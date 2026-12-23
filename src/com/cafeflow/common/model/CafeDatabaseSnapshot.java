package com.cafeflow.common.model;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

public class CafeDatabaseSnapshot implements Serializable {
    private static final long serialVersionUID = 1L;

    private final long stateVersion;
    private final long idSequence;
    private final List<UserAccount> users;
    private final List<CafeTable> tables;
    private final List<TableSession> sessions;
    private final List<MenuCategory> categories;
    private final List<MenuItem> menuItems;
    private final List<Order> orders;
    private final List<Payment> payments;
    private final Map<String, RequestRecord> requestRecords;
    private final List<AuditLogEntry> auditLogs;
    private final List<ServiceCall> serviceCalls;

    public CafeDatabaseSnapshot(
            long stateVersion,
            long idSequence,
            List<UserAccount> users,
            List<CafeTable> tables,
            List<TableSession> sessions,
            List<MenuCategory> categories,
            List<MenuItem> menuItems,
            List<Order> orders,
            List<Payment> payments,
            Map<String, RequestRecord> requestRecords,
            List<AuditLogEntry> auditLogs) {
        this(stateVersion, idSequence, users, tables, sessions, categories, menuItems,
                orders, payments, requestRecords, auditLogs, List.of());
    }

    public CafeDatabaseSnapshot(
            long stateVersion,
            long idSequence,
            List<UserAccount> users,
            List<CafeTable> tables,
            List<TableSession> sessions,
            List<MenuCategory> categories,
            List<MenuItem> menuItems,
            List<Order> orders,
            List<Payment> payments,
            Map<String, RequestRecord> requestRecords,
            List<AuditLogEntry> auditLogs,
            List<ServiceCall> serviceCalls) {
        this.stateVersion = stateVersion;
        this.idSequence = idSequence;
        this.users = users;
        this.tables = tables;
        this.sessions = sessions;
        this.categories = categories;
        this.menuItems = menuItems;
        this.orders = orders;
        this.payments = payments;
        this.requestRecords = requestRecords;
        this.auditLogs = auditLogs;
        this.serviceCalls = serviceCalls;
    }

    private List<Voucher> vouchers;
    private BankAccountConfig bankConfig;

    /** Gắn cấu hình khuyến mãi & tài khoản nhận chuyển khoản (trường mở rộng, tương thích dữ liệu cũ). */
    public CafeDatabaseSnapshot withPaymentSettings(List<Voucher> vouchers, BankAccountConfig bankConfig) {
        this.vouchers = vouchers;
        this.bankConfig = bankConfig;
        return this;
    }

    /** Có thể null khi đọc tệp dữ liệu từ phiên bản cũ. */
    public List<Voucher> getVouchersOrNull() {
        return vouchers;
    }

    public List<Voucher> getVouchers() {
        return vouchers == null ? List.of() : vouchers;
    }

    /** Có thể null khi đọc tệp dữ liệu từ phiên bản cũ. */
    public BankAccountConfig getBankConfig() {
        return bankConfig;
    }

    public long getStateVersion() {
        return stateVersion;
    }

    public long getIdSequence() {
        return idSequence;
    }

    public List<UserAccount> getUsers() {
        return users;
    }

    public List<CafeTable> getTables() {
        return tables;
    }

    public List<TableSession> getSessions() {
        return sessions;
    }

    public List<MenuCategory> getCategories() {
        return categories;
    }

    public List<MenuItem> getMenuItems() {
        return menuItems;
    }

    public List<Order> getOrders() {
        return orders;
    }

    public List<Payment> getPayments() {
        return payments;
    }

    public Map<String, RequestRecord> getRequestRecords() {
        return requestRecords;
    }

    public List<AuditLogEntry> getAuditLogs() {
        return auditLogs;
    }

    public List<ServiceCall> getServiceCalls() {
        return serviceCalls == null ? List.of() : serviceCalls;
    }
}
