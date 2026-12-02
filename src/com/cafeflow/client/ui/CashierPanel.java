package com.cafeflow.client.ui;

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
import com.cafeflow.common.protocol.ActionType;
import com.cafeflow.common.protocol.ProtocolPayloads.ProcessPaymentRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.RefundPaymentRequest;
import com.cafeflow.common.util.FormatUtil;

import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public class CashierPanel extends JPanel implements ClientContext.StateObserver {
    private final ClientContext context;

    private final DefaultTableModel activeTablesModel;
    private final JTable activeTablesTable;
    private final List<CafeTable> displayedTables = new ArrayList<>();

    private final DefaultTableModel paymentsModel;
    private final JTable paymentsTable;
    private final List<Payment> displayedPayments = new ArrayList<>();

    private final DefaultTableModel billItemsModel;
    private final JLabel lblBillHeader = new JLabel("Chọn bàn hoặc hóa đơn bên trái");
    private final JLabel lblBillTotal = new JLabel("Tổng cần thu: 0 đ");
    private final JLabel lblChange = new JLabel("Tiền thừa: 0 đ");

    private final JRadioButton rbCash = new JRadioButton("Tiền mặt", true);
    private final JRadioButton rbTransfer = new JRadioButton("Chuyển khoản");
    private final JTextField txtTendered = new JTextField("0", 12);
    private final JTextField txtPayNote = new JTextField(16);
    private final JCheckBox chkCloseImmediately = new JCheckBox("Đóng bàn Trống ngay sau thanh toán", false);

    private final JButton btnPay = CafeTheme.primaryButton("Thanh toán & Xuất hóa đơn");
    private final JButton btnCleanTable = CafeTheme.successButton("Xác nhận đã dọn (Trống)");
    private final JButton btnPreviewReceipt = CafeTheme.secondaryButton("Xem / In hóa đơn");
    private final JButton btnRefund = CafeTheme.dangerButton("Hoàn tiền / Hủy HĐ (Quản lý)");

    private String selectedTableId;
    private String selectedPaymentId;

    public CashierPanel(ClientContext context) {
        this.context = context;
        setLayout(new BorderLayout(10, 10));
        setBackground(CafeTheme.BG_CREAM);
        CafeTheme.addPadding(this, 10, 10, 10, 10);

        // LEFT: Active tables + Payment history
        activeTablesModel = new DefaultTableModel(new Object[]{"Bàn", "Trạng thái", "Số lượt", "Tổng tiền"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) { return false; }
        };
        activeTablesTable = new JTable(activeTablesModel);
        CafeTheme.styleTable(activeTablesTable);
        activeTablesTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        activeTablesTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && activeTablesTable.getSelectedRow() >= 0) {
                clearPaymentsTableSelection();
                int idx = activeTablesTable.getSelectedRow();
                if (idx < displayedTables.size()) {
                    selectedTableId = displayedTables.get(idx).getId();
                    selectedPaymentId = null;
                    refreshBillDetail();
                }
            }
        });

        JPanel activeTablesCard = CafeTheme.createCardPanel();
        activeTablesCard.setLayout(new BorderLayout(0, 6));
        JLabel atTitle = new JLabel("Bàn đang phục vụ / Chờ thanh toán / Chờ dọn");
        atTitle.setFont(CafeTheme.FONT_SECTION);
        activeTablesCard.add(atTitle, BorderLayout.NORTH);
        activeTablesCard.add(new JScrollPane(activeTablesTable), BorderLayout.CENTER);

        paymentsModel = new DefaultTableModel(new Object[]{"Mã HĐ", "Bàn", "Số tiền", "P.Thức", "Trạng thái"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) { return false; }
        };
        paymentsTable = new JTable(paymentsModel);
        CafeTheme.styleTable(paymentsTable);
        paymentsTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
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
        historyCard.setLayout(new BorderLayout(0, 6));
        JLabel hTitle = new JLabel("Lịch sử hóa đơn");
        hTitle.setFont(CafeTheme.FONT_SECTION);
        historyCard.add(hTitle, BorderLayout.NORTH);
        historyCard.add(new JScrollPane(paymentsTable), BorderLayout.CENTER);

        JSplitPane leftSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, activeTablesCard, historyCard);
        leftSplit.setResizeWeight(0.52);
        leftSplit.setBorder(null);
        leftSplit.setPreferredSize(new Dimension(500, 0));

        // RIGHT: Bill details + Payment form
        JPanel rightCard = CafeTheme.createCardPanel();
        rightCard.setLayout(new BorderLayout(0, 10));

        lblBillHeader.setFont(CafeTheme.FONT_TITLE);
        lblBillHeader.setForeground(CafeTheme.ACCENT_ESPRESSO);

        billItemsModel = new DefaultTableModel(new Object[]{"Lượt", "Món & Tùy chỉnh", "SL", "Đơn giá", "T.Tiền", "TT Món"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) { return false; }
        };
        JTable billTable = new JTable(billItemsModel);
        CafeTheme.styleTable(billTable);
        billTable.getColumnModel().getColumn(0).setMaxWidth(45);
        billTable.getColumnModel().getColumn(2).setMaxWidth(40);

        JPanel payForm = new JPanel(new BorderLayout(8, 8));
        payForm.setOpaque(false);

        JPanel summaryRow = new JPanel(new BorderLayout());
        summaryRow.setOpaque(false);
        CafeTheme.styleInput(txtTendered);
        CafeTheme.styleInput(txtPayNote);
        lblBillTotal.setFont(new java.awt.Font(CafeTheme.FONT_UI_FAMILY, java.awt.Font.BOLD, 18));
        lblBillTotal.setForeground(CafeTheme.ACCENT_CARAMEL);
        lblChange.setFont(CafeTheme.FONT_BODY_BOLD);
        lblChange.setForeground(CafeTheme.GREEN_FG);
        summaryRow.add(lblBillTotal, BorderLayout.WEST);
        summaryRow.add(lblChange, BorderLayout.EAST);

        ButtonGroup bg = new ButtonGroup();
        bg.add(rbCash);
        bg.add(rbTransfer);
        rbCash.setOpaque(false);
        rbTransfer.setOpaque(false);
        rbCash.addActionListener(e -> updateTenderedFieldState());
        rbTransfer.addActionListener(e -> updateTenderedFieldState());

        JPanel methodRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        methodRow.setOpaque(false);
        methodRow.add(new JLabel("Phương thức:"));
        methodRow.add(rbCash);
        methodRow.add(rbTransfer);
        chkCloseImmediately.setOpaque(false);
        methodRow.add(chkCloseImmediately);

        JPanel cashRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        cashRow.setOpaque(false);
        cashRow.add(new JLabel("Khách đưa (đ):"));
        cashRow.add(txtTendered);
        for (long preset : new long[]{50000L, 100000L, 200000L, 500000L}) {
            JButton b = CafeTheme.secondaryButton((preset / 1000) + "k");
            b.addActionListener(e -> txtTendered.setText(String.valueOf(preset)));
            cashRow.add(b);
        }
        JButton btnExact = CafeTheme.secondaryButton("Đủ tiền");
        btnExact.addActionListener(e -> txtTendered.setText(String.valueOf(currentActiveDue())));
        cashRow.add(btnExact);

        JPanel noteRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        noteRow.setOpaque(false);
        noteRow.add(new JLabel("Ghi chú thanh toán:"));
        noteRow.add(txtPayNote);

        txtTendered.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) { recomputeChange(); }
            @Override
            public void removeUpdate(DocumentEvent e) { recomputeChange(); }
            @Override
            public void changedUpdate(DocumentEvent e) { recomputeChange(); }
        });

        JPanel inputsStack = new JPanel(new GridLayout(3, 1, 2, 4));
        inputsStack.setOpaque(false);
        inputsStack.add(methodRow);
        inputsStack.add(cashRow);
        inputsStack.add(noteRow);

        JPanel actionRow = new JPanel(new GridLayout(2, 2, 8, 8));
        actionRow.setOpaque(false);
        btnPay.addActionListener(e -> handleProcessPayment());
        btnCleanTable.addActionListener(e -> handleCleanTable());
        btnPreviewReceipt.addActionListener(e -> handlePreviewReceipt());
        btnRefund.addActionListener(e -> handleRefundPayment());
        actionRow.add(btnPay);
        actionRow.add(btnCleanTable);
        actionRow.add(btnPreviewReceipt);
        actionRow.add(btnRefund);

        payForm.add(summaryRow, BorderLayout.NORTH);
        payForm.add(inputsStack, BorderLayout.CENTER);
        payForm.add(actionRow, BorderLayout.SOUTH);

        rightCard.add(lblBillHeader, BorderLayout.NORTH);
        rightCard.add(new JScrollPane(billTable), BorderLayout.CENTER);
        rightCard.add(payForm, BorderLayout.SOUTH);

        JSplitPane mainSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftSplit, rightCard);
        mainSplit.setResizeWeight(0.42);
        mainSplit.setBorder(null);
        add(mainSplit, BorderLayout.CENTER);

        onStateUpdated(context.getSnapshot());
    }

    private void clearPaymentsTableSelection() {
        if (paymentsTable != null) {
            paymentsTable.clearSelection();
        }
    }

    @Override
    public void onStateUpdated(CafeStateSnapshot snapshot) {
        if (snapshot == null) return;

        displayedTables.clear();
        activeTablesModel.setRowCount(0);
        for (CafeTable t : snapshot.getTables()) {
            if (t.getStatus() == TableStatus.AVAILABLE) {
                continue;
            }
            displayedTables.add(t);
            List<Order> tOrders = findSessionOrders(snapshot, t.getCurrentSessionId());
            long total = tOrders.stream().mapToLong(Order::computeActiveTotal).sum();
            activeTablesModel.addRow(new Object[]{
                    t.getName(),
                    t.getStatus().getDisplayName(),
                    tOrders.size() + " lượt",
                    FormatUtil.formatVnd(total)
            });
        }

        displayedPayments.clear();
        displayedPayments.addAll(snapshot.getPayments());
        displayedPayments.sort(Comparator.comparingLong(Payment::getPaidAt).reversed());
        paymentsModel.setRowCount(0);
        for (Payment p : displayedPayments) {
            paymentsModel.addRow(new Object[]{
                    p.getId(),
                    p.getTableName(),
                    FormatUtil.formatVnd(p.getTotalAmount()),
                    p.getMethod().getDisplayName(),
                    p.getStatus().getDisplayName()
            });
        }

        refreshBillDetail();
    }

    private void refreshBillDetail() {
        CafeStateSnapshot snap = context.getSnapshot();
        if (snap == null) return;
        billItemsModel.setRowCount(0);

        if (selectedPaymentId != null) {
            Payment p = snap.getPayments().stream()
                    .filter(x -> x.getId().equals(selectedPaymentId)).findFirst().orElse(null);
            if (p != null) {
                lblBillHeader.setText("Hóa đơn " + p.getId() + " — " + p.getTableName()
                        + " (" + p.getStatus().getDisplayName() + ")");
                populateBillItems(findSessionOrders(snap, p.getSessionId()));
                lblBillTotal.setText("Tổng hóa đơn: " + FormatUtil.formatVnd(p.getTotalAmount()));
                lblChange.setText("Khách đưa: " + FormatUtil.formatVnd(p.getAmountTendered())
                        + " | Thừa: " + FormatUtil.formatVnd(p.getChangeAmount()));
                btnPay.setEnabled(false);
                btnCleanTable.setEnabled(false);
                btnPreviewReceipt.setEnabled(true);
                btnRefund.setEnabled(p.getStatus() == PaymentStatus.PAID && context.hasRole(Role.MANAGER));
                return;
            }
        }

        CafeTable table = selectedTableId == null ? null : snap.getTables().stream()
                .filter(t -> t.getId().equals(selectedTableId)).findFirst().orElse(null);
        if (table == null || table.getCurrentSessionId() == null) {
            lblBillHeader.setText("Chọn bàn hoặc hóa đơn bên trái");
            lblBillTotal.setText("Tổng cần thu: 0 đ");
            lblChange.setText("Tiền thừa: 0 đ");
            btnPay.setEnabled(false);
            btnCleanTable.setEnabled(false);
            btnPreviewReceipt.setEnabled(false);
            btnRefund.setEnabled(false);
            return;
        }

        TableSession session = snap.getActiveSessions().stream()
                .filter(s -> s.getId().equals(table.getCurrentSessionId())).findFirst().orElse(null);
        List<Order> sessionOrders = findSessionOrders(snap, table.getCurrentSessionId());
        populateBillItems(sessionOrders);
        long due = sessionOrders.stream().mapToLong(Order::computeActiveTotal).sum();

        lblBillHeader.setText(table.getName() + " — " + table.getStatus().getDisplayName()
                + " (Phiên " + table.getCurrentSessionId() + ")");
        lblBillTotal.setText("Tổng cần thu: " + FormatUtil.formatVnd(due));

        boolean canPay = (table.getStatus() == TableStatus.SERVING || table.getStatus() == TableStatus.WAITING_PAYMENT)
                && due > 0;
        btnPay.setEnabled(canPay);
        btnCleanTable.setEnabled(table.getStatus() == TableStatus.CLEANING || (due == 0 && table.getStatus() != TableStatus.AVAILABLE));
        btnPreviewReceipt.setEnabled(session != null && session.getPaymentId() != null);
        btnRefund.setEnabled(false);

        if (rbTransfer.isSelected()) {
            txtTendered.setText(String.valueOf(due));
        }
        recomputeChange();
    }

    private void populateBillItems(List<Order> sessionOrders) {
        for (Order o : sessionOrders) {
            for (OrderItem item : o.getItems()) {
                String label = item.getMenuItemName()
                        + (item.getCustomizationSummary().isEmpty() ? "" : " (" + item.getCustomizationSummary() + ")");
                billItemsModel.addRow(new Object[]{
                        "#" + o.getRoundNumber(),
                        label,
                        item.getQuantity(),
                        FormatUtil.formatVnd(item.getUnitFinalPrice()),
                        FormatUtil.formatVnd(item.getActiveLineTotal()),
                        item.getStatus().getDisplayName()
                });
            }
        }
    }

    private long currentActiveDue() {
        CafeStateSnapshot snap = context.getSnapshot();
        if (snap == null || selectedTableId == null) return 0L;
        CafeTable table = snap.getTables().stream()
                .filter(t -> t.getId().equals(selectedTableId)).findFirst().orElse(null);
        if (table == null || table.getCurrentSessionId() == null) return 0L;
        return findSessionOrders(snap, table.getCurrentSessionId())
                .stream().mapToLong(Order::computeActiveTotal).sum();
    }

    private void updateTenderedFieldState() {
        boolean cash = rbCash.isSelected();
        txtTendered.setEnabled(cash);
        if (!cash) {
            txtTendered.setText(String.valueOf(currentActiveDue()));
        }
        recomputeChange();
    }

    private void recomputeChange() {
        long due = currentActiveDue();
        if (due <= 0) {
            lblChange.setText("Tiền thừa: 0 đ");
            return;
        }
        try {
            long tendered = Long.parseLong(txtTendered.getText().trim());
            long diff = tendered - due;
            lblChange.setText(diff >= 0
                    ? "Tiền thừa: " + FormatUtil.formatVnd(diff)
                    : "Còn thiếu: " + FormatUtil.formatVnd(-diff));
        } catch (NumberFormatException ex) {
            lblChange.setText("Tiền thừa: -");
        }
    }

    private void handleProcessPayment() {
        CafeStateSnapshot snap = context.getSnapshot();
        if (snap == null || selectedTableId == null) return;
        CafeTable table = snap.getTables().stream()
                .filter(t -> t.getId().equals(selectedTableId)).findFirst().orElse(null);
        if (table == null || table.getCurrentSessionId() == null) return;

        long tendered = 0L;
        if (rbCash.isSelected()) {
            try {
                tendered = Long.parseLong(txtTendered.getText().trim());
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Số tiền khách đưa không hợp lệ.",
                        "Lỗi nhập liệu", JOptionPane.WARNING_MESSAGE);
                return;
            }
        }
        PaymentMethod method = rbCash.isSelected() ? PaymentMethod.CASH : PaymentMethod.BANK_TRANSFER;
        ProcessPaymentRequest req = new ProcessPaymentRequest(
                table.getCurrentSessionId(),
                method,
                tendered,
                chkCloseImmediately.isSelected(),
                txtPayNote.getText().trim());

        String reqId = "PAY-" + UUID.randomUUID().toString().substring(0, 8);
        context.sendAsync(this, ActionType.PROCESS_PAYMENT, reqId, req, res -> {
            Payment paid = (Payment) res.getData();
            selectedPaymentId = paid.getId();
            selectedTableId = null;
            JOptionPane.showMessageDialog(this, res.getMessage() + "\nĐã lưu hóa đơn " + paid.getId(),
                    "Thanh toán thành công", JOptionPane.INFORMATION_MESSAGE);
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
            CafeTable t = snap.getTables().stream()
                    .filter(x -> x.getId().equals(selectedTableId)).findFirst().orElse(null);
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
        sb.append(String.format("TỔNG CỘNG  : %s%n", FormatUtil.formatVnd(p.getTotalAmount())));
        sb.append(String.format("KHÁCH ĐƯA  : %s%n", FormatUtil.formatVnd(p.getAmountTendered())));
        sb.append(String.format("TIỀN THỪA  : %s%n", FormatUtil.formatVnd(p.getChangeAmount())));
        sb.append("==========================================\n");

        JDialog dlg = new JDialog(SwingUtilities.getWindowAncestor(this),
                "Hóa đơn " + p.getId(), java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        dlg.setSize(420, 520);
        dlg.setLocationRelativeTo(this);
        JTextArea area = new JTextArea(sb.toString());
        area.setEditable(false);
        area.setFont(CafeTheme.FONT_MONO);
        JButton btnClose = CafeTheme.primaryButton("Đóng");
        btnClose.addActionListener(e -> dlg.dispose());
        JPanel wrap = new JPanel(new BorderLayout(8, 8));
        CafeTheme.addPadding(wrap, 10, 10, 10, 10);
        wrap.add(new JScrollPane(area), BorderLayout.CENTER);
        wrap.add(btnClose, BorderLayout.SOUTH);
        dlg.setContentPane(wrap);
        dlg.setVisible(true);
    }

    private List<Order> findSessionOrders(CafeStateSnapshot snap, String sessionId) {
        List<Order> result = new ArrayList<>();
        if (sessionId == null) return result;
        for (Order o : snap.getOrders()) {
            if (sessionId.equals(o.getSessionId())) {
                result.add(o);
            }
        }
        return result;
    }
}
