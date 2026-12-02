package com.cafeflow.common.protocol;

import java.io.Serializable;

public class RequestPacket implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String correlationId;
    private final String requestId;
    private final String authToken;
    private final ActionType action;
    private final Serializable payload;
    private final long sentAt;

    public RequestPacket(
            String correlationId,
            String requestId,
            String authToken,
            ActionType action,
            Serializable payload) {
        this.correlationId = correlationId;
        this.requestId = requestId;
        this.authToken = authToken;
        this.action = action;
        this.payload = payload;
        this.sentAt = System.currentTimeMillis();
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public String getRequestId() {
        return requestId;
    }

    public String getAuthToken() {
        return authToken;
    }

    public ActionType getAction() {
        return action;
    }

    public Serializable getPayload() {
        return payload;
    }

    public long getSentAt() {
        return sentAt;
    }
}
