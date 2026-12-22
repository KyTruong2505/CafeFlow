package com.cafeflow.common.model;

import java.io.Serializable;

public class CafeTable implements Serializable {
    private static final long serialVersionUID = 1L;

    private String id;
    private String code;
    private String name;
    private String area;
    private int seats;
    private TableStatus status;
    private String currentSessionId;
    private String qrToken;
    private boolean qrLocked;
    private String qrLockedDeviceHint;
    private long qrLockedAt;

    public CafeTable(
            String id,
            String code,
            String name,
            String area,
            int seats,
            TableStatus status,
            String currentSessionId) {
        this(id, code, name, area, seats, status, currentSessionId, null, false, null, 0L);
    }

    public CafeTable(
            String id,
            String code,
            String name,
            String area,
            int seats,
            TableStatus status,
            String currentSessionId,
            String qrToken,
            boolean qrLocked,
            String qrLockedDeviceHint,
            long qrLockedAt) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.area = area;
        this.seats = seats;
        this.status = status;
        this.currentSessionId = currentSessionId;
        this.qrToken = qrToken;
        this.qrLocked = qrLocked;
        this.qrLockedDeviceHint = qrLockedDeviceHint;
        this.qrLockedAt = qrLockedAt;
    }

    public String getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getArea() {
        return area;
    }

    public int getSeats() {
        return seats;
    }

    public TableStatus getStatus() {
        return status;
    }

    public void setStatus(TableStatus status) {
        this.status = status;
    }

    public String getCurrentSessionId() {
        return currentSessionId;
    }

    public void setCurrentSessionId(String currentSessionId) {
        this.currentSessionId = currentSessionId;
    }

    public String getQrToken() {
        return qrToken;
    }

    public void setQrToken(String qrToken) {
        this.qrToken = qrToken;
    }

    public boolean isQrLocked() {
        return qrLocked;
    }

    public void setQrLocked(boolean qrLocked) {
        this.qrLocked = qrLocked;
    }

    public String getQrLockedDeviceHint() {
        return qrLockedDeviceHint;
    }

    public void setQrLockedDeviceHint(String qrLockedDeviceHint) {
        this.qrLockedDeviceHint = qrLockedDeviceHint;
    }

    public long getQrLockedAt() {
        return qrLockedAt;
    }

    public void setQrLockedAt(long qrLockedAt) {
        this.qrLockedAt = qrLockedAt;
    }

    public CafeTable deepCopy() {
        return new CafeTable(
                id, code, name, area, seats, status, currentSessionId,
                qrToken, qrLocked, qrLockedDeviceHint, qrLockedAt);
    }
}
