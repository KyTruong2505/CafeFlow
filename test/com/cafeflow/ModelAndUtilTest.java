package com.cafeflow;

import com.cafeflow.common.model.Order;
import com.cafeflow.common.model.OrderItem;
import com.cafeflow.common.model.OrderItemStatus;
import com.cafeflow.common.model.OrderStatus;
import com.cafeflow.common.model.Role;
import com.cafeflow.common.model.SelectedOption;
import com.cafeflow.common.model.UserAccount;
import com.cafeflow.common.util.FormatUtil;
import com.cafeflow.common.util.PasswordUtil;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.EnumSet;
import java.util.List;

public final class ModelAndUtilTest {
    public static void runAll(TestRunner runner) {
        runner.run("PasswordUtil hashes with salt and verifies", ModelAndUtilTest::testPasswordHashing);
        runner.run("FormatUtil formats VND and computes deterministic SHA-256", ModelAndUtilTest::testFormatAndHash);
        runner.run("OrderItem computes unitFinalPrice and lineTotal from options", ModelAndUtilTest::testOrderItemPricing);
        runner.run("Order aggregates status from item statuses", ModelAndUtilTest::testOrderStatusAggregation);
        runner.run("UserAccount supports multi-role and hides passwordHash on serialization", ModelAndUtilTest::testUserSerialization);
    }

    private static void testPasswordHashing() {
        String h1 = PasswordUtil.hashPassword("123456");
        String h2 = PasswordUtil.hashPassword("123456");
        TestAssert.assertFalse(h1.equals("123456"), "Hash must not be plaintext");
        TestAssert.assertFalse(h1.equals(h2), "Each hash must use a random salt");
        TestAssert.assertTrue(PasswordUtil.verifyPassword("123456", h1), "Correct password must verify");
        TestAssert.assertFalse(PasswordUtil.verifyPassword("wrong", h1), "Wrong password must fail");
    }

    private static void testFormatAndHash() {
        TestAssert.assertEquals("35.000 đ", FormatUtil.formatVnd(35000L), "VND formatting");
        TestAssert.assertEquals("0 đ", FormatUtil.formatVnd(0L), "Zero VND formatting");
        String d1 = FormatUtil.sha256Hex("T01|ITEM1:2");
        String d2 = FormatUtil.sha256Hex("T01|ITEM1:2");
        String d3 = FormatUtil.sha256Hex("T01|ITEM1:3");
        TestAssert.assertEquals(d1, d2, "Same input gives same hash");
        TestAssert.assertFalse(d1.equals(d3), "Different input gives different hash");
    }

    private static void testOrderItemPricing() {
        List<SelectedOption> opts = List.of(
                new SelectedOption("Size", "L", 10000L),
                new SelectedOption("Topping", "Kem cheese", 10000L),
                new SelectedOption("Mức đường", "70%", 0L));
        OrderItem item = new OrderItem("OI-1", "M-01", "Trà Sữa Ô Long", 35000L, 2, opts, "Ít đá");
        TestAssert.assertEquals(55000L, item.getUnitFinalPrice(), "Unit final price = base + options");
        TestAssert.assertEquals(110000L, item.getLineTotal(), "Line total = unitFinalPrice * quantity");
        TestAssert.assertEquals(OrderItemStatus.NEW, item.getStatus(), "Initial item status is NEW");
    }

    private static void testOrderStatusAggregation() {
        OrderItem i1 = new OrderItem("OI-1", "M-01", "Cà phê sữa", 29000L, 1, List.of(), "");
        OrderItem i2 = new OrderItem("OI-2", "M-02", "Trà đào", 39000L, 1, List.of(), "");
        Order order = new Order("ORD-1", "SES-1", "T01", "Bàn 01", 1, "U-1", "Lan", System.currentTimeMillis(), List.of(i1, i2));
        OrderItem item0 = order.getItems().get(0);
        OrderItem item1 = order.getItems().get(1);

        TestAssert.assertEquals(OrderStatus.NEW, order.computeStatus(), "All NEW -> NEW");

        item0.setStatus(OrderItemStatus.IN_PROGRESS);
        TestAssert.assertEquals(OrderStatus.IN_PROGRESS, order.computeStatus(), "Any IN_PROGRESS -> IN_PROGRESS");

        item0.setStatus(OrderItemStatus.READY);
        item1.setStatus(OrderItemStatus.READY);
        TestAssert.assertEquals(OrderStatus.READY, order.computeStatus(), "All READY -> READY");

        item0.setStatus(OrderItemStatus.SERVED);
        TestAssert.assertEquals(OrderStatus.READY, order.computeStatus(), "Mix SERVED and READY -> READY");

        item1.setStatus(OrderItemStatus.CANCELLED);
        TestAssert.assertEquals(OrderStatus.SERVED, order.computeStatus(), "SERVED + CANCELLED -> SERVED");

        item0.setStatus(OrderItemStatus.CANCELLED);
        TestAssert.assertEquals(OrderStatus.CANCELLED, order.computeStatus(), "All CANCELLED -> CANCELLED");
    }

    private static void testUserSerialization() throws Exception {
        UserAccount user = new UserAccount(
                "U-1",
                "admin",
                "Quản lý Minh",
                PasswordUtil.hashPassword("secret"),
                EnumSet.of(Role.WAITER, Role.CASHIER),
                true);
        TestAssert.assertTrue(user.hasRole(Role.WAITER), "User has WAITER");
        TestAssert.assertTrue(user.hasRole(Role.CASHIER), "User has CASHIER");
        TestAssert.assertFalse(user.hasRole(Role.MANAGER), "User does not have MANAGER");

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ObjectOutputStream oos = new ObjectOutputStream(baos)) {
            oos.writeObject(user.toSafeCopy());
        }
        try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(baos.toByteArray()))) {
            UserAccount deserialized = (UserAccount) ois.readObject();
            TestAssert.assertEquals("admin", deserialized.getUsername(), "Username serialized");
            TestAssert.assertTrue(deserialized.hasRole(Role.CASHIER), "Roles serialized");
            TestAssert.assertEquals(null, deserialized.getPasswordHash(), "Safe copy must not expose password hash");
        }
    }
}
