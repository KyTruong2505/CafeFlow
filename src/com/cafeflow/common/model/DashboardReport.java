package com.cafeflow.common.model;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;

public class DashboardReport implements Serializable {
    private static final long serialVersionUID = 1L;

    public static class TopSellingItem implements Serializable {
        private static final long serialVersionUID = 1L;

        private final String menuItemId;
        private final String menuItemName;
        private final int totalQuantity;
        private final long totalRevenue;

        public TopSellingItem(String menuItemId, String menuItemName, int totalQuantity, long totalRevenue) {
            this.menuItemId = menuItemId;
            this.menuItemName = menuItemName;
            this.totalQuantity = totalQuantity;
            this.totalRevenue = totalRevenue;
        }

        public String getMenuItemId() {
            return menuItemId;
        }

        public String getMenuItemName() {
            return menuItemName;
        }

        public int getTotalQuantity() {
            return totalQuantity;
        }

        public long getTotalRevenue() {
            return totalRevenue;
        }
    }

    public static class CancelledItemInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        private final String orderId;
        private final String tableName;
        private final String itemName;
        private final int quantity;
        private final String reason;
        private final String cancelledBy;
        private final long timestamp;

        public CancelledItemInfo(
                String orderId,
                String tableName,
                String itemName,
                int quantity,
                String reason,
                String cancelledBy,
                long timestamp) {
            this.orderId = orderId;
            this.tableName = tableName;
            this.itemName = itemName;
            this.quantity = quantity;
            this.reason = reason;
            this.cancelledBy = cancelledBy;
            this.timestamp = timestamp;
        }

        public String getOrderId() {
            return orderId;
        }

        public String getTableName() {
            return tableName;
        }

        public String getItemName() {
            return itemName;
        }

        public int getQuantity() {
            return quantity;
        }

        public String getReason() {
            return reason;
        }

        public String getCancelledBy() {
            return cancelledBy;
        }

        public long getTimestamp() {
            return timestamp;
        }
    }

    private final LocalDate fromDate;
    private final LocalDate toDate;
    private final long totalRevenue;
    private final int paidBillsCount;
    private final long cashRevenue;
    private final long bankTransferRevenue;
    private final int refundedBillsCount;
    private final long refundedAmount;
    private final int activeServingTablesCount;
    private final List<TopSellingItem> topSellingItems;
    private final List<CancelledItemInfo> cancelledItems;

    public DashboardReport(
            LocalDate fromDate,
            LocalDate toDate,
            long totalRevenue,
            int paidBillsCount,
            long cashRevenue,
            long bankTransferRevenue,
            int refundedBillsCount,
            long refundedAmount,
            int activeServingTablesCount,
            List<TopSellingItem> topSellingItems,
            List<CancelledItemInfo> cancelledItems) {
        this.fromDate = fromDate;
        this.toDate = toDate;
        this.totalRevenue = totalRevenue;
        this.paidBillsCount = paidBillsCount;
        this.cashRevenue = cashRevenue;
        this.bankTransferRevenue = bankTransferRevenue;
        this.refundedBillsCount = refundedBillsCount;
        this.refundedAmount = refundedAmount;
        this.activeServingTablesCount = activeServingTablesCount;
        this.topSellingItems = topSellingItems;
        this.cancelledItems = cancelledItems;
    }

    public LocalDate getFromDate() {
        return fromDate;
    }

    public LocalDate getToDate() {
        return toDate;
    }

    public long getTotalRevenue() {
        return totalRevenue;
    }

    public int getPaidBillsCount() {
        return paidBillsCount;
    }

    public long getCashRevenue() {
        return cashRevenue;
    }

    public long getBankTransferRevenue() {
        return bankTransferRevenue;
    }

    public int getRefundedBillsCount() {
        return refundedBillsCount;
    }

    public long getRefundedAmount() {
        return refundedAmount;
    }

    public int getActiveServingTablesCount() {
        return activeServingTablesCount;
    }

    public List<TopSellingItem> getTopSellingItems() {
        return topSellingItems;
    }

    public List<CancelledItemInfo> getCancelledItems() {
        return cancelledItems;
    }
}
