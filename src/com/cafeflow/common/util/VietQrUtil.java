package com.cafeflow.common.util;

import com.cafeflow.common.model.BankAccountConfig;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Locale;

/**
 * Sinh chuỗi dữ liệu mã VietQR (chuẩn EMVCo Merchant-Presented QR của NAPAS 247)
 * để khách quét bằng bất kỳ ứng dụng ngân hàng nào, tự điền sẵn số tài khoản, số tiền và nội dung.
 * Cài đặt thuần Java, không phụ thuộc dịch vụ/thư viện bên ngoài.
 */
public final class VietQrUtil {
    private static final String NAPAS_GUID = "A000000727";
    private static final String SERVICE_TRANSFER_TO_ACCOUNT = "QRIBFTTA";

    private VietQrUtil() {
    }

    public static String buildPayload(BankAccountConfig config, long amount, String purpose) {
        if (config == null || !config.isUsable()) {
            throw new IllegalArgumentException("Chưa cấu hình tài khoản ngân hàng nhận chuyển khoản");
        }
        return buildPayload(config.getBankBin(), config.getAccountNumber(), amount, purpose);
    }

    public static String buildPayload(String bankBin, String accountNumber, long amount, String purpose) {
        String beneficiary = tlv("00", bankBin) + tlv("01", accountNumber);
        String merchantAccount = tlv("00", NAPAS_GUID)
                + tlv("01", beneficiary)
                + tlv("02", SERVICE_TRANSFER_TO_ACCOUNT);

        StringBuilder sb = new StringBuilder();
        sb.append(tlv("00", "01"));
        sb.append(tlv("01", amount > 0 ? "12" : "11"));
        sb.append(tlv("38", merchantAccount));
        sb.append(tlv("53", "704"));
        if (amount > 0) {
            sb.append(tlv("54", Long.toString(amount)));
        }
        sb.append(tlv("58", "VN"));
        String cleanPurpose = sanitizePurpose(purpose);
        if (!cleanPurpose.isEmpty()) {
            sb.append(tlv("62", tlv("08", cleanPurpose)));
        }
        sb.append("6304");
        sb.append(crc16CcittHex(sb.toString()));
        return sb.toString();
    }

    /** Nội dung chuyển khoản: bỏ dấu tiếng Việt, chỉ giữ chữ/số/khoảng trắng, tối đa 25 ký tự. */
    public static String sanitizePurpose(String raw) {
        if (raw == null) {
            return "";
        }
        String noAccent = Normalizer.normalize(raw, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('đ', 'd')
                .replace('Đ', 'D');
        String clean = noAccent.replaceAll("[^A-Za-z0-9 ]", " ").replaceAll("\\s+", " ").trim()
                .toUpperCase(Locale.ROOT);
        return clean.length() > 25 ? clean.substring(0, 25).trim() : clean;
    }

    /** Nội dung CK gợi ý cho một phiên bàn, VD: "CAFEFLOW B05 SES0123". */
    public static String suggestPurpose(String tableCode, String sessionId) {
        String ses = sessionId == null ? "" : sessionId.replace("-", "");
        return sanitizePurpose("CAFEFLOW " + (tableCode == null ? "" : tableCode) + " " + ses);
    }

    static String tlv(String id, String value) {
        int len = value.getBytes(StandardCharsets.UTF_8).length;
        if (len > 99) {
            throw new IllegalArgumentException("Trường VietQR " + id + " quá dài");
        }
        return id + String.format("%02d", len) + value;
    }

    /** CRC-16/CCITT-FALSE (đa thức 0x1021, giá trị khởi tạo 0xFFFF) theo chuẩn EMVCo. */
    public static String crc16CcittHex(String data) {
        int crc = 0xFFFF;
        for (byte b : data.getBytes(StandardCharsets.UTF_8)) {
            crc ^= (b & 0xFF) << 8;
            for (int i = 0; i < 8; i++) {
                crc = (crc & 0x8000) != 0 ? ((crc << 1) ^ 0x1021) : (crc << 1);
                crc &= 0xFFFF;
            }
        }
        return String.format("%04X", crc);
    }
}
