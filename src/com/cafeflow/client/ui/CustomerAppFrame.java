package com.cafeflow.client.ui;

import com.cafeflow.client.net.CafeNetworkClient;
import com.cafeflow.client.net.CafeNetworkClient.ClientEventListener;
import com.cafeflow.client.net.MulticastDiscoveryClient;
import com.cafeflow.client.net.MulticastDiscoveryClient.DiscoveredServer;
import com.cafeflow.common.model.CafeTable;
import com.cafeflow.common.model.CustomerTableSnapshot;
import com.cafeflow.common.model.MenuCategory;
import com.cafeflow.common.model.MenuItem;
import com.cafeflow.common.model.Order;
import com.cafeflow.common.model.OrderItem;
import com.cafeflow.common.model.OrderItemStatus;
import com.cafeflow.common.model.SelectedOption;
import com.cafeflow.common.model.TableStatus;
import com.cafeflow.common.protocol.ActionType;
import com.cafeflow.common.protocol.NetworkConstants;
import com.cafeflow.common.protocol.ProtocolPayloads.CreateOrderRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.CustomerCallStaffRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.CustomerJoinResult;
import com.cafeflow.common.protocol.ProtocolPayloads.OrderItemDraft;
import com.cafeflow.common.protocol.PushEventPacket;
import com.cafeflow.common.protocol.ResponsePacket;
import com.cafeflow.common.util.FormatUtil;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Ứng dụng giao diện riêng cho Khách hàng tự chọn bàn và đặt món.
 * Không chứa bất kỳ nghiệp vụ hay thông tin kỹ thuật của nhân viên/admin.
 */
public class CustomerAppFrame extends JFrame implements ClientEventListener {
    private static final String CARD_SELECT_TABLE = "SELECT_TABLE";
    private static final String CARD_ORDER_MENU = "ORDER_MENU";

    private static class CartEntry {
        final MenuItem item;
        int quantity;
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
    private final String kioskDeviceId = "KIOSK-" + UUID.randomUUID();
    private String serverHost;
    private int serverPort;

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel rootCards = new JPanel(cardLayout);

    // Table Select Screen
    private String selectedArea = "Tất cả";
    private List<CafeTable> publicTables = new ArrayList<>();
    private final JPanel selectAreaBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
    private final JPanel selectTableGrid = new JPanel(new GridLayout(0, 3, 14, 14));
    private final JLabel lblSelectStatus = CafeTheme.createBadge("Đang kết nối máy chủ...", CafeTheme.AMBER_FG, CafeTheme.AMBER_BG, true);

    // Order Screen
    private CustomerTableSnapshot snapshot;
    private String selectedCategoryId = "ALL";
    private final JLabel lblHeaderTitle = new JLabel("CAFÉFLOW - GỌI MÓN TẠI BÀN");
    private final JLabel lblHeaderSub = new JLabel("Chọn đồ uống và bánh ngọt yêu thích");
    private final JLabel lblOrderTableBadge = CafeTheme.createBadge("Bàn trống", CafeTheme.GREEN_FG, CafeTheme.GREEN_BG);
    private final JLabel lblOrderConnBadge = CafeTheme.createBadge("Sẵn sàng", CafeTheme.GREEN_FG, CafeTheme.GREEN_BG, true);

    private final JPanel categoryBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
    private final JTextField txtSearch = CafeTheme.createStyledInput("", 18);
    private final JPanel menuGridPanel = new JPanel(new GridLayout(0, 2, 12, 12));

    private final List<CartEntry> cart = new ArrayList<>();
    private String pendingRequestId = newRequestId();
    private final JPanel cartItemsPanel = new JPanel();
    private final JLabel lblCartTotal = new JLabel("Tổng giỏ: 0 đ");
    private final JButton btnSubmitOrder = CafeTheme.caramelButton("Gửi đơn gọi món");

    private final JPanel orderedItemsPanel = new JPanel();
    private final JLabel lblSessionTotal = new JLabel("Tổng đã gọi: 0 đ");
    private final JButton btnCallBill = CafeTheme.primaryButton("Gọi nhân viên thanh toán");

    public CustomerAppFrame(String initialHost, int initialTcpPort, String autoJoinTableCode) {
        this(new CafeNetworkClient(), initialHost, initialTcpPort, null, autoJoinTableCode);
    }

    public CustomerAppFrame(
            CafeNetworkClient existingClient,
            String host,
            int tcpPort,
            CustomerTableSnapshot preloadedSnapshot,
            String autoJoinTableCode) {
        super("CaféFlow - Tự Đặt Món Tại Bàn");
        this.netClient = existingClient;
        this.serverHost = host;
        this.serverPort = tcpPort;

        this.netClient.setAutoReconnectEnabled(true);
        this.netClient.setListener(this);

        setSize(1240, 790);
        setMinimumSize(new Dimension(1020, 680));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                netClient.disconnect();
                dispose();
                System.exit(0);
            }
        });

        rootCards.setBackground(CafeTheme.BG_CREAM);
        rootCards.add(buildTableSelectScreen(), CARD_SELECT_TABLE);
        rootCards.add(buildOrderScreen(), CARD_ORDER_MENU);
        setContentPane(rootCards);

        if (preloadedSnapshot != null) {
            applySnapshot(preloadedSnapshot);
            cardLayout.show(rootCards, CARD_ORDER_MENU);
        } else {
            cardLayout.show(rootCards, CARD_SELECT_TABLE);
            connectAndLoadTablesAsync(autoJoinTableCode);
        }
    }

    private JPanel buildTableSelectScreen() {
        JPanel screen = new JPanel(new BorderLayout(0, 16));
        screen.setBackground(CafeTheme.BG_CREAM);

        // Hero Header
        JPanel header = new JPanel(new BorderLayout(12, 8));
        header.setBackground(CafeTheme.BG_SIDEBAR);
        header.setBorder(BorderFactory.createEmptyBorder(20, 26, 20, 26));

        JPanel titles = new JPanel(new GridLayout(2, 1, 2, 4));
        titles.setOpaque(false);
        JLabel heroTitle = new JLabel("CaféFlow");
        heroTitle.setFont(CafeTheme.FONT_HERO);
        heroTitle.setForeground(Color.WHITE);
        JLabel heroSub = new JLabel("Chọn bàn đang ngồi để xem thực đơn và gọi món tại chỗ");
        heroSub.setFont(CafeTheme.FONT_SECTION);
        heroSub.setForeground(new Color(205, 198, 190));
        titles.add(heroTitle);
        titles.add(heroSub);

        JPanel rightActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 8));
        rightActions.setOpaque(false);
        JButton btnReload = CafeTheme.caramelButton("Làm mới bàn");
        btnReload.addActionListener(e -> connectAndLoadTablesAsync(null));
        JButton btnConnSettings = CafeTheme.ghostDarkButton("Cài đặt máy chủ");
        btnConnSettings.addActionListener(e -> openServerSettingsDialog());
        rightActions.add(lblSelectStatus);
        rightActions.add(btnReload);
        rightActions.add(btnConnSettings);

        header.add(titles, BorderLayout.CENTER);
        header.add(rightActions, BorderLayout.EAST);

        // Body
        JPanel body = new JPanel(new BorderLayout(0, 14));
        body.setOpaque(false);
        CafeTheme.addPadding(body, 6, 24, 24, 24);

        JPanel filterCard = CafeTheme.createCardPanel();
        filterCard.setLayout(new BorderLayout(12, 0));
        JLabel lblAreaTitle = new JLabel("Chọn khu vực ngồi:");
        lblAreaTitle.setFont(CafeTheme.FONT_SECTION);
        lblAreaTitle.setForeground(CafeTheme.ACCENT_ESPRESSO);
        filterCard.add(lblAreaTitle, BorderLayout.WEST);
        selectAreaBar.setOpaque(false);
        filterCard.add(selectAreaBar, BorderLayout.CENTER);
        refreshSelectAreaBar();

        selectTableGrid.setBackground(CafeTheme.BG_CREAM);
        JScrollPane gridScroll = new JScrollPane(selectTableGrid);
        CafeTheme.styleScrollPane(gridScroll);
        gridScroll.getViewport().setBackground(CafeTheme.BG_CREAM);

        body.add(filterCard, BorderLayout.NORTH);
        body.add(gridScroll, BorderLayout.CENTER);

        screen.add(header, BorderLayout.NORTH);
        screen.add(body, BorderLayout.CENTER);
        return screen;
    }

    private JPanel buildOrderScreen() {
        JPanel screen = new JPanel(new BorderLayout(0, 12));
        screen.setBackground(CafeTheme.BG_CREAM);

        // Top Bar
        JPanel header = new JPanel(new BorderLayout(12, 8));
        header.setBackground(CafeTheme.BG_SIDEBAR);
        header.setBorder(BorderFactory.createEmptyBorder(14, 20, 14, 20));

        JPanel titleBox = new JPanel(new GridLayout(2, 1, 2, 2));
        titleBox.setOpaque(false);
        lblHeaderTitle.setFont(CafeTheme.FONT_TITLE);
        lblHeaderTitle.setForeground(Color.WHITE);
        lblHeaderSub.setFont(CafeTheme.FONT_SMALL);
        lblHeaderSub.setForeground(new Color(235, 220, 204));
        titleBox.add(lblHeaderTitle);
        titleBox.add(lblHeaderSub);

        JPanel rightBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        rightBar.setOpaque(false);
        JButton btnCallStaff = CafeTheme.caramelButton("Gọi nhân viên");
        btnCallStaff.addActionListener(e -> openCallStaffDialog());
        JButton btnRefresh = CafeTheme.ghostDarkButton("Làm mới");
        btnRefresh.addActionListener(e -> syncCustomerAsync());
        JButton btnSwitchTable = CafeTheme.ghostDarkButton("Đổi bàn");
        btnSwitchTable.addActionListener(e -> returnToTableSelection());
        rightBar.add(lblOrderTableBadge);
        rightBar.add(lblOrderConnBadge);
        rightBar.add(btnCallStaff);
        rightBar.add(btnRefresh);
        rightBar.add(btnSwitchTable);

        header.add(titleBox, BorderLayout.CENTER);
        header.add(rightBar, BorderLayout.EAST);

        // Main Split: Menu Cards (Left) + Order Cart & Status (Right)
        JPanel menuContainer = CafeTheme.createCardPanel();
        menuContainer.setLayout(new BorderLayout(0, 12));

        JPanel menuTop = new JPanel(new BorderLayout(10, 8));
        menuTop.setOpaque(false);
        JPanel headRow = new JPanel(new BorderLayout(10, 0));
        headRow.setOpaque(false);
        JLabel mTitle = new JLabel("Thực đơn hôm nay");
        mTitle.setFont(CafeTheme.FONT_TITLE);
        mTitle.setForeground(CafeTheme.ACCENT_ESPRESSO);
        JPanel searchBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        searchBox.setOpaque(false);
        searchBox.add(new JLabel("Tìm kiếm:"));
        searchBox.add(txtSearch);
        headRow.add(mTitle, BorderLayout.WEST);
        headRow.add(searchBox, BorderLayout.EAST);

        categoryBar.setOpaque(false);
        menuTop.add(headRow, BorderLayout.NORTH);
        menuTop.add(categoryBar, BorderLayout.SOUTH);

        txtSearch.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { refreshMenu(); }
            @Override public void removeUpdate(DocumentEvent e) { refreshMenu(); }
            @Override public void changedUpdate(DocumentEvent e) { refreshMenu(); }
        });

        JPanel gridWrap = new JPanel(new BorderLayout());
        gridWrap.setBackground(Color.WHITE);
        gridWrap.add(menuGridPanel, BorderLayout.NORTH);
        menuGridPanel.setBackground(Color.WHITE);
        JScrollPane menuScroll = new JScrollPane(gridWrap);
        CafeTheme.styleScrollPane(menuScroll);

        menuContainer.add(menuTop, BorderLayout.NORTH);
        menuContainer.add(menuScroll, BorderLayout.CENTER);

        // Right Column: Cart (top) + Ordered tracking (bottom)
        JPanel cartCard = CafeTheme.createCardPanel();
        cartCard.setLayout(new BorderLayout(0, 8));

        JPanel cartHead = new JPanel(new BorderLayout());
        cartHead.setOpaque(false);
        JLabel cTitle = new JLabel("Món bạn đang chọn");
        cTitle.setFont(CafeTheme.FONT_SECTION);
        cTitle.setForeground(CafeTheme.ACCENT_ESPRESSO);
        JButton btnClearCart = CafeTheme.secondaryButton("Xóa hết");
        btnClearCart.addActionListener(e -> {
            cart.clear();
            pendingRequestId = newRequestId();
            refreshCartView();
        });
        cartHead.add(cTitle, BorderLayout.WEST);
        cartHead.add(btnClearCart, BorderLayout.EAST);

        cartItemsPanel.setLayout(new BoxLayout(cartItemsPanel, BoxLayout.Y_AXIS));
        cartItemsPanel.setBackground(Color.WHITE);
        JScrollPane cartScroll = new JScrollPane(cartItemsPanel);
        CafeTheme.styleScrollPane(cartScroll);

        JPanel cartFoot = new JPanel(new BorderLayout(8, 8));
        cartFoot.setOpaque(false);
        lblCartTotal.setFont(CafeTheme.FONT_SECTION);
        lblCartTotal.setForeground(CafeTheme.ACCENT_ESPRESSO);
        btnSubmitOrder.setPreferredSize(new Dimension(200, 42));
        btnSubmitOrder.addActionListener(e -> submitCustomerOrder());
        cartFoot.add(lblCartTotal, BorderLayout.NORTH);
        cartFoot.add(btnSubmitOrder, BorderLayout.SOUTH);

        cartCard.add(cartHead, BorderLayout.NORTH);
        cartCard.add(cartScroll, BorderLayout.CENTER);
        cartCard.add(cartFoot, BorderLayout.SOUTH);

        // Ordered tracking card
        JPanel trackCard = CafeTheme.createCardPanel();
        trackCard.setLayout(new BorderLayout(0, 8));
        JPanel trackHead = new JPanel(new BorderLayout());
        trackHead.setOpaque(false);
        JLabel tTitle = new JLabel("Món đã gọi & Trạng thái");
        tTitle.setFont(CafeTheme.FONT_SECTION);
        tTitle.setForeground(CafeTheme.ACCENT_ESPRESSO);
        lblSessionTotal.setFont(CafeTheme.FONT_BODY_BOLD);
        lblSessionTotal.setForeground(CafeTheme.ACCENT_CARAMEL);
        trackHead.add(tTitle, BorderLayout.WEST);
        trackHead.add(lblSessionTotal, BorderLayout.EAST);

        orderedItemsPanel.setLayout(new BoxLayout(orderedItemsPanel, BoxLayout.Y_AXIS));
        orderedItemsPanel.setBackground(Color.WHITE);
        JScrollPane trackScroll = new JScrollPane(orderedItemsPanel);
        CafeTheme.styleScrollPane(trackScroll);

        btnCallBill.setPreferredSize(new Dimension(200, 40));
        btnCallBill.addActionListener(e -> requestPayment());

        trackCard.add(trackHead, BorderLayout.NORTH);
        trackCard.add(trackScroll, BorderLayout.CENTER);
        trackCard.add(btnCallBill, BorderLayout.SOUTH);

        JSplitPane rightSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, cartCard, trackCard);
        rightSplit.setResizeWeight(0.47);
        rightSplit.setDividerSize(8);
        rightSplit.setBorder(null);
        rightSplit.setPreferredSize(new Dimension(430, 0));

        JSplitPane mainSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, menuContainer, rightSplit);
        mainSplit.setResizeWeight(0.60);
        mainSplit.setDividerSize(10);
        mainSplit.setBorder(null);
        CafeTheme.addPadding(mainSplit, 0, 14, 14, 14);

        screen.add(header, BorderLayout.NORTH);
        screen.add(mainSplit, BorderLayout.CENTER);
        refreshCartView();
        return screen;
    }

    private void refreshSelectAreaBar() {
        selectAreaBar.removeAll();
        for (String area : new String[]{"Tất cả", "Tầng trệt", "Sân vườn", "Tầng lầu"}) {
            boolean active = area.equals(selectedArea);
            JButton btn = active ? CafeTheme.primaryButton(area) : CafeTheme.secondaryButton(area);
            btn.addActionListener(e -> {
                selectedArea = area;
                refreshSelectAreaBar();
                renderSelectTableGrid();
            });
            selectAreaBar.add(btn);
        }
        selectAreaBar.revalidate();
        selectAreaBar.repaint();
    }

    private void renderSelectTableGrid() {
        selectTableGrid.removeAll();
        for (CafeTable t : publicTables) {
            if (!"Tất cả".equals(selectedArea) && !t.getArea().equals(selectedArea)) {
                continue;
            }
            boolean cleaning = t.getStatus() == TableStatus.CLEANING;
            boolean lockedOther = t.isQrLocked();
            boolean blocked = cleaning || lockedOther;
            JPanel card = new CafeTheme.RoundedPanel(14,
                    blocked ? new Color(242, 240, 236) : Color.WHITE,
                    CafeTheme.BORDER_WARM);
            card.setLayout(new BorderLayout(8, 10));
            card.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

            JPanel top = new JPanel(new BorderLayout());
            top.setOpaque(false);
            JLabel lblName = new JLabel(t.getName());
            lblName.setFont(CafeTheme.FONT_TITLE);
            lblName.setForeground(blocked ? CafeTheme.TEXT_MUTED : CafeTheme.ACCENT_ESPRESSO);
            JLabel lblCode = new JLabel(t.getArea());
            lblCode.setFont(CafeTheme.FONT_SMALL);
            lblCode.setForeground(CafeTheme.TEXT_MUTED);
            top.add(lblName, BorderLayout.WEST);
            top.add(lblCode, BorderLayout.EAST);

            JLabel lblMeta = new JLabel(t.getSeats() + " chỗ ngồi");
            lblMeta.setFont(CafeTheme.FONT_BODY);
            lblMeta.setForeground(CafeTheme.TEXT_MUTED);

            String friendlyStatus = lockedOther
                    ? "Đang gọi món trên máy khác"
                    : switch (t.getStatus()) {
                        case AVAILABLE -> "Bàn trống";
                        case SERVING -> "Đang phục vụ";
                        case WAITING_PAYMENT -> "Chờ thanh toán";
                        case CLEANING -> "Đang dọn bàn";
                    };
            JLabel statusBadge = CafeTheme.createBadge(
                    friendlyStatus,
                    lockedOther ? CafeTheme.RED_FG : CafeTheme.tableForeground(t.getStatus()),
                    lockedOther ? CafeTheme.RED_BG : CafeTheme.tableBackground(t.getStatus()),
                    true);

            JPanel bottom = new JPanel(new BorderLayout(6, 0));
            bottom.setOpaque(false);
            bottom.add(statusBadge, BorderLayout.WEST);
            if (!blocked) {
                JLabel actionHint = new JLabel("Chọn bàn");
                actionHint.setFont(CafeTheme.FONT_SMALL_BOLD);
                actionHint.setForeground(CafeTheme.ACCENT_CARAMEL);
                bottom.add(actionHint, BorderLayout.EAST);
                card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                card.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        joinTableAsync(t.getCode());
                    }
                });
            }

            card.add(top, BorderLayout.NORTH);
            card.add(lblMeta, BorderLayout.CENTER);
            card.add(bottom, BorderLayout.SOUTH);
            selectTableGrid.add(card);
        }
        selectTableGrid.revalidate();
        selectTableGrid.repaint();
    }

    private void connectAndLoadTablesAsync(String autoJoinTableCode) {
        lblSelectStatus.setText("Đang kết nối quán...");
        lblSelectStatus.setForeground(CafeTheme.AMBER_FG);
        lblSelectStatus.setBackground(CafeTheme.AMBER_BG);

        new SwingWorker<List<CafeTable>, Void>() {
            @Override
            protected List<CafeTable> doInBackground() throws Exception {
                try {
                    return netClient.fetchPublicTables(serverHost, serverPort);
                } catch (Exception firstErr) {
                    DiscoveredServer found = MulticastDiscoveryClient.discoverServer(
                            NetworkConstants.DEFAULT_MULTICAST_GROUP,
                            NetworkConstants.DEFAULT_MULTICAST_PORT,
                            2000);
                    if (found != null) {
                        serverHost = found.host;
                        serverPort = found.tcpPort;
                        return netClient.fetchPublicTables(serverHost, serverPort);
                    }
                    throw firstErr;
                }
            }

            @Override
            protected void done() {
                try {
                    publicTables = get();
                    lblSelectStatus.setText("Đã kết nối quầy quán");
                    lblSelectStatus.setForeground(CafeTheme.GREEN_FG);
                    lblSelectStatus.setBackground(CafeTheme.GREEN_BG);
                    renderSelectTableGrid();
                    if (autoJoinTableCode != null && !autoJoinTableCode.isBlank()) {
                        joinTableAsync(autoJoinTableCode);
                    }
                } catch (Exception ex) {
                    lblSelectStatus.setText("Chưa kết nối được máy chủ");
                    lblSelectStatus.setForeground(CafeTheme.RED_FG);
                    lblSelectStatus.setBackground(CafeTheme.RED_BG);
                }
            }
        }.execute();
    }

    private void joinTableAsync(String tableCode) {
        new SwingWorker<CustomerJoinResult, Void>() {
            @Override
            protected CustomerJoinResult doInBackground() throws Exception {
                if (!netClient.isConnected()) {
                    return netClient.connectAsCustomer(serverHost, serverPort, tableCode, null, kioskDeviceId, "Màn hình tại bàn");
                }
                return netClient.joinTableOnExistingConnection(tableCode, null, kioskDeviceId, "Màn hình tại bàn");
            }

            @Override
            protected void done() {
                try {
                    CustomerJoinResult res = get();
                    cart.clear();
                    pendingRequestId = newRequestId();
                    refreshCartView();
                    applySnapshot(res.customerSnapshot);
                    cardLayout.show(rootCards, CARD_ORDER_MENU);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(CustomerAppFrame.this,
                            "Không thể chọn bàn: " + cause.getMessage(),
                            "Thông báo", JOptionPane.WARNING_MESSAGE);
                    connectAndLoadTablesAsync(null);
                }
            }
        }.execute();
    }

    private void returnToTableSelection() {
        if (!cart.isEmpty()) {
            int ans = JOptionPane.showConfirmDialog(this,
                    "Bạn vẫn còn món trong giỏ chưa gửi. Bạn chắc chắn muốn đổi bàn?",
                    "Xác nhận đổi bàn", JOptionPane.YES_NO_OPTION);
            if (ans != JOptionPane.YES_OPTION) return;
        }
        cart.clear();
        refreshCartView();
        cardLayout.show(rootCards, CARD_SELECT_TABLE);
        connectAndLoadTablesAsync(null);
    }

    private void openServerSettingsDialog() {
        JDialog dlg = new JDialog(this, "Cài đặt kết nối máy chủ", true);
        dlg.setSize(380, 220);
        dlg.setLocationRelativeTo(this);
        JPanel p = new JPanel(new BorderLayout(10, 10));
        CafeTheme.addPadding(p, 14, 16, 14, 16);

        JTextField txtIp = CafeTheme.createStyledInput(serverHost, 16);
        JTextField txtPort = CafeTheme.createStyledInput(String.valueOf(serverPort), 8);
        JPanel form = new JPanel(new GridLayout(2, 2, 8, 10));
        form.setOpaque(false);
        form.add(new JLabel("Địa chỉ máy chủ (IP):"));
        form.add(txtIp);
        form.add(new JLabel("Cổng kết nối:"));
        form.add(txtPort);

        JButton btnOk = CafeTheme.primaryButton("Lưu & Kết nối lại");
        btnOk.addActionListener(e -> {
            try {
                serverHost = txtIp.getText().trim();
                serverPort = Integer.parseInt(txtPort.getText().trim());
                dlg.dispose();
                connectAndLoadTablesAsync(null);
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(dlg, "Cổng phải là số nguyên.");
            }
        });
        p.add(form, BorderLayout.CENTER);
        p.add(btnOk, BorderLayout.SOUTH);
        dlg.setContentPane(p);
        dlg.setVisible(true);
    }

    private void applySnapshot(CustomerTableSnapshot snap) {
        if (snap == null) return;
        this.snapshot = snap;
        CafeTable t = snap.getTable();
        lblHeaderTitle.setText("CaféFlow  ·  " + t.getName());
        lblHeaderSub.setText(t.getArea() + " · " + t.getSeats() + " chỗ ngồi");

        String tblText = switch (t.getStatus()) {
            case AVAILABLE -> "Bàn trống";
            case SERVING -> "Đang phục vụ";
            case WAITING_PAYMENT -> "Chờ thanh toán";
            case CLEANING -> "Đang dọn bàn";
        };
        lblOrderTableBadge.setText(tblText);
        lblOrderTableBadge.setForeground(CafeTheme.tableForeground(t.getStatus()));
        lblOrderTableBadge.setBackground(CafeTheme.tableBackground(t.getStatus()));

        refreshCategoryBar();
        refreshMenu();
        refreshOrderedItems();
    }

    private void refreshCategoryBar() {
        categoryBar.removeAll();
        JButton allBtn = "ALL".equals(selectedCategoryId)
                ? CafeTheme.primaryButton("Tất cả")
                : CafeTheme.secondaryButton("Tất cả");
        allBtn.addActionListener(e -> {
            selectedCategoryId = "ALL";
            refreshCategoryBar();
            refreshMenu();
        });
        categoryBar.add(allBtn);

        for (MenuCategory cat : snapshot.getCategories()) {
            boolean active = cat.getId().equals(selectedCategoryId);
            JButton btn = active ? CafeTheme.primaryButton(cat.getName()) : CafeTheme.secondaryButton(cat.getName());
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
        if (snapshot == null) return;
        String keyword = txtSearch.getText().trim().toLowerCase();
        menuGridPanel.removeAll();

        for (MenuItem item : snapshot.getMenuItems()) {
            if (!"ALL".equals(selectedCategoryId) && !item.getCategoryId().equals(selectedCategoryId)) {
                continue;
            }
            if (!keyword.isEmpty() && !item.getName().toLowerCase().contains(keyword)) {
                continue;
            }
            JPanel card = new CafeTheme.RoundedPanel(12,
                    item.isAvailable() ? Color.WHITE : new Color(246, 243, 240),
                    CafeTheme.BORDER_WARM);
            card.setLayout(new BorderLayout(10, 8));
            card.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

            JLabel icon = new JLabel(CafeTheme.categoryIcon(item.getCategoryId()));
            JPanel textBox = new JPanel(new GridLayout(2, 1, 2, 2));
            textBox.setOpaque(false);
            JLabel nameLbl = new JLabel(item.getName());
            nameLbl.setFont(CafeTheme.FONT_BODY_BOLD);
            nameLbl.setForeground(CafeTheme.ACCENT_ESPRESSO);
            JLabel descLbl = new JLabel(item.getDescription());
            descLbl.setFont(CafeTheme.FONT_SMALL);
            descLbl.setForeground(CafeTheme.TEXT_MUTED);
            textBox.add(nameLbl);
            textBox.add(descLbl);

            JPanel topPart = new JPanel(new BorderLayout(10, 0));
            topPart.setOpaque(false);
            topPart.add(icon, BorderLayout.WEST);
            topPart.add(textBox, BorderLayout.CENTER);

            JPanel bottomPart = new JPanel(new BorderLayout(8, 0));
            bottomPart.setOpaque(false);
            JLabel priceLbl = new JLabel(FormatUtil.formatVnd(item.getPrice()));
            priceLbl.setFont(CafeTheme.FONT_SECTION);
            priceLbl.setForeground(CafeTheme.ACCENT_CARAMEL);
            bottomPart.add(priceLbl, BorderLayout.WEST);

            if (item.isAvailable()) {
                JButton btnAdd = CafeTheme.caramelButton("+ Chọn");
                btnAdd.addActionListener(e -> openOptionPicker(item));
                bottomPart.add(btnAdd, BorderLayout.EAST);
                card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                card.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        openOptionPicker(item);
                    }
                });
            } else {
                bottomPart.add(CafeTheme.createBadge("Tạm hết", CafeTheme.RED_FG, CafeTheme.RED_BG), BorderLayout.EAST);
            }

            card.add(topPart, BorderLayout.CENTER);
            card.add(bottomPart, BorderLayout.SOUTH);
            menuGridPanel.add(card);
        }
        menuGridPanel.revalidate();
        menuGridPanel.repaint();
    }

    private void openOptionPicker(MenuItem item) {
        MenuOptionDialog.Result res = MenuOptionDialog.show(this, item);
        if (res != null) {
            cart.add(new CartEntry(item, res.quantity, res.selectedOptions, res.note));
            refreshCartView();
        }
    }

    private void refreshCartView() {
        cartItemsPanel.removeAll();
        long total = 0L;

        if (cart.isEmpty()) {
            JLabel empty = new JLabel("Chưa có món nào. Hãy chọn món bên trái nhé!");
            empty.setFont(CafeTheme.FONT_BODY);
            empty.setForeground(CafeTheme.TEXT_MUTED);
            empty.setBorder(BorderFactory.createEmptyBorder(24, 12, 24, 12));
            cartItemsPanel.add(empty);
        } else {
            for (int i = 0; i < cart.size(); i++) {
                final int idx = i;
                CartEntry entry = cart.get(i);
                total += entry.lineTotal();

                JPanel row = new CafeTheme.RoundedPanel(10, new Color(252, 249, 245), CafeTheme.BORDER_WARM);
                row.setLayout(new BorderLayout(8, 4));
                row.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
                row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 84));

                JPanel info = new JPanel(new GridLayout(2, 1, 2, 2));
                info.setOpaque(false);
                JLabel nameLbl = new JLabel(entry.item.getName() + " - " + FormatUtil.formatVnd(entry.lineTotal()));
                nameLbl.setFont(CafeTheme.FONT_BODY_BOLD);
                StringBuilder detail = new StringBuilder();
                for (SelectedOption opt : entry.options) {
                    if (!detail.isEmpty()) detail.append(", ");
                    detail.append(opt.getOptionName());
                }
                if (!entry.note.isEmpty()) {
                    if (!detail.isEmpty()) detail.append(" | ");
                    detail.append("Ghi chú: ").append(entry.note);
                }
                JLabel optLbl = new JLabel(detail.isEmpty() ? "Mặc định" : detail.toString());
                optLbl.setFont(CafeTheme.FONT_SMALL);
                optLbl.setForeground(CafeTheme.TEXT_MUTED);
                info.add(nameLbl);
                info.add(optLbl);

                JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 4));
                controls.setOpaque(false);
                JButton btnMinus = CafeTheme.secondaryButton("-");
                btnMinus.setBorder(BorderFactory.createEmptyBorder(4, 9, 4, 9));
                btnMinus.addActionListener(e -> {
                    if (entry.quantity > 1) {
                        entry.quantity--;
                    } else {
                        cart.remove(idx);
                    }
                    refreshCartView();
                });
                JLabel qtyLbl = new JLabel(String.valueOf(entry.quantity));
                qtyLbl.setFont(CafeTheme.FONT_BODY_BOLD);
                JButton btnPlus = CafeTheme.secondaryButton("+");
                btnPlus.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
                btnPlus.addActionListener(e -> {
                    entry.quantity++;
                    refreshCartView();
                });
                JButton btnDel = CafeTheme.dangerButton("Xóa");
                btnDel.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
                btnDel.addActionListener(e -> {
                    cart.remove(idx);
                    refreshCartView();
                });
                controls.add(btnMinus);
                controls.add(qtyLbl);
                controls.add(btnPlus);
                controls.add(btnDel);

                row.add(info, BorderLayout.CENTER);
                row.add(controls, BorderLayout.EAST);
                cartItemsPanel.add(row);
                cartItemsPanel.add(Box.createVerticalStrut(6));
            }
        }
        lblCartTotal.setText("Tổng món đang chọn: " + FormatUtil.formatVnd(total));
        btnSubmitOrder.setEnabled(!cart.isEmpty());
        cartItemsPanel.revalidate();
        cartItemsPanel.repaint();
    }

    private void refreshOrderedItems() {
        orderedItemsPanel.removeAll();
        long total = 0L;
        int count = 0;

        for (Order o : snapshot.getTableOrders()) {
            total += o.computeActiveTotal();
            for (OrderItem item : o.getItems()) {
                count++;
                JPanel row = new CafeTheme.RoundedPanel(10, Color.WHITE, CafeTheme.BORDER_WARM);
                row.setLayout(new BorderLayout(8, 4));
                row.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
                row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 66));

                JPanel info = new JPanel(new GridLayout(2, 1, 2, 2));
                info.setOpaque(false);
                JLabel nameLbl = new JLabel("Lượt " + o.getRoundNumber() + ": "
                        + item.getMenuItemName() + " x" + item.getQuantity()
                        + " (" + FormatUtil.formatVnd(item.getActiveLineTotal()) + ")");
                nameLbl.setFont(CafeTheme.FONT_BODY_BOLD);
                String detail = item.getCustomizationSummary()
                        + (item.getNote().isEmpty() ? "" : " | " + item.getNote());
                JLabel subLbl = new JLabel(detail.isEmpty() ? "Tiêu chuẩn" : detail);
                subLbl.setFont(CafeTheme.FONT_SMALL);
                subLbl.setForeground(CafeTheme.TEXT_MUTED);
                info.add(nameLbl);
                info.add(subLbl);

                String friendlyStatus = switch (item.getStatus()) {
                    case NEW -> "Đã gửi quầy";
                    case IN_PROGRESS -> "Đang pha chế";
                    case READY -> "Đã pha xong";
                    case SERVED -> "Đã phục vụ";
                    case CANCELLED -> "Đã hủy";
                };
                JLabel stBadge = CafeTheme.createBadge(
                        friendlyStatus,
                        CafeTheme.itemStatusForeground(item.getStatus()),
                        CafeTheme.itemStatusBackground(item.getStatus()),
                        true);

                row.add(info, BorderLayout.CENTER);
                row.add(stBadge, BorderLayout.EAST);
                orderedItemsPanel.add(row);
                orderedItemsPanel.add(Box.createVerticalStrut(6));
            }
        }

        if (count == 0) {
            JLabel none = new JLabel("Bạn chưa gọi món nào trong lượt ngồi này.");
            none.setFont(CafeTheme.FONT_BODY);
            none.setForeground(CafeTheme.TEXT_MUTED);
            none.setBorder(BorderFactory.createEmptyBorder(18, 12, 18, 12));
            orderedItemsPanel.add(none);
        }

        lblSessionTotal.setText("Tổng tạm tính: " + FormatUtil.formatVnd(total));
        btnCallBill.setEnabled(total > 0 && snapshot.getTable().getStatus() == TableStatus.SERVING);
        orderedItemsPanel.revalidate();
        orderedItemsPanel.repaint();
    }

    private void submitCustomerOrder() {
        if (cart.isEmpty() || snapshot == null) return;
        List<OrderItemDraft> drafts = new ArrayList<>();
        for (CartEntry c : cart) {
            drafts.add(new OrderItemDraft(c.item.getId(), c.quantity, c.options, c.note));
        }
        CreateOrderRequest req = new CreateOrderRequest(snapshot.getTable().getId(), drafts);
        String reqId = pendingRequestId;
        btnSubmitOrder.setEnabled(false);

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
                        btnSubmitOrder.setEnabled(true);
                        JOptionPane.showMessageDialog(CustomerAppFrame.this, res.getMessage(),
                                "Không thể đặt món", JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                    cart.clear();
                    pendingRequestId = newRequestId();
                    refreshCartView();
                    applySnapshot(snapshot);
                    JOptionPane.showMessageDialog(CustomerAppFrame.this,
                            "Đặt món thành công! Quầy pha chế đang chuẩn bị đồ uống cho bạn.",
                            "Đã nhận đơn", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    btnSubmitOrder.setEnabled(true);
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(CustomerAppFrame.this,
                            "Kết nối đang gián đoạn, vui lòng thử lại: " + cause.getMessage(),
                            "Thông báo", JOptionPane.WARNING_MESSAGE);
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
                        JOptionPane.showMessageDialog(CustomerAppFrame.this, res.getMessage(),
                                "Thông báo", JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                    applySnapshot(snapshot);
                    JOptionPane.showMessageDialog(CustomerAppFrame.this,
                            "Đã báo thu ngân thanh toán cho " + snapshot.getTable().getName()
                                    + ". Nhân viên sẽ đến hỗ trợ ngay!",
                            "Đã gửi yêu cầu", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(CustomerAppFrame.this,
                            "Không thể gửi yêu cầu lúc này: " + ex.getMessage(),
                            "Thông báo", JOptionPane.WARNING_MESSAGE);
                }
            }
        }.execute();
    }

    private void openCallStaffDialog() {
        if (snapshot == null) return;
        String[] reasons = {"Xin thêm đá", "Xin khăn giấy", "Hỏi mật khẩu Wi-Fi", "Nhờ nhân viên tới bàn"};
        String chosen = (String) JOptionPane.showInputDialog(
                this,
                "Chọn nội dung cần nhân viên hỗ trợ tại " + snapshot.getTable().getName() + ":",
                "Gọi nhân viên",
                JOptionPane.PLAIN_MESSAGE,
                null,
                reasons,
                reasons[0]);
        if (chosen == null || chosen.isBlank()) {
            return;
        }
        new SwingWorker<ResponsePacket, Void>() {
            @Override
            protected ResponsePacket doInBackground() throws Exception {
                ResponsePacket res = netClient.send(
                        ActionType.CUSTOMER_CALL_STAFF, newRequestId(), new CustomerCallStaffRequest(chosen));
                if (res.isSuccess()) {
                    snapshot = netClient.syncCustomerTable();
                }
                return res;
            }

            @Override
            protected void done() {
                try {
                    ResponsePacket res = get();
                    if (res.isSuccess()) {
                        applySnapshot(snapshot);
                        JOptionPane.showMessageDialog(CustomerAppFrame.this,
                                "Đã báo nhân viên: " + chosen,
                                "Đã gửi yêu cầu", JOptionPane.INFORMATION_MESSAGE);
                    } else {
                        JOptionPane.showMessageDialog(CustomerAppFrame.this,
                                res.getMessage(), "Thông báo", JOptionPane.WARNING_MESSAGE);
                    }
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(CustomerAppFrame.this,
                            "Không gửi được yêu cầu: " + ex.getMessage(),
                            "Thông báo", JOptionPane.WARNING_MESSAGE);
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
                } catch (Exception ignored) {
                }
            }
        }.execute();
    }

    private static String newRequestId() {
        return "CUST-" + UUID.randomUUID().toString().substring(0, 8);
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
                lblOrderConnBadge.setText("Sẵn sàng");
                lblOrderConnBadge.setForeground(CafeTheme.GREEN_FG);
                lblOrderConnBadge.setBackground(CafeTheme.GREEN_BG);
                if (netClient.getCurrentCustomerSnapshot() != null) {
                    applySnapshot(netClient.getCurrentCustomerSnapshot());
                }
            } else {
                lblOrderConnBadge.setText("Đang kết nối lại...");
                lblOrderConnBadge.setForeground(CafeTheme.AMBER_FG);
                lblOrderConnBadge.setBackground(CafeTheme.AMBER_BG);
            }
        });
    }
}
