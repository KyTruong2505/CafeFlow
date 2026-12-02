package com.cafeflow.common.model;

import java.io.Serializable;

public class RequestRecord implements Serializable {
    private static final long serialVersionUID = 1L;

    private String requestId;
    private String actionType;
    private String userId;
    private String payloadHash;
    private Serializable responseData;
    private String summaryMessage;
    private long createdAt;

    public RequestRecord(
            String requestId,
            String actionType,
            String userId,
            String payloadHash,
            Serializable responseData,
            String summaryMessage,
            long createdAt) {
        this.requestId = requestId;
        this.actionType = actionType;
        this.userId = userId;
        this.payloadHash = payloadHash;
        this.responseData = responseData;
        this.summaryMessage = summaryMessage;
        this.createdAt = createdAt;
    }

    public String getRequestId() {
        return requestId;
    }

    public String getActionType() {
        return actionType;
    }

    public String getUserId() {
        return userId;
    }

    public String getPayloadHash() {
        return payloadHash;
    }

    public Serializable getResponseData() {
        return responseData;
    }

    public String getSummaryMessage() {
        return summaryMessage;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public RequestRecord deepCopy() {
        return new RequestRecord(
                requestId, actionType, userId, payloadHash, responseData, summaryMessage, createdAt);
    }
}
