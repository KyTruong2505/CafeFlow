package com.cafeflow.common.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class TableSession implements Serializable {
    private static final long serialVersionUID = 1L;

    private String id;
    private String tableId;
    private String tableName;
    private String openedByUserId;
    private String openedByName;
    private long openedAt;
    private long closedAt;
    private SessionStatus status;
    private List<String> orderIds;
    private String paymentId;

    public TableSession(
            String id,
            String tableId,
            String tableName,
            String openedByUserId,
            String openedByName,
            long openedAt,
            SessionStatus status) {
        this.id = id;
        this.tableId = tableId;
        this.tableName = tableName;
        this.openedByUserId = openedByUserId;
        this.openedByName = openedByName;
        this.openedAt = openedAt;
        this.closedAt = 0L;
        this.status = status;
        this.orderIds = new ArrayList<>();
    }

    public String getId() {
        return id;
    }

    public String getTableId() {
        return tableId;
    }

    public String getTableName() {
        return tableName;
    }

    public String getOpenedByUserId() {
        return openedByUserId;
    }

    public String getOpenedByName() {
        return openedByName;
    }

    public long getOpenedAt() {
        return openedAt;
    }

    public long getClosedAt() {
        return closedAt;
    }

    public void setClosedAt(long closedAt) {
        this.closedAt = closedAt;
    }

    public SessionStatus getStatus() {
        return status;
    }

    public void setStatus(SessionStatus status) {
        this.status = status;
    }

    public List<String> getOrderIds() {
        return new ArrayList<>(orderIds);
    }

    public void addOrderId(String orderId) {
        this.orderIds.add(orderId);
    }

    /** Chuyển cả phiên sang bàn khác (khách đổi chỗ). */
    public void relocateTo(String newTableId, String newTableName) {
        this.tableId = newTableId;
        this.tableName = newTableName;
    }

    /** Gộp bàn: phiên nguồn không còn giữ đơn nào. */
    public void clearOrderIds() {
        this.orderIds.clear();
    }

    public int nextRoundNumber() {
        return orderIds.size() + 1;
    }

    public String getPaymentId() {
        return paymentId;
    }

    public void setPaymentId(String paymentId) {
        this.paymentId = paymentId;
    }

    public TableSession deepCopy() {
        TableSession copy = new TableSession(
                id, tableId, tableName, openedByUserId, openedByName, openedAt, status);
        copy.closedAt = closedAt;
        copy.orderIds = new ArrayList<>(orderIds);
        copy.paymentId = paymentId;
        return copy;
    }
}
