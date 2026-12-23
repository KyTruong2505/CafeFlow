package com.cafeflow.common.model;

import java.io.Serializable;

public class Payment implements Serializable {
    private static final long serialVersionUID = 1L;

    private String id;
    private String sessionId;
    private String tableId;
    private String tableName;
    private long totalAmount;
    private long amountTendered;
    private long changeAmount;
    private PaymentMethod method;
    private PaymentStatus status;
    private String cashierUserId;
    private String cashierName;
    private long paidAt;
    private String note;
    private String refundReason;
    private String refundedBy;
    private long refundedAt;
    private long subtotalAmount;
    private long discountAmount;
    private String voucherCode;
    private String discountLabel;

    public Payment(
            String id,
            String sessionId,
            String tableId,
            String tableName,
            long totalAmount,
            long amountTendered,
            long changeAmount,
            PaymentMethod method,
            PaymentStatus status,
            String cashierUserId,
            String cashierName,
            long paidAt,
            String note) {
        this.id = id;
        this.sessionId = sessionId;
        this.tableId = tableId;
        this.tableName = tableName;
        this.totalAmount = totalAmount;
        this.amountTendered = amountTendered;
        this.changeAmount = changeAmount;
        this.method = method;
        this.status = status;
        this.cashierUserId = cashierUserId;
        this.cashierName = cashierName;
        this.paidAt = paidAt;
        this.note = note == null ? "" : note;
    }

    public String getId() {
        return id;
    }

    public String getSessionId() {
        return sessionId;
    }

    public String getTableId() {
        return tableId;
    }

    public String getTableName() {
        return tableName;
    }

    public long getTotalAmount() {
        return totalAmount;
    }

    public long getAmountTendered() {
        return amountTendered;
    }

    public long getChangeAmount() {
        return changeAmount;
    }

    public PaymentMethod getMethod() {
        return method;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public void setStatus(PaymentStatus status) {
        this.status = status;
    }

    public String getCashierUserId() {
        return cashierUserId;
    }

    public String getCashierName() {
        return cashierName;
    }

    public long getPaidAt() {
        return paidAt;
    }

    public String getNote() {
        return note;
    }

    public String getRefundReason() {
        return refundReason;
    }

    public void setRefundReason(String refundReason) {
        this.refundReason = refundReason;
    }

    public String getRefundedBy() {
        return refundedBy;
    }

    public void setRefundedBy(String refundedBy) {
        this.refundedBy = refundedBy;
    }

    public long getRefundedAt() {
        return refundedAt;
    }

    public void setRefundedAt(long refundedAt) {
        this.refundedAt = refundedAt;
    }

    /** Tạm tính trước giảm giá (hóa đơn cũ chưa có trường này: = tổng + giảm). */
    public long getSubtotalAmount() {
        return subtotalAmount > 0 ? subtotalAmount : totalAmount + discountAmount;
    }

    public long getDiscountAmount() {
        return discountAmount;
    }

    public String getVoucherCode() {
        return voucherCode;
    }

    public String getDiscountLabel() {
        return discountLabel == null ? "" : discountLabel;
    }

    public void applyDiscountBreakdown(long subtotal, long discount, String voucherCode, String discountLabel) {
        this.subtotalAmount = subtotal;
        this.discountAmount = discount;
        this.voucherCode = voucherCode;
        this.discountLabel = discountLabel;
    }

    public Payment deepCopy() {
        Payment copy = new Payment(
                id,
                sessionId,
                tableId,
                tableName,
                totalAmount,
                amountTendered,
                changeAmount,
                method,
                status,
                cashierUserId,
                cashierName,
                paidAt,
                note);
        copy.refundReason = refundReason;
        copy.refundedBy = refundedBy;
        copy.refundedAt = refundedAt;
        copy.subtotalAmount = subtotalAmount;
        copy.discountAmount = discountAmount;
        copy.voucherCode = voucherCode;
        copy.discountLabel = discountLabel;
        return copy;
    }
}
