package com.cafeflow.common.model;

public enum PaymentStatus {
    PAID("Đã thanh toán"),
    REFUNDED("Đã hoàn tiền / Hủy");

    private final String displayName;

    PaymentStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
