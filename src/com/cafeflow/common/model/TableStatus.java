package com.cafeflow.common.model;

public enum TableStatus {
    AVAILABLE("Trống"),
    SERVING("Đang phục vụ"),
    WAITING_PAYMENT("Chờ thanh toán"),
    CLEANING("Đã TT / Chờ dọn");

    private final String displayName;

    TableStatus(String displayName) {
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
