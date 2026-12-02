package com.cafeflow.client.ui;

import com.cafeflow.client.net.CafeNetworkClient;
import com.cafeflow.client.net.CafeNetworkClient.ClientEventListener;
import com.cafeflow.client.net.CafeRmiClient;
import com.cafeflow.client.net.MulticastDiscoveryClient;
import com.cafeflow.common.model.CafeStateSnapshot;
import com.cafeflow.common.model.Role;
import com.cafeflow.common.model.UserAccount;
import com.cafeflow.common.protocol.ActionType;
import com.cafeflow.common.protocol.NetworkConstants;
import com.cafeflow.common.protocol.PushEventPacket;
import com.cafeflow.common.protocol.ResponsePacket;
import com.cafeflow.common.util.FormatUtil;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.awt.Component;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class ClientContext implements ClientEventListener {
    public interface StateObserver {
        void onStateUpdated(CafeStateSnapshot snapshot);

        default void onConnectionStatusChanged(boolean connected, String message) {
        }

        default void onTrafficLogAdded(String line) {
        }
    }

    private final CafeNetworkClient networkClient;
    private final CafeRmiClient rmiClient;
    private final MulticastDiscoveryClient multicastClient;
    private final UserAccount currentUser;
    private final List<StateObserver> observers = new ArrayList<>();
    private final List<String> trafficLogs = new ArrayList<>();

    private volatile CafeStateSnapshot snapshot;
    private volatile boolean connected = true;
    private volatile String connectionMessage;

    public ClientContext(
            CafeNetworkClient networkClient,
            CafeRmiClient rmiClient,
            MulticastDiscoveryClient multicastClient,
            UserAccount currentUser,
            CafeStateSnapshot initialSnapshot,
            int multicastPort) {
        this.networkClient = networkClient;
        this.rmiClient = rmiClient;
        this.multicastClient = multicastClient;
        this.currentUser = currentUser;
        this.snapshot = initialSnapshot;
        this.connectionMessage = "Đã kết nối TCP " + networkClient.getHost() + ":" + networkClient.getTcpPort();

        this.networkClient.setAutoReconnectEnabled(true);
        this.networkClient.setListener(this);

        this.multicastClient.startEventListener(
                NetworkConstants.DEFAULT_MULTICAST_GROUP,
                multicastPort,
                msg -> logTraffic("MULTICAST-IN", msg));
    }

    public CafeNetworkClient getNetworkClient() {
        return networkClient;
    }

    public CafeRmiClient getRmiClient() {
        return rmiClient;
    }

    public UserAccount getCurrentUser() {
        return currentUser;
    }

    public String getAuthToken() {
        return networkClient.getAuthToken();
    }

    public CafeStateSnapshot getSnapshot() {
        return snapshot;
    }

    public boolean isConnected() {
        return connected;
    }

    public String getConnectionMessage() {
        return connectionMessage;
    }

    public boolean hasRole(Role... roles) {
        return currentUser != null && currentUser.hasAnyRole(roles);
    }

    public void addObserver(StateObserver observer) {
        synchronized (observers) {
            observers.add(observer);
        }
    }

    public List<String> getTrafficLogs() {
        synchronized (trafficLogs) {
            return new ArrayList<>(trafficLogs);
        }
    }

    public void logTraffic(String direction, String detail) {
        String line = String.format("[%s] [%-12s] %s",
                FormatUtil.formatTime(System.currentTimeMillis()), direction, detail);
        synchronized (trafficLogs) {
            trafficLogs.add(line);
            if (trafficLogs.size() > 300) {
                trafficLogs.remove(0);
            }
        }
        SwingUtilities.invokeLater(() -> {
            for (StateObserver obs : snapshotObservers()) {
                obs.onTrafficLogAdded(line);
            }
        });
    }

    public void sendAsync(
            Component parent,
            ActionType action,
            String requestId,
            Serializable payload,
            Consumer<ResponsePacket> onSuccess) {
        new SwingWorker<ResponsePacket, Void>() {
            @Override
            protected ResponsePacket doInBackground() throws Exception {
                ResponsePacket res = networkClient.send(action, requestId, payload);
                if (res.isSuccess() && action != ActionType.GET_NETWORK_MONITOR) {
                    CafeStateSnapshot fresh = networkClient.syncState();
                    snapshot = fresh;
                }
                return res;
            }

            @Override
            protected void done() {
                try {
                    ResponsePacket res = get();
                    if (!res.isSuccess()) {
                        JOptionPane.showMessageDialog(parent, res.getMessage(),
                                "Thông báo (" + res.getErrorCode() + ")", JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                    notifyStateUpdated();
                    if (onSuccess != null) {
                        onSuccess.accept(res);
                    }
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(parent, "Lỗi kết nối mạng: " + cause.getMessage(),
                            "Lỗi mạng", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    public void syncNowAsync(Component parent) {
        new SwingWorker<CafeStateSnapshot, Void>() {
            @Override
            protected CafeStateSnapshot doInBackground() throws Exception {
                if (!networkClient.isConnected()) {
                    return networkClient.reconnectAndSyncNow();
                }
                return networkClient.syncState();
            }

            @Override
            protected void done() {
                try {
                    snapshot = get();
                    connected = true;
                    connectionMessage = "Đã đồng bộ v" + snapshot.getStateVersion();
                    notifyStateUpdated();
                    notifyConnectionChanged();
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(parent, "Không thể đồng bộ: " + cause.getMessage(),
                            "Lỗi đồng bộ", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    public void shutdown() {
        multicastClient.stopEventListener();
        networkClient.disconnect();
    }

    @Override
    public void onPushEvent(PushEventPacket event) {
        if (event.getSnapshot() != null) {
            this.snapshot = event.getSnapshot();
        }
        SwingUtilities.invokeLater(this::notifyStateUpdated);
    }

    @Override
    public void onConnectionStateChanged(boolean isConnected, String statusMessage) {
        this.connected = isConnected;
        this.connectionMessage = statusMessage;
        SwingUtilities.invokeLater(() -> {
            notifyConnectionChanged();
            if (isConnected && networkClient.getCurrentSnapshot() != null) {
                this.snapshot = networkClient.getCurrentSnapshot();
                notifyStateUpdated();
            }
        });
    }

    @Override
    public void onTrafficLog(String direction, String detail) {
        logTraffic(direction, detail);
    }

    private List<StateObserver> snapshotObservers() {
        synchronized (observers) {
            return new ArrayList<>(observers);
        }
    }

    private void notifyStateUpdated() {
        CafeStateSnapshot snap = this.snapshot;
        for (StateObserver obs : snapshotObservers()) {
            obs.onStateUpdated(snap);
        }
    }

    private void notifyConnectionChanged() {
        for (StateObserver obs : snapshotObservers()) {
            obs.onConnectionStatusChanged(connected, connectionMessage);
        }
    }
}
