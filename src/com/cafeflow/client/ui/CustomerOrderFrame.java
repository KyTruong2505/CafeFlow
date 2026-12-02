package com.cafeflow.client.ui;

import com.cafeflow.client.net.CafeNetworkClient;
import com.cafeflow.client.net.CafeNetworkClient.ClientEventListener;
import com.cafeflow.common.model.CafeTable;
import com.cafeflow.common.model.CustomerTableSnapshot;
import com.cafeflow.common.model.MenuCategory;
import com.cafeflow.common.model.MenuItem;
import com.cafeflow.common.model.Order;
import com.cafeflow.common.model.OrderItem;
import com.cafeflow.common.model.SelectedOption;
import com.cafeflow.common.model.TableStatus;
import com.cafeflow.common.protocol.ActionType;
import com.cafeflow.common.protocol.ProtocolPayloads.CreateOrderRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.OrderItemDraft;
import com.cafeflow.common.protocol.PushEventPacket;
import com.cafeflow.common.protocol.ResponsePacket;
import com.cafeflow.common.util.FormatUtil;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Giao diện Kiosk Khách tự đặt món tại bàn (TCP Socket + Push real-time + Idempotency).
 */
public class CustomerOrderFrame extends JFrame implements ClientEventListener {
    private static class CartEntry {
        final MenuItem item;
        final int quantity;
        final List<SelectedOption> options;
        final String note;
        final long unitPrice;

        CartEntry(MenuItem item, int quantity, List<SelectedOption> options, String note) {
            this.item = item;
            this.quantity = quantity;
            this.options = options;
            this.note = note;
            long extra = options.stream().mapToLong(SelectedOption::getExtraPrice).sum();
            this.unitPrice = item.getPrice() + extra;
        }

        long lineTotal() {
            return unitPrice * quantity;
        }
    }

    private final CafeNetworkClient netClient;
    private CustomerTableSnapshot snapshot;
    private String selectedCategoryId = "ALL";

    private final JLabel lblTableTitle = new JLabel();
    private final JLabel lblTableStatus = CafeTheme.createBadge("Trống", CafeTheme.GREEN_FG, CafeTheme.GREEN_BG);
    private final JLabel lblConnBadge = CafeTheme.createBadge("● Đã kết nối", CafeTheme.GREEN_FG, CafeTheme.GREEN_BG);
    private final JButton btnSimDrop = CafeTheme.secondaryButton("Mô phỏng rớt mạng");

    private final JPanel categoryBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
    private final JTextField txtSearch = new JTextField(16);
    private final JPanel menuListPanel = new JPanel();

    private final List<CartEntry> cart = new ArrayList<>();
    private String pendingRequestId = newRequestId();
    private String lastOrderRequestId;
    private CreateOrderRequest lastOrderPayload;

    private final DefaultTableModel cartModel;
    private final JTable cartTable;
    private final JLabel lblCartTotal = new JLabel("Tổng giỏ: 0 đ");
    private final JLabel lblReqId = new JLabel();
    private final JButton btnTestDuplicate = CafeTheme.secondaryButton("Test gửi trùng mã");

    private final DefaultTableModel orderedModel;
    private final JLabel lblSessionTotal = new JLabel("Tổng tạm tính: 0 đ");
    private final JButton btnRequestPayment = CafeTheme.caramelButton("Gọi nhân viên / Yêu cầu thanh toán");

    public CustomerOrderFrame(CafeNetworkClient netClient, CustomerTableSnapshot initialSnapshot) {
        super("CaféFlow Kiosk — Khách tự đặt món tại " + initialSnapshot.getTable().getName());
        this.netClient = netClient;
        this.snapshot = initialSnapshot;

        this.netClient.setAutoReconnectEnabled(true);
        this.netClient.setListener(this);

        setSize(1180, 760);
        setMinimumSize(new Dimension(980, 660));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                leaveKiosk(false);
            }
        });

        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBackground(CafeTheme.BG_CREAM);

        // Header
        JPanel header = new JPanel(new BorderLayout(10, 8));
        header.setBackground(CafeTheme.BG_SIDEBAR);
        header.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));

        JPanel leftHead = new JPanel(new GridLayout(2, 1, 2, 2));
        leftHead.setOpaque(false);
        lblTableTitle.setFont(CafeTheme.FONT_TITLE);
        lblTableTitle.setForeground(Color.WHITE);
        JLabel sub = new JLabel("Quét mã bàn QR: cafeflow://table/" + initialSnapshot.getTable().getCode()
                + "  •  Kết nối TCP Socket tới Server");
        sub.setFont(CafeTheme.FONT_SMALL);
        sub.setForeground(new Color(235, 220, 204));
        leftHead.add(lblTableTitle);
        leftHead.add(sub);

        JPanel rightHead = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        rightHead.setOpaque(false);
        JButton btnSync = CafeTheme.caramelButton("Đồng bộ món");
        btnSync.addActionListener(e -> syncCustomerAsync());
        btnSimDrop.addActionListener(e -> {
            if (netClient.isConnected()) {
                netClient.simulateDropConnectionKeepSession();
            } else {
                syncCustomerAsync();
            }
        });
        JButton btnBackLogin = CafeTheme.secondaryButton("Đổi bàn / Thoát");
        btnBackLogin.addActionListener(e -> leaveKiosk(true));
        rightHead.add(lblTableStatus);
        rightHead.add(lblConnBadge);
        rightHead.add(btnSync);
        rightHead.add(btnSimDrop);
        rightHead.add(btnBackLogin);

        header.add(leftHead, BorderLayout.CENTER);
        header.add(rightHead, BorderLayout.EAST);

        // Menu panel (Left/Center)
        JPanel menuCard = CafeTheme.createCardPanel();
        menuCard.setLayout(new BorderLayout(0, 8));

        JPanel menuTop = new JPanel(new BorderLayout(8, 6));
        menuTop.setOpaque(false);
        JPanel menuHead = new JPanel(new BorderLayout(8, 0));
        menuHead.setOpaque(false);
        JLabel mTitle = new JLabel("Chọn đồ uống & bánh ngọt");
        mTitle.setFont(CafeTheme.FONT_SECTION);
        JPanel searchWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        searchWrap.setOpaque(false);
        searchWrap.add(new JLabel("Tìm món:"));
        searchWrap.add(txtSearch);
        menuHead.add(mTitle, BorderLayout.WEST);
        menuHead.add(searchWrap, BorderLayout.EAST);
        categoryBar.setOpaque(false);
        menuTop.add(menuHead, BorderLayout.NORTH);
        menuTop.add(categoryBar, BorderLayout.SOUTH);

        txtSearch.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { refreshMenu(); }
            @Override public void removeUpdate(DocumentEvent e) { refreshMenu(); }
            @Override public void changedUpdate(DocumentEvent e) { refreshMenu(); }
        });

        menuListPanel.setLayout(new BoxLayout(menuListPanel, BoxLayout.Y_AXIS));
        menuListPanel.setBackground(CafeTheme.BG_CARD);
        JScrollPane menuScroll = new JScrollPane(menuListPanel);
        menuScroll.setBorder(null);

        menuCard.add(menuTop, BorderLayout.NORTH);
        menuCard.add(menuScroll, BorderLayout.CENTER);

        // Right column: Cart + Live Order Tracking
        JPanel cartCard = CafeTheme.createCardPanel();
        cartCard.setLayout(new BorderLayout(0, 6));
        JPanel cartHead = new JPanel(new BorderLayout());
        cartHead.setOpaque(false);
        JLabel cTitle = new JLabel("Món bạn đang chọn");
        cTitle.setFont(CafeTheme.FONT_SECTION);
        lblReqId.setFont(CafeTheme.FONT_MONO);
        lblReqId.setForeground(CafeTheme.TEXT_MUTED);
        cartHead.add(cTitle, BorderLayout.WEST);
        cartHead.add(lblReqId, BorderLayout.EAST);

        cartModel = new DefaultTableModel(new Object[]{"Món", "Tùy chỉnh / Ghi chú", "SL", "T.Tiền"}, 0) {
            @Override public boolean isCellEditable(int row, int col) { return false; }
        };
        cartTable = new JTable(cartModel);
        CafeTheme.styleTable(cartTable);
        cartTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        cartTable.getColumnModel().getColumn(2).setMaxWidth(45);

        JPanel cartBottom = new JPanel(new BorderLayout(6, 6));
        cartBottom.setOpaque(false);
        JPanel cartRow1 = new JPanel(new BorderLayout());
        cartRow1.setOpaque(false);
        lblCartTotal.setFont(CafeTheme.FONT_BODY_BOLD);
        JPanel cartEditBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        cartEditBtns.setOpaque(false);
        JButton btnRemoveCart = CafeTheme.secondaryButton("Xóa món");
        btnRemoveCart.addActionListener(e -> {
            int row = cartTable.getSelectedRow();
            if (row >= 0 && row < cart.size()) {
                cart.remove(row);
                refreshCartView();
            }
        });
        JButton btnClearCart = CafeTheme.secondaryButton("Xóa giỏ");
        btnClearCart.addActionListener(e -> {
            cart.clear();
            pendingRequestId = newRequestId();
            refreshCartView();
        });
        cartEditBtns.add(btnRemoveCart);
        cartEditBtns.add(btnClearCart);
        cartRow1.add(lblCartTotal, BorderLayout.WEST);
        cartRow1.add(cartEditBtns, BorderLayout.EAST);

        JPanel cartSubmitRow = new JPanel(new GridLayout(1, 2, 6, 0));
        cartSubmitRow.setOpaque(false);
        JButton btnPlaceOrder = CafeTheme.primaryButton("Đặt món ngay");
        btnPlaceOrder.addActionListener(e -> submitCustomerOrder());
        btnTestDuplicate.setEnabled(false);
        btnTestDuplicate.addActionListener(e -> replayLastOrder());
        cartSubmitRow.add(btnPlaceOrder);
        cartSubmitRow.add(btnTestDuplicate);

        cartBottom.add(cartRow1, BorderLayout.NORTH);
        cartBottom.add(cartSubmitRow, BorderLayout.SOUTH);

        cartCard.add(cartHead, BorderLayout.NORTH);
        cartCard.add(new JScrollPane(cartTable), BorderLayout.CENTER);
        cartCard.add(cartBottom, BorderLayout.SOUTH);

        // Tracking card
        JPanel trackingCard = CafeTheme.createCardPanel();
        trackingCard.setLayout(new BorderLayout(0, 6));
        JPanel trackHead = new JPanel(new BorderLayout());
        trackHead.setOpaque(false);
        JLabel tTitle = new JLabel("Món đã gọi & Trạng thái pha chế (Real-time)");
        tTitle.setFont(CafeTheme.FONT_SECTION);
        lblSessionTotal.setFont(CafeTheme.FONT_BODY_BOLD);
        lblSessionTotal.setForeground(CafeTheme.ACCENT_CARAMEL);
        trackHead.add(tTitle, BorderLayout.WEST);
        trackHead.add(lblSessionTotal, BorderLayout.EAST);

        orderedModel = new DefaultTableModel(new Object[]{"Lượt", "Món & Tùy chỉnh", "SL", "T.Tiền", "Trạng thái"}, 0) {
            @Override public boolean isCellEditable(int row, int col) { return false; }
        };
        JTable orderedTable = new JTable(orderedModel);
        CafeTheme.styleTable(orderedTable);
        orderedTable.getColumnModel().getColumn(0).setMaxWidth(45);
        orderedTable.getColumnModel().getColumn(2).setMaxWidth(40);

        btnRequestPayment.addActionListener(e -> requestPayment());

        trackingCard.add(trackHead, BorderLayout.NORTH);
        trackingCard.add(new JScrollPane(orderedTable), BorderLayout.CENTER);
        trackingCard.add(btnRequestPayment, BorderLayout.SOUTH);

        JSplitPane rightSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, cartCard, trackingCard);
        rightSplit.setResizeWeight(0.46);
        rightSplit.setBorder(null);
        rightSplit.setPreferredSize(new Dimension(470, 0));

        JSplitPane mainSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, menuCard, rightSplit);
        mainSplit.setResizeWeight(0.55);
        mainSplit.setBorder(null);
        CafeTheme.addPadding(mainSplit, 0, 10, 10, 10);

        root.add(header, BorderLayout.NORTH);
        root.add(mainSplit, BorderLayout.CENTER);
        setContentPane(root);

        refreshCartView();
        applySnapshot(snapshot);
    }

    private static String newRequestId() {
        return "GUEST-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private void applySnapshot(CustomerTableSnapshot snap) {
        if (snap == null) return;
        this.snapshot = snap;
        CafeTable t = snap.getTable();
        lblTableTitle.setText("CAFÉFLOW  •  KHÁCH TỰ ĐẶT MÓN (" + t.getName() + " - " + t.getArea() + ")");
        lblTableStatus.setText(t.getStatus().getDisplayName());
        lblTableStatus.setForeground(CafeTheme.tableForeground(t.getStatus()));
        lblTableStatus.setBackground(CafeTheme.tableBackground(t.getStatus()));

        refreshCategoryBar();
        refreshMenu();

        orderedModel.setRowCount(0);
        long total = 0L;
        for (Order o : snap.getTableOrders()) {
            total += o.computeActiveTotal();
            for (OrderItem item : o.getItems()) {
                String custom = item.getCustomizationSummary();
                if (!item.getNote().isEmpty()) {
                    custom = (custom.isEmpty() ? "" : custom + " | ") + "*" + item.getNote();
                }
                String label = item.getMenuItemName() + (custom.isEmpty() ? "" : " (" + custom + ")");
                orderedModel.addRow(new Object[]{
                        "#" + o.getRoundNumber(),
                        label,
                        item.getQuantity(),
                        FormatUtil.formatVnd(item.getActiveLineTotal()),
                        item.getStatus().getDisplayName()
                });
            }
        }
        lblSessionTotal.setText("Tổng tạm tính: " + FormatUtil.formatVnd(total));
        btnRequestPayment.setEnabled(total > 0 && t.getStatus() == TableStatus.SERVING);
    }

    private void refreshCategoryBar() {
        categoryBar.removeAll();
        JButton allBtn = CafeTheme.secondaryButton("Tất cả");
        allBtn.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        if ("ALL".equals(selectedCategoryId)) {
            allBtn.setBackground(CafeTheme.ACCENT_CARAMEL);
            allBtn.setForeground(Color.WHITE);
        }
        allBtn.addActionListener(e -> {
            selectedCategoryId = "ALL";
            refreshCategoryBar();
            refreshMenu();
        });
        categoryBar.add(allBtn);

        for (MenuCategory cat : snapshot.getCategories()) {
            JButton btn = CafeTheme.secondaryButton(cat.getName());
            btn.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
            if (cat.getId().equals(selectedCategoryId)) {
                btn.setBackground(CafeTheme.ACCENT_CARAMEL);
                btn.setForeground(Color.WHITE);
            }
            btn.addActionListener(e -> {
                selectedCategoryId = cat.getId();
                refreshCategoryBar();
                refreshMenu();
            });
            categoryBar.add(btn);
        }
        categoryBar.revalidate();
        categoryBar.repaint();
    }

    private void refreshMenu() {
        String keyword = txtSearch.getText().trim().toLowerCase();
        menuListPanel.removeAll();
        for (MenuItem item : snapshot.getMenuItems()) {
            if (!"ALL".equals(selectedCategoryId) && !item.getCategoryId().equals(selectedCategoryId)) {
                continue;
            }
            if (!keyword.isEmpty() && !item.getName().toLowerCase().contains(keyword)) {
                continue;
            }
            JPanel row = new JPanel(new BorderLayout(10, 4));
            row.setBackground(item.isAvailable() ? Color.WHITE : new Color(246, 244, 242));
            row.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, CafeTheme.BORDER_WARM),
                    BorderFactory.createEmptyBorder(8, 10, 8, 10)));
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 68));

            JPanel info = new JPanel(new GridLayout(2, 1));
            info.setOpaque(false);
            JLabel nameLbl = new JLabel(item.getName());
            nameLbl.setFont(CafeTheme.FONT_BODY_BOLD);
            JLabel descLbl = new JLabel(item.getDescription());
            descLbl.setFont(CafeTheme.FONT_SMALL);
            descLbl.setForeground(CafeTheme.TEXT_MUTED);
            info.add(nameLbl);
            info.add(descLbl);

            JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
            right.setOpaque(false);
            JLabel priceLbl = new JLabel(FormatUtil.formatVnd(item.getPrice()));
            priceLbl.setFont(CafeTheme.FONT_BODY_BOLD);
            priceLbl.setForeground(CafeTheme.ACCENT_ESPRESSO);
            right.add(priceLbl);

            if (item.isAvailable()) {
                JButton btnChoose = CafeTheme.caramelButton("+ Chọn món");
                btnChoose.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
                btnChoose.addActionListener(e -> {
                    MenuOptionDialog.Result res = MenuOptionDialog.show(this, item);
                    if (res != null) {
                        cart.add(new CartEntry(item, res.quantity, res.selectedOptions, res.note));
                        refreshCartView();
                    }
                });
                right.add(btnChoose);
            } else {
                right.add(CafeTheme.createBadge("Hết món", CafeTheme.RED_FG, CafeTheme.RED_BG));
            }

            row.add(info, BorderLayout.CENTER);
            row.add(right, BorderLayout.EAST);
            menuListPanel.add(row);
        }
        menuListPanel.revalidate();
        menuListPanel.repaint();
    }

    private void refreshCartView() {
        cartModel.setRowCount(0);
        long total = 0L;
        for (CartEntry entry : cart) {
            total += entry.lineTotal();
            StringBuilder detail = new StringBuilder();
            for (SelectedOption opt : entry.options) {
                if (!detail.isEmpty()) detail.append(", ");
                detail.append(opt.getOptionName());
            }
            if (!entry.note.isEmpty()) {
                if (!detail.isEmpty()) detail.append(" | ");
                detail.append("*").append(entry.note);
            }
            cartModel.addRow(new Object[]{
                    entry.item.getName(),
                    detail.toString(),
                    entry.quantity,
                    FormatUtil.formatVnd(entry.lineTotal())
            });
        }
        lblCartTotal.setText("Tổng giỏ: " + FormatUtil.formatVnd(total));
        lblReqId.setText("Mã YC: " + pendingRequestId);
    }

    private void submitCustomerOrder() {
        if (cart.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Bạn chưa chọn món nào.", "Giỏ trống", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        List<OrderItemDraft> drafts = new ArrayList<>();
        for (CartEntry c : cart) {
            drafts.add(new OrderItemDraft(c.item.getId(), c.quantity, c.options, c.note));
        }
        CreateOrderRequest req = new CreateOrderRequest(snapshot.getTable().getId(), drafts);
        String reqId = pendingRequestId;

        new SwingWorker<ResponsePacket, Void>() {
            @Override
            protected ResponsePacket doInBackground() throws Exception {
                ResponsePacket res = netClient.send(ActionType.CUSTOMER_CREATE_ORDER, reqId, req);
                if (res.isSuccess()) {
                    snapshot = netClient.syncCustomerTable();
                }
                return res;
            }

            @Override
            protected void done() {
                try {
                    ResponsePacket res = get();
                    if (!res.isSuccess()) {
                        JOptionPane.showMessageDialog(CustomerOrderFrame.this, res.getMessage(),
                                "Không thể đặt món", JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                    lastOrderRequestId = reqId;
                    lastOrderPayload = req;
                    btnTestDuplicate.setEnabled(true);
                    cart.clear();
                    pendingRequestId = newRequestId();
                    refreshCartView();
                    applySnapshot(snapshot);
                    JOptionPane.showMessageDialog(CustomerOrderFrame.this,
                            "Đặt món thành công! Quầy Pha chế đã nhận đơn của bạn.",
                            "Đã gửi đơn", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(CustomerOrderFrame.this, "Lỗi mạng: " + cause.getMessage(),
                            "Lỗi", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void replayLastOrder() {
        if (lastOrderRequestId == null || lastOrderPayload == null) return;
        new SwingWorker<ResponsePacket, Void>() {
            @Override
            protected ResponsePacket doInBackground() throws Exception {
                return netClient.send(ActionType.CUSTOMER_CREATE_ORDER, lastOrderRequestId, lastOrderPayload);
            }

            @Override
            protected void done() {
                try {
                    ResponsePacket res = get();
                    JOptionPane.showMessageDialog(CustomerOrderFrame.this,
                            "Kết quả gửi lại mã cũ [" + lastOrderRequestId + "]:\n"
                                    + "• duplicate = " + res.isDuplicate() + "\n"
                                    + "• " + res.getMessage(),
                            "Kiểm chứng Idempotency (Khách đặt món)",
                            JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(CustomerOrderFrame.this, "Lỗi: " + ex.getMessage(),
                            "Lỗi", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void requestPayment() {
        new SwingWorker<ResponsePacket, Void>() {
            @Override
            protected ResponsePacket doInBackground() throws Exception {
                ResponsePacket res = netClient.send(ActionType.CUSTOMER_REQUEST_PAYMENT, newRequestId(), null);
                if (res.isSuccess()) {
                    snapshot = netClient.syncCustomerTable();
                }
                return res;
            }

            @Override
            protected void done() {
                try {
                    ResponsePacket res = get();
                    if (!res.isSuccess()) {
                        JOptionPane.showMessageDialog(CustomerOrderFrame.this, res.getMessage(),
                                "Thông báo", JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                    applySnapshot(snapshot);
                    JOptionPane.showMessageDialog(CustomerOrderFrame.this,
                            "Đã gửi yêu cầu thanh toán! Nhân viên sẽ đến bàn ngay.",
                            "Thông báo", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(CustomerOrderFrame.this, "Lỗi: " + ex.getMessage(),
                            "Lỗi", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void syncCustomerAsync() {
        new SwingWorker<CustomerTableSnapshot, Void>() {
            @Override
            protected CustomerTableSnapshot doInBackground() throws Exception {
                if (!netClient.isConnected()) {
                    netClient.reconnectAndSyncNow();
                    return netClient.getCurrentCustomerSnapshot();
                }
                return netClient.syncCustomerTable();
            }

            @Override
            protected void done() {
                try {
                    applySnapshot(get());
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(CustomerOrderFrame.this, "Không đồng bộ được: " + ex.getMessage(),
                            "Lỗi", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void leaveKiosk(boolean returnToLogin) {
        netClient.disconnect();
        dispose();
        if (returnToLogin) {
            new LoginFrame().setVisible(true);
        } else {
            System.exit(0);
        }
    }

    @Override
    public void onPushEvent(PushEventPacket event) {
        if (event.getCustomerSnapshot() != null) {
            SwingUtilities.invokeLater(() -> applySnapshot(event.getCustomerSnapshot()));
        }
    }

    @Override
    public void onConnectionStateChanged(boolean connected, String statusMessage) {
        SwingUtilities.invokeLater(() -> {
            if (connected) {
                lblConnBadge.setText("● TCP Đã kết nối");
                lblConnBadge.setForeground(CafeTheme.GREEN_FG);
                lblConnBadge.setBackground(CafeTheme.GREEN_BG);
                btnSimDrop.setText("Mô phỏng rớt mạng");
                if (netClient.getCurrentCustomerSnapshot() != null) {
                    applySnapshot(netClient.getCurrentCustomerSnapshot());
                }
            } else {
                lblConnBadge.setText("● Mất kết nối");
                lblConnBadge.setForeground(CafeTheme.RED_FG);
                lblConnBadge.setBackground(CafeTheme.RED_BG);
                btnSimDrop.setText("Kết nối lại ngay");
            }
        });
    }
}
