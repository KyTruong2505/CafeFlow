package com.cafeflow.client.ui;

import com.cafeflow.common.model.CafeStateSnapshot;
import com.cafeflow.common.model.Role;
import com.cafeflow.common.model.UserAccount;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public class MainAppFrame extends JFrame implements ClientContext.StateObserver {
    private final ClientContext context;
    private final JLabel lblConnBadge = CafeTheme.createBadge("● Đã kết nối", CafeTheme.GREEN_FG, CafeTheme.GREEN_BG);
    private final JLabel lblVersion = new JLabel();
    private final JButton btnSimDrop = CafeTheme.secondaryButton("Mô phỏng rớt mạng");
    private final JButton btnSyncNow = CafeTheme.caramelButton("Đồng bộ ngay");

    public MainAppFrame(ClientContext context) {
        super("CaféFlow POS — " + context.getCurrentUser().getFullName()
                + " [" + context.getCurrentUser().getRolesLabel() + "]");
        this.context = context;
        setSize(1280, 800);
        setMinimumSize(new java.awt.Dimension(1120, 700));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                confirmLogoutAndExit(false);
            }
        });

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(CafeTheme.BG_CREAM);

        // Top Navigation & Status Header
        JPanel header = new JPanel(new BorderLayout(12, 8));
        header.setBackground(CafeTheme.BG_SIDEBAR);
        header.setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 16));

        UserAccount user = context.getCurrentUser();
        JPanel leftInfo = new JPanel(new GridLayout(2, 1, 2, 2));
        leftInfo.setOpaque(false);
        JLabel appTitle = new JLabel("CAFÉFLOW POS  •  " + user.getFullName());
        appTitle.setFont(CafeTheme.FONT_TITLE);
        appTitle.setForeground(Color.WHITE);
        lblVersion.setFont(CafeTheme.FONT_SMALL);
        lblVersion.setForeground(new Color(235, 220, 204));
        leftInfo.add(appTitle);
        leftInfo.add(lblVersion);

        JPanel rightControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        rightControls.setOpaque(false);
        JLabel roleBadge = CafeTheme.createBadge("Vai trò: " + user.getRolesLabel(),
                CafeTheme.ACCENT_ESPRESSO, new Color(243, 198, 143));

        btnSimDrop.addActionListener(e -> {
            if (context.getNetworkClient().isConnected()) {
                context.getNetworkClient().simulateDropConnectionKeepSession();
            } else {
                context.syncNowAsync(this);
            }
        });
        btnSyncNow.addActionListener(e -> context.syncNowAsync(this));

        JButton btnSwitchUser = CafeTheme.secondaryButton("Đăng xuất");
        btnSwitchUser.addActionListener(e -> confirmLogoutAndExit(true));

        rightControls.add(roleBadge);
        rightControls.add(lblConnBadge);
        rightControls.add(btnSyncNow);
        rightControls.add(btnSimDrop);
        rightControls.add(btnSwitchUser);

        header.add(leftInfo, BorderLayout.CENTER);
        header.add(rightControls, BorderLayout.EAST);

        // Role-based Tabs
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(CafeTheme.FONT_SECTION);
        tabs.setBackground(CafeTheme.BG_CREAM);

        if (context.hasRole(Role.WAITER, Role.MANAGER)) {
            WaiterPanel waiterPanel = new WaiterPanel(context);
            context.addObserver(waiterPanel);
            tabs.addTab("Phục vụ (Bàn & Gọi món)", waiterPanel);
        }
        if (context.hasRole(Role.BARISTA, Role.MANAGER)) {
            BaristaPanel baristaPanel = new BaristaPanel(context);
            context.addObserver(baristaPanel);
            tabs.addTab("Pha chế (Hàng chờ)", baristaPanel);
        }
        if (context.hasRole(Role.CASHIER, Role.MANAGER)) {
            CashierPanel cashierPanel = new CashierPanel(context);
            context.addObserver(cashierPanel);
            tabs.addTab("Thu ngân (Thanh toán & Hóa đơn)", cashierPanel);
        }
        if (context.hasRole(Role.MANAGER)) {
            ManagerPanel managerPanel = new ManagerPanel(context);
            context.addObserver(managerPanel);
            tabs.addTab("Quản lý (Báo cáo & Quản trị RMI)", managerPanel);
        }
        NetworkInspectorPanel networkPanel = new NetworkInspectorPanel(context);
        context.addObserver(networkPanel);
        tabs.addTab("Giám sát Mạng (Lập trình mạng)", networkPanel);

        root.add(header, BorderLayout.NORTH);
        root.add(tabs, BorderLayout.CENTER);
        setContentPane(root);

        context.addObserver(this);
        onStateUpdated(context.getSnapshot());
        onConnectionStatusChanged(context.isConnected(), context.getConnectionMessage());
    }

    private void confirmLogoutAndExit(boolean returnToLogin) {
        int ans = JOptionPane.showConfirmDialog(
                this,
                returnToLogin ? "Đăng xuất khỏi tài khoản hiện tại?" : "Thoát ứng dụng CaféFlow?",
                "Xác nhận",
                JOptionPane.YES_NO_OPTION);
        if (ans != JOptionPane.YES_OPTION) {
            return;
        }
        context.shutdown();
        dispose();
        if (returnToLogin) {
            new LoginFrame().setVisible(true);
        } else {
            System.exit(0);
        }
    }

    @Override
    public void onStateUpdated(CafeStateSnapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        lblVersion.setText(String.format("Server: %s:%d  |  Phiên bản dữ liệu: v%d  |  Tổng đơn: %d",
                context.getNetworkClient().getHost(),
                context.getNetworkClient().getTcpPort(),
                snapshot.getStateVersion(),
                snapshot.getOrders().size()));
    }

    @Override
    public void onConnectionStatusChanged(boolean connected, String message) {
        if (connected) {
            lblConnBadge.setText("● TCP Đã kết nối");
            lblConnBadge.setForeground(CafeTheme.GREEN_FG);
            lblConnBadge.setBackground(CafeTheme.GREEN_BG);
            btnSimDrop.setText("Mô phỏng rớt mạng");
        } else {
            lblConnBadge.setText("● Mất kết nối");
            lblConnBadge.setForeground(CafeTheme.RED_FG);
            lblConnBadge.setBackground(CafeTheme.RED_BG);
            btnSimDrop.setText("Kết nối lại ngay");
        }
    }
}
