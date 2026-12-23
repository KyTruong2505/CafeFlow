package com.cafeflow.common.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class Order implements Serializable {
    private static final long serialVersionUID = 1L;

    private String id;
    private String sessionId;
    private String tableId;
    private String tableName;
    private int roundNumber;
    private String createdByUserId;
    private String createdByName;
    private long createdAt;
    private List<OrderItem> items;

    public Order(
            String id,
            String sessionId,
            String tableId,
            String tableName,
            int roundNumber,
            String createdByUserId,
            String createdByName,
            long createdAt,
            List<OrderItem> items) {
        this.id = id;
        this.sessionId = sessionId;
        this.tableId = tableId;
        this.tableName = tableName;
        this.roundNumber = roundNumber;
        this.createdByUserId = createdByUserId;
        this.createdByName = createdByName;
        this.createdAt = createdAt;
        this.items = new ArrayList<>();
        if (items != null) {
            for (OrderItem item : items) {
                this.items.add(item.deepCopy());
            }
        }
    }

    public String getId() {
        return id;
    }

    public String getSessionId() {
        return sessionId;
    }

    public String getTableId() {
        return tableId;
    }

    public String getTableName() {
        return tableName;
    }

    public int getRoundNumber() {
        return roundNumber;
    }

    public String getCreatedByUserId() {
        return createdByUserId;
    }

    public String getCreatedByName() {
        return createdByName;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    /** Dùng khi chuyển / gộp bàn: gắn đơn sang phiên & bàn mới. */
    public void relocate(String newSessionId, String newTableId, String newTableName, int newRoundNumber) {
        this.sessionId = newSessionId;
        this.tableId = newTableId;
        this.tableName = newTableName;
        this.roundNumber = newRoundNumber;
    }

    public List<OrderItem> getItems() {
        return items;
    }

    public OrderStatus computeStatus() {
        if (items.isEmpty()) {
            return OrderStatus.CANCELLED;
        }
        boolean anyActive = false;
        boolean allNew = true;
        boolean allServed = true;
        boolean allReadyOrServed = true;
        boolean anyReady = false;

        for (OrderItem item : items) {
            OrderItemStatus st = item.getStatus();
            if (st == OrderItemStatus.CANCELLED) {
                continue;
            }
            anyActive = true;
            if (st != OrderItemStatus.NEW) {
                allNew = false;
            }
            if (st != OrderItemStatus.SERVED) {
                allServed = false;
            }
            if (st == OrderItemStatus.READY) {
                anyReady = true;
            }
            if (st != OrderItemStatus.READY && st != OrderItemStatus.SERVED) {
                allReadyOrServed = false;
            }
        }

        if (!anyActive) {
            return OrderStatus.CANCELLED;
        }
        if (allServed) {
            return OrderStatus.SERVED;
        }
        if (allReadyOrServed && anyReady) {
            return OrderStatus.READY;
        }
        if (allNew) {
            return OrderStatus.NEW;
        }
        return OrderStatus.IN_PROGRESS;
    }

    public long computeActiveTotal() {
        long sum = 0L;
        for (OrderItem item : items) {
            sum += item.getActiveLineTotal();
        }
        return sum;
    }

    public Order deepCopy() {
        return new Order(
                id,
                sessionId,
                tableId,
                tableName,
                roundNumber,
                createdByUserId,
                createdByName,
                createdAt,
                items);
    }
}
