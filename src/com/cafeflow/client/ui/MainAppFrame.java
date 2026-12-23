package com.cafeflow.client.ui;

import com.cafeflow.common.model.CafeStateSnapshot;
import com.cafeflow.common.model.Role;
import com.cafeflow.common.model.ServiceCall;
import com.cafeflow.common.model.UserAccount;
import com.cafeflow.common.protocol.ActionType;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;
import java.util.UUID;

public class MainAppFrame extends JFrame implements ClientContext.StateObserver {
    private final ClientContext context;
    private final JLabel lblConnBadge = CafeTheme.createBadge("Trực tuyến", CafeTheme.GREEN_FG, CafeTheme.GREEN_BG, true);
    private final JLabel lblVersion = new JLabel();
    private final JButton btnSimDrop = CafeTheme.ghostDarkButton("Thử mất mạng");
    private final JButton btnSyncNow = CafeTheme.caramelButton("Đồng bộ");
    private final JPanel callBannerPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));

    public MainAppFrame(ClientContext context) {
        super("CaféFlow POS — " + context.getCurrentUser().getFullName()
                + " (" + context.getCurrentUser().getRolesLabel() + ")");
        this.context = context;
        setSize(1280, 810);
        setMinimumSize(new Dimension(1120, 700));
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

        // Minimalist Top Header
        JPanel header = new JPanel(new BorderLayout(14, 8));
        header.setBackground(CafeTheme.BG_SIDEBAR);
        header.setBorder(BorderFactory.createEmptyBorder(12, 20, 12, 18));

        UserAccount user = context.getCurrentUser();
        JPanel leftInfo = new JPanel(new GridLayout(2, 1, 2, 2));
        leftInfo.setOpaque(false);
        JLabel appTitle = new JLabel("CaféFlow POS");
        appTitle.setFont(CafeTheme.FONT_TITLE);
        appTitle.setForeground(Color.WHITE);
        lblVersion.setFont(CafeTheme.FONT_SMALL);
        lblVersion.setForeground(CafeTheme.HEADER_MUTED);
        leftInfo.add(appTitle);
        leftInfo.add(lblVersion);
        JPanel brand = new JPanel(new BorderLayout(12, 0));
        brand.setOpaque(false);
        brand.add(new BrandMark(), BorderLayout.WEST);
        brand.add(leftInfo, BorderLayout.CENTER);

        JPanel rightControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        rightControls.setOpaque(false);
        JLabel roleBadge = CafeTheme.createBadge(user.getFullName() + " · " + user.getRolesLabel(),
                new Color(240, 220, 204), new Color(58, 48, 42));

        btnSimDrop.addActionListener(e -> {
            if (context.getNetworkClient().isConnected()) {
                context.getNetworkClient().simulateDropConnectionKeepSession();
            } else {
                context.syncNowAsync(this);
            }
        });
        btnSyncNow.addActionListener(e -> context.syncNowAsync(this));

        JButton btnSwitchUser = CafeTheme.ghostDarkButton("Đăng xuất");
        btnSwitchUser.addActionListener(e -> confirmLogoutAndExit(true));

        rightControls.add(roleBadge);
        rightControls.add(lblConnBadge);
        rightControls.add(btnSyncNow);
        rightControls.add(btnSimDrop);
        rightControls.add(btnSwitchUser);

        header.add(brand, BorderLayout.CENTER);
        header.add(rightControls, BorderLayout.EAST);

        // Live Service Call Notification Strip (auto-hidden when empty)
        callBannerPanel.setBackground(CafeTheme.AMBER_BG);
        callBannerPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(252, 211, 77)),
                BorderFactory.createEmptyBorder(2, 12, 2, 12)));
        callBannerPanel.setVisible(false);

        JPanel topStack = new JPanel(new BorderLayout());
        topStack.setOpaque(false);
        topStack.add(header, BorderLayout.NORTH);
        topStack.add(callBannerPanel, BorderLayout.SOUTH);

        // Role-based Tabs
        JTabbedPane tabs = new JTabbedPane();
        CafeTheme.styleTabs(tabs, true);

        if (context.hasRole(Role.WAITER, Role.MANAGER)) {
            WaiterPanel waiterPanel = new WaiterPanel(context);
            context.addObserver(waiterPanel);
            tabs.addTab("Bàn & Gọi món", waiterPanel);
        }
        if (context.hasRole(Role.BARISTA, Role.MANAGER)) {
            BaristaPanel baristaPanel = new BaristaPanel(context);
            context.addObserver(baristaPanel);
            tabs.addTab("Quầy Pha chế", baristaPanel);
        }
        if (context.hasRole(Role.CASHIER, Role.MANAGER)) {
            CashierPanel cashierPanel = new CashierPanel(context);
            context.addObserver(cashierPanel);
            tabs.addTab("Thu ngân", cashierPanel);
        }
        if (context.hasRole(Role.MANAGER)) {
            ManagerPanel managerPanel = new ManagerPanel(context);
            context.addObserver(managerPanel);
            tabs.addTab("Quản lý", managerPanel);
        }
        NetworkInspectorPanel networkPanel = new NetworkInspectorPanel(context);
        context.addObserver(networkPanel);
        tabs.addTab("Hệ thống mạng", networkPanel);

        root.add(topStack, BorderLayout.NORTH);
        root.add(tabs, BorderLayout.CENTER);
        setContentPane(root);

        context.addObserver(this);
        onStateUpdated(context.getSnapshot());
        onConnectionStatusChanged(context.isConnected(), context.getConnectionMessage());
    }

    private void confirmLogoutAndExit(boolean returnToLogin) {
        int ans = JOptionPane.showConfirmDialog(
                this,
                returnToLogin ? "Đăng xuất khỏi tài khoản hiện tại?" : "Thoát ứng dụng CaféFlow POS?",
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
        int lockedQrCount = (int) snapshot.getTables().stream().filter(t -> t.isQrLocked()).count();
        long busy = snapshot.getTables().stream()
                .filter(t -> t.getStatus() != com.cafeflow.common.model.TableStatus.AVAILABLE).count();
        lblVersion.setText(String.format("Máy chủ %s:%d  ·  %d/%d bàn có khách  ·  %d QR đang dùng  ·  %d đơn",
                context.getNetworkClient().getHost(),
                context.getNetworkClient().getTcpPort(),
                busy,
                snapshot.getTables().size(),
                lockedQrCount,
                snapshot.getOrders().size()));

        refreshCallBanner(snapshot.getActiveServiceCalls());
    }

    private void refreshCallBanner(List<ServiceCall> calls) {
        callBannerPanel.removeAll();
        boolean canResolve = context.hasRole(Role.WAITER, Role.CASHIER, Role.MANAGER);
        if (calls == null || calls.isEmpty()) {
            callBannerPanel.setVisible(false);
            return;
        }
        JLabel title = new JLabel("Khách gọi hỗ trợ:");
        title.setFont(CafeTheme.FONT_BODY_BOLD);
        title.setForeground(CafeTheme.AMBER_FG);
        callBannerPanel.add(title);

        for (ServiceCall call : calls) {
            JPanel chip = new CafeTheme.RoundedPanel(8, Color.WHITE, new Color(251, 191, 36));
            chip.setLayout(new FlowLayout(FlowLayout.LEFT, 8, 3));
            JLabel txt = new JLabel(call.getTableName() + ": " + call.getReason());
            txt.setFont(CafeTheme.FONT_SMALL_BOLD);
            txt.setForeground(CafeTheme.TEXT_DARK);
            chip.add(txt);

            if (canResolve) {
                JButton btnDone = CafeTheme.caramelButton("Đã hỗ trợ");
                btnDone.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
                btnDone.addActionListener(e -> context.sendAsync(
                        MainAppFrame.this,
                        ActionType.RESOLVE_SERVICE_CALL,
                        "RES-" + UUID.randomUUID().toString().substring(0, 8),
                        call.getId(),
                        null));
                chip.add(btnDone);
            }
            callBannerPanel.add(chip);
        }
        callBannerPanel.setVisible(true);
        callBannerPanel.revalidate();
        callBannerPanel.repaint();
    }

    /** Logo tròn màu caramel với chữ CF. */
    public static class BrandMark extends JPanel {
        public BrandMark() {
            setOpaque(false);
            setPreferredSize(new Dimension(40, 40));
        }

        @Override
        protected void paintComponent(java.awt.Graphics g) {
            java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
            g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int d = Math.min(getWidth(), getHeight()) - 2;
            int y = (getHeight() - d) / 2;
            g2.setColor(CafeTheme.ACCENT_CARAMEL);
            g2.fillRoundRect(0, y, d, d, 12, 12);
            g2.setColor(Color.WHITE);
            g2.setFont(new java.awt.Font(CafeTheme.FONT_UI_FAMILY, java.awt.Font.BOLD, 15));
            java.awt.FontMetrics fm = g2.getFontMetrics();
            String t = "CF";
            g2.drawString(t, (d - fm.stringWidth(t)) / 2, y + (d + fm.getAscent() - fm.getDescent()) / 2);
            g2.dispose();
        }
    }

    @Override
    public void onConnectionStatusChanged(boolean connected, String message) {
        if (connected) {
            lblConnBadge.setText("Trực tuyến");
            lblConnBadge.setForeground(CafeTheme.GREEN_FG);
            lblConnBadge.setBackground(CafeTheme.GREEN_BG);
            btnSimDrop.setText("Thử mất mạng");
        } else {
            lblConnBadge.setText("Đang mất kết nối");
            lblConnBadge.setForeground(CafeTheme.RED_FG);
            lblConnBadge.setBackground(CafeTheme.RED_BG);
            btnSimDrop.setText("Kết nối lại");
        }
    }
}
