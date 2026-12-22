package com.cafeflow.common.model;

import com.cafeflow.common.util.FormatUtil;

import java.io.Serializable;
import java.util.Locale;

/**
 * Mã giảm giá / chương trình khuyến mãi áp dụng khi thanh toán.
 * Server là nơi tính toán chính thức (authoritative); Client chỉ dùng để xem trước số tiền giảm.
 */
public class Voucher implements Serializable {
    private static final long serialVersionUID = 1L;

    public enum DiscountType {
        PERCENT("Giảm theo %"),
        FIXED("Giảm số tiền");

        private final String displayName;

        DiscountType(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }

    private String code;
    private String name;
    private DiscountType type;
    private long value;
    private long maxDiscount;
    private long minSubtotal;
    private boolean active;

    public Voucher(
            String code,
            String name,
            DiscountType type,
            long value,
            long maxDiscount,
            long minSubtotal,
            boolean active) {
        this.code = normalizeCode(code);
        this.name = name == null ? "" : name.trim();
        this.type = type == null ? DiscountType.PERCENT : type;
        this.value = value;
        this.maxDiscount = Math.max(0L, maxDiscount);
        this.minSubtotal = Math.max(0L, minSubtotal);
        this.active = active;
    }

    public static String normalizeCode(String raw) {
        return raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT).replaceAll("\\s+", "");
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public DiscountType getType() {
        return type;
    }

    public long getValue() {
        return value;
    }

    public long getMaxDiscount() {
        return maxDiscount;
    }

    public long getMinSubtotal() {
        return minSubtotal;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    /** Lý do không áp dụng được cho tạm tính này, hoặc null nếu hợp lệ. */
    public String checkApplicable(long subtotal) {
        if (!active) {
            return "Mã " + code + " đã ngừng áp dụng";
        }
        if (subtotal < minSubtotal) {
            return "Mã " + code + " chỉ áp dụng cho hóa đơn từ " + FormatUtil.formatVnd(minSubtotal);
        }
        return null;
    }

    /** Số tiền giảm cho tạm tính (đã chặn trần và không vượt quá tạm tính). Trả 0 nếu không hợp lệ. */
    public long computeDiscount(long subtotal) {
        if (subtotal <= 0 || checkApplicable(subtotal) != null) {
            return 0L;
        }
        long discount;
        if (type == DiscountType.PERCENT) {
            discount = subtotal * Math.min(100L, Math.max(0L, value)) / 100L;
            if (maxDiscount > 0) {
                discount = Math.min(discount, maxDiscount);
            }
        } else {
            discount = Math.max(0L, value);
        }
        return Math.min(discount, subtotal);
    }

    public String describe() {
        StringBuilder sb = new StringBuilder();
        if (type == DiscountType.PERCENT) {
            sb.append("Giảm ").append(value).append("%");
            if (maxDiscount > 0) {
                sb.append(" (tối đa ").append(FormatUtil.formatVnd(maxDiscount)).append(")");
            }
        } else {
            sb.append("Giảm ").append(FormatUtil.formatVnd(value));
        }
        if (minSubtotal > 0) {
            sb.append(" · HĐ từ ").append(FormatUtil.formatVnd(minSubtotal));
        }
        return sb.toString();
    }

    public Voucher deepCopy() {
        return new Voucher(code, name, type, value, maxDiscount, minSubtotal, active);
    }

    @Override
    public String toString() {
        return code + " — " + describe();
    }
}
