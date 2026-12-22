package com.cafeflow;

import com.cafeflow.common.model.CafeDatabaseSnapshot;
import com.cafeflow.common.model.CafeTable;
import com.cafeflow.common.model.Order;
import com.cafeflow.common.model.Payment;
import com.cafeflow.common.model.PaymentMethod;
import com.cafeflow.common.protocol.ProtocolPayloads.CreateOrderRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.OrderItemDraft;
import com.cafeflow.common.protocol.ProtocolPayloads.ProcessPaymentRequest;
import com.cafeflow.server.CafeStore;
import com.cafeflow.server.PersistenceManager;
import com.cafeflow.server.SeedData;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class PersistenceTest {
    public static void runAll(TestRunner runner) {
        runner.run("PersistenceManager saves and reloads CafeStore across restarts", PersistenceTest::testRestartPersistence);
        runner.run("PersistenceManager exports UTF-8 receipt text file via PrintWriter", PersistenceTest::testReceiptExport);
        runner.run("PersistenceManager migrates legacy database missing QR tokens cleanly", PersistenceTest::testLegacyQrTokenMigration);
    }

    private static void testRestartPersistence() throws Exception {
        Path tempDir = Files.createTempDirectory("cafeflow-persist-");
        PersistenceManager pm1 = new PersistenceManager(tempDir);
        CafeStore store1 = new CafeStore(pm1);

        String waiterToken = store1.login("phucvu", "123456").authToken;
        String cashierToken = store1.login("thungan", "123456").authToken;
        var item = store1.getSnapshot(waiterToken).getMenuItems().get(0);

        Order order = store1.createOrder(waiterToken, "REQ-PERSIST-ORD", new CreateOrderRequest(
                "T01", List.of(new OrderItemDraft(item.getId(), 2, List.of(), "Nóng")))).data;
        Payment payment = store1.processPayment(cashierToken, "REQ-PERSIST-PAY",
                new ProcessPaymentRequest(order.getSessionId(), PaymentMethod.CASH, 200000L, true, "")).data;

        // Simulate full server restart using the same directory
        PersistenceManager pm2 = new PersistenceManager(tempDir);
        CafeStore store2 = new CafeStore(pm2);
        String newManagerToken = store2.login("quanly", "123456").authToken;
        var reloaded = store2.getSnapshot(newManagerToken);

        TestAssert.assertEquals(1, reloaded.getOrders().size(), "Reloaded store retains orders");
        TestAssert.assertEquals(1, reloaded.getPayments().size(), "Reloaded store retains payments");
        TestAssert.assertEquals(payment.getId(), reloaded.getPayments().get(0).getId(), "Reloaded payment ID matches");

        // Idempotency record also survives server restart
        String newWaiterToken = store2.login("phucvu", "123456").authToken;
        var dupResult = store2.createOrder(newWaiterToken, "REQ-PERSIST-ORD", new CreateOrderRequest(
                "T01", List.of(new OrderItemDraft(item.getId(), 2, List.of(), "Nóng"))));
        TestAssert.assertTrue(dupResult.duplicate, "Idempotency survives server restart");
        TestAssert.assertEquals(1, store2.getSnapshot(newWaiterToken).getOrders().size(), "No duplicate order after restart");
    }

    private static void testReceiptExport() throws Exception {
        Path tempDir = Files.createTempDirectory("cafeflow-receipt-");
        PersistenceManager pm = new PersistenceManager(tempDir);
        CafeStore store = new CafeStore(pm);

        String waiterToken = store.login("phucvu", "123456").authToken;
        String cashierToken = store.login("thungan", "123456").authToken;
        var item = store.getSnapshot(waiterToken).getMenuItems().get(0);

        Order order = store.createOrder(waiterToken, "REQ-RCP-1", new CreateOrderRequest(
                "T01", List.of(new OrderItemDraft(item.getId(), 1, List.of(), "Ít ngọt")))).data;
        Payment payment = store.processPayment(cashierToken, "REQ-RCP-PAY",
                new ProcessPaymentRequest(order.getSessionId(), PaymentMethod.CASH, 100000L, true, "")).data;

        Path receiptPath = pm.getReceiptFile(payment.getId());
        TestAssert.assertTrue(Files.exists(receiptPath), "Receipt text file must exist");
        String content = Files.readString(receiptPath, StandardCharsets.UTF_8);
        TestAssert.assertTrue(content.contains("CAFEFLOW"), "Receipt contains store header");
        TestAssert.assertTrue(content.contains(item.getName()), "Receipt contains Vietnamese item name");
        TestAssert.assertTrue(content.contains(payment.getId()), "Receipt contains payment ID");
    }

    private static void testLegacyQrTokenMigration() throws Exception {
        Path tempDir = Files.createTempDirectory("cafeflow-legacy-mig-");
        PersistenceManager pm = new PersistenceManager(tempDir);
        CafeDatabaseSnapshot legacy = SeedData.createInitialDatabase();
        for (CafeTable t : legacy.getTables()) {
            t.setQrToken(null);
        }
        pm.save(new CafeDatabaseSnapshot(
                legacy.getStateVersion(),
                legacy.getIdSequence(),
                legacy.getUsers(),
                legacy.getTables(),
                legacy.getSessions(),
                legacy.getCategories(),
                legacy.getMenuItems(),
                legacy.getOrders(),
                legacy.getPayments(),
                legacy.getRequestRecords(),
                legacy.getAuditLogs(),
                null));

        CafeStore migrated = new CafeStore(pm);
        String adminToken = migrated.login("admin", "123456").authToken;
        for (CafeTable t : migrated.getSnapshot(adminToken).getTables()) {
            TestAssert.assertNotNull(t.getQrToken(), "Migrated legacy table receives QR token");
            TestAssert.assertTrue(!t.getQrToken().isBlank(), "Migrated QR token is non-blank");
        }
    }
}
