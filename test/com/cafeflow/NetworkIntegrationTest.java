package com.cafeflow;

import com.cafeflow.client.net.CafeNetworkClient;
import com.cafeflow.client.net.CafeNetworkClient.ClientEventListener;
import com.cafeflow.client.net.CafeRmiClient;
import com.cafeflow.client.net.MulticastDiscoveryClient;
import com.cafeflow.common.model.CafeStateSnapshot;
import com.cafeflow.common.model.DashboardReport;
import com.cafeflow.common.model.NetworkMonitorSnapshot;
import com.cafeflow.common.model.Order;
import com.cafeflow.common.model.OrderItemStatus;
import com.cafeflow.common.protocol.ActionType;
import com.cafeflow.common.protocol.NetworkConstants;
import com.cafeflow.common.protocol.ProtocolPayloads.CreateOrderRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.OrderItemDraft;
import com.cafeflow.common.protocol.ProtocolPayloads.UpdateItemStatusRequest;
import com.cafeflow.common.protocol.PushEventPacket;
import com.cafeflow.common.protocol.ResponsePacket;
import com.cafeflow.common.util.SimpleJson;
import com.cafeflow.server.CafeAdminRemoteImpl;
import com.cafeflow.server.CafeStore;
import com.cafeflow.server.HttpSocketServer;
import com.cafeflow.server.MulticastBroadcaster;
import com.cafeflow.server.PersistenceManager;
import com.cafeflow.server.TcpServerEngine;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.rmi.RemoteException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public final class NetworkIntegrationTest {
    public static void runAll(TestRunner runner) {
        runner.run("TCP concurrent clients exchange orders, push updates, and enforce wire idempotency", NetworkIntegrationTest::testTcpConcurrentAndIdempotency);
        runner.run("TCP client recovers latest state after disconnect and reconnect sync", NetworkIntegrationTest::testReconnectSync);
        runner.run("UDP Multicast discovers running CaféFlow server on LAN/loopback", NetworkIntegrationTest::testMulticastDiscovery);
        runner.run("Java RMI executes manager reports, menu toggles, and rejects unauthorized roles", NetworkIntegrationTest::testRmiAdminAndRbac);
        runner.run("TCP Server handles concurrent parallel order bursts safely", NetworkIntegrationTest::testConcurrentBurstOrders);
        runner.run("Customer self-order client sends orders over TCP and receives live Barista push updates", NetworkIntegrationTest::testCustomerSelfOrderTcpFlow);
        runner.run("Customer client fetches public table list over TCP before joining table", NetworkIntegrationTest::testCustomerPublicTableFetchOverTcp);
        runner.run("HTTP ServerSocket serves QR menu, enforces single-device QR lock, syncs with TCP Barista, and supports Web POS", NetworkIntegrationTest::testHttpQrOrderingDeviceLockAndWebPosSync);
    }

    private static void testTcpConcurrentAndIdempotency() throws Exception {
        Path tempDir = Files.createTempDirectory("cafeflow-net-tcp-");
        CafeStore store = new CafeStore(new PersistenceManager(tempDir));
        TcpServerEngine tcpServer = new TcpServerEngine(store, 0, null);
        tcpServer.start();
        int tcpPort = tcpServer.getListeningPort();

        CafeNetworkClient waiterClient = new CafeNetworkClient();
        CafeNetworkClient baristaClient = new CafeNetworkClient();
        try {
            CountDownLatch baristaSawOrder = new CountDownLatch(1);
            CountDownLatch waiterSawReady = new CountDownLatch(1);
            AtomicReference<CafeStateSnapshot> latestBaristaSnap = new AtomicReference<>();

            baristaClient.setListener(new ClientEventListener() {
                @Override
                public void onPushEvent(PushEventPacket event) {
                    latestBaristaSnap.set(event.getSnapshot());
                    if (event.getSnapshot() != null && !event.getSnapshot().getOrders().isEmpty()) {
                        baristaSawOrder.countDown();
                    }
                }
            });

            waiterClient.setListener(new ClientEventListener() {
                @Override
                public void onPushEvent(PushEventPacket event) {
                    if (event.getSnapshot() != null && event.getSnapshot().getOrders().stream()
                            .flatMap(o -> o.getItems().stream())
                            .anyMatch(i -> i.getStatus() == OrderItemStatus.READY)) {
                        waiterSawReady.countDown();
                    }
                }
            });

            waiterClient.connectAndLogin("127.0.0.1", tcpPort, "phucvu", "123456");
            baristaClient.connectAndLogin("127.0.0.1", tcpPort, "phache", "123456");

            String menuItemId = waiterClient.getCurrentSnapshot().getMenuItems().get(0).getId();
            CreateOrderRequest orderReq = new CreateOrderRequest(
                    "T01", List.of(new OrderItemDraft(menuItemId, 2, List.of(), "Ít đá")));

            ResponsePacket r1 = waiterClient.send(ActionType.CREATE_ORDER, "WIRE-REQ-1", orderReq);
            ResponsePacket r2 = waiterClient.send(ActionType.CREATE_ORDER, "WIRE-REQ-1", orderReq);

            TestAssert.assertTrue(r1.isSuccess(), "First TCP order succeeds");
            TestAssert.assertFalse(r1.isDuplicate(), "First TCP order not duplicate");
            TestAssert.assertTrue(r2.isSuccess(), "Duplicate TCP order returns cached success");
            TestAssert.assertTrue(r2.isDuplicate(), "Duplicate TCP order flagged duplicate=true");

            TestAssert.assertTrue(baristaSawOrder.await(3, TimeUnit.SECONDS), "Barista must receive TCP push for new order");
            Order created = (Order) r1.getData();
            String itemId = created.getItems().get(0).getId();

            ResponsePacket prog = baristaClient.send(ActionType.UPDATE_ITEM_STATUS, "WIRE-BAR-1",
                    new UpdateItemStatusRequest(created.getId(), itemId, OrderItemStatus.IN_PROGRESS));
            ResponsePacket ready = baristaClient.send(ActionType.UPDATE_ITEM_STATUS, "WIRE-BAR-2",
                    new UpdateItemStatusRequest(created.getId(), itemId, OrderItemStatus.READY));
            TestAssert.assertTrue(prog.isSuccess() && ready.isSuccess(), "Barista status transitions succeed over TCP");

            TestAssert.assertTrue(waiterSawReady.await(3, TimeUnit.SECONDS), "Waiter must receive TCP push when drink is READY");
            TestAssert.assertEquals(1, waiterClient.syncState().getOrders().size(), "Only 1 order exists despite duplicate send");
        } finally {
            waiterClient.disconnect();
            baristaClient.disconnect();
            tcpServer.stop();
        }
    }

    private static void testReconnectSync() throws Exception {
        Path tempDir = Files.createTempDirectory("cafeflow-net-reconn-");
        CafeStore store = new CafeStore(new PersistenceManager(tempDir));
        TcpServerEngine tcpServer = new TcpServerEngine(store, 0, null);
        tcpServer.start();
        int tcpPort = tcpServer.getListeningPort();

        CafeNetworkClient waiterClient = new CafeNetworkClient();
        CafeNetworkClient baristaClient = new CafeNetworkClient();
        try {
            waiterClient.connectAndLogin("127.0.0.1", tcpPort, "phucvu", "123456");
            baristaClient.connectAndLogin("127.0.0.1", tcpPort, "phache", "123456");

            String menuItemId = waiterClient.getCurrentSnapshot().getMenuItems().get(0).getId();
            ResponsePacket r1 = waiterClient.send(ActionType.CREATE_ORDER, "RECONN-1",
                    new CreateOrderRequest("T02", List.of(new OrderItemDraft(menuItemId, 1, List.of(), ""))));
            Order ord = (Order) r1.getData();
            String itemId = ord.getItems().get(0).getId();

            // Simulate Waiter losing network temporarily
            waiterClient.simulateDropConnectionKeepSession();

            // Barista advances item while Waiter is offline
            baristaClient.send(ActionType.UPDATE_ITEM_STATUS, "RECONN-B1",
                    new UpdateItemStatusRequest(ord.getId(), itemId, OrderItemStatus.IN_PROGRESS));
            baristaClient.send(ActionType.UPDATE_ITEM_STATUS, "RECONN-B2",
                    new UpdateItemStatusRequest(ord.getId(), itemId, OrderItemStatus.READY));

            // Waiter reconnects with preserved authToken and syncs full state
            CafeStateSnapshot synced = waiterClient.reconnectAndSyncNow();
            Order syncedOrd = synced.getOrders().stream()
                    .filter(o -> o.getId().equals(ord.getId())).findFirst().orElseThrow();
            TestAssert.assertEquals(OrderItemStatus.READY, syncedOrd.getItems().get(0).getStatus(),
                    "Reconnected client sees READY status missed while offline");
        } finally {
            waiterClient.disconnect();
            baristaClient.disconnect();
            tcpServer.stop();
        }
    }

    private static void testMulticastDiscovery() throws Exception {
        int testMcastPort = 19876;
        MulticastBroadcaster broadcaster = new MulticastBroadcaster(
                "127.0.0.1", 8888, 1099, NetworkConstants.DEFAULT_MULTICAST_GROUP, testMcastPort);
        broadcaster.start();
        try {
            var discovered = MulticastDiscoveryClient.discoverServer(
                    NetworkConstants.DEFAULT_MULTICAST_GROUP, testMcastPort, 3500);
            TestAssert.assertNotNull(discovered, "Multicast discovery must find running server");
            TestAssert.assertEquals(8888, discovered.tcpPort, "Discovered TCP port matches");
            TestAssert.assertEquals(1099, discovered.rmiPort, "Discovered RMI port matches");
        } finally {
            broadcaster.stop();
        }
    }

    private static void testRmiAdminAndRbac() throws Exception {
        Path tempDir = Files.createTempDirectory("cafeflow-net-rmi-");
        CafeStore store = new CafeStore(new PersistenceManager(tempDir));
        TcpServerEngine tcpServer = new TcpServerEngine(store, 0, null);
        tcpServer.start();

        int testRmiPort = 11099;
        CafeAdminRemoteImpl rmiServer = new CafeAdminRemoteImpl(store, tcpServer, null);
        rmiServer.startRegistryAndBind("127.0.0.1", testRmiPort);

        CafeNetworkClient waiterClient = new CafeNetworkClient();
        CafeNetworkClient managerClient = new CafeNetworkClient();
        try {
            waiterClient.connectAndLogin("127.0.0.1", tcpServer.getListeningPort(), "phucvu", "123456");
            managerClient.connectAndLogin("127.0.0.1", tcpServer.getListeningPort(), "quanly", "123456");

            CafeRmiClient rmiClient = new CafeRmiClient("127.0.0.1", testRmiPort);
            DashboardReport report = rmiClient.getDashboardReport(
                    managerClient.getAuthToken(), LocalDate.now(), LocalDate.now());
            TestAssert.assertNotNull(report, "RMI returns DashboardReport for manager");

            NetworkMonitorSnapshot monitor = rmiClient.getNetworkMonitor(managerClient.getAuthToken());
            TestAssert.assertTrue(monitor.getConnectedClients().size() >= 2, "RMI monitor reports >= 2 connected TCP clients");

            // Waiter token must be rejected via RMI
            TestAssert.assertThrowsChecked(RemoteException.class,
                    () -> rmiClient.getDashboardReport(waiterClient.getAuthToken(), LocalDate.now(), LocalDate.now()),
                    "Waiter token rejected over Java RMI");

            // Manager toggles menu item via RMI
            String firstMenuId = managerClient.getCurrentSnapshot().getMenuItems().get(0).getId();
            var toggled = rmiClient.toggleMenuAvailability(managerClient.getAuthToken(), firstMenuId, false);
            TestAssert.assertFalse(toggled.isAvailable(), "RMI toggle updates menu availability");
        } finally {
            waiterClient.disconnect();
            managerClient.disconnect();
            rmiServer.stopAndUnexport();
            tcpServer.stop();
        }
    }

    private static void testConcurrentBurstOrders() throws Exception {
        Path tempDir = Files.createTempDirectory("cafeflow-net-burst-");
        CafeStore store = new CafeStore(new PersistenceManager(tempDir));
        TcpServerEngine tcpServer = new TcpServerEngine(store, 0, null);
        tcpServer.start();
        int port = tcpServer.getListeningPort();

        List<CafeNetworkClient> clients = List.of(
                new CafeNetworkClient(), new CafeNetworkClient(), new CafeNetworkClient(), new CafeNetworkClient());
        try {
            for (CafeNetworkClient c : clients) {
                c.connectAndLogin("127.0.0.1", port, "phucvu", "123456");
            }
            String menuId = clients.get(0).getCurrentSnapshot().getMenuItems().get(0).getId();

            CountDownLatch ready = new CountDownLatch(clients.size());
            CountDownLatch startGate = new CountDownLatch(1);
            CountDownLatch done = new CountDownLatch(clients.size());
            AtomicReference<Throwable> error = new AtomicReference<>();

            for (int idx = 0; idx < clients.size(); idx++) {
                final int n = idx;
                final CafeNetworkClient c = clients.get(idx);
                new Thread(() -> {
                    try {
                        ready.countDown();
                        startGate.await(3, TimeUnit.SECONDS);
                        String tableId = String.format("T%02d", n + 1);
                        ResponsePacket res = c.send(ActionType.CREATE_ORDER, "BURST-" + n,
                                new CreateOrderRequest(tableId, List.of(new OrderItemDraft(menuId, 1, List.of(), ""))));
                        if (!res.isSuccess()) {
                            throw new AssertionError("Burst order failed: " + res.getMessage());
                        }
                    } catch (Throwable t) {
                        error.compareAndSet(null, t);
                    } finally {
                        done.countDown();
                    }
                }).start();
            }

            TestAssert.assertTrue(ready.await(3, TimeUnit.SECONDS), "All burst threads ready");
            startGate.countDown();
            TestAssert.assertTrue(done.await(5, TimeUnit.SECONDS), "All burst orders finished");
            if (error.get() != null) {
                throw new AssertionError("Burst thread failed", error.get());
            }

            CafeStateSnapshot snap = clients.get(0).syncState();
            TestAssert.assertEquals(4, snap.getOrders().size(), "All 4 concurrent orders persisted without lost updates");
        } finally {
            for (CafeNetworkClient c : clients) {
                c.disconnect();
            }
            tcpServer.stop();
        }
    }

    private static void testCustomerSelfOrderTcpFlow() throws Exception {
        Path tempDir = Files.createTempDirectory("cafeflow-net-guest-");
        CafeStore store = new CafeStore(new PersistenceManager(tempDir));
        TcpServerEngine tcpServer = new TcpServerEngine(store, 0, null);
        tcpServer.start();
        int port = tcpServer.getListeningPort();

        CafeNetworkClient guestClient = new CafeNetworkClient();
        CafeNetworkClient baristaClient = new CafeNetworkClient();
        try {
            CountDownLatch baristaSawGuestOrder = new CountDownLatch(1);
            CountDownLatch guestSawReady = new CountDownLatch(1);

            baristaClient.setListener(new ClientEventListener() {
                @Override
                public void onPushEvent(PushEventPacket event) {
                    if (event.getSnapshot() != null && event.getSnapshot().getOrders().stream()
                            .anyMatch(o -> o.getTableId().equals("T03"))) {
                        baristaSawGuestOrder.countDown();
                    }
                }
            });

            guestClient.setListener(new ClientEventListener() {
                @Override
                public void onPushEvent(PushEventPacket event) {
                    if (event.getCustomerSnapshot() != null
                            && event.getCustomerSnapshot().getTableOrders().stream()
                                    .flatMap(o -> o.getItems().stream())
                                    .anyMatch(i -> i.getStatus() == OrderItemStatus.READY)) {
                        guestSawReady.countDown();
                    }
                }
            });

            baristaClient.connectAndLogin("127.0.0.1", port, "phache", "123456");
            var joinRes = guestClient.connectAsCustomer("127.0.0.1", port, "B03");
            TestAssert.assertEquals("T03", joinRes.table.getId(), "Guest joined B03 -> T03");

            String itemId = joinRes.menuItems.get(0).getId();
            ResponsePacket orderRes = guestClient.send(ActionType.CUSTOMER_CREATE_ORDER, "G-WIRE-1",
                    new CreateOrderRequest("T03", List.of(new OrderItemDraft(itemId, 1, List.of(), "Nóng"))));
            TestAssert.assertTrue(orderRes.isSuccess(), "Guest order over TCP succeeds");
            TestAssert.assertTrue(baristaSawGuestOrder.await(3, TimeUnit.SECONDS),
                    "Barista receives TCP push for customer self-order");

            Order created = (Order) orderRes.getData();
            String oiId = created.getItems().get(0).getId();
            baristaClient.send(ActionType.UPDATE_ITEM_STATUS, "B-G1",
                    new UpdateItemStatusRequest(created.getId(), oiId, OrderItemStatus.IN_PROGRESS));
            baristaClient.send(ActionType.UPDATE_ITEM_STATUS, "B-G2",
                    new UpdateItemStatusRequest(created.getId(), oiId, OrderItemStatus.READY));

            TestAssert.assertTrue(guestSawReady.await(3, TimeUnit.SECONDS),
                    "Customer self-order client receives live READY status push");
        } finally {
            guestClient.disconnect();
            baristaClient.disconnect();
            tcpServer.stop();
        }
    }

    private static void testCustomerPublicTableFetchOverTcp() throws Exception {
        Path tempDir = Files.createTempDirectory("cafeflow-net-custtables-");
        CafeStore store = new CafeStore(new PersistenceManager(tempDir));
        TcpServerEngine tcpServer = new TcpServerEngine(store, 0, null);
        tcpServer.start();

        CafeNetworkClient guest = new CafeNetworkClient();
        try {
            var tables = guest.fetchPublicTables("127.0.0.1", tcpServer.getListeningPort());
            TestAssert.assertEquals(12, tables.size(), "Customer receives 12 public tables over TCP");
            var join = guest.joinTableOnExistingConnection("B04");
            TestAssert.assertEquals("T04", join.table.getId(), "Joined table T04 on existing TCP socket");
        } finally {
            guest.disconnect();
            tcpServer.stop();
        }
    }

    @SuppressWarnings("unchecked")
    private static void testHttpQrOrderingDeviceLockAndWebPosSync() throws Exception {
        Path tempDir = Files.createTempDirectory("cafeflow-http-qr-");
        CafeStore store = new CafeStore(new PersistenceManager(tempDir));
        TcpServerEngine tcpServer = new TcpServerEngine(store, 0, null);
        tcpServer.start();
        HttpSocketServer httpServer = new HttpSocketServer(store, tcpServer, 0, "127.0.0.1", null);
        httpServer.start();
        int httpPort = httpServer.getListeningPort();

        CafeNetworkClient tcpBarista = new CafeNetworkClient();
        try {
            // Custom domain configuration updates QR URL format cleanly
            httpServer.setPublicBaseUrl("https://cafe.demo.vn/");
            TestAssert.assertEquals("https://cafe.demo.vn/q/B06?k=tok123",
                    httpServer.buildTableQrUrl("B06", "tok123"),
                    "Custom domain QR URL formatted accurately");
            httpServer.setPublicBaseUrl("http://127.0.0.1:" + httpPort);

            CountDownLatch baristaReceivedWebQrOrder = new CountDownLatch(1);
            tcpBarista.setListener(new ClientEventListener() {
                @Override
                public void onPushEvent(PushEventPacket event) {
                    if (event.getSnapshot() != null && event.getSnapshot().getOrders().stream()
                            .anyMatch(o -> "T06".equals(o.getTableId()))) {
                        baristaReceivedWebQrOrder.countDown();
                    }
                }
            });
            var baristaLogin = tcpBarista.connectAndLogin("127.0.0.1", tcpServer.getListeningPort(), "phache", "123456");
            var b06 = baristaLogin.snapshot.getTables().stream()
                    .filter(t -> "B06".equals(t.getCode())).findFirst().orElseThrow();
            String menuId = baristaLogin.snapshot.getMenuItems().get(0).getId();

            // 1. Fetch QR page HTML & SVG QR endpoint via URLConnection (Bài 4)
            String qrHtml = httpRequest("GET", "http://127.0.0.1:" + httpPort + "/q/B06?k=" + b06.getQrToken(), null, Map.of());
            TestAssert.assertTrue(qrHtml.contains("CaféFlow") && qrHtml.contains("B06"), "Customer QR Web HTML loads");
            String svg = httpRequest("GET", "http://127.0.0.1:" + httpPort + "/api/qr.svg?text=B06", null, Map.of());
            TestAssert.assertTrue(svg.startsWith("<svg"), "SVG QR endpoint renders valid SVG");

            // 2. Device 1 scans B06 QR -> acquires exclusive lock
            Map<String, Object> join1 = SimpleJson.parseObject(httpRequest(
                    "POST",
                    "http://127.0.0.1:" + httpPort + "/api/customer/join",
                    SimpleJson.stringify(Map.of(
                            "tableCode", "B06",
                            "qrToken", b06.getQrToken(),
                            "deviceId", "IPHONE-DEV-001",
                            "deviceHint", "iPhone Safari")),
                    Map.of()));
            TestAssert.assertEquals(Boolean.TRUE, join1.get("ok"), "Device 1 joins B06 QR successfully");
            String guestToken = String.valueOf(join1.get("guestToken"));

            // 3. Device 2 scans the SAME B06 QR while Device 1 is ordering -> BLOCKED
            Map<String, Object> join2 = SimpleJson.parseObject(httpRequest(
                    "POST",
                    "http://127.0.0.1:" + httpPort + "/api/customer/join",
                    SimpleJson.stringify(Map.of(
                            "tableCode", "B06",
                            "qrToken", b06.getQrToken(),
                            "deviceId", "ANDROID-DEV-999",
                            "deviceHint", "Android Chrome")),
                    Map.of()));
            TestAssert.assertEquals(Boolean.FALSE, join2.get("ok"), "Device 2 blocked from active QR");
            TestAssert.assertEquals("TABLE_QR_LOCKED", join2.get("errorCode"), "Error code is TABLE_QR_LOCKED");

            // 4. Device 1 places order over HTTP -> Desktop TCP Barista receives live push!
            Map<String, Object> ordRes = SimpleJson.parseObject(httpRequest(
                    "POST",
                    "http://127.0.0.1:" + httpPort + "/api/customer/order",
                    SimpleJson.stringify(Map.of(
                            "requestId", "WEB-QR-ORD-1",
                            "tableId", "T06",
                            "items", List.of(Map.of(
                                    "menuItemId", menuId,
                                    "quantity", 2,
                                    "note", "Ít đá",
                                    "selectedOptions", List.of())))),
                    Map.of("X-Guest-Token", guestToken)));
            TestAssert.assertEquals(Boolean.TRUE, ordRes.get("ok"), "Customer places order over HTTP QR");
            TestAssert.assertTrue(baristaReceivedWebQrOrder.await(3, TimeUnit.SECONDS),
                    "Desktop TCP Barista immediately receives push from Web QR order");

            // 5. Device 1 calls staff over HTTP
            Map<String, Object> callRes = SimpleJson.parseObject(httpRequest(
                    "POST",
                    "http://127.0.0.1:" + httpPort + "/api/customer/call-staff",
                    SimpleJson.stringify(Map.of("requestId", "WEB-CALL-1", "reason", "Xin thêm giấy ăn")),
                    Map.of("X-Guest-Token", guestToken)));
            TestAssert.assertEquals(Boolean.TRUE, callRes.get("ok"), "Customer calls staff over HTTP");

            // 6. Staff logs in via Web POS from another device (thungan2) & processes payment -> unlocks QR
            Map<String, Object> staffLogin = SimpleJson.parseObject(httpRequest(
                    "POST",
                    "http://127.0.0.1:" + httpPort + "/api/staff/login",
                    SimpleJson.stringify(Map.of("username", "thungan2", "password", "123456")),
                    Map.of()));
            TestAssert.assertEquals(Boolean.TRUE, staffLogin.get("ok"), "Cashier 2 logs in via Web POS");
            String staffToken = String.valueOf(staffLogin.get("authToken"));

            Map<String, Object> custState = SimpleJson.parseObject(httpRequest(
                    "GET",
                    "http://127.0.0.1:" + httpPort + "/api/customer/state",
                    null,
                    Map.of("X-Guest-Token", guestToken)));
            Map<String, Object> snapMap = (Map<String, Object>) custState.get("snapshot");
            Map<String, Object> activeSession = (Map<String, Object>) snapMap.get("activeSession");
            String sessionId = String.valueOf(activeSession.get("id"));
            long totalDue = ((Number) snapMap.get("totalDue")).longValue();

            Map<String, Object> payRes = SimpleJson.parseObject(httpRequest(
                    "POST",
                    "http://127.0.0.1:" + httpPort + "/api/staff/process-payment",
                    SimpleJson.stringify(Map.of(
                            "requestId", "WEB-PAY-1",
                            "sessionId", sessionId,
                            "method", "BANK_TRANSFER",
                            "amountTendered", totalDue,
                            "closeTableImmediately", true,
                            "note", "VietQR")),
                    Map.of("X-Auth-Token", staffToken)));
            TestAssert.assertEquals(Boolean.TRUE, payRes.get("ok"), "Web POS cashier completes payment");

            // 7. After payment & close, Device 2 can now scan B06 QR for a brand-new customer!
            Map<String, Object> join2AfterPay = SimpleJson.parseObject(httpRequest(
                    "POST",
                    "http://127.0.0.1:" + httpPort + "/api/customer/join",
                    SimpleJson.stringify(Map.of(
                            "tableCode", "B06",
                            "qrToken", b06.getQrToken(),
                            "deviceId", "ANDROID-DEV-999",
                            "deviceHint", "Android Chrome")),
                    Map.of()));
            TestAssert.assertEquals(Boolean.TRUE, join2AfterPay.get("ok"),
                    "Next customer device can scan B06 QR once previous session is paid & closed");
        } finally {
            tcpBarista.disconnect();
            httpServer.stop();
            tcpServer.stop();
        }
    }

    @SuppressWarnings("deprecation")
    private static String httpRequest(String method, String urlStr, String jsonBody, Map<String, String> headers)
            throws Exception {
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(3000);
        conn.setReadTimeout(3000);
        for (Map.Entry<String, String> h : headers.entrySet()) {
            conn.setRequestProperty(h.getKey(), h.getValue());
        }
        if (jsonBody != null) {
            byte[] bodyBytes = jsonBody.getBytes(StandardCharsets.UTF_8);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("Content-Length", String.valueOf(bodyBytes.length));
            try (OutputStream os = conn.getOutputStream()) {
                os.write(bodyBytes);
                os.flush();
            }
        }
        int status = conn.getResponseCode();
        InputStream is = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
        if (is == null) {
            return "";
        }
        try (is) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
