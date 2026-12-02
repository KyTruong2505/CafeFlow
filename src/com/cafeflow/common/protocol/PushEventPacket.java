package com.cafeflow.common.protocol;

import com.cafeflow.common.model.CafeStateSnapshot;

import java.io.Serializable;

public class PushEventPacket implements Serializable {
    private static final long serialVersionUID = 1L;

    private final PushEventType eventType;
    private final String summary;
    private final long stateVersion;
    private final CafeStateSnapshot snapshot;
    private final long emittedAt;

    public PushEventPacket(
            PushEventType eventType,
            String summary,
            long stateVersion,
            CafeStateSnapshot snapshot) {
        this.eventType = eventType;
        this.summary = summary;
        this.stateVersion = stateVersion;
        this.snapshot = snapshot;
        this.emittedAt = System.currentTimeMillis();
    }

    public PushEventType getEventType() {
        return eventType;
    }

    public String getSummary() {
        return summary;
    }

    public long getStateVersion() {
        return stateVersion;
    }

    public CafeStateSnapshot getSnapshot() {
        return snapshot;
    }

    public long getEmittedAt() {
        return emittedAt;
    }
}
