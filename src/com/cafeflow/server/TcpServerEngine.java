package com.cafeflow.server;

import com.cafeflow.common.model.CafeStateSnapshot;
import com.cafeflow.common.model.NetworkMonitorSnapshot;
import com.cafeflow.common.model.NetworkMonitorSnapshot.ConnectedClientInfo;
import com.cafeflow.common.protocol.NetworkConstants;
import com.cafeflow.common.protocol.PushEventPacket;
import com.cafeflow.common.protocol.PushEventType;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * TCP Server tương tranh dùng ServerSocket & Thread per client (Bài 3, Bài 4, Bài 5, Bài 6).
 */
public class TcpServerEngine {
    private final CafeStore store;
    private final int requestedPort;
    private final ServerEventListener listener;
    private final List<ClientHandlerThread> clients = new ArrayList<>();
    private final AtomicInteger clientSeq = new AtomicInteger(0);
    private final AtomicLong totalTcpRequests = new AtomicLong(0);

    private ServerSocket serverSocket;
    private Thread acceptThread;
    private volatile boolean running = false;
    private volatile MulticastBroadcaster multicastBroadcaster;
    private volatile CafeAdminRemoteImpl rmiService;
    private volatile int rmiPort = NetworkConstants.DEFAULT_RMI_PORT;

    public TcpServerEngine(CafeStore store, int requestedPort, ServerEventListener listener) {
        this.store = store;
        this.requestedPort = requestedPort;
        this.listener = listener;
    }

    public void attachAuxiliaryServices(MulticastBroadcaster broadcaster, CafeAdminRemoteImpl rmiService, int rmiPort) {
        this.multicastBroadcaster = broadcaster;
        this.rmiService = rmiService;
        this.rmiPort = rmiPort;
    }

    public void start() throws IOException {
        if (running) {
            return;
        }
        serverSocket = new ServerSocket(requestedPort);
        running = true;
        acceptThread = new Thread(this::acceptLoop, "TCP-Accept-Thread");
        acceptThread.start();
        log("TCP", "ServerSocket đang lắng nghe tại cổng " + getListeningPort());
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket clientSocket = serverSocket.accept();
                ClientHandlerThread handler = new ClientHandlerThread(
                        clientSocket, store, this, clientSeq.incrementAndGet());
                synchronized (clients) {
                    clients.add(handler);
                }
                handler.start();
            } catch (IOException e) {
                if (running) {
                    log("TCP", "Lỗi accept(): " + e.getMessage());
                }
            }
        }
    }

    public void removeClient(ClientHandlerThread handler) {
        synchronized (clients) {
            clients.remove(handler);
        }
        notifyMonitor();
    }

    public void broadcastStateUpdate(PushEventType type, String summary) {
        CafeStateSnapshot snapshot = store.getSnapshotInternal();
        PushEventPacket packet = new PushEventPacket(type, summary, snapshot.getStateVersion(), snapshot);

        List<ClientHandlerThread> copy;
        synchronized (clients) {
            copy = new ArrayList<>(clients);
        }
        for (ClientHandlerThread client : copy) {
            client.sendPushIfAuthenticated(packet);
            String guestTableId = client.getGuestTableId();
            if (guestTableId != null) {
                var custSnap = store.getCustomerTableSnapshotByTableId(guestTableId);
                client.sendCustomerPushIfGuest(new PushEventPacket(
                        type, summary, custSnap.getStateVersion(), null, custSnap));
            }
        }

        if (multicastBroadcaster != null) {
            multicastBroadcaster.broadcastEventPulse(type, snapshot.getStateVersion());
        }
        notifyMonitor();
    }

    public NetworkMonitorSnapshot buildMonitorSnapshot() {
        String hostName = "localhost";
        String ipAddress = "127.0.0.1";
        try {
            InetAddress local = InetAddress.getLocalHost();
            hostName = local.getHostName();
            ipAddress = local.getHostAddress();
        } catch (Exception ignored) {
        }

        List<ConnectedClientInfo> connectedInfos = new ArrayList<>();
        synchronized (clients) {
            for (ClientHandlerThread c : clients) {
                connectedInfos.add(c.toClientInfo());
            }
        }

        String mGroup = multicastBroadcaster != null
                ? multicastBroadcaster.getMulticastGroup()
                : NetworkConstants.DEFAULT_MULTICAST_GROUP;
        int mPort = multicastBroadcaster != null
                ? multicastBroadcaster.getMulticastPort()
                : NetworkConstants.DEFAULT_MULTICAST_PORT;
        long mPackets = multicastBroadcaster != null ? multicastBroadcaster.getPacketsSent() : 0L;
        long rmiCalls = rmiService != null ? rmiService.getCallsHandled() : 0L;

        return new NetworkMonitorSnapshot(
                hostName,
                ipAddress,
                getListeningPort(),
                mGroup,
                mPort,
                rmiPort,
                totalTcpRequests.get(),
                store.getIdempotencyCacheSize(),
                store.getIdempotencyHits(),
                mPackets,
                rmiCalls,
                connectedInfos,
                store.getRecentRequestRecords(30));
    }

    public void incrementTotalTcpRequests() {
        totalTcpRequests.incrementAndGet();
    }

    public int getListeningPort() {
        return serverSocket == null ? requestedPort : serverSocket.getLocalPort();
    }

    public void log(String category, String message) {
        if (listener != null) {
            listener.onNetworkLog(category, message);
        }
    }

    public void notifyMonitor() {
        if (listener != null) {
            listener.onStateOrConnectionsChanged();
        }
    }

    public void stop() {
        running = false;
        if (serverSocket != null) {
            try {
                serverSocket.close();
            } catch (IOException ignored) {
            }
        }
        List<ClientHandlerThread> copy;
        synchronized (clients) {
            copy = new ArrayList<>(clients);
            clients.clear();
        }
        for (ClientHandlerThread client : copy) {
            client.closeQuietly();
        }
        if (acceptThread != null) {
            acceptThread.interrupt();
        }
    }
}
