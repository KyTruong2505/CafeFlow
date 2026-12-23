package com.cafeflow.client.ui;

import com.cafeflow.common.model.AuditLogEntry;
import com.cafeflow.common.model.BankAccountConfig;
import com.cafeflow.common.model.BankAccountConfig.BankOption;
import com.cafeflow.common.model.CafeStateSnapshot;
import com.cafeflow.common.model.DashboardReport;
import com.cafeflow.common.model.DashboardReport.CancelledItemInfo;
import com.cafeflow.common.model.DashboardReport.DailyRevenue;
import com.cafeflow.common.model.DashboardReport.TopSellingItem;
import com.cafeflow.common.model.MenuCategory;
import com.cafeflow.common.model.MenuItem;
import com.cafeflow.common.model.Role;
import com.cafeflow.common.model.UserAccount;
import com.cafeflow.common.model.Voucher;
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
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/**
 * Phân hệ Quản lý qua Java RMI (Bài 9): Báo cáo & biểu đồ doanh thu, Thực đơn, Khuyến mãi & VietQR, Nhân viên, Audit Log.
 */
public class ManagerPanel extends JPanel implements ClientContext.StateObserver {
    private final ClientContext context;

    private final JTextField txtFromDate = new JTextField(LocalDate.now().toString(), 9);
    private final JTextField txtToDate = new JTextField(LocalDate.now().toString(), 9);
    private final JLabel lblRangeCaption = CafeTheme.mutedLabel(" ");

    private final JLabel lblKpiRevenue = new JLabel("0 đ");
    private final JLabel lblKpiRevenueSub = new JLabel(" ");
    private final JLabel lblKpiBills = new JLabel("0");
    private final JLabel lblKpiBillsSub = new JLabel(" ");
    private final JLabel lblKpiAvg = new JLabel("0 đ");
    private final JLabel lblKpiAvgSub = new JLabel(" ");
    private final JLabel lblKpiDiscount = new JLabel("0 đ");
    private final JLabel lblKpiDiscountSub = new JLabel(" ");
    private final JLabel lblKpiRefunds = new JLabel("0 đ");
    private final JLabel lblKpiRefundsSub = new JLabel(" ");

    private final ChartComponents.BarChart revenueChart = new ChartComponents.BarChart();
    private final JLabel lblRevenueChartTitle = CafeTheme.sectionTitle("Doanh thu");
    private final JLabel lblRevenueChartSub = CafeTheme.mutedLabel(" ");
    private final ChartComponents.DonutChart methodChart = new ChartComponents.DonutChart();
    private final ChartComponents.HorizontalBarChart topItemsChart = new ChartComponents.HorizontalBarChart();

    private final DefaultTableModel cancelledModel;
    private final DefaultTableModel menuModel;
    private final JTable menuTable;
    private final List<MenuItem> displayedMenuItems = new ArrayList<>();

    private final DefaultTableModel voucherModel;
    private final JTable voucherTable;
    private final List<Voucher> displayedVouchers = new ArrayList<>();

    private final JComboBox<BankOption> cbBank = new JComboBox<>(BankAccountConfig.COMMON_BANKS.toArray(new BankOption[0]));
    private final JTextField txtAccountNo = new JTextField(14);
    private final JTextField txtAccountName = new JTextField(14);
    private final JCheckBox chkVietQrEnabled = new JCheckBox("Hiện mã VietQR cho khách & thu ngân", true);
    private final VietQrPanel bankPreview = new VietQrPanel();
    private boolean bankFormLoaded = false;

    private final DefaultTableModel usersModel;
    private final JTable usersTable;
    private final List<UserAccount> displayedUsers = new ArrayList<>();

    private final DefaultTableModel auditModel;

    public ManagerPanel(ClientContext context) {
        this.context = context;
        setLayout(new BorderLayout(10, 10));
        setBackground(CafeTheme.BG_CREAM);
        CafeTheme.addPadding(this, 14, 14, 14, 14);

        cancelledModel = readOnlyModel("Đơn", "Bàn", "Món", "SL", "Lý do hủy", "Người hủy", "Thời gian");
        menuModel = readOnlyModel("Mã", "Danh mục", "Tên món", "Giá hiện hành", "Trạng thái", "Mô tả");
        menuTable = new JTable(menuModel);
        voucherModel = readOnlyModel("Mã", "Chương trình", "Ưu đãi", "Điều kiện", "Trạng thái");
        voucherTable = new JTable(voucherModel);
        usersModel = readOnlyModel("Mã NV", "Tên đăng nhập", "Họ tên", "Vai trò (kiêm nhiệm)", "Trạng thái");
        usersTable = new JTable(usersModel);
        auditModel = readOnlyModel("Mã", "Thời gian", "Người thực hiện", "Hành động", "Đối tượng", "Chi tiết");

        JTabbedPane subTabs = new JTabbedPane();
        CafeTheme.styleTabs(subTabs, false);
        subTabs.addTab("Tổng quan doanh thu", buildReportTab());
        subTabs.addTab("Thực đơn", buildMenuTab());
        subTabs.addTab("Khuyến mãi & VietQR", buildPromoTab());
        subTabs.addTab("Nhân viên & Phân quyền", buildUsersTab());
        subTabs.addTab("Nhật ký hệ thống", buildAuditTab());

        JPanel rmiBar = new JPanel(new BorderLayout());
        rmiBar.setOpaque(false);
        JLabel rmiLbl = CafeTheme.mutedLabel("Dữ liệu quản trị qua Java RMI · " + context.getRmiClient().getServiceUrl());
        JButton btnReloadAll = CafeTheme.smallButton(CafeTheme.secondaryButton("Làm mới tất cả"));
        btnReloadAll.addActionListener(e -> loadAllViaRmi());
        rmiBar.add(rmiLbl, BorderLayout.WEST);
        rmiBar.add(btnReloadAll, BorderLayout.EAST);

        add(subTabs, BorderLayout.CENTER);
        add(rmiBar, BorderLayout.SOUTH);

        onStateUpdated(context.getSnapshot());
        loadAllViaRmi();
    }

    // ============================== Builders ==============================

    private static DefaultTableModel readOnlyModel(String... cols) {
        return new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
    }

    private static JScrollPane scroll(JTable t) {
        CafeTheme.styleTable(t);
        JScrollPane sp = new JScrollPane(t);
        CafeTheme.styleScrollPane(sp);
        return sp;
    }

    private static JPanel titled(String title, String sub, java.awt.Component body) {
        JPanel card = CafeTheme.createCardPanel();
        card.setLayout(new BorderLayout(0, 10));
        JPanel head = new JPanel(new GridLayout(sub == null ? 1 : 2, 1, 0, 1));
        head.setOpaque(false);
        head.add(CafeTheme.sectionTitle(title));
        if (sub != null) head.add(CafeTheme.mutedLabel(sub));
        card.add(head, BorderLayout.NORTH);
        card.add(body, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildReportTab() {
        JPanel tab = new JPanel(new BorderLayout(0, 12));
        tab.setOpaque(false);

        CafeTheme.styleInput(txtFromDate);
        CafeTheme.styleInput(txtToDate);
        JPanel filterBar = new JPanel(new BorderLayout());
        filterBar.setOpaque(false);
        JPanel quick = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        quick.setOpaque(false);
        String[][] ranges = {{"Hôm nay", "0"}, {"7 ngày", "6"}, {"30 ngày", "29"}};
        for (String[] r : ranges) {
            JButton b = CafeTheme.smallButton(CafeTheme.secondaryButton(r[0]));
            int days = Integer.parseInt(r[1]);
            b.addActionListener(e -> {
                txtFromDate.setText(LocalDate.now().minusDays(days).toString());
                txtToDate.setText(LocalDate.now().toString());
                loadReportViaRmi();
            });
            quick.add(b);
        }
        quick.add(Box(12));
        quick.add(CafeTheme.mutedLabel("Từ"));
        quick.add(txtFromDate);
        quick.add(CafeTheme.mutedLabel("đến"));
        quick.add(txtToDate);
        JButton btnRun = CafeTheme.smallButton(CafeTheme.primaryButton("Xem báo cáo"));
        btnRun.addActionListener(e -> loadReportViaRmi());
        quick.add(btnRun);
        filterBar.add(quick, BorderLayout.WEST);
        filterBar.add(lblRangeCaption, BorderLayout.EAST);

        JPanel kpiRow = new JPanel(new GridLayout(1, 5, 10, 0));
        kpiRow.setOpaque(false);
        kpiRow.add(CafeTheme.kpiCard("DOANH THU THỰC THU", lblKpiRevenue, lblKpiRevenueSub, CafeTheme.GREEN_FG));
        kpiRow.add(CafeTheme.kpiCard("HÓA ĐƠN ĐÃ THANH TOÁN", lblKpiBills, lblKpiBillsSub, CafeTheme.BLUE_FG));
        kpiRow.add(CafeTheme.kpiCard("GIÁ TRỊ TRUNG BÌNH / HĐ", lblKpiAvg, lblKpiAvgSub, CafeTheme.ACCENT_CARAMEL));
        kpiRow.add(CafeTheme.kpiCard("ĐÃ GIẢM GIÁ (KHUYẾN MÃI)", lblKpiDiscount, lblKpiDiscountSub, CafeTheme.AMBER_FG));
        kpiRow.add(CafeTheme.kpiCard("HOÀN TIỀN / HỦY HĐ", lblKpiRefunds, lblKpiRefundsSub, CafeTheme.RED_FG));

        JPanel top = new JPanel(new BorderLayout(0, 12));
        top.setOpaque(false);
        top.add(filterBar, BorderLayout.NORTH);
        top.add(kpiRow, BorderLayout.CENTER);

        // Charts row
        JPanel revenueCard = CafeTheme.createCardPanel();
        revenueCard.setLayout(new BorderLayout(0, 8));
        JPanel revHead = new JPanel(new GridLayout(2, 1, 0, 1));
        revHead.setOpaque(false);
        revHead.add(lblRevenueChartTitle);
        revHead.add(lblRevenueChartSub);
        revenueCard.add(revHead, BorderLayout.NORTH);
        revenueCard.add(revenueChart, BorderLayout.CENTER);

        JPanel methodCard = titled("Phương thức thanh toán", "Cơ cấu doanh thu thực thu", methodChart);
        methodCard.setPreferredSize(new Dimension(270, 0));

        JPanel chartsRow = new JPanel(new BorderLayout(12, 0));
        chartsRow.setOpaque(false);
        chartsRow.add(revenueCard, BorderLayout.CENTER);
        chartsRow.add(methodCard, BorderLayout.EAST);

        JTable cancelTable = new JTable(cancelledModel);
        JPanel topItemsCard = titled("Top món bán chạy", "Theo số lượng, chỉ tính hóa đơn đã thanh toán", topItemsChart);
        JPanel cancelCard = titled("Món đã hủy & lý do", null, scroll(cancelTable));
        JSplitPane bottomRow = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, topItemsCard, cancelCard);
        bottomRow.setResizeWeight(0.42);
        bottomRow.setBorder(null);
        bottomRow.setOpaque(false);

        JSplitPane body = new JSplitPane(JSplitPane.VERTICAL_SPLIT, chartsRow, bottomRow);
        body.setResizeWeight(0.55);
        body.setBorder(null);
        body.setOpaque(false);

        tab.add(top, BorderLayout.NORTH);
        tab.add(body, BorderLayout.CENTER);
        return tab;
    }

    private static java.awt.Component Box(int w) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setPreferredSize(new Dimension(w, 1));
        return p;
    }

    private JPanel buildMenuTab() {
        menuTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JPanel menuBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        menuBtns.setOpaque(false);
        JButton btnAddMenu = CafeTheme.primaryButton("+ Thêm món mới");
        btnAddMenu.addActionListener(e -> openMenuDialog(null));
        JButton btnEditMenu = CafeTheme.secondaryButton("Sửa món / Đổi giá");
        btnEditMenu.addActionListener(e -> {
            int row = menuTable.getSelectedRow();
            if (row >= 0 && row < displayedMenuItems.size()) {
                openMenuDialog(displayedMenuItems.get(row));
            }
        });
        JButton btnToggleAvail = CafeTheme.secondaryButton("Đổi Còn / Hết món");
        btnToggleAvail.addActionListener(e -> handleToggleAvailability());
        menuBtns.add(btnAddMenu);
        menuBtns.add(btnEditMenu);
        menuBtns.add(btnToggleAvail);

        JPanel card = titled("Thực đơn", "Giá mới chỉ áp dụng cho đơn tạo sau khi lưu (đơn cũ giữ nguyên giá đã chốt)", scroll(menuTable));
        card.add(menuBtns, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildPromoTab() {
        voucherTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JPanel vBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        vBtns.setOpaque(false);
        JButton btnAdd = CafeTheme.primaryButton("+ Tạo mã giảm giá");
        btnAdd.addActionListener(e -> openVoucherDialog(null));
        JButton btnEdit = CafeTheme.secondaryButton("Sửa mã");
        btnEdit.addActionListener(e -> {
            int row = voucherTable.getSelectedRow();
            if (row >= 0 && row < displayedVouchers.size()) openVoucherDialog(displayedVouchers.get(row));
        });
        JButton btnToggle = CafeTheme.secondaryButton("Bật / Tạm dừng");
        btnToggle.addActionListener(e -> {
            int row = voucherTable.getSelectedRow();
            if (row < 0 || row >= displayedVouchers.size()) return;
            Voucher v = displayedVouchers.get(row);
            Voucher next = new Voucher(v.getCode(), v.getName(), v.getType(), v.getValue(),
                    v.getMaxDiscount(), v.getMinSubtotal(), !v.isActive());
            callRmi("saveVoucher(" + v.getCode() + ")",
                    () -> context.getRmiClient().saveVoucher(context.getAuthToken(), next),
                    saved -> loadAuditViaRmi());
        });
        vBtns.add(btnAdd);
        vBtns.add(btnEdit);
        vBtns.add(btnToggle);
        JPanel voucherCard = titled("Mã giảm giá", "Thu ngân chọn mã khi thanh toán · Server kiểm tra điều kiện & trần giảm", scroll(voucherTable));
        voucherCard.add(vBtns, BorderLayout.SOUTH);

        // Bank form
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.gridy = 0;
        g.anchor = GridBagConstraints.WEST;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.weightx = 1;
        g.insets = new Insets(0, 0, 4, 0);
        cbBank.setBackground(Color.WHITE);
        cbBank.setFont(CafeTheme.FONT_BODY);
        CafeTheme.styleInput(txtAccountNo);
        CafeTheme.styleInput(txtAccountName);
        chkVietQrEnabled.setOpaque(false);
        String[] labels = {"Ngân hàng", "Số tài khoản", "Tên chủ tài khoản (không dấu)"};
        java.awt.Component[] fields = {cbBank, txtAccountNo, txtAccountName};
        for (int i = 0; i < labels.length; i++) {
            form.add(CafeTheme.mutedLabel(labels[i]), g);
            g.gridy++;
            g.insets = new Insets(0, 0, 10, 0);
            form.add(fields[i], g);
            g.gridy++;
            g.insets = new Insets(0, 0, 4, 0);
        }
        form.add(chkVietQrEnabled, g);
        g.gridy++;
        g.insets = new Insets(12, 0, 0, 0);
        JButton btnSaveBank = CafeTheme.primaryButton("Lưu tài khoản nhận tiền");
        btnSaveBank.addActionListener(e -> saveBankConfig());
        form.add(btnSaveBank, g);
        g.gridy++;
        g.weighty = 1;
        JPanel filler = new JPanel();
        filler.setOpaque(false);
        form.add(filler, g);

        Runnable refreshPreview = () -> bankPreview.update(readBankForm(), 50000L, "CAFEFLOW B01 DEMO");
        cbBank.addActionListener(e -> refreshPreview.run());
        txtAccountNo.getDocument().addDocumentListener(docListener(refreshPreview));
        txtAccountName.getDocument().addDocumentListener(docListener(refreshPreview));
        chkVietQrEnabled.addActionListener(e -> refreshPreview.run());

        bankPreview.setPreferredSize(new Dimension(240, 320));
        JPanel previewWrap = new JPanel(new BorderLayout(0, 6));
        previewWrap.setOpaque(false);
        previewWrap.add(bankPreview, BorderLayout.CENTER);
        previewWrap.add(CafeTheme.mutedLabel("Xem trước: hóa đơn mẫu 50.000 đ"), BorderLayout.SOUTH);

        JPanel bankBody = new JPanel(new BorderLayout(16, 0));
        bankBody.setOpaque(false);
        bankBody.add(form, BorderLayout.CENTER);
        bankBody.add(previewWrap, BorderLayout.EAST);
        JPanel bankCard = titled("Tài khoản nhận chuyển khoản (VietQR)",
                "Mã QR chuẩn NAPAS 247 — khách quét bằng mọi app ngân hàng, tự điền số tiền & nội dung", bankBody);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, voucherCard, bankCard);
        split.setResizeWeight(0.5);
        split.setBorder(null);
        split.setOpaque(false);
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.add(split, BorderLayout.CENTER);
        return wrap;
    }

    private JPanel buildUsersTab() {
        usersTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JPanel userBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        userBtns.setOpaque(false);
        JButton btnAddUser = CafeTheme.primaryButton("+ Tạo nhân viên");
        btnAddUser.addActionListener(e -> openUserDialog(null));
        JButton btnEditUser = CafeTheme.secondaryButton("Phân quyền / Sửa nhân viên");
        btnEditUser.addActionListener(e -> {
            int row = usersTable.getSelectedRow();
            if (row >= 0 && row < displayedUsers.size()) {
                openUserDialog(displayedUsers.get(row));
            }
        });
        userBtns.add(btnAddUser);
        userBtns.add(btnEditUser);
        JPanel card = titled("Nhân viên & Phân quyền", "Một nhân viên có thể kiêm nhiều vai trò", scroll(usersTable));
        card.add(userBtns, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildAuditTab() {
        JTable auditTable = new JTable(auditModel);
        JButton btnLoadAudit = CafeTheme.secondaryButton("Tải lại nhật ký");
        btnLoadAudit.addActionListener(e -> loadAuditViaRmi());
        JPanel foot = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        foot.setOpaque(false);
        foot.add(btnLoadAudit);
        JPanel card = titled("Nhật ký hệ thống (Audit Log)", "100 thao tác gần nhất", scroll(auditTable));
        card.add(foot, BorderLayout.SOUTH);
        return card;
    }

    private static javax.swing.event.DocumentListener docListener(Runnable r) {
        return new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { r.run(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { r.run(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { r.run(); }
        };
    }

    // ============================== State ==============================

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
                    m.getId(), catName, m.getName(), FormatUtil.formatVnd(m.getPrice()),
                    m.isAvailable() ? "Còn món" : "Hết món", m.getDescription()
            });
        }

        int selVoucher = voucherTable.getSelectedRow();
        displayedVouchers.clear();
        displayedVouchers.addAll(snapshot.getVouchers());
        voucherModel.setRowCount(0);
        for (Voucher v : displayedVouchers) {
            String benefit = v.getType() == Voucher.DiscountType.PERCENT
                    ? v.getValue() + "%" + (v.getMaxDiscount() > 0 ? " (tối đa " + FormatUtil.formatVnd(v.getMaxDiscount()) + ")" : "")
                    : FormatUtil.formatVnd(v.getValue());
            voucherModel.addRow(new Object[]{
                    v.getCode(), v.getName(), benefit,
                    v.getMinSubtotal() > 0 ? "HĐ từ " + FormatUtil.formatVnd(v.getMinSubtotal()) : "Mọi hóa đơn",
                    v.isActive() ? "Đang áp dụng" : "Tạm dừng"
            });
        }
        if (selVoucher >= 0 && selVoucher < voucherModel.getRowCount()) {
            voucherTable.setRowSelectionInterval(selVoucher, selVoucher);
        }

        if (!bankFormLoaded && snapshot.getBankConfig() != null) {
            loadBankForm(snapshot.getBankConfig());
            bankFormLoaded = true;
        }
    }

    private void loadBankForm(BankAccountConfig cfg) {
        for (int i = 0; i < cbBank.getItemCount(); i++) {
            if (cbBank.getItemAt(i).bin().equals(cfg.getBankBin())) {
                cbBank.setSelectedIndex(i);
                break;
            }
        }
        txtAccountNo.setText(cfg.getAccountNumber());
        txtAccountName.setText(cfg.getAccountName());
        chkVietQrEnabled.setSelected(cfg.isEnabled());
        bankPreview.update(readBankForm(), 50000L, "CAFEFLOW B01 DEMO");
    }

    private BankAccountConfig readBankForm() {
        BankOption opt = (BankOption) cbBank.getSelectedItem();
        return new BankAccountConfig(
                opt == null ? "" : opt.bin(),
                opt == null ? "" : opt.shortName(),
                txtAccountNo.getText(),
                txtAccountName.getText().trim().toUpperCase(),
                chkVietQrEnabled.isSelected());
    }

    private void saveBankConfig() {
        BankAccountConfig cfg = readBankForm();
        callRmi("saveBankConfig(" + cfg.getBankShortName() + ")",
                () -> context.getRmiClient().saveBankConfig(context.getAuthToken(), cfg),
                saved -> {
                    loadAuditViaRmi();
                    JOptionPane.showMessageDialog(this,
                            "Đã lưu tài khoản " + saved.getBankShortName() + " · " + saved.getAccountNumber()
                                    + "\nMã VietQR mới áp dụng ngay cho thu ngân và trang gọi món của khách.",
                            "Đã cập nhật VietQR", JOptionPane.INFORMATION_MESSAGE);
                });
    }

    /** Gọi RMI ở luồng nền rồi cập nhật giao diện; báo lỗi rõ ràng nếu Server từ chối. */
    private <T> void callRmi(String label, Callable<T> call, Consumer<T> onOk) {
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                context.logTraffic("RMI-OUT", label);
                return call.call();
            }

            @Override
            protected void done() {
                try {
                    T res = get();
                    context.logTraffic("RMI-IN", label + " OK");
                    if (onOk != null) onOk.accept(res);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    String msg = cause.getMessage() == null ? cause.toString() : cause.getMessage();
                    // RemoteException bọc thông điệp dạng "...nested exception is: ...: VALIDATION_ERROR: <nội dung>"
                    java.util.regex.Matcher m = java.util.regex.Pattern.compile("[A-Z][A-Z_]{3,}: ").matcher(msg);
                    int end = -1;
                    while (m.find()) end = m.end();
                    JOptionPane.showMessageDialog(ManagerPanel.this,
                            end >= 0 ? msg.substring(end) : msg,
                            "Không thực hiện được", JOptionPane.WARNING_MESSAGE);
                }
            }
        }.execute();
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
        callRmi("getDashboardReport(" + from + " -> " + to + ")",
                () -> context.getRmiClient().getDashboardReport(context.getAuthToken(), from, to),
                this::renderReport);
    }

    private void renderReport(DashboardReport rep) {
        boolean singleDay = rep.getFromDate().equals(rep.getToDate());
        lblRangeCaption.setText(singleDay
                ? "Ngày " + FormatUtil.formatDate(rep.getFromDate())
                : FormatUtil.formatDate(rep.getFromDate()) + " – " + FormatUtil.formatDate(rep.getToDate()));

        lblKpiRevenue.setText(FormatUtil.formatVnd(rep.getTotalRevenue()));
        lblKpiRevenueSub.setText("Đang phục vụ: " + rep.getActiveServingTablesCount() + " bàn");
        lblKpiBills.setText(rep.getPaidBillsCount() + " hóa đơn");
        lblKpiBillsSub.setText(rep.getDiscountedBillsCount() + " HĐ có ưu đãi");
        lblKpiAvg.setText(FormatUtil.formatVnd(rep.getAverageBillValue()));
        lblKpiAvgSub.setText("Thực thu / số hóa đơn");
        lblKpiDiscount.setText(FormatUtil.formatVnd(rep.getDiscountTotal()));
        long gross = rep.getTotalRevenue() + rep.getDiscountTotal();
        lblKpiDiscountSub.setText(gross == 0 ? "0% doanh thu gộp"
                : String.format("%.1f%% doanh thu gộp", rep.getDiscountTotal() * 100.0 / gross));
        lblKpiRefunds.setText(FormatUtil.formatVnd(rep.getRefundedAmount()));
        lblKpiRefundsSub.setText(rep.getRefundedBillsCount() + " hóa đơn bị hoàn");

        if (singleDay) {
            long[] hourly = rep.getHourlyRevenue();
            int[] bills = rep.getHourlyBills();
            int startH = 6;
            int endH = 23;
            for (int h = 0; h < 24; h++) {
                if (hourly[h] > 0) {
                    startH = Math.min(startH, h);
                    endH = Math.max(endH, h);
                }
            }
            int n = endH - startH + 1;
            String[] labels = new String[n];
            long[] values = new long[n];
            String[] tips = new String[n];
            int peak = -1;
            long peakVal = 0;
            for (int i = 0; i < n; i++) {
                int h = startH + i;
                labels[i] = h + "h";
                values[i] = hourly[h];
                tips[i] = String.format("%02d:00–%02d:59 · %s · %d HĐ", h, h, FormatUtil.formatVnd(hourly[h]), bills[h]);
                if (hourly[h] > peakVal) {
                    peakVal = hourly[h];
                    peak = i;
                }
            }
            revenueChart.setData(labels, values, tips, peak);
            lblRevenueChartTitle.setText("Doanh thu theo khung giờ");
            lblRevenueChartSub.setText(peak >= 0
                    ? "Giờ cao điểm: " + labels[peak] + " (" + FormatUtil.formatVnd(peakVal) + ")"
                    : "Chưa có hóa đơn nào được thanh toán trong ngày");
        } else {
            List<DailyRevenue> days = rep.getDailyRevenue();
            int n = days.size();
            String[] labels = new String[n];
            long[] values = new long[n];
            String[] tips = new String[n];
            int best = -1;
            long bestVal = 0;
            for (int i = 0; i < n; i++) {
                DailyRevenue d = days.get(i);
                labels[i] = String.format("%02d/%02d", d.getDate().getDayOfMonth(), d.getDate().getMonthValue());
                values[i] = d.getRevenue();
                tips[i] = FormatUtil.formatDate(d.getDate()) + " · " + FormatUtil.formatVnd(d.getRevenue()) + " · " + d.getBills() + " HĐ";
                if (d.getRevenue() > bestVal) {
                    bestVal = d.getRevenue();
                    best = i;
                }
            }
            revenueChart.setData(labels, values, tips, best);
            lblRevenueChartTitle.setText("Doanh thu theo ngày");
            lblRevenueChartSub.setText(best >= 0
                    ? "Ngày cao nhất: " + labels[best] + " (" + FormatUtil.formatVnd(bestVal) + ")"
                    : "Chưa có doanh thu trong khoảng thời gian này");
        }

        methodChart.setData("Thực thu",
                new String[]{"Tiền mặt", "Chuyển khoản"},
                new long[]{rep.getCashRevenue(), rep.getBankTransferRevenue()},
                new Color[]{CafeTheme.ACCENT_CARAMEL, new Color(0, 92, 168)});

        List<String> names = new ArrayList<>();
        List<Long> qty = new ArrayList<>();
        List<String> caps = new ArrayList<>();
        for (TopSellingItem item : rep.getTopSellingItems()) {
            if (names.size() >= 6) break;
            names.add(item.getMenuItemName());
            qty.add((long) item.getTotalQuantity());
            caps.add(item.getTotalQuantity() + " ly · " + FormatUtil.formatVndShort(item.getTotalRevenue()));
        }
        topItemsChart.setData(names, qty, caps);

        cancelledModel.setRowCount(0);
        for (CancelledItemInfo c : rep.getCancelledItems()) {
            cancelledModel.addRow(new Object[]{
                    c.getOrderId(), c.getTableName(), c.getItemName(), c.getQuantity(),
                    c.getReason(), c.getCancelledBy(), FormatUtil.formatDateTime(c.getTimestamp())
            });
        }
    }

    private void loadUsersViaRmi() {
        callRmi("listUsers()", () -> context.getRmiClient().listUsers(context.getAuthToken()), users -> {
            displayedUsers.clear();
            displayedUsers.addAll(users);
            usersModel.setRowCount(0);
            for (UserAccount u : users) {
                usersModel.addRow(new Object[]{
                        u.getId(), u.getUsername(), u.getFullName(), u.getRolesLabel(),
                        u.isActive() ? "Hoạt động" : "Đã khóa"
                });
            }
        });
    }

    private void loadAuditViaRmi() {
        callRmi("getAuditLogs(100)", () -> context.getRmiClient().getAuditLogs(context.getAuthToken(), 100), logs -> {
            auditModel.setRowCount(0);
            for (AuditLogEntry e : logs) {
                auditModel.addRow(new Object[]{
                        e.getId(), FormatUtil.formatDateTime(e.getTimestamp()), e.getActorName(),
                        e.getAction(), e.getTarget(), e.getDetail()
                });
            }
        });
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
        callRmi("toggleMenuAvailability(" + item.getName() + " -> " + nextState + ")",
                () -> context.getRmiClient().toggleMenuAvailability(context.getAuthToken(), item.getId(), nextState),
                res -> loadAuditViaRmi());
    }

    // ============================== Dialogs ==============================

    private JDialog newDialog(String title, int w, int h) {
        JDialog dlg = new JDialog(SwingUtilities.getWindowAncestor(this), title, java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        dlg.setSize(w, h);
        dlg.setLocationRelativeTo(this);
        return dlg;
    }

    private static JPanel formGrid(String[] labels, java.awt.Component[] fields) {
        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(18, 20, 8, 20));
        GridBagConstraints g = new GridBagConstraints();
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(0, 0, 10, 12);
        for (int i = 0; i < labels.length; i++) {
            g.gridx = 0;
            g.gridy = i;
            g.weightx = 0;
            form.add(CafeTheme.mutedLabel(labels[i]), g);
            g.gridx = 1;
            g.weightx = 1;
            if (fields[i] instanceof JTextField tf) CafeTheme.styleInput(tf);
            form.add(fields[i], g);
        }
        return form;
    }

    private static JPanel dialogShell(JPanel form, JButton primary) {
        JPanel wrap = new JPanel(new BorderLayout(8, 8));
        wrap.add(form, BorderLayout.CENTER);
        JPanel foot = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        foot.setBorder(BorderFactory.createEmptyBorder(0, 20, 14, 20));
        foot.add(primary);
        wrap.add(foot, BorderLayout.SOUTH);
        return wrap;
    }

    private void openVoucherDialog(Voucher existing) {
        JDialog dlg = newDialog(existing == null ? "Tạo mã giảm giá" : "Sửa mã " + existing.getCode(), 470, 400);
        JTextField txtCode = new JTextField(existing == null ? "" : existing.getCode());
        txtCode.setEditable(existing == null);
        JTextField txtName = new JTextField(existing == null ? "" : existing.getName());
        JComboBox<Voucher.DiscountType> cbType = new JComboBox<>(Voucher.DiscountType.values());
        cbType.setSelectedItem(existing == null ? Voucher.DiscountType.PERCENT : existing.getType());
        JTextField txtValue = new JTextField(existing == null ? "10" : String.valueOf(existing.getValue()));
        JTextField txtMax = new JTextField(existing == null ? "30000" : String.valueOf(existing.getMaxDiscount()));
        JTextField txtMin = new JTextField(existing == null ? "0" : String.valueOf(existing.getMinSubtotal()));
        JCheckBox chkActive = new JCheckBox("Đang áp dụng", existing == null || existing.isActive());
        JPanel form = formGrid(
                new String[]{"Mã (VD: GIAM10)", "Tên chương trình", "Kiểu giảm", "Giá trị (% hoặc đ)", "Giảm tối đa (đ, 0 = không giới hạn)", "Hóa đơn tối thiểu (đ)", "Trạng thái"},
                new java.awt.Component[]{txtCode, txtName, cbType, txtValue, txtMax, txtMin, chkActive});
        JButton btnSave = CafeTheme.primaryButton("Lưu mã giảm giá");
        btnSave.addActionListener(e -> {
            Voucher v;
            try {
                v = new Voucher(txtCode.getText(), txtName.getText(), (Voucher.DiscountType) cbType.getSelectedItem(),
                        Long.parseLong(txtValue.getText().trim()),
                        Long.parseLong(txtMax.getText().trim().isEmpty() ? "0" : txtMax.getText().trim()),
                        Long.parseLong(txtMin.getText().trim().isEmpty() ? "0" : txtMin.getText().trim()),
                        chkActive.isSelected());
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(dlg, "Giá trị / số tiền phải là số nguyên.");
                return;
            }
            dlg.dispose();
            callRmi("saveVoucher(" + v.getCode() + ")",
                    () -> context.getRmiClient().saveVoucher(context.getAuthToken(), v),
                    saved -> loadAuditViaRmi());
        });
        dlg.setContentPane(dialogShell(form, btnSave));
        dlg.setVisible(true);
    }

    private void openMenuDialog(MenuItem existing) {
        CafeStateSnapshot snap = context.getSnapshot();
        if (snap == null) return;
        JDialog dlg = newDialog(existing == null ? "Thêm món mới" : "Cập nhật món: " + existing.getName(), 460, 330);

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
        JPanel form = formGrid(new String[]{"Danh mục", "Tên món", "Giá (VNĐ)", "Mô tả", "Trạng thái"},
                new java.awt.Component[]{cbCat, txtName, txtPrice, txtDesc, chkAvail});
        JButton btnSave = CafeTheme.primaryButton("Lưu món");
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
            callRmi("saveMenuItem(" + req.name + ")",
                    () -> context.getRmiClient().saveMenuItem(context.getAuthToken(), req),
                    saved -> loadAuditViaRmi());
        });
        dlg.setContentPane(dialogShell(form, btnSave));
        dlg.setVisible(true);
    }

    private void openUserDialog(UserAccount existing) {
        JDialog dlg = newDialog(existing == null ? "Tạo nhân viên mới" : "Phân quyền: " + existing.getUsername(), 480, 380);

        JTextField txtUser = new JTextField(existing == null ? "" : existing.getUsername());
        txtUser.setEditable(existing == null);
        JTextField txtFull = new JTextField(existing == null ? "" : existing.getFullName());
        JPasswordField txtPass = new JPasswordField();
        CafeTheme.styleInput(txtPass);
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

        JPanel form = formGrid(
                new String[]{"Tên đăng nhập", "Họ và tên", existing == null ? "Mật khẩu" : "Mật khẩu mới (để trống = giữ)", "Vai trò", "Trạng thái"},
                new java.awt.Component[]{txtUser, txtFull, txtPass, rolesBox, chkActive});
        JButton btnSave = CafeTheme.primaryButton("Lưu nhân viên");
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
            callRmi("saveUser(" + req.username + ")",
                    () -> context.getRmiClient().saveUser(context.getAuthToken(), req),
                    saved -> {
                        loadUsersViaRmi();
                        loadAuditViaRmi();
                    });
        });
        dlg.setContentPane(dialogShell(form, btnSave));
        dlg.setVisible(true);
    }
}
