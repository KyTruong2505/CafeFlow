package com.cafeflow.common.model;

import java.io.Serializable;
import java.util.List;

public class NetworkMonitorSnapshot implements Serializable {
    private static final long serialVersionUID = 1L;

    public static class ConnectedClientInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        private final String threadName;
        private final String remoteAddress;
        private final int remotePort;
        private final String username;
        private final String roles;
        private final long connectedAt;

        public ConnectedClientInfo(
                String threadName,
                String remoteAddress,
                int remotePort,
                String username,
                String roles,
                long connectedAt) {
            this.threadName = threadName;
            this.remoteAddress = remoteAddress;
            this.remotePort = remotePort;
            this.username = username;
            this.roles = roles;
            this.connectedAt = connectedAt;
        }

        public String getThreadName() {
            return threadName;
        }

        public String getRemoteAddress() {
            return remoteAddress;
        }

        public int getRemotePort() {
            return remotePort;
        }

        public String getUsername() {
            return username;
        }

        public String getRoles() {
            return roles;
        }

        public long getConnectedAt() {
            return connectedAt;
        }
    }

    private final String serverHostName;
    private final String serverIpAddress;
    private final int tcpPort;
    private final String multicastGroup;
    private final int multicastPort;
    private final int rmiPort;
    private final long totalTcpRequests;
    private final long idempotencyCacheSize;
    private final long idempotencyHits;
    private final long multicastPacketsSent;
    private final long rmiCallsHandled;
    private final List<ConnectedClientInfo> connectedClients;
    private final List<RequestRecord> recentRequestRecords;

    public NetworkMonitorSnapshot(
            String serverHostName,
            String serverIpAddress,
            int tcpPort,
            String multicastGroup,
            int multicastPort,
            int rmiPort,
            long totalTcpRequests,
            long idempotencyCacheSize,
            long idempotencyHits,
            long multicastPacketsSent,
            long rmiCallsHandled,
            List<ConnectedClientInfo> connectedClients,
            List<RequestRecord> recentRequestRecords) {
        this.serverHostName = serverHostName;
        this.serverIpAddress = serverIpAddress;
        this.tcpPort = tcpPort;
        this.multicastGroup = multicastGroup;
        this.multicastPort = multicastPort;
        this.rmiPort = rmiPort;
        this.totalTcpRequests = totalTcpRequests;
        this.idempotencyCacheSize = idempotencyCacheSize;
        this.idempotencyHits = idempotencyHits;
        this.multicastPacketsSent = multicastPacketsSent;
        this.rmiCallsHandled = rmiCallsHandled;
        this.connectedClients = connectedClients;
        this.recentRequestRecords = recentRequestRecords;
    }

    public String getServerHostName() {
        return serverHostName;
    }

    public String getServerIpAddress() {
        return serverIpAddress;
    }

    public int getTcpPort() {
        return tcpPort;
    }

    public String getMulticastGroup() {
        return multicastGroup;
    }

    public int getMulticastPort() {
        return multicastPort;
    }

    public int getRmiPort() {
        return rmiPort;
    }

    public long getTotalTcpRequests() {
        return totalTcpRequests;
    }

    public long getIdempotencyCacheSize() {
        return idempotencyCacheSize;
    }

    public long getIdempotencyHits() {
        return idempotencyHits;
    }

    public long getMulticastPacketsSent() {
        return multicastPacketsSent;
    }

    public long getRmiCallsHandled() {
        return rmiCallsHandled;
    }

    public List<ConnectedClientInfo> getConnectedClients() {
        return connectedClients;
    }

    public List<RequestRecord> getRecentRequestRecords() {
        return recentRequestRecords;
    }
}
