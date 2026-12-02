package com.cafeflow.server;

public class StoreException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final String errorCode;

    public StoreException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
