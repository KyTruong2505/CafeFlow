package com.cafeflow.client.ui;

import com.cafeflow.common.model.BankAccountConfig;
import com.cafeflow.common.model.CafeStateSnapshot;
import com.cafeflow.common.model.CafeTable;
import com.cafeflow.common.model.Order;
import com.cafeflow.common.model.OrderItem;
import com.cafeflow.common.model.OrderItemStatus;
import com.cafeflow.common.model.Payment;
import com.cafeflow.common.model.PaymentMethod;
import com.cafeflow.common.model.PaymentStatus;
import com.cafeflow.common.model.Role;
import com.cafeflow.common.model.TableSession;
import com.cafeflow.common.model.TableStatus;
import com.cafeflow.common.model.Voucher;
import com.cafeflow.common.protocol.ActionType;
import com.cafeflow.common.protocol.ProtocolPayloads.ProcessPaymentRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.RefundPaymentRequest;
import com.cafeflow.common.util.FormatUtil;
import com.cafeflow.common.util.VietQrUtil;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Quầy Thu ngân: tính tiền, mã giảm giá / giảm tay, VietQR chuyển khoản, chuyển / gộp bàn, hóa đơn, hoàn tiền.
 */
public class CashierPanel extends JPanel implements ClientContext.StateObserver {
    private static final String NO_VOUCHER = "Không dùng mã giảm giá";

    private final ClientContext context;

    private final DefaultTableModel activeTablesModel;
    private final JTable activeTablesTable;
    private final List<CafeTable> displayedTables = new ArrayList<>();

    private final DefaultTableModel paymentsModel;
    private final JTable paymentsTable;
    private final List<Payment> displayedPayments = new ArrayList<>();

    private final DefaultTableModel billItemsModel;
    private final JLabel lblBillHeader = new JLabel("Chọn bàn hoặc hóa đơn bên trái");
    private final JLabel lblBillSub = CafeTheme.mutedLabel(" ");
    private final JLabel lblStatusBadge = CafeTheme.createBadge(" ", CafeTheme.TEXT_MUTED, CafeTheme.BG_SUBTLE, true);

    private final JLabel lblSubtotal = new JLabel("0 đ");
    private final JLabel lblDiscount = new JLabel("0 đ");
    private final JLabel lblGrandTotal = new JLabel("0 đ");
    private final JLabel lblDiscountHint = CafeTheme.mutedLabel(" ");
    private final JLabel lblChange = new JLabel("0 đ");
    private final JLabel lblChangeCaption = CafeTheme.mutedLabel("Tiền thừa trả khách");

    private final JComboBox<Object> cbVoucher = new JComboBox<>();
    private final JTextField txtManualDiscount = new JTextField("0", 8);
    private final JToggleButton tgCash = CafeTheme.chipToggle("Tiền mặt");
    private final JToggleButton tgTransfer = CafeTheme.chipToggle("Chuyển khoản · VietQR");
    private final JTextField txtTendered = new JTextField("0", 10);
    private final JTextField txtPayNote = new JTextField(16);
    private final JCheckBox chkCloseImmediately = new JCheckBox("Đóng bàn (Trống) ngay sau khi thanh toán", false);

    private final CardLayout methodCards = new CardLayout();
    private final JPanel methodCardPanel = new JPanel(methodCards);
    private final VietQrPanel vietQrPanel = new VietQrPanel();

    private final JButton btnPay = CafeTheme.primaryButton("Thanh toán & Xuất hóa đơn");
    private final JButton btnTransfer = CafeTheme.secondaryButton("Chuyển / Gộp bàn");
    private final JButton btnCleanTable = CafeTheme.successButton("Dọn xong");
    private final JButton btnPreviewReceipt = CafeTheme.secondaryButton("Xem hóa đơn");
    private final JButton btnRefund = CafeTheme.dangerButton("Hoàn tiền");

    private String selectedTableId;
    private String selectedPaymentId;
    private boolean updatingVoucherCombo = false;

    public CashierPanel(ClientContext context) {
        this.context = context;
        setLayout(new BorderLayout(12, 12));
        setBackground(CafeTheme.BG_CREAM);
        CafeTheme.addPadding(this, 14, 14, 14, 14);

        // ===== LEFT: Tables waiting + history =====
        activeTablesModel = readOnlyModel("Bàn", "Trạng thái", "Lượt", "Tạm tính");
        activeTablesTable = new JTable(activeTablesModel);
        CafeTheme.styleTable(activeTablesTable);
        activeTablesTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        activeTablesTable.getColumnModel().getColumn(1).setCellRenderer(new TableStatusRenderer());
        activeTablesTable.getColumnModel().getColumn(2).setMaxWidth(60);
        activeTablesTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && activeTablesTable.getSelectedRow() >= 0) {
                clearPaymentsSelection();
                int idx = activeTablesTable.getSelectedRow();
                if (idx < displayedTables.size()) {
                    selectTable(displayedTables.get(idx).getId());
                }
            }
        });

        JPanel activeTablesCard = CafeTheme.createCardPanel();
        activeTablesCard.setLayout(new BorderLayout(0, 8));
        activeTablesCard.add(cardHeader("Bàn cần thanh toán", "Đang phục vụ · Chờ thanh toán · Chờ dọn"), BorderLayout.NORTH);
        activeTablesCard.add(scroll(activeTablesTable), BorderLayout.CENTER);

        paymentsModel = readOnlyModel("Mã HĐ", "Bàn", "Giờ", "Thực thu", "PT", "Trạng thái");
        paymentsTable = new JTable(paymentsModel);
        CafeTheme.styleTable(paymentsTable);
        paymentsTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        int[] historyWidths = {78, 62, 48, 112, 36, 92};
        for (int i = 0; i < historyWidths.length; i++) {
            paymentsTable.getColumnModel().getColumn(i).setPreferredWidth(historyWidths[i]);
        }
        paymentsTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && paymentsTable.getSelectedRow() >= 0) {
                activeTablesTable.clearSelection();
                int idx = paymentsTable.getSelectedRow();
                if (idx < displayedPayments.size()) {
                    selectedPaymentId = displayedPayments.get(idx).getId();
                    selectedTableId = null;
                    refreshBillDetail();
                }
            }
        });

        JPanel historyCard = CafeTheme.createCardPanel();
        historyCard.setLayout(new BorderLayout(0, 8));
        historyCard.add(cardHeader("Lịch sử hóa đơn", "Chọn để xem lại, in hoặc hoàn tiền"), BorderLayout.NORTH);
        historyCard.add(scroll(paymentsTable), BorderLayout.CENTER);

        JSplitPane leftSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, activeTablesCard, historyCard);
        leftSplit.setResizeWeight(0.5);
        leftSplit.setBorder(null);
        leftSplit.setOpaque(false);
        leftSplit.setPreferredSize(new Dimension(430, 0));

        // ===== RIGHT: Bill + payment =====
        JPanel rightCard = CafeTheme.createCardPanel();
        rightCard.setLayout(new BorderLayout(0, 12));

        lblBillHeader.setFont(CafeTheme.FONT_TITLE);
        lblBillHeader.setForeground(CafeTheme.TEXT_DARK);
        JPanel headerText = new JPanel(new GridLayout(2, 1, 0, 2));
        headerText.setOpaque(false);
        headerText.add(lblBillHeader);
        headerText.add(lblBillSub);
        JPanel headerRow = new JPanel(new BorderLayout(10, 0));
        headerRow.setOpaque(false);
        headerRow.add(headerText, BorderLayout.CENTER);
        JPanel badgeWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 6));
        badgeWrap.setOpaque(false);
        badgeWrap.add(lblStatusBadge);
        headerRow.add(badgeWrap, BorderLayout.EAST);

        billItemsModel = readOnlyModel("Lượt", "Món & tùy chỉnh", "SL", "Đơn giá", "Thành tiền", "Trạng thái");
        JTable billTable = new JTable(billItemsModel);
        CafeTheme.styleTable(billTable);
        billTable.getColumnModel().getColumn(0).setMaxWidth(50);
        billTable.getColumnModel().getColumn(2).setMaxWidth(40);
        billTable.getColumnModel().getColumn(1).setPreferredWidth(240);
        billTable.setDefaultRenderer(Object.class, new BillRowRenderer());

        JPanel payArea = new JPanel(new BorderLayout(14, 0));
        payArea.setOpaque(false);
        payArea.add(buildSummaryAndOptions(), BorderLayout.CENTER);
        payArea.add(buildMethodCards(), BorderLayout.EAST);

        JPanel actionRow = new JPanel(new GridBagLayout());
        actionRow.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.fill = GridBagConstraints.BOTH;
        gc.insets = new Insets(0, 0, 0, 8);
        gc.weightx = 2.2;
        actionRow.add(btnPay, gc);
        gc.weightx = 1;
        actionRow.add(btnTransfer, gc);
        actionRow.add(btnCleanTable, gc);
        actionRow.add(btnPreviewReceipt, gc);
        gc.insets = new Insets(0, 0, 0, 0);
        actionRow.add(btnRefund, gc);
        btnPay.setFont(new Font(CafeTheme.FONT_UI_FAMILY, Font.BOLD, 14));

        btnPay.addActionListener(e -> handleProcessPayment());
        btnTransfer.addActionListener(e -> {
            if (selectedTableId != null) {
                TableTransferDialog.show(this, context, selectedTableId, newId -> selectedTableId = newId);
            }
        });
        btnCleanTable.addActionListener(e -> handleCleanTable());
        btnPreviewReceipt.addActionListener(e -> handlePreviewReceipt());
        btnRefund.addActionListener(e -> handleRefundPayment());

        JPanel south = new JPanel(new BorderLayout(0, 12));
        south.setOpaque(false);
        south.add(payArea, BorderLayout.CENTER);
        south.add(actionRow, BorderLayout.SOUTH);

        rightCard.add(headerRow, BorderLayout.NORTH);
        rightCard.add(scroll(billTable), BorderLayout.CENTER);
        rightCard.add(south, BorderLayout.SOUTH);

        JSplitPane mainSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftSplit, rightCard);
        mainSplit.setResizeWeight(0.36);
        mainSplit.setBorder(null);
        mainSplit.setOpaque(false);
        add(mainSplit, BorderLayout.CENTER);

        onStateUpdated(context.getSnapshot());
    }

    private JPanel buildSummaryAndOptions() {
        JPanel col = new JPanel(new GridBagLayout());
        col.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.gridy = 0;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.NORTHWEST;
        g.insets = new Insets(0, 0, 8, 0);

        // Summary box
        CafeTheme.RoundedPanel summary = new CafeTheme.RoundedPanel(14, CafeTheme.BG_CREAM, null);
        summary.setLayout(new GridLayout(3, 2, 6, 4));
        summary.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        summary.add(CafeTheme.mutedLabel("Tạm tính"));
        lblSubtotal.setFont(CafeTheme.FONT_BODY_BOLD);
        lblSubtotal.setHorizontalAlignment(JLabel.RIGHT);
        summary.add(lblSubtotal);
        summary.add(CafeTheme.mutedLabel("Giảm giá"));
        lblDiscount.setFont(CafeTheme.FONT_BODY_BOLD);
        lblDiscount.setForeground(CafeTheme.GREEN_FG);
        lblDiscount.setHorizontalAlignment(JLabel.RIGHT);
        summary.add(lblDiscount);
        JLabel totalCap = new JLabel("Khách cần trả");
        totalCap.setFont(CafeTheme.FONT_SECTION);
        summary.add(totalCap);
        lblGrandTotal.setFont(new Font(CafeTheme.FONT_UI_FAMILY, Font.BOLD, 22));
        lblGrandTotal.setForeground(CafeTheme.ACCENT_CARAMEL);
        lblGrandTotal.setHorizontalAlignment(JLabel.RIGHT);
        summary.add(lblGrandTotal);
        col.add(summary, g);

        // Voucher + manual discount
        g.gridy++;
        JPanel discountRow = new JPanel(new BorderLayout(8, 0));
        discountRow.setOpaque(false);
        cbVoucher.setFont(CafeTheme.FONT_BODY);
        cbVoucher.setBackground(Color.WHITE);
        cbVoucher.addActionListener(e -> {
            if (!updatingVoucherCombo) recomputeTotals();
        });
        CafeTheme.styleInput(txtManualDiscount);
        txtManualDiscount.setToolTipText("Giảm thủ công theo số tiền — bắt buộc ghi lý do");
        txtManualDiscount.getDocument().addDocumentListener(simpleListener(this::recomputeTotals));
        JPanel manualWrap = new JPanel(new BorderLayout(4, 0));
        manualWrap.setOpaque(false);
        manualWrap.add(CafeTheme.mutedLabel("Giảm tay"), BorderLayout.WEST);
        manualWrap.add(txtManualDiscount, BorderLayout.CENTER);
        discountRow.add(cbVoucher, BorderLayout.CENTER);
        discountRow.add(manualWrap, BorderLayout.EAST);
        col.add(discountRow, g);

        g.gridy++;
        g.insets = new Insets(0, 2, 8, 0);
        lblDiscountHint.setForeground(CafeTheme.TEXT_MUTED);
        col.add(lblDiscountHint, g);

        // Method toggles
        g.gridy++;
        g.insets = new Insets(0, 0, 8, 0);
        ButtonGroup bg = new ButtonGroup();
        bg.add(tgCash);
        bg.add(tgTransfer);
        tgCash.setSelected(true);
        tgCash.addActionListener(e -> updateMethodState());
        tgTransfer.addActionListener(e -> updateMethodState());
        JPanel methodRow = new JPanel(new GridLayout(1, 2, 8, 0));
        methodRow.setOpaque(false);
        methodRow.add(tgCash);
        methodRow.add(tgTransfer);
        col.add(methodRow, g);

        // Note + close
        g.gridy++;
        CafeTheme.styleInput(txtPayNote);
        txtPayNote.setToolTipText("Ghi chú / lý do giảm giá (bắt buộc nếu giảm tay)");
        JPanel noteRow = new JPanel(new BorderLayout(6, 0));
        noteRow.setOpaque(false);
        noteRow.add(CafeTheme.mutedLabel("Ghi chú"), BorderLayout.WEST);
        noteRow.add(txtPayNote, BorderLayout.CENTER);
        col.add(noteRow, g);

        g.gridy++;
        g.insets = new Insets(0, 0, 0, 0);
        chkCloseImmediately.setOpaque(false);
        chkCloseImmediately.setFont(CafeTheme.FONT_SMALL);
        col.add(chkCloseImmediately, g);
        return col;
    }

    private JPanel buildMethodCards() {
        methodCardPanel.setOpaque(false);
        methodCardPanel.setPreferredSize(new Dimension(250, 300));

        // CASH card
        JPanel cash = new CafeTheme.RoundedPanel(14, CafeTheme.BG_CREAM, null);
        cash.setLayout(new GridBagLayout());
        cash.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.gridy = 0;
        g.gridwidth = 3;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(0, 0, 6, 0);
        cash.add(CafeTheme.sectionTitle("Khách đưa"), g);
        g.gridy++;
        CafeTheme.styleInput(txtTendered);
        txtTendered.setFont(new Font(CafeTheme.FONT_UI_FAMILY, Font.BOLD, 18));
        txtTendered.getDocument().addDocumentListener(simpleListener(this::recomputeChange));
        cash.add(txtTendered, g);

        g.gridwidth = 1;
        g.insets = new Insets(0, 0, 6, 6);
        long[] presets = {50000L, 100000L, 200000L, 500000L};
        for (int i = 0; i < presets.length; i++) {
            long preset = presets[i];
            JButton b = CafeTheme.smallButton(CafeTheme.secondaryButton((preset / 1000) + "k"));
            b.addActionListener(e -> txtTendered.setText(String.valueOf(preset)));
            g.gridx = i % 2;
            g.gridy = 2 + i / 2;
            cash.add(b, g);
        }
        JButton btnExact = CafeTheme.smallButton(CafeTheme.caramelButton("Vừa đủ"));
        btnExact.addActionListener(e -> txtTendered.setText(String.valueOf(currentGrandTotal())));
        g.gridx = 2;
        g.gridy = 2;
        g.gridheight = 2;
        g.insets = new Insets(0, 0, 6, 0);
        cash.add(btnExact, g);

        g.gridx = 0;
        g.gridy = 4;
        g.gridwidth = 3;
        g.gridheight = 1;
        g.insets = new Insets(10, 0, 0, 0);
        cash.add(lblChangeCaption, g);
        g.gridy++;
        g.insets = new Insets(0, 0, 0, 0);
        lblChange.setFont(new Font(CafeTheme.FONT_UI_FAMILY, Font.BOLD, 24));
        lblChange.setForeground(CafeTheme.GREEN_FG);
        cash.add(lblChange, g);
        g.gridy++;
        g.weighty = 1;
        JPanel filler = new JPanel();
        filler.setOpaque(false);
        cash.add(filler, g);

        methodCardPanel.add(cash, "CASH");
        methodCardPanel.add(vietQrPanel, "QR");
        return methodCardPanel;
    }

    private void clearPaymentsSelection() {
        if (paymentsTable != null) {
            paymentsTable.clearSelection();
        }
    }

    private static DocumentListener simpleListener(Runnable r) {
        return new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { r.run(); }
            @Override public void removeUpdate(DocumentEvent e) { r.run(); }
            @Override public void changedUpdate(DocumentEvent e) { r.run(); }
        };
    }

    private static DefaultTableModel readOnlyModel(String... cols) {
        return new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
    }

    private static JScrollPane scroll(JTable table) {
        JScrollPane sp = new JScrollPane(table);
        CafeTheme.styleScrollPane(sp);
        return sp;
    }

    private static JPanel cardHeader(String title, String sub) {
        JPanel p = new JPanel(new GridLayout(2, 1, 0, 1));
        p.setOpaque(false);
        p.add(CafeTheme.sectionTitle(title));
        p.add(CafeTheme.mutedLabel(sub));
        return p;
    }

    // ===================== State =====================

    @Override
    public void onStateUpdated(CafeStateSnapshot snapshot) {
        if (snapshot == null) return;

        refreshVoucherCombo(snapshot);

        displayedTables.clear();
        activeTablesModel.setRowCount(0);
        int reselect = -1;
        for (CafeTable t : snapshot.getTables()) {
            if (t.getStatus() == TableStatus.AVAILABLE) {
                continue;
            }
            if (t.getId().equals(selectedTableId)) reselect = displayedTables.size();
            displayedTables.add(t);
            List<Order> tOrders = findSessionOrders(snapshot, t.getCurrentSessionId());
            long total = tOrders.stream().mapToLong(Order::computeActiveTotal).sum();
            activeTablesModel.addRow(new Object[]{t.getName(), t.getStatus(), tOrders.size(), FormatUtil.formatVnd(total)});
        }
        if (reselect >= 0) {
            activeTablesTable.getSelectionModel().setValueIsAdjusting(true);
            activeTablesTable.setRowSelectionInterval(reselect, reselect);
            activeTablesTable.getSelectionModel().setValueIsAdjusting(false);
        }

        displayedPayments.clear();
        displayedPayments.addAll(snapshot.getPayments());
        displayedPayments.sort(Comparator.comparingLong(Payment::getPaidAt).reversed());
        paymentsModel.setRowCount(0);
        for (Payment p : displayedPayments) {
            paymentsModel.addRow(new Object[]{
                    p.getId(),
                    p.getTableName(),
                    FormatUtil.formatTime(p.getPaidAt()).substring(0, 5),
                    FormatUtil.formatVnd(p.getTotalAmount()) + (p.getDiscountAmount() > 0 ? " *" : ""),
                    p.getMethod() == PaymentMethod.CASH ? "TM" : "CK",
                    p.getStatus().getDisplayName()
            });
        }

        refreshBillDetail();
    }

    private void refreshVoucherCombo(CafeStateSnapshot snapshot) {
        Object current = cbVoucher.getSelectedItem();
        String currentCode = current instanceof Voucher v ? v.getCode() : null;
        updatingVoucherCombo = true;
        cbVoucher.removeAllItems();
        cbVoucher.addItem(NO_VOUCHER);
        for (Voucher v : snapshot.getVouchers()) {
            if (v.isActive()) {
                cbVoucher.addItem(v);
                if (v.getCode().equals(currentCode)) {
                    cbVoucher.setSelectedItem(v);
                }
            }
        }
        updatingVoucherCombo = false;
    }

    private void selectTable(String tableId) {
        boolean changed = !tableId.equals(selectedTableId);
        selectedTableId = tableId;
        selectedPaymentId = null;
        if (changed) {
            cbVoucher.setSelectedIndex(0);
            txtManualDiscount.setText("0");
            txtPayNote.setText("");
        }
        refreshBillDetail();
    }

    private void setPaymentInputsEnabled(boolean enabled) {
        cbVoucher.setEnabled(enabled);
        txtManualDiscount.setEnabled(enabled);
        tgCash.setEnabled(enabled);
        tgTransfer.setEnabled(enabled);
        txtTendered.setEnabled(enabled && tgCash.isSelected());
        txtPayNote.setEnabled(enabled);
        chkCloseImmediately.setEnabled(enabled);
    }

    private void setStatusBadge(String text, Color fg, Color bg) {
        lblStatusBadge.setText(text);
        lblStatusBadge.setForeground(fg);
        lblStatusBadge.setBackground(bg);
    }

    private void refreshBillDetail() {
        CafeStateSnapshot snap = context.getSnapshot();
        if (snap == null) return;
        billItemsModel.setRowCount(0);

        if (selectedPaymentId != null) {
            Payment p = snap.getPayments().stream()
                    .filter(x -> x.getId().equals(selectedPaymentId)).findFirst().orElse(null);
            if (p != null) {
                lblBillHeader.setText("Hóa đơn " + p.getId() + " · " + p.getTableName());
                lblBillSub.setText(FormatUtil.formatDateTime(p.getPaidAt()) + " · Thu ngân " + p.getCashierName()
                        + " · " + p.getMethod().getDisplayName()
                        + (p.getDiscountLabel().isEmpty() ? "" : " · Ưu đãi: " + p.getDiscountLabel()));
                boolean refunded = p.getStatus() == PaymentStatus.REFUNDED;
                setStatusBadge(p.getStatus().getDisplayName(),
                        refunded ? CafeTheme.RED_FG : CafeTheme.GREEN_FG,
                        refunded ? CafeTheme.RED_BG : CafeTheme.GREEN_BG);
                populateBillItems(findSessionOrders(snap, p.getSessionId()));
                lblSubtotal.setText(FormatUtil.formatVnd(p.getSubtotalAmount()));
                lblDiscount.setText(p.getDiscountAmount() > 0 ? "-" + FormatUtil.formatVnd(p.getDiscountAmount()) : "0 đ");
                lblGrandTotal.setText(FormatUtil.formatVnd(p.getTotalAmount()));
                lblDiscountHint.setText(p.getMethod() == PaymentMethod.CASH
                        ? "Khách đưa " + FormatUtil.formatVnd(p.getAmountTendered()) + " · Thừa " + FormatUtil.formatVnd(p.getChangeAmount())
                        : "Đã nhận chuyển khoản");
                setPaymentInputsEnabled(false);
                btnPay.setEnabled(false);
                btnTransfer.setEnabled(false);
                btnCleanTable.setEnabled(false);
                btnPreviewReceipt.setEnabled(true);
                btnRefund.setEnabled(p.getStatus() == PaymentStatus.PAID && context.hasRole(Role.MANAGER));
                methodCards.show(methodCardPanel, "CASH");
                lblChangeCaption.setText("Tiền thừa đã trả");
                lblChange.setText(FormatUtil.formatVnd(p.getChangeAmount()));
                return;
            }
        }

        CafeTable table = selectedTableId == null ? null : snap.getTables().stream()
                .filter(t -> t.getId().equals(selectedTableId)).findFirst().orElse(null);
        if (table == null || table.getCurrentSessionId() == null) {
            selectedTableId = null;
            lblBillHeader.setText("Chọn bàn hoặc hóa đơn bên trái");
            lblBillSub.setText("Bàn đang phục vụ sẽ hiện ở danh sách \"Bàn cần thanh toán\"");
            setStatusBadge("Chưa chọn", CafeTheme.TEXT_MUTED, CafeTheme.BG_SUBTLE);
            lblSubtotal.setText("0 đ");
            lblDiscount.setText("0 đ");
            lblGrandTotal.setText("0 đ");
            lblDiscountHint.setText(" ");
            lblChange.setText("0 đ");
            setPaymentInputsEnabled(false);
            btnPay.setEnabled(false);
            btnTransfer.setEnabled(false);
            btnCleanTable.setEnabled(false);
            btnPreviewReceipt.setEnabled(false);
            btnRefund.setEnabled(false);
            vietQrPanel.update(snap.getBankConfig(), 0L, "");
            return;
        }

        TableSession session = snap.getActiveSessions().stream()
                .filter(s -> s.getId().equals(table.getCurrentSessionId())).findFirst().orElse(null);
        List<Order> sessionOrders = findSessionOrders(snap, table.getCurrentSessionId());
        populateBillItems(sessionOrders);

        lblBillHeader.setText(table.getName() + " · " + table.getArea());
        lblBillSub.setText("Phiên " + table.getCurrentSessionId()
                + (session == null ? "" : " · Mở lúc " + FormatUtil.formatTime(session.getOpenedAt()).substring(0, 5)
                + " bởi " + session.getOpenedByName())
                + " · " + sessionOrders.size() + " lượt gọi");
        setStatusBadge(table.getStatus().getDisplayName(),
                CafeTheme.tableForeground(table.getStatus()), CafeTheme.tableBackground(table.getStatus()));

        long subtotal = currentSubtotal();
        boolean canPay = (table.getStatus() == TableStatus.SERVING || table.getStatus() == TableStatus.WAITING_PAYMENT)
                && subtotal > 0;
        setPaymentInputsEnabled(canPay);
        btnPay.setEnabled(canPay);
        btnTransfer.setEnabled(TableTransferDialog.canTransfer(table));
        btnCleanTable.setEnabled(table.getStatus() == TableStatus.CLEANING
                || (subtotal == 0 && table.getStatus() != TableStatus.AVAILABLE));
        btnPreviewReceipt.setEnabled(session != null && session.getPaymentId() != null);
        btnRefund.setEnabled(false);
        lblChangeCaption.setText("Tiền thừa trả khách");
        recomputeTotals();
    }

    private void populateBillItems(List<Order> sessionOrders) {
        for (Order o : sessionOrders) {
            for (OrderItem item : o.getItems()) {
                String label = item.getMenuItemName()
                        + (item.getCustomizationSummary().isEmpty() ? "" : " · " + item.getCustomizationSummary());
                billItemsModel.addRow(new Object[]{
                        "#" + o.getRoundNumber(),
                        label,
                        item.getQuantity(),
                        FormatUtil.formatVnd(item.getUnitFinalPrice()),
                        FormatUtil.formatVnd(item.getActiveLineTotal()),
                        item.getStatus()
                });
            }
        }
    }

    // ===================== Money =====================

    private CafeTable selectedTable() {
        CafeStateSnapshot snap = context.getSnapshot();
        if (snap == null || selectedTableId == null) return null;
        return snap.getTables().stream().filter(t -> t.getId().equals(selectedTableId)).findFirst().orElse(null);
    }

    private long currentSubtotal() {
        CafeTable table = selectedTable();
        if (table == null || table.getCurrentSessionId() == null) return 0L;
        return findSessionOrders(context.getSnapshot(), table.getCurrentSessionId())
                .stream().mapToLong(Order::computeActiveTotal).sum();
    }

    private Voucher selectedVoucher() {
        Object sel = cbVoucher.getSelectedItem();
        return sel instanceof Voucher v ? v : null;
    }

    private long parseManualDiscount() {
        try {
            String raw = txtManualDiscount.getText().trim().replace(".", "").replace(",", "");
            return raw.isEmpty() ? 0L : Math.max(0L, Long.parseLong(raw));
        } catch (NumberFormatException ex) {
            return -1L;
        }
    }

    /** Xem trước giảm giá theo đúng quy tắc của Server (Server vẫn là nơi tính chính thức). */
    private long currentDiscount() {
        long subtotal = currentSubtotal();
        long discount = 0L;
        Voucher v = selectedVoucher();
        if (v != null) {
            discount += v.computeDiscount(subtotal);
        }
        long manual = parseManualDiscount();
        if (manual > 0) {
            discount += manual;
        }
        return Math.min(discount, subtotal);
    }

    private long currentGrandTotal() {
        return Math.max(0L, currentSubtotal() - currentDiscount());
    }

    private void recomputeTotals() {
        if (selectedPaymentId != null) return;
        long subtotal = currentSubtotal();
        long discount = currentDiscount();
        long total = subtotal - discount;
        lblSubtotal.setText(FormatUtil.formatVnd(subtotal));
        lblDiscount.setText(discount > 0 ? "-" + FormatUtil.formatVnd(discount) : "0 đ");
        lblGrandTotal.setText(FormatUtil.formatVnd(total));

        Voucher v = selectedVoucher();
        String hint;
        Color hintColor = CafeTheme.TEXT_MUTED;
        if (parseManualDiscount() < 0) {
            hint = "Số tiền giảm tay không hợp lệ";
            hintColor = CafeTheme.RED_FG;
        } else if (v != null && v.checkApplicable(subtotal) != null) {
            hint = v.checkApplicable(subtotal);
            hintColor = CafeTheme.RED_FG;
        } else if (v != null) {
            hint = v.getName() + " · " + v.describe();
            hintColor = CafeTheme.GREEN_FG;
        } else if (parseManualDiscount() > 0) {
            hint = "Giảm tay: nhập lý do vào ô Ghi chú";
            hintColor = CafeTheme.AMBER_FG;
        } else {
            hint = "Chọn mã ưu đãi hoặc nhập số tiền giảm tay (nếu có)";
        }
        lblDiscountHint.setText(hint);
        lblDiscountHint.setForeground(hintColor);
        updateMethodState();
    }

    private void updateMethodState() {
        boolean cash = tgCash.isSelected();
        boolean editable = selectedPaymentId == null && btnPay.isEnabled();
        txtTendered.setEnabled(editable && cash);
        methodCards.show(methodCardPanel, cash ? "CASH" : "QR");
        if (!cash) {
            CafeTable t = selectedTable();
            String purpose = t == null ? "" : VietQrUtil.suggestPurpose(t.getCode(), t.getCurrentSessionId());
            BankAccountConfig bank = context.getSnapshot() == null ? null : context.getSnapshot().getBankConfig();
            vietQrPanel.update(bank, selectedPaymentId == null ? currentGrandTotal() : 0L, purpose);
        }
        recomputeChange();
    }

    private long parseTendered() {
        String raw = txtTendered.getText().trim().replace(".", "").replace(",", "");
        return raw.isEmpty() ? 0L : Long.parseLong(raw);
    }

    private void recomputeChange() {
        if (selectedPaymentId != null) return;
        long due = currentGrandTotal();
        if (due <= 0) {
            lblChange.setText("0 đ");
            lblChange.setForeground(CafeTheme.GREEN_FG);
            return;
        }
        try {
            long diff = parseTendered() - due;
            if (diff >= 0) {
                lblChangeCaption.setText("Tiền thừa trả khách");
                lblChange.setText(FormatUtil.formatVnd(diff));
                lblChange.setForeground(CafeTheme.GREEN_FG);
            } else {
                lblChangeCaption.setText("Khách còn thiếu");
                lblChange.setText(FormatUtil.formatVnd(-diff));
                lblChange.setForeground(CafeTheme.RED_FG);
            }
        } catch (NumberFormatException ex) {
            lblChange.setText("—");
        }
    }

    // ===================== Actions =====================

    private void handleProcessPayment() {
        CafeTable table = selectedTable();
        if (table == null || table.getCurrentSessionId() == null) return;

        long manual = parseManualDiscount();
        if (manual < 0) {
            JOptionPane.showMessageDialog(this, "Số tiền giảm tay không hợp lệ.", "Lỗi nhập liệu", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (manual > 0 && txtPayNote.getText().isBlank()) {
            JOptionPane.showMessageDialog(this, "Vui lòng nhập lý do giảm giá vào ô Ghi chú.",
                    "Thiếu lý do giảm giá", JOptionPane.WARNING_MESSAGE);
            txtPayNote.requestFocus();
            return;
        }
        long tendered = 0L;
        boolean cash = tgCash.isSelected();
        if (cash) {
            try {
                tendered = parseTendered();
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Số tiền khách đưa không hợp lệ.",
                        "Lỗi nhập liệu", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (tendered < currentGrandTotal()) {
                JOptionPane.showMessageDialog(this, "Khách đưa chưa đủ: còn thiếu "
                                + FormatUtil.formatVnd(currentGrandTotal() - tendered),
                        "Chưa đủ tiền", JOptionPane.WARNING_MESSAGE);
                return;
            }
        } else {
            int ok = JOptionPane.showConfirmDialog(this,
                    "Xác nhận đã nhận đủ " + FormatUtil.formatVnd(currentGrandTotal()) + " qua chuyển khoản?",
                    "Xác nhận chuyển khoản", JOptionPane.YES_NO_OPTION);
            if (ok != JOptionPane.YES_OPTION) return;
        }
        Voucher v = selectedVoucher();
        ProcessPaymentRequest req = new ProcessPaymentRequest(
                table.getCurrentSessionId(),
                cash ? PaymentMethod.CASH : PaymentMethod.BANK_TRANSFER,
                tendered,
                chkCloseImmediately.isSelected(),
                txtPayNote.getText().trim(),
                v == null ? "" : v.getCode(),
                Math.max(0L, manual));

        String reqId = "PAY-" + UUID.randomUUID().toString().substring(0, 8);
        context.sendAsync(this, ActionType.PROCESS_PAYMENT, reqId, req, res -> {
            Payment paid = (Payment) res.getData();
            selectedPaymentId = paid.getId();
            selectedTableId = null;
            cbVoucher.setSelectedIndex(0);
            txtManualDiscount.setText("0");
            txtPayNote.setText("");
            txtTendered.setText("0");
            refreshBillDetail();
            String detail = "Đã thu " + FormatUtil.formatVnd(paid.getTotalAmount())
                    + (paid.getDiscountAmount() > 0 ? " (đã giảm " + FormatUtil.formatVnd(paid.getDiscountAmount()) + ")" : "")
                    + (paid.getMethod() == PaymentMethod.CASH && paid.getChangeAmount() > 0
                    ? "\nTrả lại khách: " + FormatUtil.formatVnd(paid.getChangeAmount()) : "")
                    + "\nĐã lưu hóa đơn " + paid.getId();
            JOptionPane.showMessageDialog(this, detail, "Thanh toán thành công", JOptionPane.INFORMATION_MESSAGE);
        });
    }

    private void handleCleanTable() {
        if (selectedTableId == null) return;
        String reqId = "CLN-" + UUID.randomUUID().toString().substring(0, 8);
        context.sendAsync(this, ActionType.MARK_TABLE_CLEANED, reqId, selectedTableId, null);
    }

    private void handleRefundPayment() {
        if (selectedPaymentId == null) return;
        String reason = JOptionPane.showInputDialog(this, "Nhập lý do hoàn tiền / hủy hóa đơn " + selectedPaymentId + ":");
        if (reason == null || reason.isBlank()) {
            return;
        }
        String reqId = "REF-" + UUID.randomUUID().toString().substring(0, 8);
        context.sendAsync(this, ActionType.REFUND_PAYMENT, reqId,
                new RefundPaymentRequest(selectedPaymentId, reason.trim()), null);
    }

    private void handlePreviewReceipt() {
        CafeStateSnapshot snap = context.getSnapshot();
        if (snap == null) return;

        String targetPayId = selectedPaymentId;
        if (targetPayId == null && selectedTableId != null) {
            CafeTable t = selectedTable();
            if (t != null && t.getCurrentSessionId() != null) {
                TableSession s = snap.getActiveSessions().stream()
                        .filter(x -> x.getId().equals(t.getCurrentSessionId())).findFirst().orElse(null);
                if (s != null) targetPayId = s.getPaymentId();
            }
        }
        if (targetPayId == null) return;

        final String payId = targetPayId;
        Payment p = snap.getPayments().stream().filter(x -> x.getId().equals(payId)).findFirst().orElse(null);
        if (p == null) return;

        StringBuilder sb = new StringBuilder();
        sb.append("==========================================\n");
        sb.append("           CAFEFLOW COFFEE HOUSE          \n");
        sb.append("==========================================\n");
        sb.append("Hóa đơn    : ").append(p.getId()).append("\n");
        sb.append("Bàn        : ").append(p.getTableName()).append("\n");
        sb.append("Thời gian  : ").append(FormatUtil.formatDateTime(p.getPaidAt())).append("\n");
        sb.append("Thu ngân   : ").append(p.getCashierName()).append("\n");
        sb.append("Phương thức: ").append(p.getMethod().getDisplayName()).append("\n");
        sb.append("Trạng thái : ").append(p.getStatus().getDisplayName()).append("\n");
        sb.append("------------------------------------------\n");
        for (Order ord : findSessionOrders(snap, p.getSessionId())) {
            sb.append("Lượt #").append(ord.getRoundNumber()).append(":\n");
            for (OrderItem item : ord.getItems()) {
                if (item.getStatus() == OrderItemStatus.CANCELLED) continue;
                sb.append(String.format("  %-22s x%d  %12s%n",
                        item.getMenuItemName(), item.getQuantity(), FormatUtil.formatVnd(item.getLineTotal())));
                if (!item.getCustomizationSummary().isEmpty()) {
                    sb.append("    + ").append(item.getCustomizationSummary()).append("\n");
                }
            }
        }
        sb.append("------------------------------------------\n");
        sb.append(String.format("TẠM TÍNH   : %s%n", FormatUtil.formatVnd(p.getSubtotalAmount())));
        if (p.getDiscountAmount() > 0) {
            sb.append(String.format("GIẢM GIÁ   : -%s%n", FormatUtil.formatVnd(p.getDiscountAmount())));
            sb.append("  (").append(p.getDiscountLabel()).append(")\n");
        }
        sb.append(String.format("TỔNG CỘNG  : %s%n", FormatUtil.formatVnd(p.getTotalAmount())));
        sb.append(String.format("KHÁCH ĐƯA  : %s%n", FormatUtil.formatVnd(p.getAmountTendered())));
        sb.append(String.format("TIỀN THỪA  : %s%n", FormatUtil.formatVnd(p.getChangeAmount())));
        if (!p.getNote().isBlank()) {
            sb.append("Ghi chú    : ").append(p.getNote()).append("\n");
        }
        sb.append("==========================================\n");
        sb.append("      Cảm ơn quý khách & Hẹn gặp lại!     \n");

        JDialog dlg = new JDialog(SwingUtilities.getWindowAncestor(this),
                "Hóa đơn " + p.getId(), java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        dlg.setSize(440, 560);
        dlg.setLocationRelativeTo(this);
        JTextArea area = new JTextArea(sb.toString());
        area.setEditable(false);
        area.setFont(CafeTheme.FONT_MONO);
        area.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JButton btnClose = CafeTheme.primaryButton("Đóng");
        btnClose.addActionListener(e -> dlg.dispose());
        JPanel wrap = new JPanel(new BorderLayout(8, 8));
        CafeTheme.addPadding(wrap, 12, 12, 12, 12);
        JScrollPane sp = new JScrollPane(area);
        sp.setBorder(BorderFactory.createLineBorder(CafeTheme.BORDER_WARM));
        wrap.add(sp, BorderLayout.CENTER);
        wrap.add(btnClose, BorderLayout.SOUTH);
        dlg.setContentPane(wrap);
        dlg.setVisible(true);
    }

    private List<Order> findSessionOrders(CafeStateSnapshot snap, String sessionId) {
        List<Order> result = new ArrayList<>();
        if (sessionId == null || snap == null) return result;
        for (Order o : snap.getOrders()) {
            if (sessionId.equals(o.getSessionId())) {
                result.add(o);
            }
        }
        return result;
    }

    // ===================== Renderers =====================

    private static class TableStatusRenderer extends DefaultTableCellRenderer {
        private final CafeTheme.PillLabel pill = new CafeTheme.PillLabel("", CafeTheme.TEXT_MUTED, CafeTheme.BG_SUBTLE, true);
        private final JPanel wrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));

        TableStatusRenderer() {
            wrap.add(pill);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            if (value instanceof TableStatus st) {
                pill.setText(st.getDisplayName());
                pill.setForeground(CafeTheme.tableForeground(st));
                pill.setBackground(CafeTheme.tableBackground(st));
            }
            wrap.setBackground(isSelected ? table.getSelectionBackground()
                    : (row % 2 == 0 ? Color.WHITE : new Color(251, 249, 246)));
            return wrap;
        }
    }

    private static class BillRowRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Object statusObj = table.getModel().getValueAt(row, 5);
            Object display = value instanceof OrderItemStatus st ? st.getDisplayName() : value;
            JLabel c = (JLabel) super.getTableCellRendererComponent(table, display, isSelected, hasFocus, row, column);
            c.setFont(CafeTheme.FONT_BODY);
            c.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
            boolean cancelled = statusObj == OrderItemStatus.CANCELLED;
            if (!isSelected) {
                c.setBackground(row % 2 == 0 ? Color.WHITE : new Color(251, 249, 246));
                c.setForeground(cancelled ? new Color(180, 170, 162) : CafeTheme.TEXT_DARK);
            }
            if (column == 5 && value instanceof OrderItemStatus st && !isSelected) {
                c.setForeground(CafeTheme.itemStatusForeground(st));
                c.setFont(CafeTheme.FONT_SMALL_BOLD);
            }
            c.setHorizontalAlignment(column >= 3 && column <= 4 ? RIGHT : LEFT);
            return c;
        }
    }
}
