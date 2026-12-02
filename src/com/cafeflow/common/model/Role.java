package com.cafeflow.common.model;

public enum Role {
    MANAGER("Quản lý"),
    WAITER("Phục vụ"),
    BARISTA("Pha chế"),
    CASHIER("Thu ngân");

    private final String displayName;

    Role(String displayName) {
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
