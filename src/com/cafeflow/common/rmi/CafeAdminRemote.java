package com.cafeflow.common.rmi;

import com.cafeflow.common.model.AuditLogEntry;
import com.cafeflow.common.model.BankAccountConfig;
import com.cafeflow.common.model.CafeStateSnapshot;
import com.cafeflow.common.model.DashboardReport;
import com.cafeflow.common.model.MenuItem;
import com.cafeflow.common.model.NetworkMonitorSnapshot;
import com.cafeflow.common.model.UserAccount;
import com.cafeflow.common.model.Voucher;
import com.cafeflow.common.protocol.ProtocolPayloads.SaveMenuItemRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.SaveUserRequest;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.time.LocalDate;
import java.util.List;

/**
 * Giao diện Java RMI (Bài 9 - Lập trình mạng) phục vụ phân hệ Quản trị & Báo cáo từ xa.
 */
public interface CafeAdminRemote extends Remote {
    DashboardReport getDashboardReport(String authToken, LocalDate fromDate, LocalDate toDate) throws RemoteException;

    List<AuditLogEntry> getAuditLogs(String authToken, int limit) throws RemoteException;

    NetworkMonitorSnapshot getNetworkMonitor(String authToken) throws RemoteException;

    MenuItem saveMenuItem(String authToken, SaveMenuItemRequest request) throws RemoteException;

    MenuItem toggleMenuAvailability(String authToken, String menuItemId, boolean available) throws RemoteException;

    List<UserAccount> listUsers(String authToken) throws RemoteException;

    UserAccount saveUser(String authToken, SaveUserRequest request) throws RemoteException;

    CafeStateSnapshot getFullSnapshot(String authToken) throws RemoteException;

    Voucher saveVoucher(String authToken, Voucher voucher) throws RemoteException;

    BankAccountConfig saveBankConfig(String authToken, BankAccountConfig config) throws RemoteException;
}
