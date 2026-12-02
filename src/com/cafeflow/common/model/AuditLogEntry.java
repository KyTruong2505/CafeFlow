package com.cafeflow.common.model;

import java.io.Serializable;

public class AuditLogEntry implements Serializable {
    private static final long serialVersionUID = 1L;

    private String id;
    private long timestamp;
    private String userId;
    private String actorName;
    private String action;
    private String target;
    private String detail;

    public AuditLogEntry(
            String id,
            long timestamp,
            String userId,
            String actorName,
            String action,
            String target,
            String detail) {
        this.id = id;
        this.timestamp = timestamp;
        this.userId = userId;
        this.actorName = actorName;
        this.action = action;
        this.target = target;
        this.detail = detail;
    }

    public String getId() {
        return id;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public String getUserId() {
        return userId;
    }

    public String getActorName() {
        return actorName;
    }

    public String getAction() {
        return action;
    }

    public String getTarget() {
        return target;
    }

    public String getDetail() {
        return detail;
    }

    public AuditLogEntry deepCopy() {
        return new AuditLogEntry(id, timestamp, userId, actorName, action, target, detail);
    }
}
