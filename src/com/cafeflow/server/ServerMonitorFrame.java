package com.cafeflow.server;

import com.cafeflow.client.ui.CafeTheme;
import com.cafeflow.common.model.CafeStateSnapshot;
import com.cafeflow.common.model.CafeTable;
import com.cafeflow.common.model.NetworkMonitorSnapshot;
import com.cafeflow.common.model.NetworkMonitorSnapshot.ConnectedClientInfo;
import com.cafeflow.common.model.RequestRecord;
import com.cafeflow.common.util.FormatUtil;
import com.cafeflow.common.util.LanAddressUtil;
import com.cafeflow.common.util.QrCodeGenerator;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.net.URI;
import java.nio.file.Path;
import java.util.List;

/**
 * Giao diện trung tâm CaféFlow Server tối giản:
 * - Tab 1: Quản lý Mã QR riêng từng bàn, cấu hình Tên miền / IP LAN, mở khóa QR & in thẻ để bàn
 * - Tab 2: Theo dõi kết nối thiết bị & bộ nhớ chống gửi trùng (Idempotency)
 * - Tab 3: Nhật ký hệ thống mạng
 */
public class ServerMonitorFrame extends JFrame implements ServerEventListener {
    private final TcpServerEngine tcpServer;
    private final HttpSocketServer httpServer;
    private final CafeStore store;
    private final Runnable onShutdown;

    private final JLabel lblNetworkInfo = new JLabel();
    private final JLabel kpiRevenue = new JLabel("0 đ");
    private final JLabel kpiRevenueSub = new JLabel(" ");
    private final JLabel kpiTables = new JLabel("0/12");
    private final JLabel kpiTablesSub = new JLabel(" ");
    private final JLabel kpiQr = new JLabel("0");
    private final JLabel kpiQrSub = new JLabel(" ");
    private final JLabel kpiDevices = new JLabel("0");
    private final JLabel kpiDevicesSub = new JLabel(" ");
    private final JLabel kpiWeb = new JLabel("0");
    private final JLabel kpiWebSub = new JLabel(" ");
    private final JTextField txtBaseUrl = CafeTheme.createStyledInput("", 28);
    private final JPanel qrCardsGrid = new JPanel(new GridLayout(0, 4, 12, 12));
    private final DefaultTableModel clientsModel;
    private final DefaultTableModel idempotencyModel;
    private final JTextArea logArea = new JTextArea();
    private final Timer refreshTimer;

    private String lastQrRenderSignature = "";
    private int renderedQrCount = 0;

    public ServerMonitorFrame(TcpServerEngine tcpServer, Runnable onShutdown) {
        this(tcpServer, null, null, onShutdown);
    }

    public ServerMonitorFrame(
            TcpServerEngine tcpServer,
            HttpSocketServer httpServer,
            CafeStore store,
            Runnable onShutdown) {
        super("CaféFlow Server — Trung tâm Mã QR Bàn & Điều phối Hệ thống");
        this.tcpServer = tcpServer;
        this.httpServer = httpServer;
        this.store = store;
        this.onShutdown = onShutdown;

        setSize(1180, 790);
        setMinimumSize(new Dimension(980, 660));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                int confirm = JOptionPane.showConfirmDialog(
                        ServerMonitorFrame.this,
                        "Tắt CaféFlow Server? Điện thoại quét QR và các máy trạm sẽ ngắt kết nối.",
                        "Xác nhận tắt Server",
                        JOptionPane.YES_NO_OPTION);
                if (confirm == JOptionPane.YES_OPTION) {
                    onShutdown.run();
                    dispose();
                    System.exit(0);
                }
            }
        });

        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBackground(CafeTheme.BG_CREAM);

        // Minimalist Top Header
        JPanel header = new JPanel(new BorderLayout(12, 8));
        header.setBackground(CafeTheme.BG_SIDEBAR);
        header.setBorder(BorderFactory.createEmptyBorder(14, 20, 14, 20));

        JPanel titleBox = new JPanel(new GridLayout(2, 1, 2, 2));
        titleBox.setOpaque(false);
        JLabel title = new JLabel("CaféFlow Server  ·  Trung tâm điều phối");
        title.setFont(CafeTheme.FONT_TITLE);
        title.setForeground(Color.WHITE);
        lblNetworkInfo.setFont(CafeTheme.FONT_SMALL);
        lblNetworkInfo.setForeground(new Color(205, 198, 190));
        titleBox.add(title);
        titleBox.add(lblNetworkInfo);

        JPanel rightButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        rightButtons.setOpaque(false);
        if (httpServer != null) {
            JButton btnQrSheet = CafeTheme.caramelButton("Trang In 12 Mã QR");
            btnQrSheet.addActionListener(e -> openUrlInBrowser("http://127.0.0.1:" + httpServer.getListeningPort() + "/qr-sheet"));
            JButton btnWebPos = CafeTheme.ghostDarkButton("Mở Web Nhân viên");
            btnWebPos.addActionListener(e -> openUrlInBrowser(httpServer.getPublicBaseUrl() + "/staff"));
            rightButtons.add(btnQrSheet);
            rightButtons.add(btnWebPos);
        }
        JButton btnSpawnClient = CafeTheme.ghostDarkButton("App Nhân viên");
        btnSpawnClient.addActionListener(e -> launchProcess("com.cafeflow.client.CafeClientApp", null));
        JButton btnSpawnCustomer = CafeTheme.ghostDarkButton("App Khách");
        btnSpawnCustomer.addActionListener(e -> launchProcess("com.cafeflow.client.CafeCustomerApp", null));
        rightButtons.add(btnSpawnClient);
        rightButtons.add(btnSpawnCustomer);

        JPanel brand = new JPanel(new BorderLayout(12, 0));
        brand.setOpaque(false);
        brand.add(new com.cafeflow.client.ui.MainAppFrame.BrandMark(), BorderLayout.WEST);
        brand.add(titleBox, BorderLayout.CENTER);
        header.add(brand, BorderLayout.CENTER);
        header.add(rightButtons, BorderLayout.EAST);

        // Body Wrapper
        JPanel body = new JPanel(new BorderLayout(0, 10));
        body.setOpaque(false);
        CafeTheme.addPadding(body, 12, 16, 14, 16);

        JPanel metricsBar = new JPanel(new GridLayout(1, 5, 10, 0));
        metricsBar.setOpaque(false);
        metricsBar.add(CafeTheme.kpiCard("DOANH THU HÔM NAY", kpiRevenue, kpiRevenueSub, CafeTheme.GREEN_FG));
        metricsBar.add(CafeTheme.kpiCard("BÀN CÓ KHÁCH", kpiTables, kpiTablesSub, CafeTheme.ACCENT_CARAMEL));
        metricsBar.add(CafeTheme.kpiCard("QR ĐANG KHÓA", kpiQr, kpiQrSub, CafeTheme.RED_FG));
        metricsBar.add(CafeTheme.kpiCard("THIẾT BỊ TCP", kpiDevices, kpiDevicesSub, CafeTheme.BLUE_FG));
        metricsBar.add(CafeTheme.kpiCard("TRUY CẬP WEB / QR", kpiWeb, kpiWebSub, CafeTheme.AMBER_FG));

        JTabbedPane tabs = new JTabbedPane();
        CafeTheme.styleTabs(tabs, true);

        if (httpServer != null && store != null) {
            tabs.addTab("Mã QR 12 Bàn & Tên miền", buildQrManagementTab());
        }

        // Tab 2: Connections & Idempotency
        clientsModel = new DefaultTableModel(
                new Object[]{"Luồng", "Địa chỉ thiết bị", "Tài khoản / Bàn", "Vai trò", "Kết nối lúc"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable clientsTable = new JTable(clientsModel);
        CafeTheme.styleTable(clientsTable);
        JPanel clientsCard = CafeTheme.createCardPanel();
        clientsCard.setLayout(new BorderLayout(0, 8));
        JLabel cTitle = new JLabel("Thiết bị đang giữ kết nối TCP");
        cTitle.setFont(CafeTheme.FONT_SECTION);
        clientsCard.add(cTitle, BorderLayout.NORTH);
        JScrollPane clientsScroll = new JScrollPane(clientsTable);
        CafeTheme.styleScrollPane(clientsScroll);
        clientsCard.add(clientsScroll, BorderLayout.CENTER);

        idempotencyModel = new DefaultTableModel(
                new Object[]{"Mã yêu cầu", "Thao tác", "Người gửi", "Kết quả ghi nhận", "Thời gian"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable idempTable = new JTable(idempotencyModel);
        CafeTheme.styleTable(idempTable);
        JPanel idempCard = CafeTheme.createCardPanel();
        idempCard.setLayout(new BorderLayout(0, 8));
        JLabel iTitle = new JLabel("Bộ nhớ chống gửi trùng yêu cầu");
        iTitle.setFont(CafeTheme.FONT_SECTION);
        idempCard.add(iTitle, BorderLayout.NORTH);
        JScrollPane idempScroll = new JScrollPane(idempTable);
        CafeTheme.styleScrollPane(idempScroll);
        idempCard.add(idempScroll, BorderLayout.CENTER);

        JSplitPane tablesSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, clientsCard, idempCard);
        tablesSplit.setResizeWeight(0.48);
        tablesSplit.setBorder(null);
        tabs.addTab("Kết nối & Chống trùng", tablesSplit);

        // Tab 3: Network Log
        logArea.setEditable(false);
        logArea.setFont(CafeTheme.FONT_MONO);
        logArea.setBackground(new Color(24, 22, 20));
        logArea.setForeground(new Color(231, 229, 228));
        JPanel logCard = CafeTheme.createCardPanel();
        logCard.setLayout(new BorderLayout(0, 8));
        JPanel logHead = new JPanel(new BorderLayout());
        logHead.setOpaque(false);
        JLabel lTitle = new JLabel("Nhật ký hoạt động (HTTP QR / TCP / Multicast / RMI)");
        lTitle.setFont(CafeTheme.FONT_SECTION);
        JButton btnClearLog = CafeTheme.secondaryButton("Xóa nhật ký");
        btnClearLog.addActionListener(e -> logArea.setText(""));
        logHead.add(lTitle, BorderLayout.WEST);
        logHead.add(btnClearLog, BorderLayout.EAST);
        logCard.add(logHead, BorderLayout.NORTH);
        logCard.add(new JScrollPane(logArea), BorderLayout.CENTER);
        tabs.addTab("Nhật ký hệ thống", logCard);

        body.add(metricsBar, BorderLayout.NORTH);
        body.add(tabs, BorderLayout.CENTER);

        root.add(header, BorderLayout.NORTH);
        root.add(body, BorderLayout.CENTER);
        setContentPane(root);

        if (httpServer != null) {
            txtBaseUrl.setText(httpServer.getPublicBaseUrl());
        }
        refreshMonitor();
        refreshTimer = new Timer(2000, e -> refreshMonitor());
        refreshTimer.start();
    }

    private JPanel buildQrManagementTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setBackground(CafeTheme.BG_CREAM);
        CafeTheme.addPadding(panel, 8, 2, 2, 2);

        JPanel domainBar = CafeTheme.createCardPanel();
        domainBar.setLayout(new BorderLayout(12, 8));

        JPanel leftLabelBox = new JPanel(new GridLayout(2, 1, 0, 2));
        leftLabelBox.setOpaque(false);
        JLabel domTitle = new JLabel("Địa chỉ Web / Tên miền gắn vào mã QR");
        domTitle.setFont(CafeTheme.FONT_BODY_BOLD);
        JLabel domHint = new JLabel("Điện thoại cùng Wi-Fi quét theo IP LAN, hoặc nhập tên miền riêng (VD: https://order.tenquan.vn)");
        domHint.setFont(CafeTheme.FONT_SMALL);
        domHint.setForeground(CafeTheme.TEXT_MUTED);
        leftLabelBox.add(domTitle);
        leftLabelBox.add(domHint);

        JPanel rightControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightControls.setOpaque(false);
        JButton btnApplyDomain = CafeTheme.caramelButton("Áp dụng cho 12 QR");
        btnApplyDomain.addActionListener(e -> {
            httpServer.setPublicBaseUrl(txtBaseUrl.getText().trim());
            txtBaseUrl.setText(httpServer.getPublicBaseUrl());
            lastQrRenderSignature = "";
            refreshQrGrid();
        });
        JButton btnResetLan = CafeTheme.secondaryButton("Dùng IP Wi-Fi LAN");
        btnResetLan.addActionListener(e -> {
            String lanUrl = LanAddressUtil.normalizeBaseUrl("", LanAddressUtil.detectPreferredLanIp(), httpServer.getListeningPort());
            httpServer.setPublicBaseUrl(lanUrl);
            txtBaseUrl.setText(httpServer.getPublicBaseUrl());
            lastQrRenderSignature = "";
            refreshQrGrid();
        });
        rightControls.add(txtBaseUrl);
        rightControls.add(btnApplyDomain);
        rightControls.add(btnResetLan);

        domainBar.add(leftLabelBox, BorderLayout.CENTER);
        domainBar.add(rightControls, BorderLayout.EAST);

        qrCardsGrid.setBackground(CafeTheme.BG_CREAM);
        JPanel gridHolder = new JPanel(new BorderLayout());
        gridHolder.setBackground(CafeTheme.BG_CREAM);
        gridHolder.add(qrCardsGrid, BorderLayout.NORTH);

        JScrollPane scroll = new JScrollPane(gridHolder);
        CafeTheme.styleScrollPane(scroll);
        scroll.getViewport().setBackground(CafeTheme.BG_CREAM);

        panel.add(domainBar, BorderLayout.NORTH);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    private void refreshQrGrid() {
        if (httpServer == null || store == null) {
            return;
        }
        CafeStateSnapshot snap = store.getSnapshotInternal();
        String baseUrl = httpServer.getPublicBaseUrl();
        String sig = snap.getStateVersion() + "|" + baseUrl;
        if (sig.equals(lastQrRenderSignature)) {
            return;
        }
        lastQrRenderSignature = sig;

        qrCardsGrid.removeAll();
        List<CafeTable> tables = snap.getTables();
        renderedQrCount = tables.size();

        for (CafeTable t : tables) {
            String qrUrl = httpServer.buildTableQrUrl(t.getCode(), t.getQrToken());

            JPanel card = new CafeTheme.AccentCard(t.isQrLocked()
                    ? CafeTheme.RED_FG : CafeTheme.tableForeground(t.getStatus()));
            card.setLayout(new BorderLayout(0, 8));
            card.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 12));

            JPanel top = new JPanel(new BorderLayout(4, 2));
            top.setOpaque(false);
            JLabel nameLbl = new JLabel(t.getName() + " · " + t.getArea());
            nameLbl.setFont(CafeTheme.FONT_BODY_BOLD);
            JLabel lockBadge = t.isQrLocked()
                    ? CafeTheme.createBadge("Khóa QR", CafeTheme.RED_FG, CafeTheme.RED_BG)
                    : CafeTheme.createBadge(t.getStatus().getDisplayName(),
                            CafeTheme.tableForeground(t.getStatus()),
                            CafeTheme.tableBackground(t.getStatus()));
            top.add(nameLbl, BorderLayout.WEST);
            top.add(lockBadge, BorderLayout.EAST);

            JLabel qrImgLabel = new JLabel(new ImageIcon(QrCodeGenerator.toBufferedImage(qrUrl, 3, 2)));
            qrImgLabel.setHorizontalAlignment(SwingConstants.CENTER);

            JLabel subHint = new JLabel(
                    t.isQrLocked()
                            ? "Đang dùng: " + (t.getQrLockedDeviceHint() == null ? "Thiết bị khách" : t.getQrLockedDeviceHint())
                            : (t.getStatus() == com.cafeflow.common.model.TableStatus.AVAILABLE
                                    ? "Sẵn sàng cho khách quét"
                                    : "QR mở · " + t.getSeats() + " chỗ"),
                    SwingConstants.CENTER);
            subHint.setFont(CafeTheme.FONT_SMALL);
            subHint.setForeground(t.isQrLocked() ? CafeTheme.RED_FG : CafeTheme.TEXT_MUTED);

            JPanel centerBox = new JPanel(new BorderLayout(0, 4));
            centerBox.setOpaque(false);
            centerBox.add(qrImgLabel, BorderLayout.CENTER);
            centerBox.add(subHint, BorderLayout.SOUTH);

            JPanel actions = new JPanel(new GridLayout(1, 2, 6, 0));
            actions.setOpaque(false);
            JButton btnZoom = CafeTheme.secondaryButton("Chi tiết QR");
            btnZoom.setBorder(BorderFactory.createEmptyBorder(5, 8, 5, 8));
            btnZoom.addActionListener(e -> showTableQrDialog(t, qrUrl));
            actions.add(btnZoom);

            if (t.isQrLocked()) {
                JButton btnUnlock = CafeTheme.dangerButton("Mở khóa");
                btnUnlock.setBorder(BorderFactory.createEmptyBorder(5, 8, 5, 8));
                btnUnlock.addActionListener(e -> {
                    var res = store.serverUnlockTableQr(t.getId(), false);
                    tcpServer.broadcastStateUpdate(res.pushType, res.message);
                    lastQrRenderSignature = "";
                    refreshQrGrid();
                });
                actions.add(btnUnlock);
            } else {
                JButton btnOpen = CafeTheme.secondaryButton("Mở thử");
                btnOpen.setBorder(BorderFactory.createEmptyBorder(5, 8, 5, 8));
                btnOpen.addActionListener(e -> openUrlInBrowser(qrUrl));
                actions.add(btnOpen);
            }

            card.add(top, BorderLayout.NORTH);
            card.add(centerBox, BorderLayout.CENTER);
            card.add(actions, BorderLayout.SOUTH);
            qrCardsGrid.add(card);
        }

        qrCardsGrid.revalidate();
        qrCardsGrid.repaint();
    }

    private void showTableQrDialog(CafeTable table, String qrUrl) {
        JDialog dlg = new JDialog(this, "Mã QR " + table.getName(), true);
        dlg.setSize(420, 500);
        dlg.setLocationRelativeTo(this);

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(Color.WHITE);
        CafeTheme.addPadding(root, 18, 20, 18, 20);

        JPanel head = new JPanel(new GridLayout(2, 1, 0, 2));
        head.setOpaque(false);
        JLabel title = new JLabel(table.getName() + " · " + table.getArea() + " (" + table.getSeats() + " chỗ)", SwingConstants.CENTER);
        title.setFont(CafeTheme.FONT_TITLE);
        JLabel st = new JLabel(
                table.isQrLocked() ? "Đang khóa cho thiết bị: " + table.getQrLockedDeviceHint() : "Mã QR đang mở — Quét bằng camera điện thoại",
                SwingConstants.CENTER);
        st.setFont(CafeTheme.FONT_SMALL);
        st.setForeground(table.isQrLocked() ? CafeTheme.RED_FG : CafeTheme.TEXT_MUTED);
        head.add(title);
        head.add(st);

        JLabel bigQr = new JLabel(new ImageIcon(QrCodeGenerator.toBufferedImage(qrUrl, 7, 3)));
        bigQr.setHorizontalAlignment(SwingConstants.CENTER);

        JTextField urlField = CafeTheme.createStyledInput(qrUrl, 24);
        urlField.setEditable(false);

        JPanel btns = new JPanel(new GridLayout(2, 2, 8, 8));
        btns.setOpaque(false);
        JButton btnCopy = CafeTheme.secondaryButton("Sao chép link");
        btnCopy.addActionListener(e -> {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(qrUrl), null);
            JOptionPane.showMessageDialog(dlg, "Đã sao chép đường dẫn mã QR.");
        });
        JButton btnBrowser = CafeTheme.caramelButton("Mở trên trình duyệt");
        btnBrowser.addActionListener(e -> openUrlInBrowser(qrUrl));
        JButton btnRotate = CafeTheme.secondaryButton("Đổi mã QR mới");
        btnRotate.addActionListener(e -> {
            var res = store.serverUnlockTableQr(table.getId(), true);
            tcpServer.broadcastStateUpdate(res.pushType, res.message);
            lastQrRenderSignature = "";
            refreshQrGrid();
            dlg.dispose();
        });
        JButton btnClose = CafeTheme.primaryButton("Đóng");
        btnClose.addActionListener(e -> dlg.dispose());
        btns.add(btnCopy);
        btns.add(btnBrowser);
        btns.add(btnRotate);
        btns.add(btnClose);

        JPanel foot = new JPanel(new BorderLayout(0, 8));
        foot.setOpaque(false);
        foot.add(urlField, BorderLayout.NORTH);
        foot.add(btns, BorderLayout.SOUTH);

        root.add(head, BorderLayout.NORTH);
        root.add(bigQr, BorderLayout.CENTER);
        root.add(foot, BorderLayout.SOUTH);
        dlg.setContentPane(root);
        dlg.setVisible(true);
    }

    private void openUrlInBrowser(String url) {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(new URI(url));
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Đường dẫn: " + url, "Mở trình duyệt", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    @Override
    public void dispose() {
        refreshTimer.stop();
        super.dispose();
    }

    public int getRenderedQrTableCount() {
        return renderedQrCount;
    }

    private void launchProcess(String mainClass, String extraArg) {
        try {
            String javaBin = Path.of(System.getProperty("java.home"), "bin", "java").toString();
            String classpath = System.getProperty("java.class.path");
            ProcessBuilder pb = extraArg == null
                    ? new ProcessBuilder(javaBin, "-Dfile.encoding=UTF-8", "-cp", classpath, mainClass)
                    : new ProcessBuilder(javaBin, "-Dfile.encoding=UTF-8", "-cp", classpath, mainClass, extraArg);
            pb.inheritIO().start();
            onNetworkLog("SYSTEM", "Đã khởi chạy " + mainClass);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Không mở được ứng dụng: " + ex.getMessage(),
                    "Lỗi", JOptionPane.ERROR_MESSAGE);
        }
    }

    public void refreshMonitor() {
        NetworkMonitorSnapshot snap = tcpServer.buildMonitorSnapshot();
        String webPart = httpServer != null ? ("Web QR/POS: " + httpServer.getPublicBaseUrl() + "  ·  ") : "";
        lblNetworkInfo.setText(String.format(
                "%sIP: %s  ·  TCP: %d  ·  Multicast: %s:%d  ·  RMI: %d",
                webPart,
                LanAddressUtil.detectPreferredLanIp(),
                snap.getTcpPort(),
                snap.getMulticastGroup(),
                snap.getMulticastPort(),
                snap.getRmiPort()));

        long httpReqs = httpServer != null ? httpServer.getTotalHttpRequests() : 0L;
        int lockedCount = 0;
        int busyCount = 0;
        int waitingPay = 0;
        int totalTables = 0;
        long revenueToday = 0;
        int billsToday = 0;
        if (store != null) {
            CafeStateSnapshot state = store.getSnapshotInternal();
            for (CafeTable t : state.getTables()) {
                totalTables++;
                if (t.isQrLocked()) lockedCount++;
                if (t.getStatus() != com.cafeflow.common.model.TableStatus.AVAILABLE) busyCount++;
                if (t.getStatus() == com.cafeflow.common.model.TableStatus.WAITING_PAYMENT) waitingPay++;
            }
            java.time.LocalDate today = java.time.LocalDate.now();
            for (com.cafeflow.common.model.Payment p : state.getPayments()) {
                if (p.getStatus() == com.cafeflow.common.model.PaymentStatus.PAID
                        && java.time.Instant.ofEpochMilli(p.getPaidAt())
                        .atZone(java.time.ZoneId.systemDefault()).toLocalDate().equals(today)) {
                    revenueToday += p.getTotalAmount();
                    billsToday++;
                }
            }
        }
        kpiRevenue.setText(FormatUtil.formatVnd(revenueToday));
        kpiRevenueSub.setText(billsToday + " hóa đơn đã thanh toán");
        kpiTables.setText(busyCount + "/" + totalTables);
        kpiTablesSub.setText(waitingPay > 0 ? waitingPay + " bàn chờ thanh toán" : "Không có bàn chờ thanh toán");
        kpiQr.setText(String.valueOf(lockedCount));
        kpiQrSub.setText("Mỗi bàn chỉ 1 điện thoại đặt món");
        kpiDevices.setText(String.valueOf(snap.getConnectedClients().size()));
        kpiDevicesSub.setText(snap.getTotalTcpRequests() + " yêu cầu · chặn trùng " + snap.getIdempotencyHits());
        kpiWeb.setText(String.valueOf(httpReqs));
        kpiWebSub.setText("HTTP thuần trên ServerSocket");

        clientsModel.setRowCount(0);
        for (ConnectedClientInfo c : snap.getConnectedClients()) {
            clientsModel.addRow(new Object[]{
                    c.getThreadName(),
                    c.getRemoteAddress() + ":" + c.getRemotePort(),
                    c.getUsername(),
                    c.getRoles(),
                    FormatUtil.formatTime(c.getConnectedAt())
            });
        }

        idempotencyModel.setRowCount(0);
        for (RequestRecord r : snap.getRecentRequestRecords()) {
            idempotencyModel.addRow(new Object[]{
                    r.getRequestId(),
                    r.getActionType(),
                    r.getUserId(),
                    r.getSummaryMessage(),
                    FormatUtil.formatTime(r.getCreatedAt())
            });
        }

        refreshQrGrid();
    }

    @Override
    public void onNetworkLog(String category, String message) {
        String line = String.format("[%s] [%-10s] %s%n",
                FormatUtil.formatTime(System.currentTimeMillis()), category, message);
        SwingUtilities.invokeLater(() -> {
            logArea.append(line);
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }

    @Override
    public void onStateOrConnectionsChanged() {
        SwingUtilities.invokeLater(this::refreshMonitor);
    }
}
