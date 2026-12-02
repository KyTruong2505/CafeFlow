package com.cafeflow.client;

import com.cafeflow.client.net.CafeNetworkClient;
import com.cafeflow.client.ui.CafeTheme;
import com.cafeflow.client.ui.CustomerOrderFrame;
import com.cafeflow.client.ui.LoginFrame;
import com.cafeflow.common.protocol.NetworkConstants;
import com.cafeflow.common.protocol.ProtocolPayloads.CustomerJoinResult;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

public class CafeClientApp {
    public static void main(String[] args) {
        String customerTable = null;
        String host = "127.0.0.1";
        int tcpPort = NetworkConstants.DEFAULT_TCP_PORT;

        for (String arg : args) {
            if ("--customer".equalsIgnoreCase(arg)) {
                customerTable = "B01";
            } else if (arg.startsWith("--customer=")) {
                customerTable = arg.substring("--customer=".length());
            } else if (arg.startsWith("--host=")) {
                host = arg.substring("--host=".length());
            } else if (arg.startsWith("--port=")) {
                tcpPort = Integer.parseInt(arg.substring("--port=".length()));
            }
        }

        final String targetTable = customerTable;
        final String targetHost = host;
        final int targetPort = tcpPort;

        SwingUtilities.invokeLater(() -> {
            CafeTheme.applyGlobalLookAndFeel();
            if (targetTable != null) {
                try {
                    CafeNetworkClient netClient = new CafeNetworkClient();
                    CustomerJoinResult join = netClient.connectAsCustomer(targetHost, targetPort, targetTable);
                    new CustomerOrderFrame(netClient, join.customerSnapshot).setVisible(true);
                    return;
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(null,
                            "Không kết nối trực tiếp được tới " + targetTable + ": " + ex.getMessage()
                                    + "\nMở màn hình kết nối để chọn Server.",
                            "Thông báo", JOptionPane.WARNING_MESSAGE);
                }
            }
            new LoginFrame().setVisible(true);
        });
    }
}
