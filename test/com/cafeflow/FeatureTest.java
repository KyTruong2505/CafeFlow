package com.cafeflow;

import com.cafeflow.client.net.CafeNetworkClient;
import com.cafeflow.common.model.BankAccountConfig;
import com.cafeflow.common.model.CafeStateSnapshot;
import com.cafeflow.common.model.CafeTable;
import com.cafeflow.common.model.DashboardReport;
import com.cafeflow.common.model.MenuItem;
import com.cafeflow.common.model.Order;
import com.cafeflow.common.model.Payment;
import com.cafeflow.common.model.PaymentMethod;
import com.cafeflow.common.model.TableSession;
import com.cafeflow.common.model.TableStatus;
import com.cafeflow.common.model.Voucher;
import com.cafeflow.common.protocol.ActionType;
import com.cafeflow.common.protocol.ProtocolPayloads.CreateOrderRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.OrderItemDraft;
import com.cafeflow.common.protocol.ProtocolPayloads.ProcessPaymentRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.TransferTableRequest;
import com.cafeflow.common.protocol.ResponsePacket;
import com.cafeflow.common.util.QrCodeGenerator;
import com.cafeflow.common.util.SimpleJson;
import com.cafeflow.common.util.VietQrUtil;
import com.cafeflow.server.CafeStore;
import com.cafeflow.server.HttpSocketServer;
import com.cafeflow.server.PersistenceManager;
import com.cafeflow.server.StoreException;
import com.cafeflow.server.TcpServerEngine;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Kiểm thử các chức năng mở rộng: Chuyển / Gộp bàn, Mã giảm giá, VietQR, Biểu đồ doanh thu.
 */
public final class FeatureTest {
    public static void runAll(TestRunner runner) {
        runner.run("Transfer table moves the whole session to an empty table and keeps the bill payable", FeatureTest::testTransferToEmptyTable);
        runner.run("Merge table combines both bills, continues round numbers and frees the source table", FeatureTest::testMergeTables);
        runner.run("Transfer / merge rejects empty source, same table, cleaning target and unauthorized roles", FeatureTest::testTransferValidation);
        runner.run("Transfer table relocates unresolved service calls to the target table", FeatureTest::testTransferMovesUnresolvedServiceCalls);
        runner.run("Vouchers and manual discounts are validated, capped and recorded on the payment", FeatureTest::testVoucherAndManualDiscount);
        runner.run("Manager saves vouchers and bank account; both persist across restarts", FeatureTest::testSaveVoucherBankAndPersistence);
        runner.run("Dashboard report exposes daily/hourly trends, discount totals and top items sorted desc", FeatureTest::testReportTrendsAndTopItems);
        runner.run("VietQR payload follows EMVCo/NAPAS TLV format with valid CRC16 and fits the QR encoder", FeatureTest::testVietQrPayload);
        runner.run("TCP TRANSFER_TABLE and HTTP transfer / voucher payment / VietQR SVG endpoints work end-to-end", FeatureTest::testNetworkEndpoints);
    }

    private static CafeStore newTempStore(Path dir) throws Exception {
        return new CafeStore(new PersistenceManager(dir));
    }

    private static CafeStore newTempStore() throws Exception {
        return newTempStore(Files.createTempDirectory("cafeflow-feature-test-"));
    }

    private static Order order(CafeStore store, String token, String tableId, MenuItem item, int qty, String reqId) {
        return store.createOrder(token, reqId, new CreateOrderRequest(tableId,
                List.of(new OrderItemDraft(item.getId(), qty, List.of(), "")))).data;
    }

    private static CafeTable table(CafeStateSnapshot snap, String id) {
        return snap.getTables().stream().filter(t -> t.getId().equals(id)).findFirst().orElseThrow();
    }

    private static long sessionTotal(CafeStateSnapshot snap, String sessionId) {
        return snap.getOrders().stream().filter(o -> o.getSessionId().equals(sessionId))
                .mapToLong(Order::computeActiveTotal).sum();
    }

    private static void testTransferToEmptyTable() throws Exception {
        CafeStore store = newTempStore();
        String waiter = store.login("phucvu", "123456").authToken;
        String cashier = store.login("thungan", "123456").authToken;
        MenuItem item = store.getSnapshot(waiter).getMenuItems().get(0);

        Order o1 = order(store, waiter, "T01", item, 2, "TR-O1");
        long due = o1.computeActiveTotal();
        var res = store.transferTable(waiter, "TR-1", new TransferTableRequest("T01", "T05"));
        TestAssert.assertTrue(res.message.contains("chuyển"), "Message describes a transfer");

        CafeStateSnapshot snap = store.getSnapshot(waiter);
        CafeTable src = table(snap, "T01");
        CafeTable dst = table(snap, "T05");
        TestAssert.assertEquals(TableStatus.AVAILABLE, src.getStatus(), "Source table becomes AVAILABLE");
        TestAssert.assertEquals(null, src.getCurrentSessionId(), "Source table has no session");
        TestAssert.assertEquals(TableStatus.SERVING, dst.getStatus(), "Target table is SERVING");
        TestAssert.assertEquals(o1.getSessionId(), dst.getCurrentSessionId(), "Session moved to target table");
        Order moved = snap.getOrders().stream().filter(o -> o.getId().equals(o1.getId())).findFirst().orElseThrow();
        TestAssert.assertEquals("T05", moved.getTableId(), "Order now belongs to target table");
        TableSession ses = snap.getActiveSessions().stream()
                .filter(s -> s.getId().equals(o1.getSessionId())).findFirst().orElseThrow();
        TestAssert.assertEquals("T05", ses.getTableId(), "Session table id updated");

        var dup = store.transferTable(waiter, "TR-1", new TransferTableRequest("T01", "T05"));
        TestAssert.assertTrue(dup.duplicate, "Same requestId is idempotent");

        Payment p = store.processPayment(cashier, "TR-PAY",
                new ProcessPaymentRequest(o1.getSessionId(), PaymentMethod.CASH, due, true, "")).data;
        TestAssert.assertEquals(due, p.getTotalAmount(), "Bill amount unchanged after transfer");
        TestAssert.assertEquals("T05", p.getTableId(), "Payment recorded on target table");
    }

    private static void testMergeTables() throws Exception {
        CafeStore store = newTempStore();
        String waiter = store.login("phucvu", "123456").authToken;
        List<MenuItem> menu = store.getSnapshot(waiter).getMenuItems();

        Order a1 = order(store, waiter, "T02", menu.get(0), 1, "MG-A1");
        Order a2 = order(store, waiter, "T02", menu.get(1), 2, "MG-A2");
        Order b1 = order(store, waiter, "T03", menu.get(2), 1, "MG-B1");
        store.requestPayment(waiter, "MG-REQ", "T03");
        long expected = a1.computeActiveTotal() + a2.computeActiveTotal() + b1.computeActiveTotal();

        var res = store.transferTable(waiter, "MG-1", new TransferTableRequest("T02", "T03"));
        TestAssert.assertTrue(res.message.contains("gộp"), "Message describes a merge");

        CafeStateSnapshot snap = store.getSnapshot(waiter);
        CafeTable src = table(snap, "T02");
        CafeTable dst = table(snap, "T03");
        TestAssert.assertEquals(TableStatus.AVAILABLE, src.getStatus(), "Merged source table freed");
        TestAssert.assertEquals(TableStatus.SERVING, dst.getStatus(), "Target back to SERVING after merge");
        TestAssert.assertEquals(b1.getSessionId(), dst.getCurrentSessionId(), "Target keeps its own session");
        TestAssert.assertEquals(expected, sessionTotal(snap, dst.getCurrentSessionId()), "Merged bill = sum of both tables");

        List<Integer> rounds = snap.getOrders().stream()
                .filter(o -> o.getSessionId().equals(b1.getSessionId()))
                .map(Order::getRoundNumber).sorted().toList();
        TestAssert.assertEquals(List.of(1, 2, 3), rounds, "Round numbers continue on the merged session");
        TestAssert.assertFalse(snap.getActiveSessions().stream().anyMatch(s -> s.getId().equals(a1.getSessionId())),
                "Source session is closed after merge");
    }

    private static void testTransferValidation() throws Exception {
        CafeStore store = newTempStore();
        String waiter = store.login("phucvu", "123456").authToken;
        String barista = store.login("phache", "123456").authToken;
        String cashier = store.login("thungan", "123456").authToken;
        MenuItem item = store.getSnapshot(waiter).getMenuItems().get(0);

        TestAssert.assertThrows(StoreException.class,
                () -> store.transferTable(waiter, "V-1", new TransferTableRequest("T01", "T02")),
                "Cannot transfer from an empty table");
        Order o = order(store, waiter, "T01", item, 1, "V-O1");
        TestAssert.assertThrows(StoreException.class,
                () -> store.transferTable(waiter, "V-2", new TransferTableRequest("T01", "T01")),
                "Cannot transfer to the same table");
        TestAssert.assertThrows(StoreException.class,
                () -> store.transferTable(barista, "V-3", new TransferTableRequest("T01", "T02")),
                "Barista cannot transfer tables");

        Order o4 = order(store, waiter, "T04", item, 1, "V-O4");
        store.processPayment(cashier, "V-PAY4",
                new ProcessPaymentRequest(o4.getSessionId(), PaymentMethod.CASH, o4.computeActiveTotal(), false, ""));
        TestAssert.assertThrows(StoreException.class,
                () -> store.transferTable(waiter, "V-4", new TransferTableRequest("T01", "T04")),
                "Cannot move onto a table waiting to be cleaned");
        TestAssert.assertThrows(StoreException.class,
                () -> store.transferTable(waiter, "V-5", new TransferTableRequest("T04", "T06")),
                "Cannot move a paid table");

        store.transferTable(cashier, "V-6", new TransferTableRequest("T01", "T06"));
        TestAssert.assertEquals(o.getSessionId(), table(store.getSnapshot(cashier), "T06").getCurrentSessionId(),
                "Cashier is allowed to transfer");
    }

    private static void testTransferMovesUnresolvedServiceCalls() throws Exception {
        CafeStore store = newTempStore();
        String waiter = store.login("phucvu", "123456").authToken;
        CafeTable t01 = table(store.getSnapshot(waiter), "T01");
        MenuItem item = store.getSnapshot(waiter).getMenuItems().get(0);
        order(store, waiter, "T01", item, 1, "SC-O1");
        var join = store.joinTableViaQr(t01.getCode(), t01.getQrToken(), "dev-sc-1", "iPhone");
        store.customerCallStaff(join.guestToken, "SC-C1", "Xin thêm đá");

        store.transferTable(waiter, "SC-TR", new TransferTableRequest("T01", "T08"));
        CafeStateSnapshot snap = store.getSnapshot(waiter);
        TestAssert.assertEquals(1L, snap.getActiveServiceCalls().size(), "Unresolved service call kept");
        TestAssert.assertEquals("T08", snap.getActiveServiceCalls().get(0).getTableId(), "Service call moved to target tableId");
        TestAssert.assertEquals("B08", snap.getActiveServiceCalls().get(0).getTableCode(), "Service call moved to target tableCode");
        TestAssert.assertEquals("Bàn 08", snap.getActiveServiceCalls().get(0).getTableName(), "Service call moved to target tableName");
    }

    private static void testVoucherAndManualDiscount() throws Exception {
        CafeStore store = newTempStore();
        String waiter = store.login("phucvu", "123456").authToken;
        String cashier = store.login("thungan", "123456").authToken;
        MenuItem item = store.getSnapshot(waiter).getMenuItems().get(0);

        // Voucher maths (client preview uses same rules)
        Voucher pct = new Voucher("P", "x", Voucher.DiscountType.PERCENT, 10, 30000L, 0L, true);
        TestAssert.assertEquals(10000L, pct.computeDiscount(100000L), "10% of 100k = 10k");
        TestAssert.assertEquals(30000L, pct.computeDiscount(500000L), "10% capped at 30k");
        Voucher fixed = new Voucher("F", "x", Voucher.DiscountType.FIXED, 20000L, 0L, 100000L, true);
        TestAssert.assertEquals(0L, fixed.computeDiscount(80000L), "Fixed voucher below min subtotal gives 0");
        TestAssert.assertEquals(20000L, fixed.computeDiscount(120000L), "Fixed voucher gives 20k");
        TestAssert.assertEquals(5000L, new Voucher("Z", "x", Voucher.DiscountType.FIXED, 90000L, 0L, 0L, true)
                .computeDiscount(5000L), "Discount never exceeds subtotal");

        Order o = order(store, waiter, "T07", item, 4, "VC-O1");
        long subtotal = o.computeActiveTotal();
        TestAssert.assertThrows(StoreException.class, () -> store.processPayment(cashier, "VC-BAD",
                        new ProcessPaymentRequest(o.getSessionId(), PaymentMethod.CASH, subtotal, true, "", "KHONGCO", 0L)),
                "Unknown voucher rejected");
        TestAssert.assertThrows(StoreException.class, () -> store.processPayment(cashier, "VC-OFF",
                        new ProcessPaymentRequest(o.getSessionId(), PaymentMethod.CASH, subtotal, true, "", "HAPPYHOUR", 0L)),
                "Inactive voucher rejected");
        TestAssert.assertThrows(StoreException.class, () -> store.processPayment(cashier, "VC-NONOTE",
                        new ProcessPaymentRequest(o.getSessionId(), PaymentMethod.CASH, subtotal, true, "", "", 5000L)),
                "Manual discount without a reason rejected");

        long expectedDiscount = Math.min(subtotal / 10, 30000L) + 5000L;
        long expectedTotal = subtotal - expectedDiscount;
        TestAssert.assertThrows(StoreException.class, () -> store.processPayment(cashier, "VC-LOW",
                        new ProcessPaymentRequest(o.getSessionId(), PaymentMethod.CASH, expectedTotal - 1, true,
                                "Khách quen", "giam10", 5000L)),
                "Cash below discounted total rejected");
        Payment p = store.processPayment(cashier, "VC-OK", new ProcessPaymentRequest(
                o.getSessionId(), PaymentMethod.CASH, expectedTotal + 3000L, true, "Khách quen", " giam10 ", 5000L)).data;
        TestAssert.assertEquals(subtotal, p.getSubtotalAmount(), "Payment stores subtotal");
        TestAssert.assertEquals(expectedDiscount, p.getDiscountAmount(), "Payment stores voucher + manual discount");
        TestAssert.assertEquals(expectedTotal, p.getTotalAmount(), "Payment total = subtotal - discount");
        TestAssert.assertEquals(3000L, p.getChangeAmount(), "Change computed on discounted total");
        TestAssert.assertEquals("GIAM10", p.getVoucherCode(), "Voucher code normalised");

        DashboardReport rep = store.getDashboardReport(store.login("quanly", "123456").authToken,
                LocalDate.now(), LocalDate.now());
        TestAssert.assertEquals(expectedTotal, rep.getTotalRevenue(), "Revenue counts the discounted amount");
        TestAssert.assertEquals(expectedDiscount, rep.getDiscountTotal(), "Report sums discounts");
        TestAssert.assertEquals(1L, rep.getDiscountedBillsCount(), "Report counts discounted bills");
    }

    private static void testSaveVoucherBankAndPersistence() throws Exception {
        Path dir = Files.createTempDirectory("cafeflow-feature-persist-");
        CafeStore store = newTempStore(dir);
        String manager = store.login("quanly", "123456").authToken;
        String cashier = store.login("thungan", "123456").authToken;

        TestAssert.assertThrows(StoreException.class, () -> store.saveVoucher(cashier,
                new Voucher("TEST5", "x", Voucher.DiscountType.PERCENT, 5, 0L, 0L, true)), "Cashier cannot create vouchers");
        TestAssert.assertThrows(StoreException.class, () -> store.saveVoucher(manager,
                new Voucher("BAD", "x", Voucher.DiscountType.PERCENT, 150, 0L, 0L, true)), "Percent > 100 rejected");
        store.saveVoucher(manager, new Voucher("tet2027", "Lì xì Tết", Voucher.DiscountType.FIXED, 27000L, 0L, 0L, true));
        store.saveVoucher(manager, new Voucher("GIAM10", "Ưu đãi thành viên", Voucher.DiscountType.PERCENT, 12, 30000L, 0L, false));

        TestAssert.assertThrows(StoreException.class, () -> store.saveBankConfig(manager,
                new BankAccountConfig("97", "X", "123", "A", true)), "Invalid BIN / account rejected");
        store.saveBankConfig(manager, new BankAccountConfig("970422", "MB Bank", "0987 654 321", "QUAN CAFEFLOW", true));

        CafeStore reloaded = newTempStore(dir);
        CafeStateSnapshot snap = reloaded.getSnapshotInternal();
        Voucher tet = snap.getVouchers().stream().filter(v -> v.getCode().equals("TET2027")).findFirst().orElseThrow();
        TestAssert.assertEquals(27000L, tet.getValue(), "New voucher persisted with normalised code");
        Voucher g10 = snap.getVouchers().stream().filter(v -> v.getCode().equals("GIAM10")).findFirst().orElseThrow();
        TestAssert.assertFalse(g10.isActive(), "Voucher update persisted (deactivated)");
        TestAssert.assertEquals(12L, g10.getValue(), "Voucher update replaced value");
        TestAssert.assertEquals("0987654321", snap.getBankConfig().getAccountNumber(), "Bank account persisted without spaces");
        TestAssert.assertEquals("970422", snap.getBankConfig().getBankBin(), "Bank BIN persisted");
    }

    private static void testReportTrendsAndTopItems() throws Exception {
        CafeStore store = newTempStore();
        String waiter = store.login("phucvu", "123456").authToken;
        String cashier = store.login("thungan", "123456").authToken;
        String manager = store.login("quanly", "123456").authToken;
        List<MenuItem> menu = store.getSnapshot(waiter).getMenuItems();

        Order big = order(store, waiter, "T08", menu.get(1), 5, "RP-1");
        Order small = order(store, waiter, "T09", menu.get(0), 1, "RP-2");
        store.processPayment(cashier, "RP-P1", new ProcessPaymentRequest(big.getSessionId(), PaymentMethod.BANK_TRANSFER, 0L, true, ""));
        store.processPayment(cashier, "RP-P2", new ProcessPaymentRequest(small.getSessionId(), PaymentMethod.CASH, small.computeActiveTotal(), true, ""));

        DashboardReport rep = store.getDashboardReport(manager, LocalDate.now().minusDays(6), LocalDate.now());
        TestAssert.assertEquals(7L, rep.getDailyRevenue().size(), "7-day report has 7 daily buckets");
        long dailySum = rep.getDailyRevenue().stream().mapToLong(DashboardReport.DailyRevenue::getRevenue).sum();
        TestAssert.assertEquals(rep.getTotalRevenue(), dailySum, "Daily buckets sum to total revenue");
        TestAssert.assertEquals(rep.getTotalRevenue(),
                rep.getDailyRevenue().get(6).getRevenue(), "All of today's revenue lands in the last bucket");
        long hourlySum = 0L;
        for (long h : rep.getHourlyRevenue()) hourlySum += h;
        TestAssert.assertEquals(rep.getTotalRevenue(), hourlySum, "Hourly buckets sum to total revenue");
        TestAssert.assertEquals(big.computeActiveTotal() + small.computeActiveTotal(), rep.getAverageBillValue() * 2
                + (rep.getTotalRevenue() % 2), "Average bill value computed");
        TestAssert.assertEquals(menu.get(1).getId(), rep.getTopSellingItems().get(0).getMenuItemId(),
                "Best seller (qty 5) is listed first");
    }

    private static void testVietQrPayload() {
        TestAssert.assertEquals("29B1", VietQrUtil.crc16CcittHex("123456789"), "CRC16/CCITT-FALSE reference vector");
        String payload = VietQrUtil.buildPayload("970436", "1234567890", 125000L, "Bàn 05 – Thanh toán");
        TestAssert.assertTrue(payload.startsWith("000201010212"), "Dynamic QR header (01 version, 12 dynamic)");
        TestAssert.assertTrue(payload.contains("0010A000000727"), "NAPAS GUID present");
        TestAssert.assertTrue(payload.contains("0006970436"), "Bank BIN encoded as TLV");
        TestAssert.assertTrue(payload.contains("01101234567890"), "Account number encoded as TLV");
        TestAssert.assertTrue(payload.contains("0208QRIBFTTA"), "Transfer-to-account service code");
        TestAssert.assertTrue(payload.contains("5303704") && payload.contains("5802VN"), "VND currency and VN country");
        TestAssert.assertTrue(payload.contains("5406125000"), "Amount encoded");
        TestAssert.assertTrue(payload.contains("BAN 05 THANH TOAN"), "Purpose stripped of Vietnamese diacritics");
        String body = payload.substring(0, payload.length() - 4);
        TestAssert.assertTrue(body.endsWith("6304"), "CRC tag precedes checksum");
        TestAssert.assertEquals(VietQrUtil.crc16CcittHex(body), payload.substring(payload.length() - 4), "CRC valid");
        TestAssert.assertTrue(VietQrUtil.buildPayload("970436", "1234567890", 0L, "").contains("010211"),
                "Zero amount produces a static QR");
        boolean[][] modules = QrCodeGenerator.encodeText(payload);
        TestAssert.assertTrue(modules.length >= 21, "VietQR payload fits the built-in QR encoder");
        TestAssert.assertEquals("CAFEFLOW B05 SES0012", VietQrUtil.suggestPurpose("B05", "SES-0012"), "Suggested purpose");
    }

    private static void testNetworkEndpoints() throws Exception {
        Path tempDir = Files.createTempDirectory("cafeflow-feature-net-");
        CafeStore store = new CafeStore(new PersistenceManager(tempDir));
        TcpServerEngine tcpServer = new TcpServerEngine(store, 0, null);
        tcpServer.start();
        HttpSocketServer httpServer = new HttpSocketServer(store, tcpServer, 0, "127.0.0.1", null);
        httpServer.start();
        String base = "http://127.0.0.1:" + httpServer.getListeningPort();
        CafeNetworkClient waiterClient = new CafeNetworkClient();
        try {
            var login = waiterClient.connectAndLogin("127.0.0.1", tcpServer.getListeningPort(), "admin", "123456");
            String token = login.authToken;
            MenuItem item = login.snapshot.getMenuItems().get(0);
            order(store, token, "T10", item, 3, "NET-O1");

            ResponsePacket tcpRes = waiterClient.send(ActionType.TRANSFER_TABLE, "NET-TR",
                    new TransferTableRequest("T10", "T11"));
            TestAssert.assertTrue(tcpRes.isSuccess(), "TCP TRANSFER_TABLE succeeds: " + tcpRes.getMessage());
            TestAssert.assertEquals(TableStatus.SERVING, table(store.getSnapshotInternal(), "T11").getStatus(),
                    "TCP transfer moved the table");

            Map<String, String> auth = Map.of("X-Auth-Token", token);
            Map<String, Object> state = SimpleJson.parseObject(httpRequest("GET", base + "/api/staff/state", null, auth));
            Map<?, ?> snap = (Map<?, ?>) state.get("snapshot");
            TestAssert.assertTrue(((List<?>) snap.get("vouchers")).size() >= 3, "Staff JSON lists vouchers");
            TestAssert.assertNotNull(snap.get("bank"), "Staff JSON includes bank info");
            TestAssert.assertNotNull(snap.get("week"), "Manager JSON includes 7-day trend");

            Map<String, Object> tr = SimpleJson.parseObject(httpRequest("POST", base + "/api/staff/transfer-table",
                    SimpleJson.stringify(Map.of("requestId", "WEB-TR", "fromTableId", "T11", "toTableId", "T12")), auth));
            TestAssert.assertEquals(Boolean.TRUE, tr.get("ok"), "HTTP transfer-table succeeds");
            CafeTable t12 = table(store.getSnapshotInternal(), "T12");
            long subtotal = sessionTotal(store.getSnapshotInternal(), t12.getCurrentSessionId());

            Map<String, Object> pay = SimpleJson.parseObject(httpRequest("POST", base + "/api/staff/process-payment",
                    SimpleJson.stringify(Map.of("requestId", "WEB-PAY", "sessionId", t12.getCurrentSessionId(),
                            "method", "BANK_TRANSFER", "amountTendered", 0, "closeTableImmediately", true,
                            "note", "", "voucherCode", "SINHVIEN", "manualDiscount", 0)), auth));
            TestAssert.assertEquals(Boolean.TRUE, pay.get("ok"), "HTTP voucher payment succeeds");
            Payment p = store.getSnapshotInternal().getPayments().get(0);
            long expectedDiscount = Math.min(subtotal * 15 / 100, 25000L);
            TestAssert.assertEquals(expectedDiscount, p.getDiscountAmount(), "HTTP payment applied SINHVIEN voucher");

            String svg = httpRequest("GET", base + "/api/vietqr.svg?amount=45000&info=CAFEFLOW%20B12", null, Map.of());
            TestAssert.assertTrue(svg.startsWith("<svg"), "VietQR SVG endpoint renders a QR image");
        } finally {
            waiterClient.disconnect();
            httpServer.stop();
            tcpServer.stop();
        }
    }

    private static String httpRequest(String method, String urlStr, String jsonBody, Map<String, String> headers)
            throws Exception {
        HttpURLConnection conn = (HttpURLConnection) URI.create(urlStr).toURL().openConnection();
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
            try (OutputStream os = conn.getOutputStream()) {
                os.write(bodyBytes);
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
