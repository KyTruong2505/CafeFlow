package com.cafeflow.common.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class OrderItem implements Serializable {
    private static final long serialVersionUID = 1L;

    private String id;
    private String menuItemId;
    private String menuItemName;
    private long unitBasePrice;
    private int quantity;
    private List<SelectedOption> selectedOptions;
    private long unitFinalPrice;
    private long lineTotal;
    private String note;
    private OrderItemStatus status;
    private String cancelReason;
    private String cancelledBy;
    private long updatedAt;

    public OrderItem(
            String id,
            String menuItemId,
            String menuItemName,
            long unitBasePrice,
            int quantity,
            List<SelectedOption> selectedOptions,
            String note) {
        this.id = id;
        this.menuItemId = menuItemId;
        this.menuItemName = menuItemName;
        this.unitBasePrice = unitBasePrice;
        this.quantity = quantity;
        this.selectedOptions = new ArrayList<>();
        long extras = 0L;
        if (selectedOptions != null) {
            for (SelectedOption opt : selectedOptions) {
                this.selectedOptions.add(opt.deepCopy());
                extras += opt.getExtraPrice();
            }
        }
        this.unitFinalPrice = unitBasePrice + extras;
        this.lineTotal = this.unitFinalPrice * quantity;
        this.note = note == null ? "" : note.trim();
        this.status = OrderItemStatus.NEW;
        this.updatedAt = System.currentTimeMillis();
    }

    public String getId() {
        return id;
    }

    public String getMenuItemId() {
        return menuItemId;
    }

    public String getMenuItemName() {
        return menuItemName;
    }

    public long getUnitBasePrice() {
        return unitBasePrice;
    }

    public int getQuantity() {
        return quantity;
    }

    public List<SelectedOption> getSelectedOptions() {
        List<SelectedOption> copy = new ArrayList<>(selectedOptions.size());
        for (SelectedOption opt : selectedOptions) {
            copy.add(opt.deepCopy());
        }
        return copy;
    }

    public String getCustomizationSummary() {
        if (selectedOptions.isEmpty()) {
            return "";
        }
        return selectedOptions.stream()
                .map(SelectedOption::getOptionName)
                .collect(Collectors.joining(", "));
    }

    public long getUnitFinalPrice() {
        return unitFinalPrice;
    }

    public long getLineTotal() {
        return lineTotal;
    }

    public long getActiveLineTotal() {
        return status == OrderItemStatus.CANCELLED ? 0L : lineTotal;
    }

    public String getNote() {
        return note;
    }

    public OrderItemStatus getStatus() {
        return status;
    }

    public void setStatus(OrderItemStatus status) {
        this.status = status;
        this.updatedAt = System.currentTimeMillis();
    }

    public String getCancelReason() {
        return cancelReason;
    }

    public void setCancelReason(String cancelReason) {
        this.cancelReason = cancelReason;
    }

    public String getCancelledBy() {
        return cancelledBy;
    }

    public void setCancelledBy(String cancelledBy) {
        this.cancelledBy = cancelledBy;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public OrderItem deepCopy() {
        OrderItem copy = new OrderItem(
                id, menuItemId, menuItemName, unitBasePrice, quantity, selectedOptions, note);
        copy.status = status;
        copy.cancelReason = cancelReason;
        copy.cancelledBy = cancelledBy;
        copy.updatedAt = updatedAt;
        return copy;
    }
}
