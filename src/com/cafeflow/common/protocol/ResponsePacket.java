package com.cafeflow.common.protocol;

import java.io.Serializable;

public class ResponsePacket implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String correlationId;
    private final String requestId;
    private final boolean success;
    private final boolean duplicate;
    private final String errorCode;
    private final String message;
    private final Serializable data;
    private final long stateVersion;

    public ResponsePacket(
            String correlationId,
            String requestId,
            boolean success,
            boolean duplicate,
            String errorCode,
            String message,
            Serializable data,
            long stateVersion) {
        this.correlationId = correlationId;
        this.requestId = requestId;
        this.success = success;
        this.duplicate = duplicate;
        this.errorCode = errorCode;
        this.message = message;
        this.data = data;
        this.stateVersion = stateVersion;
    }

    public static ResponsePacket ok(
            String correlationId,
            String requestId,
            boolean duplicate,
            String message,
            Serializable data,
            long stateVersion) {
        return new ResponsePacket(correlationId, requestId, true, duplicate, null, message, data, stateVersion);
    }

    public static ResponsePacket fail(
            String correlationId,
            String requestId,
            String errorCode,
            String message,
            long stateVersion) {
        return new ResponsePacket(correlationId, requestId, false, false, errorCode, message, null, stateVersion);
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public String getRequestId() {
        return requestId;
    }

    public boolean isSuccess() {
        return success;
    }

    public boolean isDuplicate() {
        return duplicate;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public String getMessage() {
        return message;
    }

    public Serializable getData() {
        return data;
    }

    public long getStateVersion() {
        return stateVersion;
    }
}
