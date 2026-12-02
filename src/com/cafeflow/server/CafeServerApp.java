package com.cafeflow.server;

import com.cafeflow.client.ui.CafeTheme;
import com.cafeflow.common.protocol.NetworkConstants;

import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.net.InetAddress;
import java.nio.file.Path;

/**
 * Điểm khởi chạy CaféFlow Server (TCP ServerSocket + UDP Multicast + Java RMI + Lưu trữ tập tin).
 */
public class CafeServerApp {
    public static void main(String[] args) throws Exception {
        CafeTheme.ensureUtf8Console();
        boolean noGui = false;
        int tcpPort = NetworkConstants.DEFAULT_TCP_PORT;
        int rmiPort = NetworkConstants.DEFAULT_RMI_PORT;
        int mcastPort = NetworkConstants.DEFAULT_MULTICAST_PORT;
        Path dataDir = Path.of("data");

        for (String arg : args) {
            if ("--nogui".equalsIgnoreCase(arg)) {
                noGui = true;
            } else if (arg.startsWith("--port=")) {
                tcpPort = Integer.parseInt(arg.substring("--port=".length()));
            } else if (arg.startsWith("--rmi-port=")) {
                rmiPort = Integer.parseInt(arg.substring("--rmi-port=".length()));
            } else if (arg.startsWith("--mcast-port=")) {
                mcastPort = Integer.parseInt(arg.substring("--mcast-port=".length()));
            } else if (arg.startsWith("--data-dir=")) {
                dataDir = Path.of(arg.substring("--data-dir=".length()));
            }
        }

        PersistenceManager persistence = new PersistenceManager(dataDir);
        CafeStore store = new CafeStore(persistence);

        InetAddress localHost = InetAddress.getLocalHost();
        String hostIp = localHost.getHostAddress();

        final ServerEventListener[] listenerHolder = new ServerEventListener[1];
        ServerEventListener dispatcher = new ServerEventListener() {
            @Override
            public void onNetworkLog(String category, String message) {
                System.out.println("[" + category + "] " + message);
                if (listenerHolder[0] != null) {
                    listenerHolder[0].onNetworkLog(category, message);
                }
            }

            @Override
            public void onStateOrConnectionsChanged() {
                if (listenerHolder[0] != null) {
                    listenerHolder[0].onStateOrConnectionsChanged();
                }
            }
        };

        TcpServerEngine tcpServer = new TcpServerEngine(store, tcpPort, dispatcher);
        tcpServer.start();

        MulticastBroadcaster broadcaster = new MulticastBroadcaster(
                hostIp,
                tcpServer.getListeningPort(),
                rmiPort,
                NetworkConstants.DEFAULT_MULTICAST_GROUP,
                mcastPort,
                dispatcher);
        broadcaster.start();

        CafeAdminRemoteImpl rmiService = new CafeAdminRemoteImpl(store, tcpServer, dispatcher);
        rmiService.startRegistryAndBind(hostIp, rmiPort);

        tcpServer.attachAuxiliaryServices(broadcaster, rmiService, rmiPort);

        Runnable shutdown = () -> {
            broadcaster.stop();
            rmiService.stopAndUnexport();
            tcpServer.stop();
        };
        Runtime.getRuntime().addShutdownHook(new Thread(shutdown, "CafeFlow-Shutdown"));

        System.out.println("====================================================");
        System.out.println("  CAFEFLOW SERVER READY");
        System.out.println("  Host / IP       : " + localHost.getHostName() + " (" + hostIp + ")");
        System.out.println("  TCP ServerSocket: " + tcpServer.getListeningPort());
        System.out.println("  UDP Multicast   : " + NetworkConstants.DEFAULT_MULTICAST_GROUP + ":" + mcastPort);
        System.out.println("  Java RMI        : rmi://" + hostIp + ":" + rmiPort + "/" + NetworkConstants.RMI_SERVICE_NAME);
        System.out.println("  Data Dir        : " + dataDir.toAbsolutePath());
        System.out.println("====================================================");

        if (!noGui && !GraphicsEnvironment.isHeadless()) {
            SwingUtilities.invokeLater(() -> {
                CafeTheme.applyGlobalLookAndFeel();
                ServerMonitorFrame frame = new ServerMonitorFrame(tcpServer, shutdown);
                listenerHolder[0] = frame;
                frame.setVisible(true);
                frame.onNetworkLog("SYSTEM", "Server đã sẵn sàng trên IP " + hostIp);
            });
        } else {
            Thread.currentThread().join();
        }
    }
}
