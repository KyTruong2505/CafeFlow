package com.cafeflow;

import com.cafeflow.common.model.CafeTable;
import com.cafeflow.common.model.DashboardReport;
import com.cafeflow.common.model.MenuItem;
import com.cafeflow.common.model.Order;
import com.cafeflow.common.model.OrderItem;
import com.cafeflow.common.model.OrderItemStatus;
import com.cafeflow.common.model.Payment;
import com.cafeflow.common.model.PaymentMethod;
import com.cafeflow.common.model.PaymentStatus;
import com.cafeflow.common.model.Role;
import com.cafeflow.common.model.SelectedOption;
import com.cafeflow.common.model.ServiceCall;
import com.cafeflow.common.model.TableSession;
import com.cafeflow.common.model.TableStatus;
import com.cafeflow.common.protocol.ProtocolPayloads.CancelItemRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.CreateOrderRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.LoginResult;
import com.cafeflow.common.protocol.ProtocolPayloads.OrderItemDraft;
import com.cafeflow.common.protocol.ProtocolPayloads.ProcessPaymentRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.RefundPaymentRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.SaveMenuItemRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.SaveUserRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.UpdateItemStatusRequest;
import com.cafeflow.server.CafeStore;
import com.cafeflow.server.PersistenceManager;
import com.cafeflow.server.StoreException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;

public final class CafeStoreTest {
    public static void runAll(TestRunner runner) {
        runner.run("CafeStore enforces RBAC across roles and multi-role accounts", CafeStoreTest::testRbacAndMultiRole);
        runner.run("CafeStore supports multi-round table session and price snapshot", CafeStoreTest::testMultiRoundAndPriceSnapshot);
        runner.run("CafeStore rejects out-of-stock items and enforces server option pricing", CafeStoreTest::testOutOfStockAndAuthoritativePricing);
        runner.run("CafeStore enforces item status transitions and cancellation permissions", CafeStoreTest::testStatusTransitionsAndCancelRules);
        runner.run("CafeStore guarantees idempotency for duplicate and conflicting requestIds", CafeStoreTest::testIdempotency);
        runner.run("CafeStore processes cash/transfer payments, refund, and excludes unpaid/refunded from report", CafeStoreTest::testPaymentRefundAndReports);
        runner.run("CafeStore supports customer self-order with idempotency and table isolation", CafeStoreTest::testCustomerSelfOrder);
        runner.run("CafeStore seeds second cashier thungan2 and lists sanitized tables for customer app", CafeStoreTest::testSecondCashierAndPublicTableList);
        runner.run("CafeStore assigns unique table QR tokens and locks active QR to a single device", CafeStoreTest::testUniqueTableQrTokensAndExclusiveDeviceLock);
        runner.run("CafeStore expires idle QR lock without orders, retains lock after ordering, and releases on payment/unlock", CafeStoreTest::testQrLockLifecycleAndUnlock);
        runner.run("CafeStore handles customer call-staff requests with idempotency and staff resolution", CafeStoreTest::testCustomerServiceCallAndResolution);
    }

    private static CafeStore newTempStore() throws Exception {
        Path tempDir = Files.createTempDirectory("cafeflow-store-test-");
        return new CafeStore(new PersistenceManager(tempDir));
    }

    private static void testRbacAndMultiRole() throws Exception {
        CafeStore store = newTempStore();
        LoginResult waiterLogin = store.login("phucvu", "123456");
        LoginResult baristaLogin = store.login("phache", "123456");
        LoginResult managerLogin = store.login("quanly", "123456");

        TestAssert.assertThrows(StoreException.class, () -> store.login("phucvu", "wrong"), "Wrong password rejected");
        TestAssert.assertThrows(StoreException.class,
                () -> store.saveMenuItem(baristaLogin.authToken, new SaveMenuItemRequest(null, "CAT-1", "Món lậu", 10000L, "", true, List.of())),
                "Barista cannot edit menu");
        TestAssert.assertThrows(StoreException.class,
                () -> store.openTable(baristaLogin.authToken, "REQ-1", "T01"),
                "Barista cannot open table");

        // Manager creates a multi-role user (WAITER + CASHIER)
        var comboUser = store.saveUser(managerLogin.authToken, new SaveUserRequest(
                null, "combo", "Nhân viên Đa năng", "pass123", EnumSet.of(Role.WAITER, Role.CASHIER), true));
        LoginResult comboLogin = store.login("combo", "pass123");
        TestAssert.assertTrue(comboLogin.user.hasRole(Role.WAITER), "Combo user has WAITER");
        TestAssert.assertTrue(comboLogin.user.hasRole(Role.CASHIER), "Combo user has CASHIER");
        TestAssert.assertNotNull(comboUser.getId(), "Saved user has ID");

        store.openTable(waiterLogin.authToken, "REQ-2", "T01");
        // Combo user can create order (WAITER) and later pay (CASHIER), but cannot access manager reports
        TestAssert.assertThrows(StoreException.class,
                () -> store.getDashboardReport(comboLogin.authToken, LocalDate.now(), LocalDate.now()),
                "WAITER+CASHIER cannot view manager report");
    }

    private static void testMultiRoundAndPriceSnapshot() throws Exception {
        CafeStore store = newTempStore();
        String waiterToken = store.login("phucvu", "123456").authToken;
        String managerToken = store.login("quanly", "123456").authToken;

        MenuItem coffee = store.getSnapshot(waiterToken).getMenuItems().get(0);
        long oldBasePrice = coffee.getPrice();

        // Round 1 opens T01 automatically or explicitly
        TableSession s1 = store.openTable(waiterToken, "R-OPEN-1", "T01").data;
        Order round1 = store.createOrder(waiterToken, "R-ORD-1", new CreateOrderRequest(
                "T01",
                List.of(new OrderItemDraft(coffee.getId(), 2, List.of(), "Ít đá")))).data;
        TestAssert.assertEquals(1, round1.getRoundNumber(), "First order is round 1");
        TestAssert.assertEquals(oldBasePrice * 2, round1.computeActiveTotal(), "Round 1 total uses initial price");

        // Manager updates menu item price later
        store.saveMenuItem(managerToken, new SaveMenuItemRequest(
                coffee.getId(),
                coffee.getCategoryId(),
                coffee.getName(),
                oldBasePrice + 15000L,
                coffee.getDescription(),
                true,
                coffee.getOptionGroups()));

        // Round 2 in same session uses new price, while Round 1 keeps snapshot price
        Order round2 = store.createOrder(waiterToken, "R-ORD-2", new CreateOrderRequest(
                "T01",
                List.of(new OrderItemDraft(coffee.getId(), 1, List.of(), "")))).data;
        TestAssert.assertEquals(2, round2.getRoundNumber(), "Second order is round 2");
        TestAssert.assertEquals(s1.getId(), round2.getSessionId(), "Round 2 stays in same TableSession");

        var snapshot = store.getSnapshot(waiterToken);
        Order persistedRound1 = snapshot.getOrders().stream()
                .filter(o -> o.getId().equals(round1.getId())).findFirst().orElseThrow();
        TestAssert.assertEquals(oldBasePrice, persistedRound1.getItems().get(0).getUnitBasePrice(),
                "Old order item keeps snapshot price after menu price change");
    }

    private static void testOutOfStockAndAuthoritativePricing() throws Exception {
        CafeStore store = newTempStore();
        String waiterToken = store.login("phucvu", "123456").authToken;
        String managerToken = store.login("quanly", "123456").authToken;

        MenuItem itemWithOptions = store.getSnapshot(waiterToken).getMenuItems().stream()
                .filter(m -> !m.getOptionGroups().isEmpty())
                .findFirst().orElseThrow();

        // Client sends tampered extraPrice = 0 for a priced option; server must charge authoritative extraPrice
        var firstGroup = itemWithOptions.getOptionGroups().stream()
                .filter(g -> g.getOptions().stream().anyMatch(o -> o.getExtraPrice() > 0))
                .findFirst().orElseThrow();
        var paidOpt = firstGroup.getOptions().stream().filter(o -> o.getExtraPrice() > 0).findFirst().orElseThrow();

        Order ord = store.createOrder(waiterToken, "R-AUTH-PRICE", new CreateOrderRequest(
                "T02",
                List.of(new OrderItemDraft(
                        itemWithOptions.getId(),
                        1,
                        List.of(new SelectedOption(firstGroup.getName(), paidOpt.getName(), 0L)),
                        "")))).data;
        TestAssert.assertEquals(
                itemWithOptions.getPrice() + paidOpt.getExtraPrice(),
                ord.getItems().get(0).getUnitFinalPrice(),
                "Server must use authoritative option extraPrice");

        // Mark item unavailable -> ordering must fail
        store.toggleMenuAvailability(managerToken, itemWithOptions.getId(), false);
        TestAssert.assertThrows(StoreException.class,
                () -> store.createOrder(waiterToken, "R-OOS", new CreateOrderRequest(
                        "T02", List.of(new OrderItemDraft(itemWithOptions.getId(), 1, List.of(), "")))),
                "Out-of-stock item cannot be ordered");
    }

    private static void testStatusTransitionsAndCancelRules() throws Exception {
        CafeStore store = newTempStore();
        String waiterToken = store.login("phucvu", "123456").authToken;
        String baristaToken = store.login("phache", "123456").authToken;
        String managerToken = store.login("quanly", "123456").authToken;

        MenuItem item = store.getSnapshot(waiterToken).getMenuItems().get(0);
        Order order = store.createOrder(waiterToken, "R-ST-1", new CreateOrderRequest(
                "T03",
                List.of(
                        new OrderItemDraft(item.getId(), 1, List.of(), "Ly 1"),
                        new OrderItemDraft(item.getId(), 1, List.of(), "Ly 2")))).data;
        String i1 = order.getItems().get(0).getId();
        String i2 = order.getItems().get(1).getId();

        // Waiter cannot jump NEW -> SERVED directly
        TestAssert.assertThrows(StoreException.class,
                () -> store.updateItemStatus(waiterToken, "R-BAD-1", new UpdateItemStatusRequest(order.getId(), i1, OrderItemStatus.SERVED)),
                "Cannot skip IN_PROGRESS and READY");

        // Waiter can cancel NEW item with reason, cannot cancel with blank reason
        TestAssert.assertThrows(StoreException.class,
                () -> store.cancelOrderItem(waiterToken, "R-CAN-BLANK", new CancelItemRequest(order.getId(), i2, "   ")),
                "Cancel requires non-blank reason");
        OrderItem cancelled = store.cancelOrderItem(waiterToken, "R-CAN-2", new CancelItemRequest(order.getId(), i2, "Khách đổi ý")).data;
        TestAssert.assertEquals(OrderItemStatus.CANCELLED, cancelled.getStatus(), "NEW item cancelled by waiter");

        // Barista moves i1: NEW -> IN_PROGRESS -> READY
        store.updateItemStatus(baristaToken, "R-PR-1", new UpdateItemStatusRequest(order.getId(), i1, OrderItemStatus.IN_PROGRESS));
        // Waiter CANNOT cancel once IN_PROGRESS
        TestAssert.assertThrows(StoreException.class,
                () -> store.cancelOrderItem(waiterToken, "R-CAN-FAIL", new CancelItemRequest(order.getId(), i1, "Trễ")),
                "Waiter cannot cancel IN_PROGRESS item");
        // Barista marks READY, Waiter marks SERVED
        store.updateItemStatus(baristaToken, "R-RD-1", new UpdateItemStatusRequest(order.getId(), i1, OrderItemStatus.READY));
        OrderItem served = store.updateItemStatus(waiterToken, "R-SV-1", new UpdateItemStatusRequest(order.getId(), i1, OrderItemStatus.SERVED)).data;
        TestAssert.assertEquals(OrderItemStatus.SERVED, served.getStatus(), "Waiter serves READY item");

        // Manager cannot cancel already SERVED item
        TestAssert.assertThrows(StoreException.class,
                () -> store.cancelOrderItem(managerToken, "R-CAN-SV", new CancelItemRequest(order.getId(), i1, "Test")),
                "Served item cannot be individually cancelled");
    }

    private static void testIdempotency() throws Exception {
        CafeStore store = newTempStore();
        String waiterToken = store.login("phucvu", "123456").authToken;
        MenuItem item = store.getSnapshot(waiterToken).getMenuItems().get(0);

        CreateOrderRequest payload = new CreateOrderRequest(
                "T04", List.of(new OrderItemDraft(item.getId(), 2, List.of(), "Không đường")));
        var first = store.createOrder(waiterToken, "REQ-IDEM-100", payload);
        var second = store.createOrder(waiterToken, "REQ-IDEM-100", payload);

        TestAssert.assertFalse(first.duplicate, "First execution is not duplicate");
        TestAssert.assertTrue(second.duplicate, "Second execution with same requestId is flagged duplicate");
        TestAssert.assertEquals(first.data.getId(), second.data.getId(), "Same Order ID returned");
        TestAssert.assertEquals(1, store.getSnapshot(waiterToken).getOrders().size(), "Only 1 order created in store");

        // Different payload with same requestId must throw CONFLICT
        CreateOrderRequest tamperedPayload = new CreateOrderRequest(
                "T04", List.of(new OrderItemDraft(item.getId(), 5, List.of(), "Khác số lượng")));
        TestAssert.assertThrows(StoreException.class,
                () -> store.createOrder(waiterToken, "REQ-IDEM-100", tamperedPayload),
                "Same requestId with different payload must fail");
    }

    private static void testPaymentRefundAndReports() throws Exception {
        CafeStore store = newTempStore();
        String waiterToken = store.login("phucvu", "123456").authToken;
        String cashierToken = store.login("thungan", "123456").authToken;
        String managerToken = store.login("quanly", "123456").authToken;

        MenuItem item1 = store.getSnapshot(waiterToken).getMenuItems().get(0);
        MenuItem item2 = store.getSnapshot(waiterToken).getMenuItems().get(1);

        // Table T05: serving (unpaid) -> MUST NOT count into revenue
        store.createOrder(waiterToken, "R-UNPAID", new CreateOrderRequest(
                "T05", List.of(new OrderItemDraft(item1.getId(), 3, List.of(), ""))));

        // Table T06: paid in CASH
        Order o6 = store.createOrder(waiterToken, "R-PAID-6", new CreateOrderRequest(
                "T06", List.of(new OrderItemDraft(item1.getId(), 2, List.of(), "")))).data;
        store.requestPayment(waiterToken, "R-REQPAY-6", "T06");
        CafeTable t6 = store.getSnapshot(waiterToken).getTables().stream()
                .filter(t -> t.getId().equals("T06")).findFirst().orElseThrow();
        TestAssert.assertEquals(TableStatus.WAITING_PAYMENT, t6.getStatus(), "Table transitions to WAITING_PAYMENT");

        long due6 = o6.computeActiveTotal();
        TestAssert.assertThrows(StoreException.class,
                () -> store.processPayment(cashierToken, "R-LOW-CASH",
                        new ProcessPaymentRequest(o6.getSessionId(), PaymentMethod.CASH, due6 - 1000L, false, "")),
                "Insufficient cash rejected");

        Payment p6 = store.processPayment(cashierToken, "R-PAY-6",
                new ProcessPaymentRequest(o6.getSessionId(), PaymentMethod.CASH, due6 + 20000L, false, "")).data;
        TestAssert.assertEquals(20000L, p6.getChangeAmount(), "Cash change computed accurately");
        t6 = store.getSnapshot(waiterToken).getTables().stream()
                .filter(t -> t.getId().equals("T06")).findFirst().orElseThrow();
        TestAssert.assertEquals(TableStatus.CLEANING, t6.getStatus(), "Table moves to CLEANING when closeImmediately=false");

        store.markTableCleaned(waiterToken, "R-CLN-6", "T06");
        t6 = store.getSnapshot(waiterToken).getTables().stream()
                .filter(t -> t.getId().equals("T06")).findFirst().orElseThrow();
        TestAssert.assertEquals(TableStatus.AVAILABLE, t6.getStatus(), "Table returns to AVAILABLE after cleaning");

        // Table T07: paid via BANK_TRANSFER, then refunded by MANAGER
        Order o7 = store.createOrder(waiterToken, "R-PAID-7", new CreateOrderRequest(
                "T07", List.of(new OrderItemDraft(item2.getId(), 1, List.of(), "")))).data;
        Payment p7 = store.processPayment(cashierToken, "R-PAY-7",
                new ProcessPaymentRequest(o7.getSessionId(), PaymentMethod.BANK_TRANSFER, 0L, true, "VCB")).data;
        TestAssert.assertEquals(PaymentStatus.PAID, p7.getStatus(), "Payment initially PAID");

        TestAssert.assertThrows(StoreException.class,
                () -> store.refundPayment(cashierToken, "R-REF-FAIL", new RefundPaymentRequest(p7.getId(), "Nhầm")),
                "Cashier cannot refund without MANAGER role");

        store.refundPayment(managerToken, "R-REF-OK", new RefundPaymentRequest(p7.getId(), "Hoàn tiền theo yêu cầu"));

        DashboardReport report = store.getDashboardReport(managerToken, LocalDate.now(), LocalDate.now());
        TestAssert.assertEquals(due6, report.getTotalRevenue(), "Report counts only PAID non-refunded revenue");
        TestAssert.assertEquals(1, report.getPaidBillsCount(), "Report counts 1 paid bill");
        TestAssert.assertEquals(1, report.getRefundedBillsCount(), "Report counts 1 refunded bill");
        TestAssert.assertEquals(1, report.getActiveServingTablesCount(), "T05 still active serving");
    }

    private static void testCustomerSelfOrder() throws Exception {
        CafeStore store = newTempStore();
        var join = store.joinTableAsCustomer("B08");
        TestAssert.assertEquals("T08", join.table.getId(), "B08 maps to table T08");
        TestAssert.assertNotNull(join.guestToken, "Guest receives scoped token");

        // Guest token MUST NOT access staff-only endpoints
        TestAssert.assertThrows(StoreException.class,
                () -> store.getSnapshot(join.guestToken),
                "Guest token cannot pull full staff snapshot");
        TestAssert.assertThrows(StoreException.class,
                () -> store.openTable(join.guestToken, "G-STAFF", "T01"),
                "Guest token cannot call staff openTable");

        MenuItem drink = join.menuItems.get(0);
        // Guest on T08 cannot tamper tableId to order into T01
        TestAssert.assertThrows(StoreException.class,
                () -> store.customerCreateOrder(join.guestToken, "G-HACK-1",
                        new CreateOrderRequest("T01", List.of(new OrderItemDraft(drink.getId(), 1, List.of(), "")))),
                "Guest on T08 cannot place order for T01");

        // Guest places order with idempotency
        CreateOrderRequest req = new CreateOrderRequest(
                "T08", List.of(new OrderItemDraft(drink.getId(), 2, List.of(), "Ít đá")));
        var r1 = store.customerCreateOrder(join.guestToken, "GUEST-REQ-1", req);
        var r2 = store.customerCreateOrder(join.guestToken, "GUEST-REQ-1", req);
        TestAssert.assertFalse(r1.duplicate, "First guest order is new");
        TestAssert.assertTrue(r2.duplicate, "Duplicate guest order prevented");
        TestAssert.assertEquals(r1.data.getId(), r2.data.getId(), "Returns same order ID");

        // Guest requests payment for T08
        CafeTable updated = store.customerRequestPayment(join.guestToken, "GUEST-PAY-REQ").data;
        TestAssert.assertEquals(TableStatus.WAITING_PAYMENT, updated.getStatus(), "Table moves to WAITING_PAYMENT");

        // Staff sees the customer order in snapshot
        String waiterToken = store.login("phucvu", "123456").authToken;
        long t08Orders = store.getSnapshot(waiterToken).getOrders().stream()
                .filter(o -> o.getTableId().equals("T08")).count();
        TestAssert.assertEquals(1L, t08Orders, "Staff sees exactly 1 customer order on T08");
    }

    private static void testSecondCashierAndPublicTableList() throws Exception {
        CafeStore store = newTempStore();
        LoginResult cashier2 = store.login("thungan2", "123456");
        TestAssert.assertTrue(cashier2.user.hasRole(Role.CASHIER), "thungan2 must have CASHIER role");
        TestAssert.assertFalse(cashier2.user.hasRole(Role.MANAGER), "thungan2 must not have MANAGER role");

        String waiterToken = store.login("phucvu", "123456").authToken;
        MenuItem item = store.getSnapshot(waiterToken).getMenuItems().get(0);
        Order ord = store.createOrder(waiterToken, "C2-ORD-1",
                new CreateOrderRequest("T09", List.of(new OrderItemDraft(item.getId(), 1, List.of(), "")))).data;

        List<CafeTable> publicTables = store.listTablesForCustomer();
        TestAssert.assertEquals(12, publicTables.size(), "Customer public table list has 12 tables");
        CafeTable t09 = publicTables.stream().filter(t -> t.getId().equals("T09")).findFirst().orElseThrow();
        TestAssert.assertEquals(TableStatus.SERVING, t09.getStatus(), "Public table shows SERVING status");
        TestAssert.assertEquals(null, t09.getCurrentSessionId(), "Public table list hides internal sessionId");

        Payment pay = store.processPayment(cashier2.authToken, "C2-PAY-1",
                new ProcessPaymentRequest(ord.getSessionId(), PaymentMethod.CASH, ord.computeActiveTotal(), true, "")).data;
        TestAssert.assertEquals(cashier2.user.getFullName(), pay.getCashierName(), "Payment records thungan2 cashier name");
    }

    private static void testUniqueTableQrTokensAndExclusiveDeviceLock() throws Exception {
        CafeStore store = newTempStore();
        String managerToken = store.login("quanly", "123456").authToken;
        List<CafeTable> staffTables = store.getSnapshot(managerToken).getTables();

        java.util.Set<String> tokens = new java.util.HashSet<>();
        for (CafeTable t : staffTables) {
            TestAssert.assertNotNull(t.getQrToken(), "Each table must have a QR token");
            TestAssert.assertTrue(!t.getQrToken().isBlank(), "QR token must be non-blank");
            tokens.add(t.getQrToken());
        }
        TestAssert.assertEquals(staffTables.size(), tokens.size(), "Every table must have a distinct QR token");

        // Public table list must NOT leak secret qrToken
        for (CafeTable pub : store.listTablesForCustomer()) {
            TestAssert.assertEquals(null, pub.getQrToken(), "Public table list hides secret qrToken");
        }

        CafeTable b01 = staffTables.stream().filter(t -> t.getCode().equals("B01")).findFirst().orElseThrow();

        // Wrong QR token rejected
        TestAssert.assertThrows(StoreException.class,
                () -> store.joinTableViaQr("B01", "wrong-secret", "DEV-IPHONE-1", "iPhone Safari"),
                "Spoofed QR token must be rejected");

        // First device scans valid QR -> locks B01
        var joinA1 = store.joinTableViaQr("B01", b01.getQrToken(), "DEV-IPHONE-1", "iPhone Safari");
        TestAssert.assertTrue(joinA1.table.isQrLocked(), "Table B01 marked QR-locked");

        // Same device reloads / re-scans -> allowed seamlessly
        var joinA2 = store.joinTableViaQr("B01", b01.getQrToken(), "DEV-IPHONE-1", "iPhone Safari");
        TestAssert.assertEquals(joinA1.guestToken, joinA2.guestToken, "Same device keeps active guest session");

        // Second device scans B01 while Device 1 holds lock -> BLOCKED
        TestAssert.assertThrows(StoreException.class,
                () -> store.joinTableViaQr("B01", b01.getQrToken(), "DEV-ANDROID-2", "Samsung Chrome"),
                "Second device must be blocked from scanning active QR");
    }

    private static void testQrLockLifecycleAndUnlock() throws Exception {
        CafeStore store = newTempStore();
        store.setQrIdleTimeoutMs(50L);
        String waiterToken = store.login("phucvu", "123456").authToken;
        String cashierToken = store.login("thungan", "123456").authToken;

        List<CafeTable> tables = store.getSnapshot(waiterToken).getTables();
        CafeTable b02 = tables.stream().filter(t -> t.getCode().equals("B02")).findFirst().orElseThrow();
        CafeTable b03 = tables.stream().filter(t -> t.getCode().equals("B03")).findFirst().orElseThrow();
        MenuItem drink = store.getSnapshot(waiterToken).getMenuItems().get(0);

        // 1. Device A scans B02 without ordering, then goes idle -> lock expires so Device B can scan
        store.joinTableViaQr("B02", b02.getQrToken(), "DEV-IDLE-A", "Phone A");
        Thread.sleep(80L);
        var joinB = store.joinTableViaQr("B02", b02.getQrToken(), "DEV-ACTIVE-B", "Phone B");
        TestAssert.assertNotNull(joinB.guestToken, "Device B acquires B02 after Device A idle timeout with 0 orders");

        // 2. Device B places an order -> lock must NOT expire even after idle timeout
        Order ord = store.customerCreateOrder(joinB.guestToken, "QR-ORD-1",
                new CreateOrderRequest("T02", List.of(new OrderItemDraft(drink.getId(), 1, List.of(), "")))).data;
        Thread.sleep(80L);
        TestAssert.assertThrows(StoreException.class,
                () -> store.joinTableViaQr("B02", b02.getQrToken(), "DEV-INTRUDER-C", "Phone C"),
                "Ordered table QR stays locked across idle periods");

        // 3. Staff unlocks B02 (e.g. customer's phone died) -> Device C can take over, Device B's old token dies
        store.unlockTableQr(waiterToken, "REQ-UNLK-2", "T02", false);
        TestAssert.assertThrows(StoreException.class,
                () -> store.customerCreateOrder(joinB.guestToken, "QR-ORD-OLD",
                        new CreateOrderRequest("T02", List.of(new OrderItemDraft(drink.getId(), 1, List.of(), "")))),
                "Old device guestToken invalidated after staff unlock");
        var joinC = store.joinTableViaQr("B02", b02.getQrToken(), "DEV-NEW-C", "Phone C");
        TestAssert.assertEquals(1, joinC.customerSnapshot.getTableOrders().size(),
                "Replacement device sees existing table order after staff unlock");

        // 4. Cashier completes payment and closes table -> QR lock automatically released
        store.processPayment(cashierToken, "REQ-PAY-QR2",
                new ProcessPaymentRequest(ord.getSessionId(), PaymentMethod.CASH, ord.computeActiveTotal(), true, ""));
        CafeTable afterPay = store.getSnapshot(waiterToken).getTables().stream()
                .filter(t -> t.getId().equals("T02")).findFirst().orElseThrow();
        TestAssert.assertFalse(afterPay.isQrLocked(), "Payment + table close releases QR lock automatically");
        TestAssert.assertThrows(StoreException.class,
                () -> store.customerCreateOrder(joinC.guestToken, "QR-AFTER-PAY",
                        new CreateOrderRequest("T02", List.of(new OrderItemDraft(drink.getId(), 1, List.of(), "")))),
                "Guest token invalidated once bill is paid and closed");

        // 5. Staff rotates QR token on B03 -> old printed/stolen QR token rejected
        String oldToken = b03.getQrToken();
        CafeTable rotated = store.unlockTableQr(waiterToken, "REQ-ROT-3", "T03", true).data;
        TestAssert.assertTrue(!oldToken.equals(rotated.getQrToken()), "Rotated QR token must differ from previous");
        TestAssert.assertThrows(StoreException.class,
                () -> store.joinTableViaQr("B03", oldToken, "DEV-X", "Phone X"),
                "Old rotated QR token rejected");
    }

    private static void testCustomerServiceCallAndResolution() throws Exception {
        CafeStore store = newTempStore();
        String waiterToken = store.login("phucvu", "123456").authToken;
        CafeTable b04 = store.getSnapshot(waiterToken).getTables().stream()
                .filter(t -> t.getCode().equals("B04")).findFirst().orElseThrow();

        var join = store.joinTableViaQr("B04", b04.getQrToken(), "DEV-CALL-1", "iPhone");
        var c1 = store.customerCallStaff(join.guestToken, "CALL-IDEM-1", "Xin thêm đá");
        var c2 = store.customerCallStaff(join.guestToken, "CALL-IDEM-1", "Xin thêm đá");
        TestAssert.assertFalse(c1.duplicate, "First service call is new");
        TestAssert.assertTrue(c2.duplicate, "Duplicate service call prevented");

        List<ServiceCall> active = store.getSnapshot(waiterToken).getActiveServiceCalls();
        TestAssert.assertEquals(1, active.size(), "Staff sees 1 active service call");
        TestAssert.assertEquals("Xin thêm đá", active.get(0).getReason(), "Reason matches");

        store.resolveServiceCall(waiterToken, "RESOLVE-1", c1.data.getId());
        TestAssert.assertEquals(0, store.getSnapshot(waiterToken).getActiveServiceCalls().size(),
                "Resolved service call removed from active list");
    }
}
