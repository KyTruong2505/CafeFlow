package com.cafeflow.common.model;

import java.io.Serializable;
import java.util.List;

/**
 * Snapshot giới hạn chỉ dành cho Kiosk Khách tại bàn (không chứa dữ liệu bàn khác, hóa đơn hay nhân sự).
 */
public class CustomerTableSnapshot implements Serializable {
    private static final long serialVersionUID = 1L;

    private final long stateVersion;
    private final CafeTable table;
    private final TableSession activeSession;
    private final List<MenuCategory> categories;
    private final List<MenuItem> menuItems;
    private final List<Order> tableOrders;

    public CustomerTableSnapshot(
            long stateVersion,
            CafeTable table,
            TableSession activeSession,
            List<MenuCategory> categories,
            List<MenuItem> menuItems,
            List<Order> tableOrders) {
        this.stateVersion = stateVersion;
        this.table = table;
        this.activeSession = activeSession;
        this.categories = categories;
        this.menuItems = menuItems;
        this.tableOrders = tableOrders;
    }

    public long getStateVersion() {
        return stateVersion;
    }

    public CafeTable getTable() {
        return table;
    }

    public TableSession getActiveSession() {
        return activeSession;
    }

    public List<MenuCategory> getCategories() {
        return categories;
    }

    public List<MenuItem> getMenuItems() {
        return menuItems;
    }

    public List<Order> getTableOrders() {
        return tableOrders;
    }
}
