package com.cafeflow.common.model;

public enum OrderStatus {
    NEW("Mới"),
    IN_PROGRESS("Đang pha chế"),
    READY("Sẵn sàng"),
    SERVED("Đã giao"),
    CANCELLED("Đã hủy");

    private final String displayName;

    OrderStatus(String displayName) {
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
