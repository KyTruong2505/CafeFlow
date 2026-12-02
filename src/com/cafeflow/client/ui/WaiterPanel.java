package com.cafeflow.client.ui;

import com.cafeflow.common.model.CafeStateSnapshot;
import com.cafeflow.common.model.CafeTable;
import com.cafeflow.common.model.MenuCategory;
import com.cafeflow.common.model.MenuItem;
import com.cafeflow.common.model.MenuOption;
import com.cafeflow.common.model.MenuOptionGroup;
import com.cafeflow.common.model.Order;
import com.cafeflow.common.model.OrderItem;
import com.cafeflow.common.model.OrderItemStatus;
import com.cafeflow.common.model.Role;
import com.cafeflow.common.model.SelectedOption;
import com.cafeflow.common.model.TableSession;
import com.cafeflow.common.model.TableStatus;
import com.cafeflow.common.protocol.ActionType;
import com.cafeflow.common.protocol.ProtocolPayloads.CancelItemRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.CreateOrderRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.OrderItemDraft;
import com.cafeflow.common.protocol.ProtocolPayloads.UpdateItemStatusRequest;
import com.cafeflow.common.util.FormatUtil;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class WaiterPanel extends JPanel implements ClientContext.StateObserver {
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

    private static class OrderedRowRef {
        final String orderId;
        final OrderItem item;

        OrderedRowRef(String orderId, OrderItem item) {
            this.orderId = orderId;
            this.item = item;
        }
    }

    private final ClientContext context;
    private String selectedArea = "Tất cả";
    private String selectedCategoryId = "ALL";
    private String selectedTableId = "T01";

    private final JPanel tablesGrid = new JPanel(new GridLayout(0, 2, 8, 8));
    private final JPanel menuListPanel = new JPanel();
    private final JPanel categoryBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
    private final JTextField txtSearch = new JTextField(16);

    private final JLabel lblSelectedTableHeader = new JLabel("Chọn bàn để phục vụ");
    private final JButton btnOpenTable = CafeTheme.primaryButton("Mở bàn");
    private final JButton btnRequestPayment = CafeTheme.caramelButton("Yêu cầu TT");
    private final JButton btnMarkCleaned = CafeTheme.successButton("Dọn xong");

    private final List<CartEntry> cart = new ArrayList<>();
    private String pendingRequestId = newRequestId();
    private String lastOrderRequestId;
    private CreateOrderRequest lastOrderPayload;

    private final DefaultTableModel cartModel;
    private final JTable cartTable;
    private final JLabel lblCartTotal = new JLabel("Tổng giỏ: 0 đ");
    private final JLabel lblReqId = new JLabel();
    private final JButton btnTestDuplicate = CafeTheme.secondaryButton("Test gửi trùng mã");

    private final List<OrderedRowRef> orderedRefs = new ArrayList<>();
    private final DefaultTableModel orderedModel;
    private final JTable orderedTable;
    private final JLabel lblSessionTotal = new JLabel("Tổng bàn hiện tại: 0 đ");

    public WaiterPanel(ClientContext context) {
        this.context = context;
        setLayout(new BorderLayout(10, 10));
        setBackground(CafeTheme.BG_CREAM);
        CafeTheme.addPadding(this, 10, 10, 10, 10);

        // LEFT: Tables
        JPanel leftCard = CafeTheme.createCardPanel();
        leftCard.setLayout(new BorderLayout(0, 8));
        leftCard.setPreferredSize(new Dimension(340, 0));

        JPanel leftTop = new JPanel(new BorderLayout(0, 6));
        leftTop.setOpaque(false);
        JLabel tblTitle = new JLabel("Sơ đồ bàn");
        tblTitle.setFont(CafeTheme.FONT_SECTION);
        JPanel areaFilterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        areaFilterBar.setOpaque(false);
        for (String area : new String[]{"Tất cả", "Tầng trệt", "Sân vườn", "Tầng lầu"}) {
            JButton btn = CafeTheme.secondaryButton(area);
            btn.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
            btn.addActionListener(e -> {
                selectedArea = area;
                refreshTables();
            });
            areaFilterBar.add(btn);
        }
        leftTop.add(tblTitle, BorderLayout.NORTH);
        leftTop.add(areaFilterBar, BorderLayout.SOUTH);

        tablesGrid.setBackground(CafeTheme.BG_CARD);
        JScrollPane tablesScroll = new JScrollPane(tablesGrid);
        tablesScroll.setBorder(null);

        JPanel tableActions = new JPanel(new GridLayout(1, 3, 6, 0));
        tableActions.setOpaque(false);
        btnOpenTable.addActionListener(e -> handleOpenTable());
        btnRequestPayment.addActionListener(e -> handleRequestPayment());
        btnMarkCleaned.addActionListener(e -> handleMarkCleaned());
        tableActions.add(btnOpenTable);
        tableActions.add(btnRequestPayment);
        tableActions.add(btnMarkCleaned);

        leftCard.add(leftTop, BorderLayout.NORTH);
        leftCard.add(tablesScroll, BorderLayout.CENTER);
        leftCard.add(tableActions, BorderLayout.SOUTH);

        // CENTER: Menu
        JPanel centerCard = CafeTheme.createCardPanel();
        centerCard.setLayout(new BorderLayout(0, 8));

        JPanel menuTop = new JPanel(new BorderLayout(8, 6));
        menuTop.setOpaque(false);
        JPanel menuHead = new JPanel(new BorderLayout(8, 0));
        menuHead.setOpaque(false);
        JLabel mTitle = new JLabel("Thực đơn & Tùy chỉnh món");
        mTitle.setFont(CafeTheme.FONT_SECTION);
        JPanel searchWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        searchWrap.setOpaque(false);
        searchWrap.add(new JLabel("Tìm:"));
        searchWrap.add(txtSearch);
        menuHead.add(mTitle, BorderLayout.WEST);
        menuHead.add(searchWrap, BorderLayout.EAST);

        categoryBar.setOpaque(false);
        menuTop.add(menuHead, BorderLayout.NORTH);
        menuTop.add(categoryBar, BorderLayout.SOUTH);

        txtSearch.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) { refreshMenu(); }
            @Override
            public void removeUpdate(DocumentEvent e) { refreshMenu(); }
            @Override
            public void changedUpdate(DocumentEvent e) { refreshMenu(); }
        });

        menuListPanel.setLayout(new BoxLayout(menuListPanel, BoxLayout.Y_AXIS));
        menuListPanel.setBackground(CafeTheme.BG_CARD);
        JScrollPane menuScroll = new JScrollPane(menuListPanel);
        menuScroll.setBorder(null);

        centerCard.add(menuTop, BorderLayout.NORTH);
        centerCard.add(menuScroll, BorderLayout.CENTER);

        // RIGHT: Cart + Active Session Orders
        JPanel rightContainer = new JPanel(new BorderLayout(0, 8));
        rightContainer.setOpaque(false);
        rightContainer.setPreferredSize(new Dimension(430, 0));

        JPanel selectedHeaderCard = CafeTheme.createCardPanel();
        selectedHeaderCard.setLayout(new BorderLayout());
        lblSelectedTableHeader.setFont(CafeTheme.FONT_SECTION);
        lblSelectedTableHeader.setForeground(CafeTheme.ACCENT_ESPRESSO);
        lblSessionTotal.setFont(CafeTheme.FONT_BODY_BOLD);
        lblSessionTotal.setForeground(CafeTheme.ACCENT_CARAMEL);
        selectedHeaderCard.add(lblSelectedTableHeader, BorderLayout.WEST);
        selectedHeaderCard.add(lblSessionTotal, BorderLayout.EAST);

        // Cart card
        JPanel cartCard = CafeTheme.createCardPanel();
        cartCard.setLayout(new BorderLayout(0, 6));
        JPanel cartHead = new JPanel(new BorderLayout());
        cartHead.setOpaque(false);
        JLabel cTitle = new JLabel("Giỏ gọi món mới (Lượt kế tiếp)");
        cTitle.setFont(CafeTheme.FONT_SECTION);
        lblReqId.setFont(CafeTheme.FONT_MONO);
        lblReqId.setForeground(CafeTheme.TEXT_MUTED);
        cartHead.add(cTitle, BorderLayout.WEST);
        cartHead.add(lblReqId, BorderLayout.EAST);

        cartModel = new DefaultTableModel(new Object[]{"Món", "Tùy chỉnh / Ghi chú", "SL", "T.Tiền"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) { return false; }
        };
        cartTable = new JTable(cartModel);
        CafeTheme.styleTable(cartTable);
        cartTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        cartTable.getColumnModel().getColumn(2).setMaxWidth(45);
        cartTable.getColumnModel().getColumn(3).setPreferredWidth(90);

        JPanel cartBottom = new JPanel(new BorderLayout(6, 6));
        cartBottom.setOpaque(false);
        JPanel cartRow1 = new JPanel(new BorderLayout());
        cartRow1.setOpaque(false);
        lblCartTotal.setFont(CafeTheme.FONT_BODY_BOLD);
        JPanel cartEditBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        cartEditBtns.setOpaque(false);
        JButton btnRemoveCart = CafeTheme.secondaryButton("Xóa món");
        btnRemoveCart.addActionListener(e -> removeSelectedCartItem());
        JButton btnClearCart = CafeTheme.secondaryButton("Xóa giỏ");
        btnClearCart.addActionListener(e -> clearCart());
        cartEditBtns.add(btnRemoveCart);
        cartEditBtns.add(btnClearCart);
        cartRow1.add(lblCartTotal, BorderLayout.WEST);
        cartRow1.add(cartEditBtns, BorderLayout.EAST);

        JPanel cartSubmitRow = new JPanel(new GridLayout(1, 2, 6, 0));
        cartSubmitRow.setOpaque(false);
        JButton btnSendOrder = CafeTheme.primaryButton("Gửi đơn xuống Pha chế");
        btnSendOrder.addActionListener(e -> submitOrder());
        btnTestDuplicate.setEnabled(false);
        btnTestDuplicate.addActionListener(e -> replayLastOrderForIdempotencyTest());
        cartSubmitRow.add(btnSendOrder);
        cartSubmitRow.add(btnTestDuplicate);

        cartBottom.add(cartRow1, BorderLayout.NORTH);
        cartBottom.add(cartSubmitRow, BorderLayout.SOUTH);

        cartCard.add(cartHead, BorderLayout.NORTH);
        cartCard.add(new JScrollPane(cartTable), BorderLayout.CENTER);
        cartCard.add(cartBottom, BorderLayout.SOUTH);

        // Ordered items card
        JPanel orderedCard = CafeTheme.createCardPanel();
        orderedCard.setLayout(new BorderLayout(0, 6));
        JLabel ordTitle = new JLabel("Lịch sử các món đã gọi của bàn");
        ordTitle.setFont(CafeTheme.FONT_SECTION);
        orderedModel = new DefaultTableModel(new Object[]{"Lượt", "Món & Tùy chỉnh", "SL", "Trạng thái"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) { return false; }
        };
        orderedTable = new JTable(orderedModel);
        CafeTheme.styleTable(orderedTable);
        orderedTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        orderedTable.getColumnModel().getColumn(0).setMaxWidth(45);
        orderedTable.getColumnModel().getColumn(2).setMaxWidth(40);

        JPanel ordActions = new JPanel(new GridLayout(1, 2, 6, 0));
        ordActions.setOpaque(false);
        JButton btnMarkServed = CafeTheme.successButton("Giao món (Đã giao)");
        btnMarkServed.addActionListener(e -> handleMarkServed());
        JButton btnCancelItem = CafeTheme.dangerButton("Hủy món");
        btnCancelItem.addActionListener(e -> handleCancelItem());
        ordActions.add(btnMarkServed);
        ordActions.add(btnCancelItem);

        orderedCard.add(ordTitle, BorderLayout.NORTH);
        orderedCard.add(new JScrollPane(orderedTable), BorderLayout.CENTER);
        orderedCard.add(ordActions, BorderLayout.SOUTH);

        JSplitPane rightSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, cartCard, orderedCard);
        rightSplit.setResizeWeight(0.45);
        rightSplit.setBorder(null);

        rightContainer.add(selectedHeaderCard, BorderLayout.NORTH);
        rightContainer.add(rightSplit, BorderLayout.CENTER);

        JSplitPane centerRightSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, centerCard, rightContainer);
        centerRightSplit.setResizeWeight(0.50);
        centerRightSplit.setBorder(null);

        add(leftCard, BorderLayout.WEST);
        add(centerRightSplit, BorderLayout.CENTER);

        refreshCartView();
        onStateUpdated(context.getSnapshot());
    }

    private static String newRequestId() {
        return "REQ-" + UUID.randomUUID().toString().substring(0, 8);
    }

    @Override
    public void onStateUpdated(CafeStateSnapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        refreshCategoryBar();
        refreshTables();
        refreshMenu();
        refreshSelectedTableOrders();
    }

    private void refreshCategoryBar() {
        CafeStateSnapshot snap = context.getSnapshot();
        if (snap == null) return;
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

        for (MenuCategory cat : snap.getCategories()) {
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

    private void refreshTables() {
        CafeStateSnapshot snap = context.getSnapshot();
        if (snap == null) return;
        tablesGrid.removeAll();

        Map<String, Long> sessionTotals = computeSessionTotals(snap);
        for (CafeTable t : snap.getTables()) {
            if (!"Tất cả".equals(selectedArea) && !t.getArea().equals(selectedArea)) {
                continue;
            }
            JPanel card = new JPanel(new BorderLayout(4, 4));
            boolean isSelected = t.getId().equals(selectedTableId);
            card.setBackground(isSelected ? new Color(252, 243, 232) : Color.WHITE);
            card.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(
                            isSelected ? CafeTheme.ACCENT_CARAMEL : CafeTheme.BORDER_WARM,
                            isSelected ? 2 : 1),
                    BorderFactory.createEmptyBorder(8, 10, 8, 10)));

            JLabel nameLbl = new JLabel(t.getName() + " (" + t.getSeats() + "g)");
            nameLbl.setFont(CafeTheme.FONT_BODY_BOLD);
            JLabel areaLbl = new JLabel(t.getArea());
            areaLbl.setFont(CafeTheme.FONT_SMALL);
            areaLbl.setForeground(CafeTheme.TEXT_MUTED);

            JLabel badge = CafeTheme.createBadge(
                    t.getStatus().getDisplayName(),
                    CafeTheme.tableForeground(t.getStatus()),
                    CafeTheme.tableBackground(t.getStatus()));

            long due = t.getCurrentSessionId() == null ? 0L : sessionTotals.getOrDefault(t.getCurrentSessionId(), 0L);
            JLabel totalLbl = new JLabel(due > 0 ? FormatUtil.formatVnd(due) : " ");
            totalLbl.setFont(CafeTheme.FONT_BODY_BOLD);
            totalLbl.setForeground(CafeTheme.ACCENT_ESPRESSO);

            JPanel top = new JPanel(new BorderLayout());
            top.setOpaque(false);
            top.add(nameLbl, BorderLayout.WEST);
            top.add(areaLbl, BorderLayout.EAST);

            JPanel bottom = new JPanel(new BorderLayout());
            bottom.setOpaque(false);
            bottom.add(badge, BorderLayout.WEST);
            bottom.add(totalLbl, BorderLayout.EAST);

            card.add(top, BorderLayout.NORTH);
            card.add(bottom, BorderLayout.SOUTH);
            card.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            card.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseClicked(java.awt.event.MouseEvent e) {
                    selectedTableId = t.getId();
                    refreshTables();
                    refreshSelectedTableOrders();
                }
            });
            tablesGrid.add(card);
        }
        tablesGrid.revalidate();
        tablesGrid.repaint();
    }

    private void refreshMenu() {
        CafeStateSnapshot snap = context.getSnapshot();
        if (snap == null) return;
        String keyword = txtSearch.getText().trim().toLowerCase();
        menuListPanel.removeAll();

        for (MenuItem item : snap.getMenuItems()) {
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
                JButton btnAdd = CafeTheme.caramelButton("+ Chọn");
                btnAdd.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
                btnAdd.addActionListener(e -> openCustomizeDialog(item));
                right.add(btnAdd);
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

    private void openCustomizeDialog(MenuItem item) {
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(this),
                "Tùy chỉnh: " + item.getName(), java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setSize(430, 480);
        dialog.setLocationRelativeTo(this);

        JPanel content = new JPanel(new BorderLayout(10, 10));
        content.setBackground(CafeTheme.BG_CREAM);
        CafeTheme.addPadding(content, 12, 14, 12, 14);

        JPanel optionsPanel = new JPanel();
        optionsPanel.setLayout(new BoxLayout(optionsPanel, BoxLayout.Y_AXIS));
        optionsPanel.setBackground(CafeTheme.BG_CARD);
        CafeTheme.addPadding(optionsPanel, 10, 12, 10, 12);

        List<Runnable> collectSelections = new ArrayList<>();
        List<SelectedOption> chosen = new ArrayList<>();

        for (MenuOptionGroup group : item.getOptionGroups()) {
            JLabel gLabel = new JLabel(group.getName() + (group.isMultiSelect() ? " (Chọn nhiều)" : ""));
            gLabel.setFont(CafeTheme.FONT_BODY_BOLD);
            optionsPanel.add(gLabel);

            JPanel groupBox = new JPanel(new GridLayout(0, 2, 6, 4));
            groupBox.setOpaque(false);
            if (group.isMultiSelect()) {
                for (MenuOption opt : group.getOptions()) {
                    JCheckBox cb = new JCheckBox(opt.getName()
                            + (opt.getExtraPrice() > 0 ? " (+" + FormatUtil.formatVnd(opt.getExtraPrice()) + ")" : ""));
                    cb.setOpaque(false);
                    collectSelections.add(() -> {
                        if (cb.isSelected()) {
                            chosen.add(new SelectedOption(group.getName(), opt.getName(), opt.getExtraPrice()));
                        }
                    });
                    groupBox.add(cb);
                }
            } else {
                ButtonGroup bg = new ButtonGroup();
                List<JRadioButton> radios = new ArrayList<>();
                for (int i = 0; i < group.getOptions().size(); i++) {
                    MenuOption opt = group.getOptions().get(i);
                    JRadioButton rb = new JRadioButton(opt.getName()
                            + (opt.getExtraPrice() > 0 ? " (+" + FormatUtil.formatVnd(opt.getExtraPrice()) + ")" : ""));
                    rb.setOpaque(false);
                    if (i == 0) rb.setSelected(true);
                    bg.add(rb);
                    radios.add(rb);
                    groupBox.add(rb);
                }
                collectSelections.add(() -> {
                    for (int i = 0; i < radios.size(); i++) {
                        if (radios.get(i).isSelected()) {
                            MenuOption opt = group.getOptions().get(i);
                            chosen.add(new SelectedOption(group.getName(), opt.getName(), opt.getExtraPrice()));
                        }
                    }
                });
            }
            optionsPanel.add(groupBox);
            optionsPanel.add(Box.createVerticalStrut(8));
        }

        JPanel qtyNotePanel = new JPanel(new GridLayout(2, 2, 8, 8));
        qtyNotePanel.setOpaque(false);
        JSpinner spQty = new JSpinner(new SpinnerNumberModel(1, 1, 50, 1));
        JTextField txtNote = new JTextField();
        qtyNotePanel.add(new JLabel("Số lượng:"));
        qtyNotePanel.add(spQty);
        qtyNotePanel.add(new JLabel("Ghi chú cho Pha chế:"));
        qtyNotePanel.add(txtNote);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        JButton btnCancel = CafeTheme.secondaryButton("Đóng");
        btnCancel.addActionListener(e -> dialog.dispose());
        JButton btnConfirm = CafeTheme.primaryButton("Thêm vào giỏ");
        btnConfirm.addActionListener(e -> {
            chosen.clear();
            for (Runnable r : collectSelections) {
                r.run();
            }
            int qty = (Integer) spQty.getValue();
            cart.add(new CartEntry(item, qty, new ArrayList<>(chosen), txtNote.getText().trim()));
            refreshCartView();
            dialog.dispose();
        });
        btns.add(btnCancel);
        btns.add(btnConfirm);

        JPanel bottom = new JPanel(new BorderLayout(0, 10));
        bottom.setOpaque(false);
        bottom.add(qtyNotePanel, BorderLayout.NORTH);
        bottom.add(btns, BorderLayout.SOUTH);

        content.add(new JScrollPane(optionsPanel), BorderLayout.CENTER);
        content.add(bottom, BorderLayout.SOUTH);
        dialog.setContentPane(content);
        dialog.setVisible(true);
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

    private void removeSelectedCartItem() {
        int row = cartTable.getSelectedRow();
        if (row >= 0 && row < cart.size()) {
            cart.remove(row);
            refreshCartView();
        }
    }

    private void clearCart() {
        cart.clear();
        pendingRequestId = newRequestId();
        refreshCartView();
    }

    private void submitOrder() {
        if (cart.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Giỏ gọi món đang trống.", "Thông báo", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        List<OrderItemDraft> drafts = new ArrayList<>();
        for (CartEntry c : cart) {
            drafts.add(new OrderItemDraft(c.item.getId(), c.quantity, c.options, c.note));
        }
        CreateOrderRequest req = new CreateOrderRequest(selectedTableId, drafts);
        String reqIdToSend = pendingRequestId;

        context.sendAsync(this, ActionType.CREATE_ORDER, reqIdToSend, req, res -> {
            lastOrderRequestId = reqIdToSend;
            lastOrderPayload = req;
            btnTestDuplicate.setEnabled(true);
            cart.clear();
            pendingRequestId = newRequestId();
            refreshCartView();
            JOptionPane.showMessageDialog(this, res.getMessage(), "Thành công", JOptionPane.INFORMATION_MESSAGE);
        });
    }

    private void replayLastOrderForIdempotencyTest() {
        if (lastOrderRequestId == null || lastOrderPayload == null) {
            return;
        }
        context.sendAsync(this, ActionType.CREATE_ORDER, lastOrderRequestId, lastOrderPayload, res ->
                JOptionPane.showMessageDialog(
                        this,
                        "Kết quả Server trả về:\n"
                                + "• duplicate = " + res.isDuplicate() + "\n"
                                + "• Thông điệp: " + res.getMessage(),
                        "Kiểm chứng chống gửi trùng (Idempotency)",
                        JOptionPane.INFORMATION_MESSAGE));
    }

    private void refreshSelectedTableOrders() {
        CafeStateSnapshot snap = context.getSnapshot();
        if (snap == null) return;

        CafeTable table = snap.getTables().stream()
                .filter(t -> t.getId().equals(selectedTableId)).findFirst().orElse(null);
        if (table == null) return;

        lblSelectedTableHeader.setText(table.getName() + " — " + table.getStatus().getDisplayName());
        btnOpenTable.setEnabled(table.getStatus() == TableStatus.AVAILABLE);
        btnRequestPayment.setEnabled(table.getStatus() == TableStatus.SERVING);

        orderedRefs.clear();
        orderedModel.setRowCount(0);
        long sessionTotal = 0L;

        if (table.getCurrentSessionId() != null) {
            for (Order o : snap.getOrders()) {
                if (o.getSessionId().equals(table.getCurrentSessionId())) {
                    sessionTotal += o.computeActiveTotal();
                    for (OrderItem item : o.getItems()) {
                        orderedRefs.add(new OrderedRowRef(o.getId(), item));
                        String custom = item.getCustomizationSummary();
                        if (!item.getNote().isEmpty()) {
                            custom = (custom.isEmpty() ? "" : custom + " | ") + "*" + item.getNote();
                        }
                        String label = item.getMenuItemName() + (custom.isEmpty() ? "" : " (" + custom + ")");
                        orderedModel.addRow(new Object[]{
                                "#" + o.getRoundNumber(),
                                label,
                                item.getQuantity(),
                                item.getStatus().getDisplayName()
                        });
                    }
                }
            }
        }
        lblSessionTotal.setText("Tổng bàn: " + FormatUtil.formatVnd(sessionTotal));
        btnMarkCleaned.setEnabled(table.getStatus() == TableStatus.CLEANING
                || (table.getStatus() != TableStatus.AVAILABLE && sessionTotal == 0));
    }

    private void handleOpenTable() {
        context.sendAsync(this, ActionType.OPEN_TABLE, newRequestId(), selectedTableId, null);
    }

    private void handleRequestPayment() {
        context.sendAsync(this, ActionType.REQUEST_PAYMENT, newRequestId(), selectedTableId,
                res -> JOptionPane.showMessageDialog(this, res.getMessage(), "Thông báo", JOptionPane.INFORMATION_MESSAGE));
    }

    private void handleMarkCleaned() {
        context.sendAsync(this, ActionType.MARK_TABLE_CLEANED, newRequestId(), selectedTableId, null);
    }

    private void handleMarkServed() {
        int row = orderedTable.getSelectedRow();
        if (row < 0 || row >= orderedRefs.size()) {
            JOptionPane.showMessageDialog(this, "Vui lòng chọn 1 dòng món đã Sẵn sàng để giao.",
                    "Chưa chọn món", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        OrderedRowRef ref = orderedRefs.get(row);
        context.sendAsync(this, ActionType.UPDATE_ITEM_STATUS, newRequestId(),
                new UpdateItemStatusRequest(ref.orderId, ref.item.getId(), OrderItemStatus.SERVED), null);
    }

    private void handleCancelItem() {
        int row = orderedTable.getSelectedRow();
        if (row < 0 || row >= orderedRefs.size()) {
            JOptionPane.showMessageDialog(this, "Vui lòng chọn dòng món cần hủy.",
                    "Chưa chọn món", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        OrderedRowRef ref = orderedRefs.get(row);
        if ((ref.item.getStatus() == OrderItemStatus.IN_PROGRESS || ref.item.getStatus() == OrderItemStatus.READY)
                && !context.hasRole(Role.MANAGER)) {
            JOptionPane.showMessageDialog(this,
                    "Món đang ở trạng thái '" + ref.item.getStatus().getDisplayName()
                            + "' chỉ Quản lý mới được phép hủy (theo quy định phân quyền).",
                    "Không đủ quyền", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String reason = JOptionPane.showInputDialog(this, "Nhập lý do hủy món '" + ref.item.getMenuItemName() + "':");
        if (reason == null || reason.isBlank()) {
            return;
        }
        context.sendAsync(this, ActionType.CANCEL_ORDER_ITEM, newRequestId(),
                new CancelItemRequest(ref.orderId, ref.item.getId(), reason.trim()), null);
    }

    private Map<String, Long> computeSessionTotals(CafeStateSnapshot snap) {
        Map<String, Long> totals = new LinkedHashMap<>();
        for (TableSession s : snap.getActiveSessions()) {
            totals.put(s.getId(), 0L);
        }
        for (Order o : snap.getOrders()) {
            if (totals.containsKey(o.getSessionId())) {
                totals.merge(o.getSessionId(), o.computeActiveTotal(), Long::sum);
            }
        }
        return totals;
    }
}
