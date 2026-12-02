package com.cafeflow.client;

import com.cafeflow.client.ui.CafeTheme;
import com.cafeflow.client.ui.CustomerAppFrame;
import com.cafeflow.common.protocol.NetworkConstants;

import javax.swing.SwingUtilities;

/**
 * Ứng dụng giao diện riêng dành cho Khách hàng tự đặt món tại quán CaféFlow.
 */
public class CafeCustomerApp {
    public static void main(String[] args) {
        CafeTheme.ensureUtf8Console();
        String host = "127.0.0.1";
        int tcpPort = NetworkConstants.DEFAULT_TCP_PORT;
        String tableCode = null;

        for (String arg : args) {
            if (arg.startsWith("--table=")) {
                tableCode = arg.substring("--table=".length());
            } else if (arg.startsWith("--customer=")) {
                tableCode = arg.substring("--customer=".length());
            } else if (arg.startsWith("--host=")) {
                host = arg.substring("--host=".length());
            } else if (arg.startsWith("--port=")) {
                tcpPort = Integer.parseInt(arg.substring("--port=".length()));
            }
        }

        final String fHost = host;
        final int fPort = tcpPort;
        final String fTable = tableCode;

        SwingUtilities.invokeLater(() -> {
            CafeTheme.applyGlobalLookAndFeel();
            new CustomerAppFrame(fHost, fPort, fTable).setVisible(true);
        });
    }
}
