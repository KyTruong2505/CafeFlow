package com.cafeflow;

import com.cafeflow.common.model.Order;
import com.cafeflow.common.model.OrderItem;
import com.cafeflow.common.model.OrderItemStatus;
import com.cafeflow.common.model.OrderStatus;
import com.cafeflow.common.model.Role;
import com.cafeflow.common.model.SelectedOption;
import com.cafeflow.common.model.UserAccount;
import com.cafeflow.common.util.FormatUtil;
import com.cafeflow.common.util.LanAddressUtil;
import com.cafeflow.common.util.PasswordUtil;
import com.cafeflow.common.util.QrCodeGenerator;
import com.cafeflow.common.util.SimpleJson;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ModelAndUtilTest {
    public static void runAll(TestRunner runner) {
        runner.run("PasswordUtil hashes with salt and verifies", ModelAndUtilTest::testPasswordHashing);
        runner.run("FormatUtil formats VND and computes deterministic SHA-256", ModelAndUtilTest::testFormatAndHash);
        runner.run("OrderItem computes unitFinalPrice and lineTotal from options", ModelAndUtilTest::testOrderItemPricing);
        runner.run("Order aggregates status from item statuses", ModelAndUtilTest::testOrderStatusAggregation);
        runner.run("UserAccount supports multi-role and hides passwordHash on serialization", ModelAndUtilTest::testUserSerialization);
        runner.run("QrCodeGenerator builds valid ISO QR matrix, zero-syndrome Reed-Solomon, SVG and BufferedImage", ModelAndUtilTest::testQrCodeGenerator);
        runner.run("SimpleJson parses and stringifies nested UTF-8 objects and arrays accurately", ModelAndUtilTest::testSimpleJsonRoundTrip);
        runner.run("LanAddressUtil detects valid IPv4 LAN address and normalizes custom domain URLs", ModelAndUtilTest::testLanAddressUtil);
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

    private static void testQrCodeGenerator() {
        byte[] sample = "http://192.168.1.20:8080/q/B01?k=a1b2c3d4e5".getBytes(StandardCharsets.UTF_8);
        int eccLen = 15;
        byte[] ecc = QrCodeGenerator.computeReedSolomonRemainder(sample, eccLen);
        TestAssert.assertEquals(eccLen, ecc.length, "Reed-Solomon ECC length matches degree");
        byte[] codeword = new byte[sample.length + ecc.length];
        System.arraycopy(sample, 0, codeword, 0, sample.length);
        System.arraycopy(ecc, 0, codeword, sample.length, ecc.length);
        for (int i = 0; i < eccLen; i++) {
            TestAssert.assertEquals(0, QrCodeGenerator.gfEvalPoly(codeword, i),
                    "Reed-Solomon codeword syndrome must be 0 at root alpha^" + i);
        }

        String url = "https://order.cafeflow.vn/q/B08?k=9f8e7d6c5b";
        boolean[][] matrix = QrCodeGenerator.encodeText(url);
        int n = matrix.length;
        TestAssert.assertTrue(n >= 21 && (n - 17) % 4 == 0, "QR matrix dimension must equal 17 + 4*version");
        TestAssert.assertEquals(n, matrix[0].length, "QR matrix is square");

        // Top-left, top-right, bottom-left 7x7 finder outer corners & centers must be dark
        TestAssert.assertTrue(matrix[0][0] && matrix[3][3] && matrix[6][6], "Top-left finder pattern present");
        TestAssert.assertTrue(matrix[0][n - 1] && matrix[3][n - 4] && matrix[6][n - 7], "Top-right finder pattern present");
        TestAssert.assertTrue(matrix[n - 1][0] && matrix[n - 4][3] && matrix[n - 7][6], "Bottom-left finder pattern present");
        // Always-dark module at (n - 8, 8)
        TestAssert.assertTrue(matrix[n - 8][8], "ISO dark module at (4V+9, 8) is set");

        String svg = QrCodeGenerator.toSvg(url, 4);
        TestAssert.assertTrue(svg.startsWith("<svg") && svg.contains("<path"), "QR SVG renders vector path");
        BufferedImage img = QrCodeGenerator.toBufferedImage(url, 6, 4);
        TestAssert.assertEquals((n + 8) * 6, img.getWidth(), "QR BufferedImage width includes quiet zone * scale");
    }

    @SuppressWarnings("unchecked")
    private static void testSimpleJsonRoundTrip() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tableCode", "B05");
        payload.put("note", "Ít đá, \"không đường\"\nThêm trân châu");
        payload.put("total", 65000L);
        payload.put("locked", true);
        payload.put("items", List.of(
                Map.of("id", "M-01", "qty", 2),
                Map.of("id", "M-03", "qty", 1)));

        String json = SimpleJson.stringify(payload);
        Map<String, Object> parsed = SimpleJson.parseObject(json);
        TestAssert.assertEquals("B05", parsed.get("tableCode"), "String field round-trips");
        TestAssert.assertEquals("Ít đá, \"không đường\"\nThêm trân châu", parsed.get("note"), "Escaped UTF-8 string round-trips");
        TestAssert.assertEquals(65000L, ((Number) parsed.get("total")).longValue(), "Number round-trips");
        TestAssert.assertEquals(Boolean.TRUE, parsed.get("locked"), "Boolean round-trips");
        List<Object> items = (List<Object>) parsed.get("items");
        TestAssert.assertEquals(2, items.size(), "Nested array round-trips");
        TestAssert.assertEquals("M-01", ((Map<String, Object>) items.get(0)).get("id"), "Nested object field round-trips");
    }

    private static void testLanAddressUtil() {
        String ip = LanAddressUtil.detectPreferredLanIp();
        TestAssert.assertNotNull(ip, "Detected LAN IP is non-null");
        TestAssert.assertTrue(!ip.isBlank(), "Detected LAN IP is non-blank");

        TestAssert.assertEquals("http://192.168.1.50:8080",
                LanAddressUtil.normalizeBaseUrl("", "192.168.1.50", 8080),
                "Blank custom domain falls back to http://LAN:port");
        TestAssert.assertEquals("https://menu.cafeflow.vn",
                LanAddressUtil.normalizeBaseUrl("https://menu.cafeflow.vn/", "192.168.1.50", 8080),
                "Custom HTTPS domain trims trailing slash");
        TestAssert.assertEquals("http://cafe.local:8080",
                LanAddressUtil.normalizeBaseUrl("cafe.local:8080", "192.168.1.50", 8080),
                "Bare host:port gets http:// scheme prepended");
    }
}
