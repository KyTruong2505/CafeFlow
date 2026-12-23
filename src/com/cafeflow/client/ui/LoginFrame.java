package com.cafeflow.client.ui;

import com.cafeflow.client.net.CafeNetworkClient;
import com.cafeflow.client.net.CafeRmiClient;
import com.cafeflow.client.net.MulticastDiscoveryClient;
import com.cafeflow.client.net.MulticastDiscoveryClient.DiscoveredServer;
import com.cafeflow.common.protocol.NetworkConstants;
import com.cafeflow.common.protocol.ProtocolPayloads.LoginResult;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;

/**
 * Màn hình đăng nhập dành riêng cho Nhân viên & Quản lý (POS).
 */
public class LoginFrame extends JFrame {
    private String serverHost = "127.0.0.1";
    private int tcpPort = NetworkConstants.DEFAULT_TCP_PORT;
    private int rmiPort = NetworkConstants.DEFAULT_RMI_PORT;
    private int mcastPort = NetworkConstants.DEFAULT_MULTICAST_PORT;

    private final JTextField txtUsername = CafeTheme.createStyledInput("phucvu", 20);
    private final JPasswordField txtPassword = new JPasswordField("123456");
    private final JLabel lblStatus = new JLabel("Sẵn sàng kết nối tới máy chủ CaféFlow");
    private final JButton btnLogin = CafeTheme.primaryButton("Đăng nhập hệ thống");
    private final JButton btnNetConfig = CafeTheme.secondaryButton("Cấu hình mạng (127.0.0.1:8888)");

    public LoginFrame() {
        super("CaféFlow POS - Đăng nhập Nhân viên & Quản lý");
        setSize(940, 560);
        setMinimumSize(new Dimension(880, 520));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        CafeTheme.styleInput(txtPassword);

        JPanel root = new JPanel(new GridLayout(1, 2));

        // Left branding panel (pure Swing labels - no HTML font fallback issues)
        JPanel hero = new JPanel(new BorderLayout(0, 16));
        hero.setBackground(CafeTheme.BG_SIDEBAR);
        hero.setBorder(BorderFactory.createEmptyBorder(32, 30, 28, 30));

        JPanel heroBody = new JPanel();
        heroBody.setLayout(new BoxLayout(heroBody, BoxLayout.Y_AXIS));
        heroBody.setOpaque(false);

        JPanel brandRow = new JPanel(new BorderLayout(12, 0));
        brandRow.setOpaque(false);
        brandRow.setAlignmentX(LEFT_ALIGNMENT);
        brandRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        MainAppFrame.BrandMark mark = new MainAppFrame.BrandMark();
        brandRow.add(mark, BorderLayout.WEST);
        JLabel brand = new JLabel("CaféFlow POS");
        brand.setFont(CafeTheme.FONT_HERO);
        brand.setForeground(Color.WHITE);
        brandRow.add(brand, BorderLayout.CENTER);

        JLabel sub = new JLabel("Vận hành quán cà phê tinh gọn & đồng bộ");
        sub.setFont(CafeTheme.FONT_SECTION);
        sub.setForeground(new Color(202, 195, 187));
        sub.setAlignmentX(LEFT_ALIGNMENT);

        heroBody.add(brandRow);
        heroBody.add(Box.createVerticalStrut(10));
        heroBody.add(sub);
        heroBody.add(Box.createVerticalStrut(24));

        String[][] highlights = {
                {"Phục vụ", "Sơ đồ bàn, chuyển / gộp bàn, khóa mã QR"},
                {"Pha chế", "Hàng chờ FIFO, cảnh báo món chờ lâu"},
                {"Thu ngân", "Voucher, giảm tay, tiền mặt & VietQR"},
                {"Quản lý", "Biểu đồ doanh thu theo giờ / ngày, top món"},
                {"Đa thiết bị", "App máy tính, Web POS (/staff), QR tại bàn"}
        };
        for (String[] item : highlights) {
            JPanel line = new JPanel(new GridLayout(2, 1, 0, 1));
            line.setOpaque(false);
            line.setAlignmentX(LEFT_ALIGNMENT);
            line.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
            JLabel k = new JLabel(item[0]);
            k.setFont(CafeTheme.FONT_BODY_BOLD);
            k.setForeground(new Color(235, 212, 195));
            JLabel v = new JLabel(item[1]);
            v.setFont(CafeTheme.FONT_BODY);
            v.setForeground(new Color(196, 189, 182));
            line.add(k);
            line.add(v);
            heroBody.add(line);
            heroBody.add(Box.createVerticalStrut(10));
        }

        JLabel demoHint = new JLabel("Mật khẩu mặc định tài khoản mẫu: 123456");
        demoHint.setFont(CafeTheme.FONT_SMALL);
        demoHint.setForeground(new Color(168, 162, 158));

        hero.add(heroBody, BorderLayout.CENTER);
        hero.add(demoHint, BorderLayout.SOUTH);

        // Right login form
        JPanel rightWrap = new JPanel(new BorderLayout(0, 16));
        rightWrap.setBackground(CafeTheme.BG_CREAM);
        rightWrap.setBorder(BorderFactory.createEmptyBorder(28, 32, 24, 32));

        JPanel titleHead = new JPanel(new GridLayout(2, 1, 2, 4));
        titleHead.setOpaque(false);
        JLabel formTitle = new JLabel("Đăng nhập ca làm việc");
        formTitle.setFont(CafeTheme.FONT_TITLE);
        formTitle.setForeground(CafeTheme.ACCENT_ESPRESSO);
        JLabel formSub = new JLabel("Nhập tài khoản nhân viên hoặc chọn nhanh vai trò để dùng thử");
        formSub.setFont(CafeTheme.FONT_SMALL);
        formSub.setForeground(CafeTheme.TEXT_MUTED);
        titleHead.add(formTitle);
        titleHead.add(formSub);

        JPanel formCard = CafeTheme.createCardPanel();
        formCard.setLayout(new BoxLayout(formCard, BoxLayout.Y_AXIS));

        JLabel lblUser = new JLabel("Tên đăng nhập");
        lblUser.setFont(CafeTheme.FONT_BODY_BOLD);
        lblUser.setAlignmentX(LEFT_ALIGNMENT);
        txtUsername.setAlignmentX(LEFT_ALIGNMENT);
        txtUsername.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));

        JLabel lblPass = new JLabel("Mật khẩu");
        lblPass.setFont(CafeTheme.FONT_BODY_BOLD);
        lblPass.setAlignmentX(LEFT_ALIGNMENT);
        txtPassword.setAlignmentX(LEFT_ALIGNMENT);
        txtPassword.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));

        JLabel lblQuick = new JLabel("Chọn nhanh tài khoản:");
        lblQuick.setFont(CafeTheme.FONT_SMALL_BOLD);
        lblQuick.setForeground(CafeTheme.TEXT_MUTED);
        lblQuick.setAlignmentX(LEFT_ALIGNMENT);

        JPanel quickGrid = new JPanel(new GridLayout(2, 3, 6, 6));
        quickGrid.setOpaque(false);
        quickGrid.setAlignmentX(LEFT_ALIGNMENT);
        quickGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 76));

        String[][] demos = {
                {"admin", "Admin (Đủ quyền)"},
                {"phucvu", "Phục vụ"},
                {"phache", "Pha chế"},
                {"thungan", "Thu ngân 1"},
                {"thungan2", "Thu ngân 2"},
                {"quanly", "Quản lý"}
        };
        for (String[] d : demos) {
            JButton b = CafeTheme.secondaryButton(d[1]);
            b.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
            b.addActionListener(e -> {
                txtUsername.setText(d[0]);
                txtPassword.setText("123456");
            });
            quickGrid.add(b);
        }

        formCard.add(lblUser);
        formCard.add(Box.createVerticalStrut(4));
        formCard.add(txtUsername);
        formCard.add(Box.createVerticalStrut(12));
        formCard.add(lblPass);
        formCard.add(Box.createVerticalStrut(4));
        formCard.add(txtPassword);
        formCard.add(Box.createVerticalStrut(14));
        formCard.add(lblQuick);
        formCard.add(Box.createVerticalStrut(6));
        formCard.add(quickGrid);

        JPanel bottom = new JPanel(new BorderLayout(0, 8));
        bottom.setOpaque(false);
        lblStatus.setFont(CafeTheme.FONT_SMALL);
        lblStatus.setForeground(CafeTheme.TEXT_MUTED);

        JPanel actionBtns = new JPanel(new GridLayout(2, 1, 0, 8));
        actionBtns.setOpaque(false);
        btnLogin.setPreferredSize(new Dimension(200, 42));
        actionBtns.add(btnLogin);
        actionBtns.add(btnNetConfig);

        bottom.add(lblStatus, BorderLayout.NORTH);
        bottom.add(actionBtns, BorderLayout.SOUTH);

        rightWrap.add(titleHead, BorderLayout.NORTH);
        rightWrap.add(formCard, BorderLayout.CENTER);
        rightWrap.add(bottom, BorderLayout.SOUTH);

        root.add(hero);
        root.add(rightWrap);
        setContentPane(root);

        getRootPane().setDefaultButton(btnLogin);
        btnNetConfig.addActionListener(e -> openNetworkConfigDialog());
        btnLogin.addActionListener(e -> performLogin());
    }

    private void openNetworkConfigDialog() {
        JDialog dlg = new JDialog(this, "Cấu hình kết nối máy chủ", true);
        dlg.setSize(440, 290);
        dlg.setLocationRelativeTo(this);

        JPanel root = new JPanel(new BorderLayout(10, 12));
        CafeTheme.addPadding(root, 14, 16, 14, 16);

        JTextField txtHost = CafeTheme.createStyledInput(serverHost, 16);
        JTextField txtTcp = CafeTheme.createStyledInput(String.valueOf(tcpPort), 8);
        JTextField txtRmi = CafeTheme.createStyledInput(String.valueOf(rmiPort), 8);
        JTextField txtMcast = CafeTheme.createStyledInput(String.valueOf(mcastPort), 8);

        JPanel form = new JPanel(new GridLayout(4, 2, 8, 8));
        form.setOpaque(false);
        form.add(new JLabel("IP / Host Server:"));
        form.add(txtHost);
        form.add(new JLabel("Cổng TCP Socket:"));
        form.add(txtTcp);
        form.add(new JLabel("Cổng Java RMI:"));
        form.add(txtRmi);
        form.add(new JLabel("Cổng UDP Multicast:"));
        form.add(txtMcast);

        JLabel dlgStatus = new JLabel("Có thể tìm tự động Server đang chạy trong mạng LAN.");
        dlgStatus.setFont(CafeTheme.FONT_SMALL);
        dlgStatus.setForeground(CafeTheme.TEXT_MUTED);

        JButton btnFind = CafeTheme.caramelButton("Tìm Server LAN (Multicast)");
        btnFind.addActionListener(e -> {
            btnFind.setEnabled(false);
            dlgStatus.setText("Đang quét UDP Multicast...");
            int mp;
            try {
                mp = Integer.parseInt(txtMcast.getText().trim());
            } catch (NumberFormatException ex) {
                mp = NetworkConstants.DEFAULT_MULTICAST_PORT;
            }
            final int scanPort = mp;
            new SwingWorker<DiscoveredServer, Void>() {
                @Override
                protected DiscoveredServer doInBackground() throws Exception {
                    return MulticastDiscoveryClient.discoverServer(
                            NetworkConstants.DEFAULT_MULTICAST_GROUP, scanPort, 2500);
                }

                @Override
                protected void done() {
                    btnFind.setEnabled(true);
                    try {
                        DiscoveredServer found = get();
                        if (found == null) {
                            dlgStatus.setText("Không tìm thấy Server trong 2.5 giây.");
                        } else {
                            txtHost.setText(found.host);
                            txtTcp.setText(String.valueOf(found.tcpPort));
                            txtRmi.setText(String.valueOf(found.rmiPort));
                            dlgStatus.setText("Đã thấy " + found.serverName + " tại " + found.host);
                        }
                    } catch (Exception ex) {
                        dlgStatus.setText("Lỗi Multicast: " + ex.getMessage());
                    }
                }
            }.execute();
        });

        JButton btnPing = CafeTheme.secondaryButton("Ping Host");
        btnPing.addActionListener(e -> {
            String h = txtHost.getText().trim();
            new SwingWorker<Boolean, Void>() {
                @Override
                protected Boolean doInBackground() throws Exception {
                    return CafeNetworkClient.isHostReachable(h, 2000);
                }

                @Override
                protected void done() {
                    try {
                        dlgStatus.setText(get()
                                ? "Ping " + h + " thành công (isReachable = true)"
                                : "Host " + h + " không phản hồi ICMP");
                    } catch (Exception ex) {
                        dlgStatus.setText("Lỗi host: " + ex.getMessage());
                    }
                }
            }.execute();
        });

        JButton btnSave = CafeTheme.primaryButton("Lưu cấu hình");
        btnSave.addActionListener(e -> {
            try {
                serverHost = txtHost.getText().trim();
                tcpPort = Integer.parseInt(txtTcp.getText().trim());
                rmiPort = Integer.parseInt(txtRmi.getText().trim());
                mcastPort = Integer.parseInt(txtMcast.getText().trim());
                btnNetConfig.setText("Cấu hình mạng (" + serverHost + ":" + tcpPort + ")");
                dlg.dispose();
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(dlg, "Số hiệu cổng phải là số nguyên.");
            }
        });

        JPanel btnBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        btnBar.setOpaque(false);
        btnBar.add(btnFind);
        btnBar.add(btnPing);
        btnBar.add(btnSave);

        JPanel foot = new JPanel(new BorderLayout(0, 8));
        foot.setOpaque(false);
        foot.add(dlgStatus, BorderLayout.NORTH);
        foot.add(btnBar, BorderLayout.SOUTH);

        root.add(form, BorderLayout.CENTER);
        root.add(foot, BorderLayout.SOUTH);
        dlg.setContentPane(root);
        dlg.setVisible(true);
    }

    private void performLogin() {
        String username = txtUsername.getText().trim();
        String password = new String(txtPassword.getPassword());

        btnLogin.setEnabled(false);
        lblStatus.setText("Đang kết nối máy chủ và xác thực tài khoản...");

        new SwingWorker<LoginResult, Void>() {
            private final CafeNetworkClient netClient = new CafeNetworkClient();

            @Override
            protected LoginResult doInBackground() throws Exception {
                return netClient.connectAndLogin(serverHost, tcpPort, username, password);
            }

            @Override
            protected void done() {
                btnLogin.setEnabled(true);
                try {
                    LoginResult res = get();
                    CafeRmiClient rmiClient = new CafeRmiClient(serverHost, rmiPort);
                    MulticastDiscoveryClient mcastClient = new MulticastDiscoveryClient();
                    ClientContext ctx = new ClientContext(
                            netClient, rmiClient, mcastClient, res.user, res.snapshot, mcastPort);
                    MainAppFrame mainFrame = new MainAppFrame(ctx);
                    mainFrame.setVisible(true);
                    dispose();
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    lblStatus.setText("Đăng nhập thất bại: " + cause.getMessage());
                    JOptionPane.showMessageDialog(LoginFrame.this,
                            "Không thể đăng nhập: " + cause.getMessage(),
                            "Lỗi đăng nhập", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }
}
