package com.cafeflow.client.net;

import com.cafeflow.common.model.CafeStateSnapshot;
import com.cafeflow.common.model.CafeTable;
import com.cafeflow.common.model.CustomerTableSnapshot;
import com.cafeflow.common.model.UserAccount;
import com.cafeflow.common.protocol.ActionType;
import com.cafeflow.common.protocol.ProtocolPayloads.CustomerJoinRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.CustomerJoinResult;
import com.cafeflow.common.protocol.ProtocolPayloads.LoginRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.LoginResult;
import com.cafeflow.common.protocol.PushEventPacket;
import com.cafeflow.common.protocol.RequestPacket;
import com.cafeflow.common.protocol.ResponsePacket;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.net.InetAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * TCP Client quản lý kết nối Socket liên tục, đồng bộ hóa chờ phản hồi bằng wait()/notifyAll()
 * và hỗ trợ tự kết nối lại + đồng bộ trạng thái (Bài 3, 4, 5, 6 - Lập trình mạng).
 */
public class CafeNetworkClient {
    public interface ClientEventListener {
        default void onPushEvent(PushEventPacket event) {
        }

        default void onConnectionStateChanged(boolean connected, String statusMessage) {
        }

        default void onTrafficLog(String direction, String detail) {
        }
    }

    private final Object writeLock = new Object();
    private final Object correlationLock = new Object();
    private final Map<String, ResponsePacket> pendingResponses = new HashMap<>();

    private String host;
    private int tcpPort;
    private Socket socket;
    private ObjectOutputStream oos;
    private ObjectInputStream ois;
    private Thread readerThread;
    private Thread reconnectThread;

    private volatile boolean connected = false;
    private volatile boolean intentionalClose = false;
    private volatile boolean autoReconnectEnabled = false;
    private volatile String authToken;
    private volatile UserAccount currentUser;
    private volatile CafeStateSnapshot currentSnapshot;
    private volatile CustomerTableSnapshot currentCustomerSnapshot;
    private volatile boolean customerMode = false;
    private volatile ClientEventListener listener;

    public void setListener(ClientEventListener listener) {
        this.listener = listener;
    }

    public void setAutoReconnectEnabled(boolean enabled) {
        this.autoReconnectEnabled = enabled;
    }

    public boolean isConnected() {
        return connected;
    }

    public String getHost() {
        return host;
    }

    public int getTcpPort() {
        return tcpPort;
    }

    public String getAuthToken() {
        return authToken;
    }

    public UserAccount getCurrentUser() {
        return currentUser;
    }

    public CafeStateSnapshot getCurrentSnapshot() {
        return currentSnapshot;
    }

    public CustomerTableSnapshot getCurrentCustomerSnapshot() {
        return currentCustomerSnapshot;
    }

    public boolean isCustomerMode() {
        return customerMode;
    }

    public static boolean isHostReachable(String host, int timeoutMs) throws IOException {
        InetAddress addr = InetAddress.getByName(host);
        return addr.isReachable(timeoutMs);
    }

    public LoginResult connectAndLogin(String host, int tcpPort, String username, String password) throws IOException {
        this.host = host;
        this.tcpPort = tcpPort;
        this.intentionalClose = false;
        openSocketAndStartReader();

        ResponsePacket response = send(ActionType.LOGIN, UUID.randomUUID().toString(),
                new LoginRequest(username, password));
        if (!response.isSuccess()) {
            disconnect();
            throw new IOException(response.getMessage());
        }
        LoginResult result = (LoginResult) response.getData();
        this.authToken = result.authToken;
        this.currentUser = result.user;
        this.currentSnapshot = result.snapshot;
        this.customerMode = false;
        this.currentCustomerSnapshot = null;
        notifyConnectionState(true, "Đã kết nối TCP " + host + ":" + tcpPort);
        return result;
    }

    public CustomerJoinResult connectAsCustomer(String host, int tcpPort, String tableCodeOrId) throws IOException {
        return connectAsCustomer(host, tcpPort, tableCodeOrId, null, null, "App Khách Desktop");
    }

    public CustomerJoinResult connectAsCustomer(
            String host,
            int tcpPort,
            String tableCodeOrId,
            String qrToken,
            String deviceId,
            String deviceHint) throws IOException {
        this.host = host;
        this.tcpPort = tcpPort;
        this.intentionalClose = false;
        openSocketAndStartReader();
        return joinTableOnExistingConnection(tableCodeOrId, qrToken, deviceId, deviceHint);
    }

    @SuppressWarnings("unchecked")
    public List<CafeTable> fetchPublicTables(String host, int tcpPort) throws IOException {
        if (!connected || !host.equals(this.host) || tcpPort != this.tcpPort) {
            this.host = host;
            this.tcpPort = tcpPort;
            this.intentionalClose = false;
            openSocketAndStartReader();
        }
        ResponsePacket response = send(ActionType.CUSTOMER_LIST_TABLES, UUID.randomUUID().toString(), null);
        if (!response.isSuccess()) {
            throw new IOException(response.getMessage());
        }
        return new ArrayList<>((List<CafeTable>) response.getData());
    }

    public CustomerJoinResult joinTableOnExistingConnection(String tableCodeOrId) throws IOException {
        return joinTableOnExistingConnection(tableCodeOrId, null, null, "App Khách Desktop");
    }

    public CustomerJoinResult joinTableOnExistingConnection(
            String tableCodeOrId,
            String qrToken,
            String deviceId,
            String deviceHint) throws IOException {
        ResponsePacket response = send(
                ActionType.CUSTOMER_JOIN_TABLE,
                UUID.randomUUID().toString(),
                new CustomerJoinRequest(tableCodeOrId, qrToken, deviceId, deviceHint));
        if (!response.isSuccess()) {
            throw new IOException(response.getMessage());
        }
        CustomerJoinResult result = (CustomerJoinResult) response.getData();
        this.authToken = result.guestToken;
        this.currentUser = null;
        this.currentSnapshot = null;
        this.currentCustomerSnapshot = result.customerSnapshot;
        this.customerMode = true;
        notifyConnectionState(true, "Đã chọn " + result.table.getName());
        return result;
    }

    private synchronized void openSocketAndStartReader() throws IOException {
        closeSocketOnly();
        InetAddress address = InetAddress.getByName(host);
        socket = new Socket(address, tcpPort);
        socket.setTcpNoDelay(true);
        oos = new ObjectOutputStream(new BufferedOutputStream(socket.getOutputStream()));
        oos.flush();
        ois = new ObjectInputStream(new BufferedInputStream(socket.getInputStream()));
        connected = true;

        readerThread = new Thread(this::readLoop, "Client-TCP-Reader");
        readerThread.setDaemon(true);
        readerThread.start();
        logTraffic("CONNECT", "Mở Socket TCP tới " + address.getHostAddress() + ":" + tcpPort);
    }

    private void readLoop() {
        try {
            while (!intentionalClose && connected) {
                Object obj = ois.readObject();
                if (obj instanceof ResponsePacket res) {
                    logTraffic("TCP-IN", "Response " + (res.isSuccess() ? "OK" : res.getErrorCode())
                            + (res.isDuplicate() ? " [DUPLICATE]" : "") + " - " + res.getMessage());
                    synchronized (correlationLock) {
                        pendingResponses.put(res.getCorrelationId(), res);
                        correlationLock.notifyAll();
                    }
                } else if (obj instanceof PushEventPacket push) {
                    if (push.getSnapshot() != null) {
                        this.currentSnapshot = push.getSnapshot();
                    }
                    if (push.getCustomerSnapshot() != null) {
                        this.currentCustomerSnapshot = push.getCustomerSnapshot();
                    }
                    logTraffic("TCP-PUSH", push.getEventType() + " (v" + push.getStateVersion() + "): " + push.getSummary());
                    if (listener != null) {
                        listener.onPushEvent(push);
                    }
                }
            }
        } catch (IOException | ClassNotFoundException e) {
            connected = false;
            synchronized (correlationLock) {
                correlationLock.notifyAll();
            }
            if (!intentionalClose) {
                logTraffic("DISCONNECT", "Mất kết nối TCP tới Server: " + e.getMessage());
                notifyConnectionState(false, "Mất kết nối Server — Đang chờ kết nối lại...");
                if (autoReconnectEnabled && authToken != null) {
                    scheduleAutoReconnect();
                }
            }
        }
    }

    private synchronized void scheduleAutoReconnect() {
        if (reconnectThread != null && reconnectThread.isAlive()) {
            return;
        }
        reconnectThread = new Thread(() -> {
            while (!intentionalClose && !connected && authToken != null) {
                try {
                    Thread.sleep(2000L);
                    if (intentionalClose || connected) {
                        break;
                    }
                    reconnectAndSyncNow();
                    break;
                } catch (Exception ignored) {
                    notifyConnectionState(false, "Đang thử kết nối lại " + host + ":" + tcpPort + "...");
                }
            }
        }, "Client-TCP-Reconnect");
        reconnectThread.setDaemon(true);
        reconnectThread.start();
    }

    public CafeStateSnapshot reconnectAndSyncNow() throws IOException {
        if (host == null || authToken == null) {
            throw new IOException("Chưa có phiên để đồng bộ lại");
        }
        intentionalClose = false;
        openSocketAndStartReader();
        if (customerMode) {
            CustomerTableSnapshot cs = syncCustomerTable();
            notifyConnectionState(true, "Đã khôi phục kết nối & đồng bộ bàn v" + cs.getStateVersion());
            return null;
        }
        CafeStateSnapshot snap = syncState();
        notifyConnectionState(true, "Đã khôi phục kết nối & đồng bộ trạng thái v" + snap.getStateVersion());
        return snap;
    }

    public CustomerTableSnapshot syncCustomerTable() throws IOException {
        ResponsePacket res = send(ActionType.CUSTOMER_SYNC_TABLE, UUID.randomUUID().toString(), null);
        if (!res.isSuccess()) {
            throw new IOException(res.getMessage());
        }
        CustomerTableSnapshot snap = (CustomerTableSnapshot) res.getData();
        this.currentCustomerSnapshot = snap;
        return snap;
    }

    public CafeStateSnapshot syncState() throws IOException {
        ResponsePacket res = send(ActionType.SYNC_STATE, UUID.randomUUID().toString(), null);
        if (!res.isSuccess()) {
            throw new IOException(res.getMessage());
        }
        CafeStateSnapshot snap = (CafeStateSnapshot) res.getData();
        this.currentSnapshot = snap;
        return snap;
    }

    public ResponsePacket send(ActionType action, String requestId, Serializable payload) throws IOException {
        if (!connected || oos == null) {
            throw new IOException("Chưa kết nối tới Server");
        }
        String correlationId = UUID.randomUUID().toString();
        RequestPacket req = new RequestPacket(correlationId, requestId, authToken, action, payload);
        logTraffic("TCP-OUT", action + " (reqId=" + (requestId == null ? "-" : requestId) + ")");

        synchronized (writeLock) {
            oos.writeObject(req);
            oos.reset();
            oos.flush();
        }

        long deadline = System.currentTimeMillis() + 10_000L;
        synchronized (correlationLock) {
            while (!pendingResponses.containsKey(correlationId)) {
                if (!connected) {
                    throw new IOException("Kết nối đã bị đóng trong khi chờ phản hồi");
                }
                long remaining = deadline - System.currentTimeMillis();
                if (remaining <= 0) {
                    throw new IOException("Hết thời gian chờ phản hồi từ Server (" + action + ")");
                }
                try {
                    correlationLock.wait(Math.min(remaining, 500L));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Bị gián đoạn khi chờ phản hồi", e);
                }
            }
            return pendingResponses.remove(correlationId);
        }
    }

    /**
     * Dùng để kiểm thử / trình diễn kịch bản rớt mạng rồi khôi phục đồng bộ lại.
     */
    public void simulateDropConnectionKeepSession() {
        connected = false;
        closeSocketOnly();
        notifyConnectionState(false, "Đã ngắt kết nối mô phỏng (giữ nguyên token phiên)");
    }

    public void disconnect() {
        intentionalClose = true;
        connected = false;
        if (reconnectThread != null) {
            reconnectThread.interrupt();
        }
        try {
            if (authToken != null && oos != null) {
                RequestPacket logout = new RequestPacket(
                        UUID.randomUUID().toString(),
                        UUID.randomUUID().toString(),
                        authToken,
                        ActionType.LOGOUT,
                        null);
                synchronized (writeLock) {
                    oos.writeObject(logout);
                    oos.flush();
                }
            }
        } catch (IOException ignored) {
        } finally {
            authToken = null;
            currentUser = null;
            closeSocketOnly();
            synchronized (correlationLock) {
                correlationLock.notifyAll();
            }
        }
    }

    private void closeSocketOnly() {
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }

    private void notifyConnectionState(boolean isConnected, String message) {
        if (listener != null) {
            listener.onConnectionStateChanged(isConnected, message);
        }
    }

    private void logTraffic(String direction, String detail) {
        if (listener != null) {
            listener.onTrafficLog(direction, detail);
        }
    }
}
