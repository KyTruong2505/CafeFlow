package com.cafeflow.client.ui;

import com.cafeflow.client.net.CafeNetworkClient;
import com.cafeflow.common.model.CafeStateSnapshot;
import com.cafeflow.common.model.NetworkMonitorSnapshot;
import com.cafeflow.common.model.NetworkMonitorSnapshot.ConnectedClientInfo;
import com.cafeflow.common.model.RequestRecord;
import com.cafeflow.common.protocol.ActionType;
import com.cafeflow.common.util.FormatUtil;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.UUID;

public class NetworkInspectorPanel extends JPanel implements ClientContext.StateObserver {
    private final ClientContext context;
    private final JLabel lblSummary = new JLabel("Nhấn 'Tải trạng thái Server' để xem chi tiết TCP / Multicast / RMI");
    private final DefaultTableModel serverClientsModel;
    private final DefaultTableModel idempModel;
    private final JTextArea trafficArea = new JTextArea();

    public NetworkInspectorPanel(ClientContext context) {
        this.context = context;
        setLayout(new BorderLayout(10, 10));
        setBackground(CafeTheme.BG_CREAM);
        CafeTheme.addPadding(this, 10, 10, 10, 10);

        JPanel topCard = CafeTheme.createCardPanel();
        topCard.setLayout(new BorderLayout(8, 8));
        JPanel head = new JPanel(new GridLayout(2, 1, 2, 4));
        head.setOpaque(false);
        JLabel title = new JLabel("Giám sát Giao thức Mạng (Đối chiếu giáo trình Lập trình Mạng Bài 1–Bài 9)");
        title.setFont(CafeTheme.FONT_SECTION);
        lblSummary.setFont(CafeTheme.FONT_BODY_BOLD);
        lblSummary.setForeground(CafeTheme.ACCENT_ESPRESSO);
        head.add(title);
        head.add(lblSummary);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        btns.setOpaque(false);
        JButton btnPing = CafeTheme.secondaryButton("Ping Host (InetAddress)");
        btnPing.addActionListener(e -> pingServer());
        JButton btnFetchMonitor = CafeTheme.primaryButton("Tải trạng thái Server (TCP)");
        btnFetchMonitor.addActionListener(e -> fetchMonitorFromServer());
        btns.add(btnPing);
        btns.add(btnFetchMonitor);

        topCard.add(head, BorderLayout.CENTER);
        topCard.add(btns, BorderLayout.EAST);

        serverClientsModel = new DefaultTableModel(
                new Object[]{"Thread trên Server", "Client IP:Port", "User", "Vai trò", "Kết nối lúc"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable clientsTbl = new JTable(serverClientsModel);
        CafeTheme.styleTable(clientsTbl);
        JPanel cCard = CafeTheme.createCardPanel();
        cCard.setLayout(new BorderLayout(0, 6));
        cCard.add(new JLabel("Các kết nối TCP đồng thời trên ServerSocket"), BorderLayout.NORTH);
        cCard.add(new JScrollPane(clientsTbl), BorderLayout.CENTER);

        idempModel = new DefaultTableModel(
                new Object[]{"RequestId", "Action", "User", "Tóm tắt", "Thời điểm"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable idempTbl = new JTable(idempModel);
        CafeTheme.styleTable(idempTbl);
        JPanel iCard = CafeTheme.createCardPanel();
        iCard.setLayout(new BorderLayout(0, 6));
        iCard.add(new JLabel("Bảng RequestRecord chống gửi trùng đơn trên Server"), BorderLayout.NORTH);
        iCard.add(new JScrollPane(idempTbl), BorderLayout.CENTER);

        JSplitPane topTables = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, cCard, iCard);
        topTables.setResizeWeight(0.5);
        topTables.setBorder(null);

        trafficArea.setEditable(false);
        trafficArea.setFont(CafeTheme.FONT_MONO);
        trafficArea.setBackground(new Color(28, 25, 23));
        trafficArea.setForeground(new Color(231, 229, 228));
        for (String line : context.getTrafficLogs()) {
            trafficArea.append(line + "\n");
        }

        JPanel logCard = CafeTheme.createCardPanel();
        logCard.setLayout(new BorderLayout(0, 6));
        logCard.add(new JLabel("Log gói tin tại Client này (TCP-OUT / TCP-IN / TCP-PUSH / MULTICAST-IN / RMI)"), BorderLayout.NORTH);
        logCard.add(new JScrollPane(trafficArea), BorderLayout.CENTER);

        JSplitPane mainSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, topTables, logCard);
        mainSplit.setResizeWeight(0.55);
        mainSplit.setBorder(null);

        add(topCard, BorderLayout.NORTH);
        add(mainSplit, BorderLayout.CENTER);

        fetchMonitorFromServer();
    }

    private void pingServer() {
        String host = context.getNetworkClient().getHost();
        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                return CafeNetworkClient.isHostReachable(host, 2000);
            }

            @Override
            protected void done() {
                try {
                    boolean ok = get();
                    context.logTraffic("INETADDRESS", "isReachable(" + host + ") = " + ok);
                    JOptionPane.showMessageDialog(NetworkInspectorPanel.this,
                            "InetAddress.getByName(\"" + host + "\").isReachable(2000) = " + ok,
                            "Kiểm tra kết nối", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(NetworkInspectorPanel.this,
                            "Lỗi Ping: " + ex.getMessage(), "Lỗi", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void fetchMonitorFromServer() {
        if (!context.getNetworkClient().isConnected()) {
            return;
        }
        context.sendAsync(this, ActionType.GET_NETWORK_MONITOR,
                "MON-" + UUID.randomUUID().toString().substring(0, 8), null, res -> {
                    NetworkMonitorSnapshot snap = (NetworkMonitorSnapshot) res.getData();
                    lblSummary.setText(String.format(
                            "Server: %s (%s) | TCP:%d | Mcast:%s:%d (%d gói) | RMI:%d (%d lần gọi) | Chống trùng:%d lần chặn",
                            snap.getServerHostName(),
                            snap.getServerIpAddress(),
                            snap.getTcpPort(),
                            snap.getMulticastGroup(),
                            snap.getMulticastPort(),
                            snap.getMulticastPacketsSent(),
                            snap.getRmiPort(),
                            snap.getRmiCallsHandled(),
                            snap.getIdempotencyHits()));

                    serverClientsModel.setRowCount(0);
                    for (ConnectedClientInfo c : snap.getConnectedClients()) {
                        serverClientsModel.addRow(new Object[]{
                                c.getThreadName(),
                                c.getRemoteAddress() + ":" + c.getRemotePort(),
                                c.getUsername(),
                                c.getRoles(),
                                FormatUtil.formatTime(c.getConnectedAt())
                        });
                    }

                    idempModel.setRowCount(0);
                    for (RequestRecord r : snap.getRecentRequestRecords()) {
                        idempModel.addRow(new Object[]{
                                r.getRequestId(),
                                r.getActionType(),
                                r.getUserId(),
                                r.getSummaryMessage(),
                                FormatUtil.formatTime(r.getCreatedAt())
                        });
                    }
                });
    }

    @Override
    public void onStateUpdated(CafeStateSnapshot snapshot) {
        // Keep traffic logs live; user can refresh server tables on demand.
    }

    @Override
    public void onTrafficLogAdded(String line) {
        trafficArea.append(line + "\n");
        trafficArea.setCaretPosition(trafficArea.getDocument().getLength());
    }
}
