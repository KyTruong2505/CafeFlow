package com.cafeflow.client.net;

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
import com.cafeflow.common.rmi.CafeAdminRemote;

import java.rmi.Naming;
import java.rmi.RemoteException;
import java.time.LocalDate;
import java.util.List;

/**
 * Client gọi phương thức từ xa Java RMI (Bài 9 - Lập trình mạng).
 */
public class CafeRmiClient {
    private final String serviceUrl;
    private volatile CafeAdminRemote remoteStub;

    public CafeRmiClient(String host, int rmiPort) {
        this.serviceUrl = "rmi://" + host + ":" + rmiPort + "/" + NetworkConstants.RMI_SERVICE_NAME;
    }

    public String getServiceUrl() {
        return serviceUrl;
    }

    private synchronized CafeAdminRemote getStub() throws RemoteException {
        if (remoteStub == null) {
            try {
                remoteStub = (CafeAdminRemote) Naming.lookup(serviceUrl);
            } catch (Exception e) {
                throw new RemoteException("Không kết nối được RMI [" + serviceUrl + "]: " + e.getMessage(), e);
            }
        }
        return remoteStub;
    }

    public void resetStub() {
        remoteStub = null;
    }

    public DashboardReport getDashboardReport(String authToken, LocalDate fromDate, LocalDate toDate)
            throws RemoteException {
        return getStub().getDashboardReport(authToken, fromDate, toDate);
    }

    public List<AuditLogEntry> getAuditLogs(String authToken, int limit) throws RemoteException {
        return getStub().getAuditLogs(authToken, limit);
    }

    public NetworkMonitorSnapshot getNetworkMonitor(String authToken) throws RemoteException {
        return getStub().getNetworkMonitor(authToken);
    }

    public MenuItem saveMenuItem(String authToken, SaveMenuItemRequest request) throws RemoteException {
        return getStub().saveMenuItem(authToken, request);
    }

    public MenuItem toggleMenuAvailability(String authToken, String menuItemId, boolean available)
            throws RemoteException {
        return getStub().toggleMenuAvailability(authToken, menuItemId, available);
    }

    public List<UserAccount> listUsers(String authToken) throws RemoteException {
        return getStub().listUsers(authToken);
    }

    public UserAccount saveUser(String authToken, SaveUserRequest request) throws RemoteException {
        return getStub().saveUser(authToken, request);
    }

    public CafeStateSnapshot getFullSnapshot(String authToken) throws RemoteException {
        return getStub().getFullSnapshot(authToken);
    }

    public Voucher saveVoucher(String authToken, Voucher voucher) throws RemoteException {
        return getStub().saveVoucher(authToken, voucher);
    }

    public BankAccountConfig saveBankConfig(String authToken, BankAccountConfig config) throws RemoteException {
        return getStub().saveBankConfig(authToken, config);
    }
}
