package com.cafeflow.server;

import com.cafeflow.common.model.AuditLogEntry;
import com.cafeflow.common.model.BankAccountConfig;
import com.cafeflow.common.model.CafeStateSnapshot;
import com.cafeflow.common.model.DashboardReport;
import com.cafeflow.common.model.MenuItem;
import com.cafeflow.common.model.NetworkMonitorSnapshot;
import com.cafeflow.common.model.UserAccount;
import com.cafeflow.common.model.Voucher;
import com.cafeflow.common.protocol.NetworkConstants;
import com.cafeflow.common.protocol.ProtocolPayloads.SaveMenuItemRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.SaveUserRequest;
import com.cafeflow.common.protocol.PushEventType;
import com.cafeflow.common.rmi.CafeAdminRemote;

import java.rmi.Naming;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Cài đặt đối tượng từ xa Java RMI (Bài 9 - Lập trình mạng).
 */
public class CafeAdminRemoteImpl extends UnicastRemoteObject implements CafeAdminRemote {
    private static final long serialVersionUID = 1L;

    private final transient CafeStore store;
    private final transient TcpServerEngine tcpServer;
    private final transient ServerEventListener listener;
    private final AtomicLong callsHandled = new AtomicLong(0);

    private transient Registry registry;
    private transient String boundUrl;

    public CafeAdminRemoteImpl(CafeStore store, TcpServerEngine tcpServer, ServerEventListener listener)
            throws RemoteException {
        super();
        this.store = store;
        this.tcpServer = tcpServer;
        this.listener = listener;
    }

    public void startRegistryAndBind(String bindHost, int rmiPort) throws Exception {
        System.setProperty("java.rmi.server.hostname", bindHost);
        try {
            registry = LocateRegistry.createRegistry(rmiPort);
        } catch (RemoteException existing) {
            registry = LocateRegistry.getRegistry(bindHost, rmiPort);
        }
        boundUrl = "rmi://" + bindHost + ":" + rmiPort + "/" + NetworkConstants.RMI_SERVICE_NAME;
        Naming.rebind(boundUrl, this);
        log("RMI", "Đã đăng ký RMI Service tại " + boundUrl);
    }

    public long getCallsHandled() {
        return callsHandled.get();
    }

    @Override
    public DashboardReport getDashboardReport(String authToken, LocalDate fromDate, LocalDate toDate)
            throws RemoteException {
        callsHandled.incrementAndGet();
        try {
            DashboardReport report = store.getDashboardReport(authToken, fromDate, toDate);
            log("RMI", "getDashboardReport(" + fromDate + " -> " + toDate + ")");
            return report;
        } catch (StoreException e) {
            log("RMI-DENIED", "getDashboardReport: " + e.getMessage());
            throw new RemoteException(e.getErrorCode() + ": " + e.getMessage());
        }
    }

    @Override
    public List<AuditLogEntry> getAuditLogs(String authToken, int limit) throws RemoteException {
        callsHandled.incrementAndGet();
        try {
            List<AuditLogEntry> logs = store.getAuditLogs(authToken, limit);
            log("RMI", "getAuditLogs(limit=" + limit + ") -> " + logs.size() + " dòng");
            return logs;
        } catch (StoreException e) {
            throw new RemoteException(e.getErrorCode() + ": " + e.getMessage());
        }
    }

    @Override
    public NetworkMonitorSnapshot getNetworkMonitor(String authToken) throws RemoteException {
        callsHandled.incrementAndGet();
        try {
            store.requireRole(authToken, com.cafeflow.common.model.Role.MANAGER);
            return tcpServer.buildMonitorSnapshot();
        } catch (StoreException e) {
            throw new RemoteException(e.getErrorCode() + ": " + e.getMessage());
        }
    }

    @Override
    public MenuItem saveMenuItem(String authToken, SaveMenuItemRequest request) throws RemoteException {
        callsHandled.incrementAndGet();
        try {
            MenuItem saved = store.saveMenuItem(authToken, request);
            log("RMI", "saveMenuItem(" + saved.getName() + ")");
            tcpServer.broadcastStateUpdate(PushEventType.MENU_UPDATED, "Cập nhật thực đơn: " + saved.getName());
            return saved;
        } catch (StoreException e) {
            throw new RemoteException(e.getErrorCode() + ": " + e.getMessage());
        }
    }

    @Override
    public MenuItem toggleMenuAvailability(String authToken, String menuItemId, boolean available)
            throws RemoteException {
        callsHandled.incrementAndGet();
        try {
            MenuItem updated = store.toggleMenuAvailability(authToken, menuItemId, available);
            log("RMI", "toggleMenuAvailability(" + updated.getName() + " = " + available + ")");
            tcpServer.broadcastStateUpdate(
                    PushEventType.MENU_UPDATED,
                    updated.getName() + " → " + (available ? "Còn món" : "Hết món"));
            return updated;
        } catch (StoreException e) {
            throw new RemoteException(e.getErrorCode() + ": " + e.getMessage());
        }
    }

    @Override
    public List<UserAccount> listUsers(String authToken) throws RemoteException {
        callsHandled.incrementAndGet();
        try {
            return store.listUsers(authToken);
        } catch (StoreException e) {
            throw new RemoteException(e.getErrorCode() + ": " + e.getMessage());
        }
    }

    @Override
    public UserAccount saveUser(String authToken, SaveUserRequest request) throws RemoteException {
        callsHandled.incrementAndGet();
        try {
            UserAccount saved = store.saveUser(authToken, request);
            log("RMI", "saveUser(" + saved.getUsername() + ")");
            tcpServer.broadcastStateUpdate(PushEventType.USER_UPDATED, "Cập nhật nhân viên: " + saved.getFullName());
            return saved;
        } catch (StoreException e) {
            throw new RemoteException(e.getErrorCode() + ": " + e.getMessage());
        }
    }

    @Override
    public CafeStateSnapshot getFullSnapshot(String authToken) throws RemoteException {
        callsHandled.incrementAndGet();
        try {
            return store.getSnapshot(authToken);
        } catch (StoreException e) {
            throw new RemoteException(e.getErrorCode() + ": " + e.getMessage());
        }
    }

    @Override
    public Voucher saveVoucher(String authToken, Voucher voucher) throws RemoteException {
        callsHandled.incrementAndGet();
        try {
            Voucher saved = store.saveVoucher(authToken, voucher);
            log("RMI", "saveVoucher(" + saved.getCode() + ")");
            tcpServer.broadcastStateUpdate(PushEventType.MENU_UPDATED, "Cập nhật mã giảm giá " + saved.getCode());
            return saved;
        } catch (StoreException e) {
            throw new RemoteException(e.getErrorCode() + ": " + e.getMessage());
        }
    }

    @Override
    public BankAccountConfig saveBankConfig(String authToken, BankAccountConfig config) throws RemoteException {
        callsHandled.incrementAndGet();
        try {
            BankAccountConfig saved = store.saveBankConfig(authToken, config);
            log("RMI", "saveBankConfig(" + saved.getBankShortName() + ")");
            tcpServer.broadcastStateUpdate(PushEventType.MENU_UPDATED, "Cập nhật tài khoản nhận chuyển khoản");
            return saved;
        } catch (StoreException e) {
            throw new RemoteException(e.getErrorCode() + ": " + e.getMessage());
        }
    }

    private void log(String cat, String msg) {
        if (listener != null) {
            listener.onNetworkLog(cat, msg);
        }
    }

    public void stopAndUnexport() {
        try {
            if (boundUrl != null) {
                Naming.unbind(boundUrl);
            }
        } catch (Exception ignored) {
        }
        try {
            UnicastRemoteObject.unexportObject(this, true);
        } catch (Exception ignored) {
        }
        try {
            if (registry != null) {
                UnicastRemoteObject.unexportObject(registry, true);
            }
        } catch (Exception ignored) {
        }
    }
}
