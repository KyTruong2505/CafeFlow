package com.cafeflow.common.model;

import java.io.Serializable;

public class ServiceCall implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String id;
    private final String tableId;
    private final String tableCode;
    private final String tableName;
    private final String reason;
    private final long createdAt;
    private boolean resolved;
    private String resolvedBy;
    private long resolvedAt;

    public ServiceCall(
            String id,
            String tableId,
            String tableCode,
            String tableName,
            String reason,
            long createdAt,
            boolean resolved,
            String resolvedBy,
            long resolvedAt) {
        this.id = id;
        this.tableId = tableId;
        this.tableCode = tableCode;
        this.tableName = tableName;
        this.reason = reason;
        this.createdAt = createdAt;
        this.resolved = resolved;
        this.resolvedBy = resolvedBy;
        this.resolvedAt = resolvedAt;
    }

    public String getId() {
        return id;
    }

    public String getTableId() {
        return tableId;
    }

    public String getTableCode() {
        return tableCode;
    }

    public String getTableName() {
        return tableName;
    }

    public String getReason() {
        return reason;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public boolean isResolved() {
        return resolved;
    }

    public void setResolved(boolean resolved) {
        this.resolved = resolved;
    }

    public String getResolvedBy() {
        return resolvedBy;
    }

    public void setResolvedBy(String resolvedBy) {
        this.resolvedBy = resolvedBy;
    }

    public long getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(long resolvedAt) {
        this.resolvedAt = resolvedAt;
    }

    public ServiceCall deepCopy() {
        return new ServiceCall(id, tableId, tableCode, tableName, reason, createdAt, resolved, resolvedBy, resolvedAt);
    }
}
