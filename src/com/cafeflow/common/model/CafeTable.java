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

    public CafeTable(
            String id,
            String code,
            String name,
            String area,
            int seats,
            TableStatus status,
            String currentSessionId) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.area = area;
        this.seats = seats;
        this.status = status;
        this.currentSessionId = currentSessionId;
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

    public CafeTable deepCopy() {
        return new CafeTable(id, code, name, area, seats, status, currentSessionId);
    }
}
