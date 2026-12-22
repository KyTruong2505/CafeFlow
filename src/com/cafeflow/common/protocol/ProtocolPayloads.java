package com.cafeflow.common.protocol;

import com.cafeflow.common.model.CafeStateSnapshot;
import com.cafeflow.common.model.CafeTable;
import com.cafeflow.common.model.CustomerTableSnapshot;
import com.cafeflow.common.model.MenuCategory;
import com.cafeflow.common.model.MenuItem;
import com.cafeflow.common.model.MenuOptionGroup;
import com.cafeflow.common.model.OrderItemStatus;
import com.cafeflow.common.model.PaymentMethod;
import com.cafeflow.common.model.Role;
import com.cafeflow.common.model.SelectedOption;
import com.cafeflow.common.model.UserAccount;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public final class ProtocolPayloads {
    private ProtocolPayloads() {
    }

    public static class LoginRequest implements Serializable {
        private static final long serialVersionUID = 1L;
        public final String username;
        public final String password;

        public LoginRequest(String username, String password) {
            this.username = username;
            this.password = password;
        }
    }

    public static class LoginResult implements Serializable {
        private static final long serialVersionUID = 1L;
        public final String authToken;
        public final UserAccount user;
        public final CafeStateSnapshot snapshot;

        public LoginResult(String authToken, UserAccount user, CafeStateSnapshot snapshot) {
            this.authToken = authToken;
            this.user = user;
            this.snapshot = snapshot;
        }
    }

    public static class CustomerJoinResult implements Serializable {
        private static final long serialVersionUID = 1L;
        public final String guestToken;
        public final CafeTable table;
        public final List<MenuCategory> categories;
        public final List<MenuItem> menuItems;
        public final CustomerTableSnapshot customerSnapshot;

        public CustomerJoinResult(
                String guestToken,
                CafeTable table,
                List<MenuCategory> categories,
                List<MenuItem> menuItems,
                CustomerTableSnapshot customerSnapshot) {
            this.guestToken = guestToken;
            this.table = table;
            this.categories = categories;
            this.menuItems = menuItems;
            this.customerSnapshot = customerSnapshot;
        }
    }

    public static class CustomerJoinRequest implements Serializable {
        private static final long serialVersionUID = 1L;
        public final String tableCodeOrId;
        public final String qrToken;
        public final String deviceId;
        public final String deviceHint;

        public CustomerJoinRequest(String tableCodeOrId, String qrToken, String deviceId, String deviceHint) {
            this.tableCodeOrId = tableCodeOrId;
            this.qrToken = qrToken;
            this.deviceId = deviceId;
            this.deviceHint = deviceHint;
        }
    }

    public static class UnlockQrRequest implements Serializable {
        private static final long serialVersionUID = 1L;
        public final String tableId;
        public final boolean rotateToken;

        public UnlockQrRequest(String tableId, boolean rotateToken) {
            this.tableId = tableId;
            this.rotateToken = rotateToken;
        }
    }

    public static class CustomerCallStaffRequest implements Serializable {
        private static final long serialVersionUID = 1L;
        public final String reason;

        public CustomerCallStaffRequest(String reason) {
            this.reason = reason;
        }
    }

    public static class OrderItemDraft implements Serializable {
        private static final long serialVersionUID = 1L;
        public final String menuItemId;
        public final int quantity;
        public final List<SelectedOption> selectedOptions;
        public final String note;

        public OrderItemDraft(
                String menuItemId,
                int quantity,
                List<SelectedOption> selectedOptions,
                String note) {
            this.menuItemId = menuItemId;
            this.quantity = quantity;
            this.selectedOptions = selectedOptions == null ? new ArrayList<>() : new ArrayList<>(selectedOptions);
            this.note = note == null ? "" : note;
        }
    }

    public static class CreateOrderRequest implements Serializable {
        private static final long serialVersionUID = 1L;
        public final String tableId;
        public final List<OrderItemDraft> items;

        public CreateOrderRequest(String tableId, List<OrderItemDraft> items) {
            this.tableId = tableId;
            this.items = items == null ? new ArrayList<>() : new ArrayList<>(items);
        }
    }

    public static class UpdateItemStatusRequest implements Serializable {
        private static final long serialVersionUID = 1L;
        public final String orderId;
        public final String orderItemId;
        public final OrderItemStatus targetStatus;

        public UpdateItemStatusRequest(String orderId, String orderItemId, OrderItemStatus targetStatus) {
            this.orderId = orderId;
            this.orderItemId = orderItemId;
            this.targetStatus = targetStatus;
        }
    }

    public static class CancelItemRequest implements Serializable {
        private static final long serialVersionUID = 1L;
        public final String orderId;
        public final String orderItemId;
        public final String reason;

        public CancelItemRequest(String orderId, String orderItemId, String reason) {
            this.orderId = orderId;
            this.orderItemId = orderItemId;
            this.reason = reason;
        }
    }

    public static class ProcessPaymentRequest implements Serializable {
        private static final long serialVersionUID = 1L;
        public final String sessionId;
        public final PaymentMethod method;
        public final long amountTendered;
        public final boolean closeTableImmediately;
        public final String note;
        /** Mã giảm giá khách đưa (có thể rỗng). */
        public final String voucherCode;
        /** Giảm giá thủ công theo số tiền (VNĐ), bắt buộc kèm ghi chú lý do. */
        public final long manualDiscount;

        public ProcessPaymentRequest(
                String sessionId,
                PaymentMethod method,
                long amountTendered,
                boolean closeTableImmediately,
                String note) {
            this(sessionId, method, amountTendered, closeTableImmediately, note, null, 0L);
        }

        public ProcessPaymentRequest(
                String sessionId,
                PaymentMethod method,
                long amountTendered,
                boolean closeTableImmediately,
                String note,
                String voucherCode,
                long manualDiscount) {
            this.sessionId = sessionId;
            this.method = method;
            this.amountTendered = amountTendered;
            this.closeTableImmediately = closeTableImmediately;
            this.note = note == null ? "" : note;
            this.voucherCode = voucherCode == null ? "" : voucherCode.trim();
            this.manualDiscount = Math.max(0L, manualDiscount);
        }
    }

    /** Chuyển khách sang bàn trống, hoặc gộp vào bàn đang phục vụ. */
    public static class TransferTableRequest implements Serializable {
        private static final long serialVersionUID = 1L;
        public final String fromTableId;
        public final String toTableId;

        public TransferTableRequest(String fromTableId, String toTableId) {
            this.fromTableId = fromTableId;
            this.toTableId = toTableId;
        }
    }

    public static class RefundPaymentRequest implements Serializable {
        private static final long serialVersionUID = 1L;
        public final String paymentId;
        public final String reason;

        public RefundPaymentRequest(String paymentId, String reason) {
            this.paymentId = paymentId;
            this.reason = reason;
        }
    }

    public static class SaveMenuItemRequest implements Serializable {
        private static final long serialVersionUID = 1L;
        public final String id;
        public final String categoryId;
        public final String name;
        public final long price;
        public final String description;
        public final boolean available;
        public final List<MenuOptionGroup> optionGroups;

        public SaveMenuItemRequest(
                String id,
                String categoryId,
                String name,
                long price,
                String description,
                boolean available,
                List<MenuOptionGroup> optionGroups) {
            this.id = id;
            this.categoryId = categoryId;
            this.name = name;
            this.price = price;
            this.description = description;
            this.available = available;
            this.optionGroups = optionGroups == null ? new ArrayList<>() : new ArrayList<>(optionGroups);
        }
    }

    public static class SaveUserRequest implements Serializable {
        private static final long serialVersionUID = 1L;
        public final String id;
        public final String username;
        public final String fullName;
        public final String rawPassword;
        public final EnumSet<Role> roles;
        public final boolean active;

        public SaveUserRequest(
                String id,
                String username,
                String fullName,
                String rawPassword,
                Set<Role> roles,
                boolean active) {
            this.id = id;
            this.username = username;
            this.fullName = fullName;
            this.rawPassword = rawPassword;
            this.roles = (roles == null || roles.isEmpty()) ? EnumSet.noneOf(Role.class) : EnumSet.copyOf(roles);
            this.active = active;
        }
    }
}
