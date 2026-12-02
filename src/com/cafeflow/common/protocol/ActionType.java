package com.cafeflow.common.protocol;

public enum ActionType {
    LOGIN,
    LOGOUT,
    SYNC_STATE,
    PING,
    OPEN_TABLE,
    REQUEST_PAYMENT,
    MARK_TABLE_CLEANED,
    CREATE_ORDER,
    UPDATE_ITEM_STATUS,
    CANCEL_ORDER_ITEM,
    PROCESS_PAYMENT,
    REFUND_PAYMENT,
    GET_NETWORK_MONITOR
}
