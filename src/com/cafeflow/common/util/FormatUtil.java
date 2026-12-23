package com.cafeflow.common.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class FormatUtil {
    private static final DecimalFormat VND_FORMAT;
    private static final DateTimeFormatter TIME_FMT =
            DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter DATE_TIME_FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy");

    static {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.of("vi", "VN"));
        symbols.setGroupingSeparator('.');
        VND_FORMAT = new DecimalFormat("#,##0", symbols);
    }

    private FormatUtil() {
    }

    public static String formatVnd(long amount) {
        return VND_FORMAT.format(amount) + " đ";
    }

    /** Dạng rút gọn cho trục biểu đồ: 950k, 1,2tr, 15tr. */
    public static String formatVndShort(long amount) {
        long abs = Math.abs(amount);
        String sign = amount < 0 ? "-" : "";
        if (abs >= 1_000_000L) {
            double m = abs / 1_000_000.0;
            String txt = m >= 10 ? String.valueOf(Math.round(m)) : String.format(Locale.ROOT, "%.1f", m).replace('.', ',');
            if (txt.endsWith(",0")) txt = txt.substring(0, txt.length() - 2);
            return sign + txt + "tr";
        }
        if (abs >= 1_000L) {
            return sign + Math.round(abs / 1000.0) + "k";
        }
        return sign + abs;
    }

    public static String formatTime(long epochMillis) {
        return TIME_FMT.format(Instant.ofEpochMilli(epochMillis));
    }

    public static String formatDateTime(long epochMillis) {
        return DATE_TIME_FMT.format(Instant.ofEpochMilli(epochMillis));
    }

    public static String formatDate(LocalDate date) {
        return DATE_FMT.format(date);
    }

    public static LocalDate toLocalDate(long epochMillis) {
        return Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate();
    }

    public static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest((input == null ? "" : input).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
