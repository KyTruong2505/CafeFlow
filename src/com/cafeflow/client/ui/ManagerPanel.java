package com.cafeflow.client.ui;

import com.cafeflow.common.model.AuditLogEntry;
import com.cafeflow.common.model.CafeStateSnapshot;
import com.cafeflow.common.model.DashboardReport;
import com.cafeflow.common.model.DashboardReport.CancelledItemInfo;
import com.cafeflow.common.model.DashboardReport.TopSellingItem;
import com.cafeflow.common.model.MenuCategory;
import com.cafeflow.common.model.MenuItem;
import com.cafeflow.common.model.Role;
import com.cafeflow.common.model.UserAccount;
import com.cafeflow.common.protocol.ProtocolPayloads.SaveMenuItemRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.SaveUserRequest;
import com.cafeflow.common.util.FormatUtil;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

public class ManagerPanel extends JPanel implements ClientContext.StateObserver {
    private final ClientContext context;

    private final JTextField txtFromDate = new JTextField(LocalDate.now().toString(), 10);
    private final JTextField txtToDate = new JTextField(LocalDate.now().toString(), 10);

    private final JLabel lblKpiRevenue = new JLabel("0 đ");
    private final JLabel lblKpiBills = new JLabel("0 hóa đơn");
    private final JLabel lblKpiMethods = new JLabel("Tiền mặt: 0 đ | CK: 0 đ");
    private final JLabel lblKpiRefunds = new JLabel("0 đơn (0 đ)");

    private final DefaultTableModel topItemsModel;
    private final DefaultTableModel cancelledModel;
    private final DefaultTableModel menuModel;
    private final JTable menuTable;
    private final List<MenuItem> displayedMenuItems = new ArrayList<>();

    private final DefaultTableModel usersModel;
    private final JTable usersTable;
    private final List<UserAccount> displayedUsers = new ArrayList<>();

    private final DefaultTableModel auditModel;

    public ManagerPanel(ClientContext context) {
        this.context = context;
        setLayout(new BorderLayout(10, 10));
        setBackground(CafeTheme.BG_CREAM);
        CafeTheme.addPadding(this, 10, 10, 10, 10);

        JPanel rmiBanner = CafeTheme.createCardPanel();
        rmiBanner.setLayout(new BorderLayout(10, 0));
        JLabel rmiLbl = new JLabel("Phân hệ Quản trị & Báo cáo qua Java RMI (Bài 9): "
                + context.getRmiClient().getServiceUrl());
        rmiLbl.setFont(CafeTheme.FONT_BODY_BOLD);
        rmiLbl.setForeground(CafeTheme.BLUE_FG);
        JButton btnReloadAll = CafeTheme.primaryButton("Làm mới toàn bộ qua Java RMI");
        btnReloadAll.addActionListener(e -> loadAllViaRmi());
        rmiBanner.add(rmiLbl, BorderLayout.WEST);
        rmiBanner.add(btnReloadAll, BorderLayout.EAST);

        JTabbedPane subTabs = new JTabbedPane();

        // Tab 1: Reports
        JPanel reportTab = new JPanel(new BorderLayout(10, 10));
        reportTab.setBackground(CafeTheme.BG_CREAM);

        CafeTheme.styleInput(txtFromDate);
        CafeTheme.styleInput(txtToDate);
        JPanel filterBar = CafeTheme.createCardPanel();
        filterBar.setLayout(new FlowLayout(FlowLayout.LEFT, 8, 4));
        filterBar.add(new JLabel("Từ ngày (yyyy-MM-dd):"));
        filterBar.add(txtFromDate);
        filterBar.add(new JLabel("Đến ngày:"));
        filterBar.add(txtToDate);
        JButton btnRunReport = CafeTheme.primaryButton("Xem báo cáo (RMI)");
        btnRunReport.addActionListener(e -> loadReportViaRmi());
        JButton btnToday = CafeTheme.secondaryButton("Hôm nay");
        btnToday.addActionListener(e -> {
            String today = LocalDate.now().toString();
            txtFromDate.setText(today);
            txtToDate.setText(today);
            loadReportViaRmi();
        });
        JButton btn7Days = CafeTheme.secondaryButton("7 ngày gần đây");
        btn7Days.addActionListener(e -> {
            txtFromDate.setText(LocalDate.now().minusDays(6).toString());
            txtToDate.setText(LocalDate.now().toString());
            loadReportViaRmi();
        });
        filterBar.add(btnRunReport);
        filterBar.add(btnToday);
        filterBar.add(btn7Days);

        JPanel kpiRow = new JPanel(new GridLayout(1, 4, 10, 0));
        kpiRow.setOpaque(false);
        kpiRow.add(makeKpiCard("Doanh thu thực nhận (Đã TT)", lblKpiRevenue, CafeTheme.GREEN_FG));
        kpiRow.add(makeKpiCard("Số hóa đơn đã thanh toán", lblKpiBills, CafeTheme.BLUE_FG));
        kpiRow.add(makeKpiCard("Theo phương thức thanh toán", lblKpiMethods, CafeTheme.ACCENT_ESPRESSO));
        kpiRow.add(makeKpiCard("Hoàn tiền / Hủy hóa đơn", lblKpiRefunds, CafeTheme.RED_FG));

        JPanel reportTop = new JPanel(new BorderLayout(0, 8));
        reportTop.setOpaque(false);
        reportTop.add(filterBar, BorderLayout.NORTH);
        reportTop.add(kpiRow, BorderLayout.CENTER);

        topItemsModel = new DefaultTableModel(new Object[]{"Mã món", "Tên món", "SL bán", "Doanh thu"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable topTable = new JTable(topItemsModel);
        CafeTheme.styleTable(topTable);
        JPanel topCard = CafeTheme.createCardPanel();
        topCard.setLayout(new BorderLayout(0, 6));
        topCard.add(new JLabel("Top món bán chạy (chỉ tính từ hóa đơn đã thanh toán)"), BorderLayout.NORTH);
        topCard.add(new JScrollPane(topTable), BorderLayout.CENTER);

        cancelledModel = new DefaultTableModel(new Object[]{"Đơn", "Bàn", "Món", "SL", "Lý do hủy", "Người hủy", "Thời gian"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable cancelTable = new JTable(cancelledModel);
        CafeTheme.styleTable(cancelTable);
        JPanel cancelCard = CafeTheme.createCardPanel();
        cancelCard.setLayout(new BorderLayout(0, 6));
        cancelCard.add(new JLabel("Món đã hủy và lý do"), BorderLayout.NORTH);
        cancelCard.add(new JScrollPane(cancelTable), BorderLayout.CENTER);

        JSplitPane reportSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, topCard, cancelCard);
        reportSplit.setResizeWeight(0.45);
        reportSplit.setBorder(null);

        reportTab.add(reportTop, BorderLayout.NORTH);
        reportTab.add(reportSplit, BorderLayout.CENTER);

        // Tab 2: Menu Management
        JPanel menuTab = CafeTheme.createCardPanel();
        menuTab.setLayout(new BorderLayout(0, 8));
        menuModel = new DefaultTableModel(new Object[]{"Mã", "Danh mục", "Tên món", "Giá hiện hành", "Trạng thái", "Mô tả"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) { return false; }
        };
        menuTable = new JTable(menuModel);
        CafeTheme.styleTable(menuTable);
        menuTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JPanel menuBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        menuBtns.setOpaque(false);
        JButton btnAddMenu = CafeTheme.primaryButton("+ Thêm món mới (RMI)");
        btnAddMenu.addActionListener(e -> openMenuDialog(null));
        JButton btnEditMenu = CafeTheme.caramelButton("Sửa món / Đổi giá (RMI)");
        btnEditMenu.addActionListener(e -> {
            int row = menuTable.getSelectedRow();
            if (row >= 0 && row < displayedMenuItems.size()) {
                openMenuDialog(displayedMenuItems.get(row));
            }
        });
        JButton btnToggleAvail = CafeTheme.secondaryButton("Đổi Còn / Hết món (RMI)");
        btnToggleAvail.addActionListener(e -> handleToggleAvailability());
        menuBtns.add(btnAddMenu);
        menuBtns.add(btnEditMenu);
        menuBtns.add(btnToggleAvail);

        menuTab.add(menuBtns, BorderLayout.NORTH);
        menuTab.add(new JScrollPane(menuTable), BorderLayout.CENTER);

        // Tab 3: Staff & Multi-Role Management
        JPanel usersTab = CafeTheme.createCardPanel();
        usersTab.setLayout(new BorderLayout(0, 8));
        usersModel = new DefaultTableModel(new Object[]{"Mã NV", "Tên đăng nhập", "Họ tên", "Vai trò (kiêm nhiệm)", "Trạng thái"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) { return false; }
        };
        usersTable = new JTable(usersModel);
        CafeTheme.styleTable(usersTable);
        usersTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JPanel userBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        userBtns.setOpaque(false);
        JButton btnAddUser = CafeTheme.primaryButton("+ Tạo nhân viên (RMI)");
        btnAddUser.addActionListener(e -> openUserDialog(null));
        JButton btnEditUser = CafeTheme.caramelButton("Phân quyền / Sửa NV (RMI)");
        btnEditUser.addActionListener(e -> {
            int row = usersTable.getSelectedRow();
            if (row >= 0 && row < displayedUsers.size()) {
                openUserDialog(displayedUsers.get(row));
            }
        });
        userBtns.add(btnAddUser);
        userBtns.add(btnEditUser);

        usersTab.add(userBtns, BorderLayout.NORTH);
        usersTab.add(new JScrollPane(usersTable), BorderLayout.CENTER);

        // Tab 4: Audit Log
        JPanel auditTab = CafeTheme.createCardPanel();
        auditTab.setLayout(new BorderLayout(0, 8));
        auditModel = new DefaultTableModel(new Object[]{"Mã", "Thời gian", "Người thực hiện", "Hành động", "Đối tượng", "Chi tiết"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable auditTable = new JTable(auditModel);
        CafeTheme.styleTable(auditTable);
        JButton btnLoadAudit = CafeTheme.primaryButton("Tải nhật ký kiểm toán (RMI)");
        btnLoadAudit.addActionListener(e -> loadAuditViaRmi());
        JPanel auditTop = new JPanel(new FlowLayout(FlowLayout.LEFT));
        auditTop.setOpaque(false);
        auditTop.add(btnLoadAudit);
        auditTab.add(auditTop, BorderLayout.NORTH);
        auditTab.add(new JScrollPane(auditTable), BorderLayout.CENTER);

        subTabs.addTab("Báo cáo doanh thu", reportTab);
        subTabs.addTab("Quản lý thực đơn", menuTab);
        subTabs.addTab("Nhân viên & Phân quyền", usersTab);
        subTabs.addTab("Nhật ký hệ thống (AuditLog)", auditTab);

        add(rmiBanner, BorderLayout.NORTH);
        add(subTabs, BorderLayout.CENTER);

        onStateUpdated(context.getSnapshot());
        loadAllViaRmi();
    }

    private JPanel makeKpiCard(String label, JLabel valueLbl, Color accentColor) {
        JPanel card = CafeTheme.createCardPanel();
        card.setLayout(new GridLayout(2, 1, 2, 4));
        JLabel title = new JLabel(label);
        title.setFont(CafeTheme.FONT_SMALL);
        title.setForeground(CafeTheme.TEXT_MUTED);
        valueLbl.setFont(new java.awt.Font(CafeTheme.FONT_UI_FAMILY, java.awt.Font.BOLD, 16));
        valueLbl.setForeground(accentColor);
        card.add(title);
        card.add(valueLbl);
        return card;
    }

    @Override
    public void onStateUpdated(CafeStateSnapshot snapshot) {
        if (snapshot == null) return;
        displayedMenuItems.clear();
        displayedMenuItems.addAll(snapshot.getMenuItems());
        menuModel.setRowCount(0);
        for (MenuItem m : displayedMenuItems) {
            String catName = snapshot.getCategories().stream()
                    .filter(c -> c.getId().equals(m.getCategoryId()))
                    .map(MenuCategory::getName).findFirst().orElse(m.getCategoryId());
            menuModel.addRow(new Object[]{
                    m.getId(),
                    catName,
                    m.getName(),
                    FormatUtil.formatVnd(m.getPrice()),
                    m.isAvailable() ? "Còn món" : "Hết món",
                    m.getDescription()
            });
        }
    }

    private void loadAllViaRmi() {
        loadReportViaRmi();
        loadUsersViaRmi();
        loadAuditViaRmi();
    }

    private void loadReportViaRmi() {
        LocalDate from;
        LocalDate to;
        try {
            from = LocalDate.parse(txtFromDate.getText().trim());
            to = LocalDate.parse(txtToDate.getText().trim());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Định dạng ngày phải là yyyy-MM-dd",
                    "Lỗi ngày", JOptionPane.WARNING_MESSAGE);
            return;
        }
        new SwingWorker<DashboardReport, Void>() {
            @Override
            protected DashboardReport doInBackground() throws Exception {
                context.logTraffic("RMI-OUT", "getDashboardReport(" + from + " -> " + to + ")");
                return context.getRmiClient().getDashboardReport(context.getAuthToken(), from, to);
            }

            @Override
            protected void done() {
                try {
                    DashboardReport rep = get();
                    context.logTraffic("RMI-IN", "DashboardReport: revenue=" + FormatUtil.formatVnd(rep.getTotalRevenue()));
                    lblKpiRevenue.setText(FormatUtil.formatVnd(rep.getTotalRevenue()));
                    lblKpiBills.setText(rep.getPaidBillsCount() + " hóa đơn (Đang phục vụ: " + rep.getActiveServingTablesCount() + " bàn)");
                    lblKpiMethods.setText("TM: " + FormatUtil.formatVnd(rep.getCashRevenue())
                            + " | CK: " + FormatUtil.formatVnd(rep.getBankTransferRevenue()));
                    lblKpiRefunds.setText(rep.getRefundedBillsCount() + " đơn (" + FormatUtil.formatVnd(rep.getRefundedAmount()) + ")");

                    topItemsModel.setRowCount(0);
                    for (TopSellingItem item : rep.getTopSellingItems()) {
                        topItemsModel.addRow(new Object[]{
                                item.getMenuItemId(),
                                item.getMenuItemName(),
                                item.getTotalQuantity(),
                                FormatUtil.formatVnd(item.getTotalRevenue())
                        });
                    }

                    cancelledModel.setRowCount(0);
                    for (CancelledItemInfo c : rep.getCancelledItems()) {
                        cancelledModel.addRow(new Object[]{
                                c.getOrderId(),
                                c.getTableName(),
                                c.getItemName(),
                                c.getQuantity(),
                                c.getReason(),
                                c.getCancelledBy(),
                                FormatUtil.formatDateTime(c.getTimestamp())
                        });
                    }
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(ManagerPanel.this,
                            "Lỗi gọi Java RMI: " + cause.getMessage(), "RMI Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void loadUsersViaRmi() {
        new SwingWorker<List<UserAccount>, Void>() {
            @Override
            protected List<UserAccount> doInBackground() throws Exception {
                context.logTraffic("RMI-OUT", "listUsers()");
                return context.getRmiClient().listUsers(context.getAuthToken());
            }

            @Override
            protected void done() {
                try {
                    List<UserAccount> users = get();
                    displayedUsers.clear();
                    displayedUsers.addAll(users);
                    usersModel.setRowCount(0);
                    for (UserAccount u : users) {
                        usersModel.addRow(new Object[]{
                                u.getId(),
                                u.getUsername(),
                                u.getFullName(),
                                u.getRolesLabel(),
                                u.isActive() ? "Hoạt động" : "Đã khóa"
                        });
                    }
                } catch (Exception ignored) {
                }
            }
        }.execute();
    }

    private void loadAuditViaRmi() {
        new SwingWorker<List<AuditLogEntry>, Void>() {
            @Override
            protected List<AuditLogEntry> doInBackground() throws Exception {
                context.logTraffic("RMI-OUT", "getAuditLogs(100)");
                return context.getRmiClient().getAuditLogs(context.getAuthToken(), 100);
            }

            @Override
            protected void done() {
                try {
                    List<AuditLogEntry> logs = get();
                    auditModel.setRowCount(0);
                    for (AuditLogEntry e : logs) {
                        auditModel.addRow(new Object[]{
                                e.getId(),
                                FormatUtil.formatDateTime(e.getTimestamp()),
                                e.getActorName(),
                                e.getAction(),
                                e.getTarget(),
                                e.getDetail()
                        });
                    }
                } catch (Exception ignored) {
                }
            }
        }.execute();
    }

    private void handleToggleAvailability() {
        int row = menuTable.getSelectedRow();
        if (row < 0 || row >= displayedMenuItems.size()) {
            JOptionPane.showMessageDialog(this, "Vui lòng chọn 1 món trong bảng.",
                    "Chưa chọn món", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        MenuItem item = displayedMenuItems.get(row);
        boolean nextState = !item.isAvailable();
        new SwingWorker<MenuItem, Void>() {
            @Override
            protected MenuItem doInBackground() throws Exception {
                context.logTraffic("RMI-OUT", "toggleMenuAvailability(" + item.getName() + " -> " + nextState + ")");
                return context.getRmiClient().toggleMenuAvailability(context.getAuthToken(), item.getId(), nextState);
            }

            @Override
            protected void done() {
                try {
                    get();
                    loadAuditViaRmi();
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(ManagerPanel.this, "Lỗi RMI: " + cause.getMessage(),
                            "Lỗi", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void openMenuDialog(MenuItem existing) {
        CafeStateSnapshot snap = context.getSnapshot();
        if (snap == null) return;

        JDialog dlg = new JDialog(SwingUtilities.getWindowAncestor(this),
                existing == null ? "Thêm món mới (RMI)" : "Cập nhật món: " + existing.getName(),
                java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        dlg.setSize(420, 320);
        dlg.setLocationRelativeTo(this);

        JComboBox<MenuCategory> cbCat = new JComboBox<>(snap.getCategories().toArray(new MenuCategory[0]));
        JTextField txtName = new JTextField(existing == null ? "" : existing.getName());
        JTextField txtPrice = new JTextField(existing == null ? "35000" : String.valueOf(existing.getPrice()));
        JTextField txtDesc = new JTextField(existing == null ? "" : existing.getDescription());
        JCheckBox chkAvail = new JCheckBox("Còn món", existing == null || existing.isAvailable());

        if (existing != null) {
            for (int i = 0; i < cbCat.getItemCount(); i++) {
                if (cbCat.getItemAt(i).getId().equals(existing.getCategoryId())) {
                    cbCat.setSelectedIndex(i);
                    break;
                }
            }
        }

        JPanel form = new JPanel(new GridLayout(5, 2, 8, 8));
        CafeTheme.addPadding(form, 14, 14, 14, 14);
        form.add(new JLabel("Danh mục:"));
        form.add(cbCat);
        form.add(new JLabel("Tên món:"));
        form.add(txtName);
        form.add(new JLabel("Giá (VNĐ):"));
        form.add(txtPrice);
        form.add(new JLabel("Mô tả:"));
        form.add(txtDesc);
        form.add(new JLabel("Trạng thái:"));
        form.add(chkAvail);

        JButton btnSave = CafeTheme.primaryButton("Lưu qua Java RMI");
        btnSave.addActionListener(e -> {
            long price;
            try {
                price = Long.parseLong(txtPrice.getText().trim());
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(dlg, "Giá món không hợp lệ");
                return;
            }
            MenuCategory cat = (MenuCategory) cbCat.getSelectedItem();
            SaveMenuItemRequest req = new SaveMenuItemRequest(
                    existing == null ? null : existing.getId(),
                    cat.getId(),
                    txtName.getText().trim(),
                    price,
                    txtDesc.getText().trim(),
                    chkAvail.isSelected(),
                    existing == null ? List.of() : existing.getOptionGroups());
            dlg.dispose();
            new SwingWorker<MenuItem, Void>() {
                @Override
                protected MenuItem doInBackground() throws Exception {
                    context.logTraffic("RMI-OUT", "saveMenuItem(" + req.name + ")");
                    return context.getRmiClient().saveMenuItem(context.getAuthToken(), req);
                }

                @Override
                protected void done() {
                    try {
                        get();
                        loadAuditViaRmi();
                    } catch (Exception ex) {
                        Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                        JOptionPane.showMessageDialog(ManagerPanel.this, "Lỗi RMI: " + cause.getMessage(),
                                "Lỗi", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }.execute();
        });

        JPanel wrap = new JPanel(new BorderLayout(8, 8));
        wrap.add(form, BorderLayout.CENTER);
        JPanel foot = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        foot.setBorder(BorderFactory.createEmptyBorder(0, 14, 10, 14));
        foot.add(btnSave);
        wrap.add(foot, BorderLayout.SOUTH);
        dlg.setContentPane(wrap);
        dlg.setVisible(true);
    }

    private void openUserDialog(UserAccount existing) {
        JDialog dlg = new JDialog(SwingUtilities.getWindowAncestor(this),
                existing == null ? "Tạo nhân viên mới (RMI)" : "Phân quyền: " + existing.getUsername(),
                java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        dlg.setSize(430, 360);
        dlg.setLocationRelativeTo(this);

        JTextField txtUser = new JTextField(existing == null ? "" : existing.getUsername());
        txtUser.setEditable(existing == null);
        JTextField txtFull = new JTextField(existing == null ? "" : existing.getFullName());
        JPasswordField txtPass = new JPasswordField();
        JCheckBox chkActive = new JCheckBox("Tài khoản đang hoạt động", existing == null || existing.isActive());

        JCheckBox cbWaiter = new JCheckBox("Phục vụ", existing != null && existing.hasRole(Role.WAITER));
        JCheckBox cbBarista = new JCheckBox("Pha chế", existing != null && existing.hasRole(Role.BARISTA));
        JCheckBox cbCashier = new JCheckBox("Thu ngân", existing != null && existing.hasRole(Role.CASHIER));
        JCheckBox cbManager = new JCheckBox("Quản lý", existing != null && existing.hasRole(Role.MANAGER));

        JPanel rolesBox = new JPanel(new GridLayout(2, 2));
        rolesBox.add(cbWaiter);
        rolesBox.add(cbBarista);
        rolesBox.add(cbCashier);
        rolesBox.add(cbManager);

        JPanel form = new JPanel(new GridLayout(5, 2, 8, 8));
        CafeTheme.addPadding(form, 14, 14, 10, 14);
        form.add(new JLabel("Tên đăng nhập:"));
        form.add(txtUser);
        form.add(new JLabel("Họ và tên:"));
        form.add(txtFull);
        form.add(new JLabel(existing == null ? "Mật khẩu:" : "Mật khẩu mới (để trống nếu giữ cũ):"));
        form.add(txtPass);
        form.add(new JLabel("Vai trò (có thể kiêm nhiệm):"));
        form.add(rolesBox);
        form.add(new JLabel("Trạng thái:"));
        form.add(chkActive);

        JButton btnSave = CafeTheme.primaryButton("Lưu nhân viên qua Java RMI");
        btnSave.addActionListener(e -> {
            EnumSet<Role> roles = EnumSet.noneOf(Role.class);
            if (cbWaiter.isSelected()) roles.add(Role.WAITER);
            if (cbBarista.isSelected()) roles.add(Role.BARISTA);
            if (cbCashier.isSelected()) roles.add(Role.CASHIER);
            if (cbManager.isSelected()) roles.add(Role.MANAGER);

            SaveUserRequest req = new SaveUserRequest(
                    existing == null ? null : existing.getId(),
                    txtUser.getText().trim(),
                    txtFull.getText().trim(),
                    new String(txtPass.getPassword()),
                    roles,
                    chkActive.isSelected());
            dlg.dispose();
            new SwingWorker<UserAccount, Void>() {
                @Override
                protected UserAccount doInBackground() throws Exception {
                    context.logTraffic("RMI-OUT", "saveUser(" + req.username + ")");
                    return context.getRmiClient().saveUser(context.getAuthToken(), req);
                }

                @Override
                protected void done() {
                    try {
                        get();
                        loadUsersViaRmi();
                        loadAuditViaRmi();
                    } catch (Exception ex) {
                        Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                        JOptionPane.showMessageDialog(ManagerPanel.this, "Lỗi RMI: " + cause.getMessage(),
                                "Lỗi", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }.execute();
        });

        JPanel wrap = new JPanel(new BorderLayout(8, 8));
        wrap.add(form, BorderLayout.CENTER);
        JPanel foot = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        foot.setBorder(BorderFactory.createEmptyBorder(0, 14, 10, 14));
        foot.add(btnSave);
        wrap.add(foot, BorderLayout.SOUTH);
        dlg.setContentPane(wrap);
        dlg.setVisible(true);
    }
}
