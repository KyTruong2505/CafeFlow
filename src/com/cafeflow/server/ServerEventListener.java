package com.cafeflow.server;

public interface ServerEventListener {
    void onNetworkLog(String category, String message);

    void onStateOrConnectionsChanged();
}
