package com.cafeflow.common.protocol;

public final class NetworkConstants {
    public static final int DEFAULT_TCP_PORT = 8888;
    public static final int DEFAULT_HTTP_PORT = 8080;
    public static final String DEFAULT_MULTICAST_GROUP = "239.255.10.10";
    public static final int DEFAULT_MULTICAST_PORT = 9876;
    public static final int DEFAULT_RMI_PORT = 1099;
    public static final String RMI_SERVICE_NAME = "CafeAdminService";
    public static final String MULTICAST_DISCOVERY_PREFIX = "CAFEFLOW_SERVER";
    public static final String MULTICAST_EVENT_PREFIX = "CAFEFLOW_EVENT";

    private NetworkConstants() {
    }
}
