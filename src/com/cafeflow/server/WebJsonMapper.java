package com.cafeflow.server;

import com.cafeflow.common.model.BankAccountConfig;
import com.cafeflow.common.model.CafeStateSnapshot;
import com.cafeflow.common.model.CafeTable;
import com.cafeflow.common.model.CustomerTableSnapshot;
import com.cafeflow.common.model.DashboardReport;
import com.cafeflow.common.model.MenuCategory;
import com.cafeflow.common.model.MenuItem;
import com.cafeflow.common.model.MenuOption;
import com.cafeflow.common.model.MenuOptionGroup;
import com.cafeflow.common.model.Order;
import com.cafeflow.common.model.OrderItem;
import com.cafeflow.common.model.Payment;
import com.cafeflow.common.model.SelectedOption;
import com.cafeflow.common.model.ServiceCall;
import com.cafeflow.common.model.TableSession;
import com.cafeflow.common.model.UserAccount;
import com.cafeflow.common.model.Voucher;
import com.cafeflow.common.util.VietQrUtil;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Chuyển đổi các đối tượng nghiệp vụ CaféFlow sang cấu trúc Map/List cho SimpleJson.
 */
public final class WebJsonMapper {
    private WebJsonMapper() {
    }

    public static Map<String, Object> toUserMap(UserAccount u) {
        if (u == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("username", u.getUsername());
        m.put("fullName", u.getFullName());
        List<String> roles = new ArrayList<>();
        u.getRoles().forEach(r -> roles.add(r.name()));
        m.put("roles", roles);
        m.put("rolesLabel", u.getRolesLabel());
        m.put("active", u.isActive());
        return m;
    }

    public static Map<String, Object> toTableMap(CafeTable t, boolean includeQrToken, String publicBaseUrl) {
        if (t == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.getId());
        m.put("code", t.getCode());
        m.put("name", t.getName());
        m.put("area", t.getArea());
        m.put("seats", t.getSeats());
        m.put("status", t.getStatus().name());
        m.put("statusLabel", t.getStatus().getDisplayName());
        m.put("currentSessionId", t.getCurrentSessionId());
        m.put("qrLocked", t.isQrLocked());
        m.put("qrLockedDeviceHint", t.getQrLockedDeviceHint());
        m.put("qrLockedAt", t.getQrLockedAt());
        if (includeQrToken) {
            m.put("qrToken", t.getQrToken());
            if (publicBaseUrl != null && t.getQrToken() != null) {
                m.put("qrUrl", publicBaseUrl + "/q/" + t.getCode() + "?k=" + t.getQrToken());
            }
        }
        return m;
    }

    public static Map<String, Object> toSessionMap(TableSession s) {
        if (s == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("tableId", s.getTableId());
        m.put("tableName", s.getTableName());
        m.put("openedByName", s.getOpenedByName());
        m.put("openedAt", s.getOpenedAt());
        m.put("status", s.getStatus().name());
        return m;
    }

    public static Map<String, Object> toCategoryMap(MenuCategory c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("name", c.getName());
        m.put("sortOrder", c.getSortOrder());
        return m;
    }

    public static Map<String, Object> toMenuItemMap(MenuItem item) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", item.getId());
        m.put("categoryId", item.getCategoryId());
        m.put("name", item.getName());
        m.put("price", item.getPrice());
        m.put("description", item.getDescription());
        m.put("available", item.isAvailable());
        List<Map<String, Object>> groups = new ArrayList<>();
        for (MenuOptionGroup g : item.getOptionGroups()) {
            Map<String, Object> gm = new LinkedHashMap<>();
            gm.put("id", g.getId());
            gm.put("name", g.getName());
            gm.put("multiSelect", g.isMultiSelect());
            gm.put("required", g.isRequired());
            List<Map<String, Object>> opts = new ArrayList<>();
            for (MenuOption o : g.getOptions()) {
                Map<String, Object> om = new LinkedHashMap<>();
                om.put("id", o.getId());
                om.put("name", o.getName());
                om.put("extraPrice", o.getExtraPrice());
                opts.add(om);
            }
            gm.put("options", opts);
            groups.add(gm);
        }
        m.put("optionGroups", groups);
        return m;
    }

    public static Map<String, Object> toOrderMap(Order o) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId());
        m.put("sessionId", o.getSessionId());
        m.put("tableId", o.getTableId());
        m.put("tableName", o.getTableName());
        m.put("roundNumber", o.getRoundNumber());
        m.put("createdByName", o.getCreatedByName());
        m.put("createdAt", o.getCreatedAt());
        m.put("status", o.computeStatus().name());
        m.put("statusLabel", o.computeStatus().getDisplayName());
        m.put("activeTotal", o.computeActiveTotal());
        List<Map<String, Object>> items = new ArrayList<>();
        for (OrderItem i : o.getItems()) {
            Map<String, Object> im = new LinkedHashMap<>();
            im.put("id", i.getId());
            im.put("menuItemId", i.getMenuItemId());
            im.put("menuItemName", i.getMenuItemName());
            im.put("unitBasePrice", i.getUnitBasePrice());
            im.put("unitFinalPrice", i.getUnitFinalPrice());
            im.put("quantity", i.getQuantity());
            im.put("lineTotal", i.getLineTotal());
            im.put("note", i.getNote());
            im.put("status", i.getStatus().name());
            im.put("statusLabel", i.getStatus().getDisplayName());
            im.put("cancelReason", i.getCancelReason());
            im.put("optionsSummary", i.getCustomizationSummary());
            List<Map<String, Object>> opts = new ArrayList<>();
            for (SelectedOption so : i.getSelectedOptions()) {
                Map<String, Object> som = new LinkedHashMap<>();
                som.put("groupName", so.getGroupName());
                som.put("optionName", so.getOptionName());
                som.put("extraPrice", so.getExtraPrice());
                opts.add(som);
            }
            im.put("selectedOptions", opts);
            items.add(im);
        }
        m.put("items", items);
        return m;
    }

    public static Map<String, Object> toPaymentMap(Payment p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("sessionId", p.getSessionId());
        m.put("tableId", p.getTableId());
        m.put("tableName", p.getTableName());
        m.put("totalAmount", p.getTotalAmount());
        m.put("amountTendered", p.getAmountTendered());
        m.put("changeAmount", p.getChangeAmount());
        m.put("method", p.getMethod().name());
        m.put("methodLabel", p.getMethod().getDisplayName());
        m.put("status", p.getStatus().name());
        m.put("cashierName", p.getCashierName());
        m.put("paidAt", p.getPaidAt());
        m.put("subtotalAmount", p.getSubtotalAmount());
        m.put("discountAmount", p.getDiscountAmount());
        m.put("voucherCode", p.getVoucherCode());
        m.put("discountLabel", p.getDiscountLabel());
        return m;
    }

    public static Map<String, Object> toVoucherMap(Voucher v) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", v.getCode());
        m.put("name", v.getName());
        m.put("type", v.getType().name());
        m.put("value", v.getValue());
        m.put("maxDiscount", v.getMaxDiscount());
        m.put("minSubtotal", v.getMinSubtotal());
        m.put("active", v.isActive());
        m.put("description", v.describe());
        return m;
    }

    /** Chỉ lộ thông tin công khai của tài khoản nhận tiền (không có gì bí mật). */
    public static Map<String, Object> toBankMap(BankAccountConfig b) {
        if (b == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("bankBin", b.getBankBin());
        m.put("bankName", b.getBankShortName());
        m.put("accountNumber", b.getAccountNumber());
        m.put("accountName", b.getAccountName());
        m.put("usable", b.isUsable());
        return m;
    }

    public static Map<String, Object> toServiceCallMap(ServiceCall c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("tableId", c.getTableId());
        m.put("tableCode", c.getTableCode());
        m.put("tableName", c.getTableName());
        m.put("reason", c.getReason());
        m.put("createdAt", c.getCreatedAt());
        m.put("resolved", c.isResolved());
        return m;
    }

    public static Map<String, Object> toCustomerSnapshotMap(CustomerTableSnapshot snap) {
        return toCustomerSnapshotMap(null, snap);
    }

    public static Map<String, Object> toCustomerSnapshotMap(BankAccountConfig bank, CustomerTableSnapshot snap) {
        Map<String, Object> m = new LinkedHashMap<>();
        if (bank != null && bank.isUsable()) {
            m.put("bank", toBankMap(bank));
            String ses = snap.getActiveSession() == null ? "" : snap.getActiveSession().getId();
            m.put("transferInfo", VietQrUtil.suggestPurpose(snap.getTable().getCode(), ses));
        }
        m.put("stateVersion", snap.getStateVersion());
        m.put("table", toTableMap(snap.getTable(), false, null));
        m.put("activeSession", toSessionMap(snap.getActiveSession()));
        List<Map<String, Object>> cats = new ArrayList<>();
        snap.getCategories().forEach(c -> cats.add(toCategoryMap(c)));
        m.put("categories", cats);
        List<Map<String, Object>> items = new ArrayList<>();
        snap.getMenuItems().forEach(i -> items.add(toMenuItemMap(i)));
        m.put("menuItems", items);
        List<Map<String, Object>> orders = new ArrayList<>();
        long totalDue = 0L;
        for (Order o : snap.getTableOrders()) {
            orders.add(toOrderMap(o));
            totalDue += o.computeActiveTotal();
        }
        m.put("tableOrders", orders);
        m.put("totalDue", totalDue);
        List<Map<String, Object>> calls = new ArrayList<>();
        snap.getActiveServiceCalls().forEach(c -> calls.add(toServiceCallMap(c)));
        m.put("activeServiceCalls", calls);
        return m;
    }

    public static Map<String, Object> toStaffSnapshotMap(
            CafeStateSnapshot snap,
            String publicBaseUrl,
            DashboardReport report) {
        return toStaffSnapshotMap(snap, publicBaseUrl, report, null);
    }

    public static Map<String, Object> toStaffSnapshotMap(
            CafeStateSnapshot snap,
            String publicBaseUrl,
            DashboardReport report,
            DashboardReport weekReport) {
        Map<String, Object> m = new LinkedHashMap<>();
        List<Map<String, Object>> vouchers = new ArrayList<>();
        snap.getVouchers().forEach(v -> vouchers.add(toVoucherMap(v)));
        m.put("vouchers", vouchers);
        m.put("bank", toBankMap(snap.getBankConfig()));
        m.put("stateVersion", snap.getStateVersion());
        m.put("serverTime", snap.getServerTime());
        m.put("publicBaseUrl", publicBaseUrl);
        List<Map<String, Object>> tables = new ArrayList<>();
        snap.getTables().forEach(t -> tables.add(toTableMap(t, true, publicBaseUrl)));
        m.put("tables", tables);
        List<Map<String, Object>> sessions = new ArrayList<>();
        snap.getActiveSessions().forEach(s -> sessions.add(toSessionMap(s)));
        m.put("activeSessions", sessions);
        List<Map<String, Object>> cats = new ArrayList<>();
        snap.getCategories().forEach(c -> cats.add(toCategoryMap(c)));
        m.put("categories", cats);
        List<Map<String, Object>> items = new ArrayList<>();
        snap.getMenuItems().forEach(i -> items.add(toMenuItemMap(i)));
        m.put("menuItems", items);
        List<Map<String, Object>> orders = new ArrayList<>();
        snap.getOrders().forEach(o -> orders.add(toOrderMap(o)));
        m.put("orders", orders);
        List<Map<String, Object>> payments = new ArrayList<>();
        snap.getPayments().forEach(p -> payments.add(toPaymentMap(p)));
        m.put("payments", payments);
        List<Map<String, Object>> calls = new ArrayList<>();
        snap.getActiveServiceCalls().forEach(c -> calls.add(toServiceCallMap(c)));
        m.put("activeServiceCalls", calls);

        if (report != null) {
            Map<String, Object> rm = new LinkedHashMap<>();
            rm.put("totalRevenue", report.getTotalRevenue());
            rm.put("paidBillsCount", report.getPaidBillsCount());
            rm.put("cashRevenue", report.getCashRevenue());
            rm.put("bankTransferRevenue", report.getBankTransferRevenue());
            rm.put("refundedBillsCount", report.getRefundedBillsCount());
            rm.put("activeServingTablesCount", report.getActiveServingTablesCount());
            List<Map<String, Object>> top = new ArrayList<>();
            for (var ts : report.getTopSellingItems()) {
                Map<String, Object> tm = new LinkedHashMap<>();
                tm.put("menuItemName", ts.getMenuItemName());
                tm.put("totalQuantity", ts.getTotalQuantity());
                tm.put("totalRevenue", ts.getTotalRevenue());
                top.add(tm);
            }
            rm.put("topSellingItems", top);
            rm.put("discountTotal", report.getDiscountTotal());
            rm.put("averageBill", report.getAverageBillValue());
            List<Long> hourly = new ArrayList<>();
            for (long h : report.getHourlyRevenue()) hourly.add(h);
            rm.put("hourlyRevenue", hourly);
            m.put("report", rm);
        }
        if (weekReport != null) {
            List<Map<String, Object>> days = new ArrayList<>();
            for (var d : weekReport.getDailyRevenue()) {
                Map<String, Object> dm = new LinkedHashMap<>();
                dm.put("date", d.getDate().toString());
                dm.put("revenue", d.getRevenue());
                dm.put("bills", d.getBills());
                days.add(dm);
            }
            Map<String, Object> wm = new LinkedHashMap<>();
            wm.put("totalRevenue", weekReport.getTotalRevenue());
            wm.put("paidBillsCount", weekReport.getPaidBillsCount());
            wm.put("days", days);
            m.put("week", wm);
        }
        return m;
    }
}
