package com.cafeflow.common.model;

public enum SessionStatus {
    OPEN("Đang phục vụ"),
    WAITING_PAYMENT("Chờ thanh toán"),
    PAID("Đã thanh toán"),
    CLOSED("Đã đóng");

    private final String displayName;

    SessionStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
