package com.cafeflow.common.model;

import java.io.Serializable;
import java.util.List;

public class CafeStateSnapshot implements Serializable {
    private static final long serialVersionUID = 1L;

    private final long stateVersion;
    private final long serverTime;
    private final List<CafeTable> tables;
    private final List<TableSession> activeSessions;
    private final List<MenuCategory> categories;
    private final List<MenuItem> menuItems;
    private final List<Order> orders;
    private final List<Payment> payments;
    private final List<UserAccount> users;
    private final List<ServiceCall> activeServiceCalls;

    public CafeStateSnapshot(
            long stateVersion,
            long serverTime,
            List<CafeTable> tables,
            List<TableSession> activeSessions,
            List<MenuCategory> categories,
            List<MenuItem> menuItems,
            List<Order> orders,
            List<Payment> payments,
            List<UserAccount> users) {
        this(stateVersion, serverTime, tables, activeSessions, categories, menuItems, orders, payments, users, List.of());
    }

    public CafeStateSnapshot(
            long stateVersion,
            long serverTime,
            List<CafeTable> tables,
            List<TableSession> activeSessions,
            List<MenuCategory> categories,
            List<MenuItem> menuItems,
            List<Order> orders,
            List<Payment> payments,
            List<UserAccount> users,
            List<ServiceCall> activeServiceCalls) {
        this.stateVersion = stateVersion;
        this.serverTime = serverTime;
        this.tables = tables;
        this.activeSessions = activeSessions;
        this.categories = categories;
        this.menuItems = menuItems;
        this.orders = orders;
        this.payments = payments;
        this.users = users;
        this.activeServiceCalls = activeServiceCalls;
    }

    public long getStateVersion() {
        return stateVersion;
    }

    public long getServerTime() {
        return serverTime;
    }

    public List<CafeTable> getTables() {
        return tables;
    }

    public List<TableSession> getActiveSessions() {
        return activeSessions;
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

    public List<UserAccount> getUsers() {
        return users;
    }

    public List<ServiceCall> getActiveServiceCalls() {
        return activeServiceCalls == null ? List.of() : activeServiceCalls;
    }
}
