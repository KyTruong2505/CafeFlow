package com.cafeflow.client.ui;

import com.cafeflow.client.net.CafeNetworkClient;
import com.cafeflow.client.net.CafeRmiClient;
import com.cafeflow.client.net.MulticastDiscoveryClient;
import com.cafeflow.client.net.MulticastDiscoveryClient.DiscoveredServer;
import com.cafeflow.common.protocol.NetworkConstants;
import com.cafeflow.common.protocol.ProtocolPayloads.CustomerJoinResult;
import com.cafeflow.common.protocol.ProtocolPayloads.LoginResult;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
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
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;

public class LoginFrame extends JFrame {
    private final JTextField txtHost = new JTextField("127.0.0.1");
    private final JTextField txtTcpPort = new JTextField(String.valueOf(NetworkConstants.DEFAULT_TCP_PORT));
    private final JTextField txtRmiPort = new JTextField(String.valueOf(NetworkConstants.DEFAULT_RMI_PORT));
    private final JTextField txtMcastPort = new JTextField(String.valueOf(NetworkConstants.DEFAULT_MULTICAST_PORT));
    private final JTextField txtUsername = new JTextField("phucvu");
    private final JPasswordField txtPassword = new JPasswordField("123456");
    private final JLabel lblStatus = new JLabel("Sẵn sàng kết nối tới CaféFlow Server");
    private final JButton btnLogin = CafeTheme.primaryButton("Đăng nhập nhân viên");
    private final JButton btnCustomerKiosk = CafeTheme.caramelButton("Khách tự đặt món tại bàn");
    private final JComboBox<String> cbGuestTable = new JComboBox<>(new String[]{
            "B01", "B02", "B03", "B04", "B05", "B06", "B07", "B08", "B09", "B10", "B11", "B12"
    });
    private final JButton btnDiscover = CafeTheme.caramelButton("Tìm Server LAN (UDP Multicast)");
    private final JButton btnPing = CafeTheme.secondaryButton("Ping Host (InetAddress)");

    public LoginFrame() {
        super("CaféFlow — Đăng nhập POS & Quản lý Quán Cà phê");
        setSize(920, 560);
        setMinimumSize(new Dimension(860, 520));
        setResizable(true);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        JPanel root = new JPanel(new GridLayout(1, 2));

        // Left hero panel
        JPanel hero = new JPanel(new BorderLayout());
        hero.setBackground(CafeTheme.BG_SIDEBAR);
        hero.setBorder(BorderFactory.createEmptyBorder(34, 30, 34, 30));

        JPanel heroContent = new JPanel();
        heroContent.setLayout(new BoxLayout(heroContent, BoxLayout.Y_AXIS));
        heroContent.setOpaque(false);

        JLabel brand = new JLabel("CAFÉFLOW");
        brand.setFont(new Font("Segoe UI", Font.BOLD, 32));
        brand.setForeground(new Color(243, 198, 143));

        JLabel sub = new JLabel("<html>Hệ thống Quản lý & Gọi món tại bàn<br/>Kiến trúc Lập trình Mạng Java</html>");
        sub.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        sub.setForeground(new Color(235, 224, 212));

        JLabel features = new JLabel("<html><br/>"
                + "• <b>TCP ServerSocket đa tuyến</b> (Bài 3, 5, 6)<br/>"
                + "• <b>Tuần tự hóa đối tượng</b> & <b>reset()</b> (Bài 6)<br/>"
                + "• <b>Chống gửi trùng đơn</b> bằng RequestId<br/>"
                + "• <b>UDP Multicast</b> khám phá Server LAN (Bài 7, 8)<br/>"
                + "• <b>Java RMI</b> phân hệ Báo cáo & Quản trị (Bài 9)<br/>"
                + "• <b>Lưu trữ I/O</b> & Xuất hóa đơn UTF-8 (Bài 2)</html>");
        features.setFont(CafeTheme.FONT_BODY);
        features.setForeground(new Color(214, 199, 185));

        heroContent.add(brand);
        heroContent.add(Box.createVerticalStrut(8));
        heroContent.add(sub);
        heroContent.add(Box.createVerticalStrut(18));
        heroContent.add(features);

        JLabel demoHint = new JLabel("<html><i>Mật khẩu mặc định mọi tài khoản demo: <b>123456</b></i></html>");
        demoHint.setForeground(new Color(243, 198, 143));
        demoHint.setFont(CafeTheme.FONT_SMALL);

        hero.add(heroContent, BorderLayout.CENTER);
        hero.add(demoHint, BorderLayout.SOUTH);

        // Right login form
        JPanel formPanel = new JPanel(new BorderLayout(0, 10));
        formPanel.setBackground(CafeTheme.BG_CREAM);
        formPanel.setBorder(BorderFactory.createEmptyBorder(24, 28, 22, 28));

        JLabel formTitle = new JLabel("Kết nối & Đăng nhập nhân viên");
        formTitle.setFont(CafeTheme.FONT_TITLE);
        formTitle.setForeground(CafeTheme.ACCENT_ESPRESSO);

        JPanel fields = new JPanel(new GridBagLayout());
        fields.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 4, 5, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0.32;
        fields.add(new JLabel("IP / Host Server:"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.68;
        fields.add(txtHost, gbc);

        gbc.gridx = 0; gbc.gridy = 1; gbc.weightx = 0.32;
        fields.add(new JLabel("Cổng TCP / RMI / Mcast:"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.68;
        JPanel portsRow = new JPanel(new GridLayout(1, 3, 6, 0));
        portsRow.setOpaque(false);
        portsRow.add(txtTcpPort);
        portsRow.add(txtRmiPort);
        portsRow.add(txtMcastPort);
        fields.add(portsRow, gbc);

        gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 2;
        JPanel netToolsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        netToolsRow.setOpaque(false);
        netToolsRow.add(btnDiscover);
        netToolsRow.add(btnPing);
        fields.add(netToolsRow, gbc);
        gbc.gridwidth = 1;

        gbc.gridx = 0; gbc.gridy = 3; gbc.weightx = 0.32;
        fields.add(new JLabel("Tài khoản:"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.68;
        fields.add(txtUsername, gbc);

        gbc.gridx = 0; gbc.gridy = 4; gbc.weightx = 0.32;
        fields.add(new JLabel("Mật khẩu:"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.68;
        fields.add(txtPassword, gbc);

        gbc.gridx = 0; gbc.gridy = 5; gbc.gridwidth = 2;
        JPanel quickDemo = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 2));
        quickDemo.setOpaque(false);
        quickDemo.add(new JLabel("Chọn nhanh:"));
        String[][] demos = {
                {"admin", "Admin"},
                {"phucvu", "Phục vụ"},
                {"phache", "Pha chế"},
                {"thungan", "Thu ngân"},
                {"quanly", "Quản lý"}
        };
        for (String[] d : demos) {
            JButton b = CafeTheme.secondaryButton(d[1]);
            b.setMargin(new Insets(3, 8, 3, 8));
            b.addActionListener(e -> {
                txtUsername.setText(d[0]);
                txtPassword.setText("123456");
            });
            quickDemo.add(b);
        }
        fields.add(quickDemo, gbc);

        JPanel bottom = new JPanel(new BorderLayout(0, 8));
        bottom.setOpaque(false);
        lblStatus.setFont(CafeTheme.FONT_SMALL);
        lblStatus.setForeground(CafeTheme.TEXT_MUTED);
        btnLogin.setPreferredSize(new Dimension(200, 38));

        JPanel guestBox = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        guestBox.setBackground(CafeTheme.BG_SUBTLE);
        guestBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(CafeTheme.BORDER_WARM, 1),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        guestBox.add(new JLabel("Khách tại bàn:"));
        guestBox.add(cbGuestTable);
        guestBox.add(btnCustomerKiosk);

        JPanel actionsStack = new JPanel(new GridLayout(2, 1, 0, 8));
        actionsStack.setOpaque(false);
        actionsStack.add(btnLogin);
        actionsStack.add(guestBox);

        bottom.add(lblStatus, BorderLayout.NORTH);
        bottom.add(actionsStack, BorderLayout.SOUTH);

        formPanel.add(formTitle, BorderLayout.NORTH);
        formPanel.add(fields, BorderLayout.CENTER);
        formPanel.add(bottom, BorderLayout.SOUTH);

        root.add(hero);
        root.add(formPanel);
        setContentPane(root);

        getRootPane().setDefaultButton(btnLogin);
        btnDiscover.addActionListener(e -> runDiscovery());
        btnPing.addActionListener(e -> runPing());
        btnLogin.addActionListener(e -> performLogin());
        btnCustomerKiosk.addActionListener(e -> enterCustomerMode());
    }

    private void runDiscovery() {
        btnDiscover.setEnabled(false);
        lblStatus.setText("Đang lắng nghe UDP Multicast " + NetworkConstants.DEFAULT_MULTICAST_GROUP + "...");
        int mcastPort;
        try {
            mcastPort = Integer.parseInt(txtMcastPort.getText().trim());
        } catch (NumberFormatException ex) {
            mcastPort = NetworkConstants.DEFAULT_MULTICAST_PORT;
        }
        final int port = mcastPort;

        new SwingWorker<DiscoveredServer, Void>() {
            @Override
            protected DiscoveredServer doInBackground() throws Exception {
                return MulticastDiscoveryClient.discoverServer(
                        NetworkConstants.DEFAULT_MULTICAST_GROUP, port, 3000);
            }

            @Override
            protected void done() {
                btnDiscover.setEnabled(true);
                try {
                    DiscoveredServer found = get();
                    if (found == null) {
                        lblStatus.setText("Không thấy gói Multicast Server trong 3 giây (hãy kiểm tra Server đã bật chưa).");
                    } else {
                        txtHost.setText(found.host);
                        txtTcpPort.setText(String.valueOf(found.tcpPort));
                        txtRmiPort.setText(String.valueOf(found.rmiPort));
                        lblStatus.setText("Đã tìm thấy " + found.serverName + " tại " + found.host + ":" + found.tcpPort);
                    }
                } catch (Exception ex) {
                    lblStatus.setText("Lỗi Multicast: " + ex.getMessage());
                }
            }
        }.execute();
    }

    private void runPing() {
        String host = txtHost.getText().trim();
        btnPing.setEnabled(false);
        lblStatus.setText("Đang kiểm tra InetAddress.isReachable(" + host + ")...");
        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                return CafeNetworkClient.isHostReachable(host, 2000);
            }

            @Override
            protected void done() {
                btnPing.setEnabled(true);
                try {
                    boolean ok = get();
                    lblStatus.setText(ok
                            ? "Host " + host + " phản hồi thành công (InetAddress.isReachable = true)"
                            : "Host " + host + " không phản hồi ICMP/Echo");
                } catch (Exception ex) {
                    lblStatus.setText("Không phân giải được host '" + host + "': " + ex.getMessage());
                }
            }
        }.execute();
    }

    private void performLogin() {
        String host = txtHost.getText().trim();
        String username = txtUsername.getText().trim();
        String password = new String(txtPassword.getPassword());

        int tcpPort;
        int rmiPort;
        int mcastPort;
        try {
            tcpPort = Integer.parseInt(txtTcpPort.getText().trim());
            rmiPort = Integer.parseInt(txtRmiPort.getText().trim());
            mcastPort = Integer.parseInt(txtMcastPort.getText().trim());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Số hiệu cổng phải là số nguyên hợp lệ.",
                    "Lỗi nhập liệu", JOptionPane.WARNING_MESSAGE);
            return;
        }

        btnLogin.setEnabled(false);
        lblStatus.setText("Đang kết nối TCP Socket và xác thực tài khoản...");

        new SwingWorker<LoginResult, Void>() {
            private final CafeNetworkClient netClient = new CafeNetworkClient();

            @Override
            protected LoginResult doInBackground() throws Exception {
                return netClient.connectAndLogin(host, tcpPort, username, password);
            }

            @Override
            protected void done() {
                btnLogin.setEnabled(true);
                try {
                    LoginResult res = get();
                    CafeRmiClient rmiClient = new CafeRmiClient(host, rmiPort);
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

    private void enterCustomerMode() {
        String host = txtHost.getText().trim();
        String tableCode = (String) cbGuestTable.getSelectedItem();
        int tcpPort;
        try {
            tcpPort = Integer.parseInt(txtTcpPort.getText().trim());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Số hiệu cổng TCP không hợp lệ.",
                    "Lỗi nhập liệu", JOptionPane.WARNING_MESSAGE);
            return;
        }

        btnCustomerKiosk.setEnabled(false);
        lblStatus.setText("Đang mở Kiosk tự đặt món cho " + tableCode + "...");

        new SwingWorker<CustomerJoinResult, Void>() {
            private final CafeNetworkClient netClient = new CafeNetworkClient();

            @Override
            protected CustomerJoinResult doInBackground() throws Exception {
                return netClient.connectAsCustomer(host, tcpPort, tableCode);
            }

            @Override
            protected void done() {
                btnCustomerKiosk.setEnabled(true);
                try {
                    CustomerJoinResult join = get();
                    CustomerOrderFrame kiosk = new CustomerOrderFrame(netClient, join.customerSnapshot);
                    kiosk.setVisible(true);
                    dispose();
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    lblStatus.setText("Không mở được Kiosk bàn: " + cause.getMessage());
                    JOptionPane.showMessageDialog(LoginFrame.this,
                            "Không mở được màn hình tự đặt món: " + cause.getMessage(),
                            "Lỗi kết nối bàn", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }
}
