package com.cafeflow.server;

import com.cafeflow.client.ui.CafeTheme;
import com.cafeflow.common.model.NetworkMonitorSnapshot;
import com.cafeflow.common.model.NetworkMonitorSnapshot.ConnectedClientInfo;
import com.cafeflow.common.model.RequestRecord;
import com.cafeflow.common.util.FormatUtil;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;

public class ServerMonitorFrame extends JFrame implements ServerEventListener {
    private final TcpServerEngine tcpServer;
    private final Runnable onShutdown;

    private final JLabel lblNetworkInfo = new JLabel();
    private final JLabel lblMetrics = new JLabel();
    private final DefaultTableModel clientsModel;
    private final DefaultTableModel idempotencyModel;
    private final JTextArea logArea = new JTextArea();
    private final Timer refreshTimer;

    public ServerMonitorFrame(TcpServerEngine tcpServer, Runnable onShutdown) {
        super("CaféFlow Server — Giám sát Mạng & Kết nối (TCP / UDP Multicast / Java RMI)");
        this.tcpServer = tcpServer;
        this.onShutdown = onShutdown;

        setSize(1080, 720);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                int confirm = JOptionPane.showConfirmDialog(
                        ServerMonitorFrame.this,
                        "Tắt CaféFlow Server? Các máy trạm sẽ mất kết nối.",
                        "Xác nhận tắt Server",
                        JOptionPane.YES_NO_OPTION);
                if (confirm == JOptionPane.YES_OPTION) {
                    onShutdown.run();
                    dispose();
                    System.exit(0);
                }
            }
        });

        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBackground(CafeTheme.BG_CREAM);
        CafeTheme.addPadding(root, 12, 14, 12, 14);

        // Header panel
        JPanel header = new JPanel(new BorderLayout(10, 8));
        header.setBackground(CafeTheme.BG_SIDEBAR);
        header.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));

        JPanel titleBox = new JPanel(new GridLayout(2, 1, 2, 2));
        titleBox.setOpaque(false);
        JLabel title = new JLabel("CAFÉFLOW SERVER ENGINE");
        title.setFont(CafeTheme.FONT_TITLE);
        title.setForeground(java.awt.Color.WHITE);
        lblNetworkInfo.setFont(CafeTheme.FONT_BODY);
        lblNetworkInfo.setForeground(new java.awt.Color(240, 224, 206));
        titleBox.add(title);
        titleBox.add(lblNetworkInfo);

        JPanel rightButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightButtons.setOpaque(false);
        JButton btnSpawnClient = CafeTheme.caramelButton("+ Mở 1 Client POS");
        btnSpawnClient.addActionListener(e -> launchClientWindow(null));
        JButton btnSpawnCustomer = CafeTheme.successButton("+ Mở Kiosk Khách đặt món");
        btnSpawnCustomer.addActionListener(e -> launchCustomerKiosk());
        JButton btnRefresh = CafeTheme.secondaryButton("Làm mới");
        btnRefresh.addActionListener(e -> refreshMonitor());
        rightButtons.add(btnRefresh);
        rightButtons.add(btnSpawnCustomer);
        rightButtons.add(btnSpawnClient);

        header.add(titleBox, BorderLayout.CENTER);
        header.add(rightButtons, BorderLayout.EAST);

        // Metrics bar
        JPanel metricsBar = CafeTheme.createCardPanel();
        metricsBar.setLayout(new BorderLayout());
        lblMetrics.setFont(CafeTheme.FONT_BODY_BOLD);
        lblMetrics.setForeground(CafeTheme.ACCENT_ESPRESSO);
        metricsBar.add(lblMetrics, BorderLayout.CENTER);

        JPanel topWrapper = new JPanel(new BorderLayout(0, 8));
        topWrapper.setOpaque(false);
        topWrapper.add(header, BorderLayout.NORTH);
        topWrapper.add(metricsBar, BorderLayout.SOUTH);

        // Center tables
        clientsModel = new DefaultTableModel(
                new Object[]{"Thread xử lý", "IP:Port", "Tài khoản", "Vai trò", "Kết nối lúc"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable clientsTable = new JTable(clientsModel);
        CafeTheme.styleTable(clientsTable);
        JPanel clientsCard = CafeTheme.createCardPanel();
        clientsCard.setLayout(new BorderLayout(0, 6));
        JLabel cTitle = new JLabel("Client TCP đang kết nối (ServerSocket đa tuyến - Bài 3, 5, 6)");
        cTitle.setFont(CafeTheme.FONT_SECTION);
        clientsCard.add(cTitle, BorderLayout.NORTH);
        clientsCard.add(new JScrollPane(clientsTable), BorderLayout.CENTER);

        idempotencyModel = new DefaultTableModel(
                new Object[]{"Request ID (Chống trùng)", "Thao tác", "User", "Kết quả đã lưu", "Thời gian"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable idempTable = new JTable(idempotencyModel);
        CafeTheme.styleTable(idempTable);
        JPanel idempCard = CafeTheme.createCardPanel();
        idempCard.setLayout(new BorderLayout(0, 6));
        JLabel iTitle = new JLabel("Bộ nhớ chống gửi trùng (Idempotency RequestRecord)");
        iTitle.setFont(CafeTheme.FONT_SECTION);
        idempCard.add(iTitle, BorderLayout.NORTH);
        idempCard.add(new JScrollPane(idempTable), BorderLayout.CENTER);

        JSplitPane tablesSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, clientsCard, idempCard);
        tablesSplit.setResizeWeight(0.48);
        tablesSplit.setBorder(null);

        // Bottom log panel
        logArea.setEditable(false);
        logArea.setFont(CafeTheme.FONT_MONO);
        logArea.setBackground(new java.awt.Color(28, 25, 23));
        logArea.setForeground(new java.awt.Color(231, 229, 228));
        JPanel logCard = CafeTheme.createCardPanel();
        logCard.setLayout(new BorderLayout(0, 6));
        JPanel logHead = new JPanel(new BorderLayout());
        logHead.setOpaque(false);
        JLabel lTitle = new JLabel("Nhật ký hoạt động mạng (TCP / Multicast / Java RMI)");
        lTitle.setFont(CafeTheme.FONT_SECTION);
        JButton btnClearLog = CafeTheme.secondaryButton("Xóa log");
        btnClearLog.addActionListener(e -> logArea.setText(""));
        logHead.add(lTitle, BorderLayout.WEST);
        logHead.add(btnClearLog, BorderLayout.EAST);
        logCard.add(logHead, BorderLayout.NORTH);
        logCard.add(new JScrollPane(logArea), BorderLayout.CENTER);

        JSplitPane mainSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tablesSplit, logCard);
        mainSplit.setResizeWeight(0.58);
        mainSplit.setBorder(null);

        root.add(topWrapper, BorderLayout.NORTH);
        root.add(mainSplit, BorderLayout.CENTER);
        setContentPane(root);

        refreshMonitor();
        refreshTimer = new Timer(2000, e -> refreshMonitor());
        refreshTimer.start();
    }

    @Override
    public void dispose() {
        refreshTimer.stop();
        super.dispose();
    }

    private void launchCustomerKiosk() {
        Object tableChoice = JOptionPane.showInputDialog(
                this,
                "Chọn mã bàn cho Kiosk khách tự đặt món:",
                "Mở Kiosk Khách hàng",
                JOptionPane.QUESTION_MESSAGE,
                null,
                new Object[]{"B01", "B02", "B03", "B04", "B05", "B06", "B07", "B08", "B09", "B10", "B11", "B12"},
                "B01");
        if (tableChoice != null) {
            launchClientWindow("--customer=" + tableChoice);
        }
    }

    private void launchClientWindow(String extraArg) {
        try {
            String javaBin = Path.of(System.getProperty("java.home"), "bin", "java").toString();
            String classpath = System.getProperty("java.class.path");
            ProcessBuilder pb = extraArg == null
                    ? new ProcessBuilder(javaBin, "-Dfile.encoding=UTF-8", "-cp", classpath, "com.cafeflow.client.CafeClientApp")
                    : new ProcessBuilder(javaBin, "-Dfile.encoding=UTF-8", "-cp", classpath, "com.cafeflow.client.CafeClientApp", extraArg);
            pb.inheritIO().start();
            onNetworkLog("SYSTEM", extraArg == null
                    ? "Đã mở thêm 1 tiến trình CaféFlow Client POS"
                    : "Đã mở Kiosk Khách tự đặt món (" + extraArg + ")");
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Không mở được Client: " + ex.getMessage(),
                    "Lỗi", JOptionPane.ERROR_MESSAGE);
        }
    }

    public void refreshMonitor() {
        NetworkMonitorSnapshot snap = tcpServer.buildMonitorSnapshot();
        lblNetworkInfo.setText(String.format(
                "Host: %s (%s)  |  TCP ServerSocket: %d  |  UDP Multicast: %s:%d  |  Java RMI: %d",
                snap.getServerHostName(),
                snap.getServerIpAddress(),
                snap.getTcpPort(),
                snap.getMulticastGroup(),
                snap.getMulticastPort(),
                snap.getRmiPort()));
        lblMetrics.setText(String.format(
                "Client đang kết nối: %d   |   Tổng yêu cầu TCP: %d   |   Chống trùng đã chặn: %d (Cache: %d)   |   Gói Multicast đã phát: %d   |   Lời gọi Java RMI: %d",
                snap.getConnectedClients().size(),
                snap.getTotalTcpRequests(),
                snap.getIdempotencyHits(),
                snap.getIdempotencyCacheSize(),
                snap.getMulticastPacketsSent(),
                snap.getRmiCallsHandled()));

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
        for (RequestRecord rec : snap.getRecentRequestRecords()) {
            idempotencyModel.addRow(new Object[]{
                    rec.getRequestId(),
                    rec.getActionType(),
                    rec.getUserId(),
                    rec.getSummaryMessage(),
                    FormatUtil.formatTime(rec.getCreatedAt())
            });
        }
    }

    @Override
    public void onNetworkLog(String category, String message) {
        String line = String.format("[%s] [%-11s] %s%n",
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
