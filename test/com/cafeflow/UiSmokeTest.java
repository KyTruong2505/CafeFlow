package com.cafeflow;

import com.cafeflow.client.net.CafeNetworkClient;
import com.cafeflow.client.net.CafeRmiClient;
import com.cafeflow.client.net.MulticastDiscoveryClient;
import com.cafeflow.client.ui.CafeTheme;
import com.cafeflow.client.ui.ClientContext;
import com.cafeflow.client.ui.CustomerAppFrame;
import com.cafeflow.client.ui.LoginFrame;
import com.cafeflow.client.ui.MainAppFrame;
import com.cafeflow.common.protocol.ProtocolPayloads.CustomerJoinResult;
import com.cafeflow.common.protocol.ProtocolPayloads.LoginResult;
import com.cafeflow.server.CafeAdminRemoteImpl;
import com.cafeflow.server.CafeStore;
import com.cafeflow.server.HttpSocketServer;
import com.cafeflow.server.PersistenceManager;
import com.cafeflow.server.ServerMonitorFrame;
import com.cafeflow.server.TcpServerEngine;

import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.nio.file.Files;
import java.nio.file.Path;

public final class UiSmokeTest {
    public static void runAll(TestRunner runner) {
        runner.run("CafeTheme selects a Vietnamese-complete font without missing glyphs", UiSmokeTest::testVietnameseFontSupport);
        runner.run("Swing ServerMonitorFrame, Staff LoginFrame, MainAppFrame, and standalone CustomerAppFrame initialize cleanly", UiSmokeTest::testSwingFramesMount);
    }

    private static void testVietnameseFontSupport() {
        Font f = CafeTheme.FONT_BODY;
        int badIdx = f.canDisplayUpTo("Cà phê Sữa Đá - Đang pha chế - Sẵn sàng - 35.000 đ");
        TestAssert.assertEquals(-1, badIdx, "Resolved UI font (" + f.getFamily() + ") must display all Vietnamese glyphs");
    }

    private static void testSwingFramesMount() throws Exception {
        if (GraphicsEnvironment.isHeadless()) {
            System.out.println("  [SKIP-INFO] Headless environment detected");
            return;
        }
        Path tempDir = Files.createTempDirectory("cafeflow-ui-smoke-");
        CafeStore store = new CafeStore(new PersistenceManager(tempDir));
        TcpServerEngine tcpServer = new TcpServerEngine(store, 0, null);
        tcpServer.start();
        HttpSocketServer httpServer = new HttpSocketServer(store, tcpServer, 0, "127.0.0.1", null);
        httpServer.start();
        int rmiPort = 12099;
        CafeAdminRemoteImpl rmiServer = new CafeAdminRemoteImpl(store, tcpServer, null);
        rmiServer.startRegistryAndBind("127.0.0.1", rmiPort);

        CafeNetworkClient netClient = new CafeNetworkClient();
        LoginResult login = netClient.connectAndLogin("127.0.0.1", tcpServer.getListeningPort(), "admin", "123456");

        CafeNetworkClient guestClient = new CafeNetworkClient();
        CustomerJoinResult guestJoin = guestClient.connectAsCustomer("127.0.0.1", tcpServer.getListeningPort(), "B05");

        final ServerMonitorFrame[] monitorRef = new ServerMonitorFrame[1];
        final LoginFrame[] loginRef = new LoginFrame[1];
        final MainAppFrame[] mainRef = new MainAppFrame[1];
        final CustomerAppFrame[] customerRef = new CustomerAppFrame[1];
        final ClientContext[] ctxRef = new ClientContext[1];

        try {
            SwingUtilities.invokeAndWait(() -> {
                CafeTheme.applyGlobalLookAndFeel();
                monitorRef[0] = new ServerMonitorFrame(tcpServer, httpServer, store, () -> {});
                TestAssert.assertEquals(12, monitorRef[0].getRenderedQrTableCount(),
                        "ServerMonitorFrame renders 12 table QR cards");
                loginRef[0] = new LoginFrame();

                CafeRmiClient rmiClient = new CafeRmiClient("127.0.0.1", rmiPort);
                MulticastDiscoveryClient mcastClient = new MulticastDiscoveryClient();
                ctxRef[0] = new ClientContext(netClient, rmiClient, mcastClient, login.user, login.snapshot, 19877);
                mainRef[0] = new MainAppFrame(ctxRef[0]);
                customerRef[0] = new CustomerAppFrame(
                        guestClient, "127.0.0.1", tcpServer.getListeningPort(), guestJoin.customerSnapshot, null);

                JTabbedPane tabs = findFirstTabbedPane(mainRef[0]);
                TestAssert.assertNotNull(tabs, "MainAppFrame must contain JTabbedPane");
                TestAssert.assertEquals(5, tabs.getTabCount(), "Admin user must see all 5 tabs");
                TestAssert.assertEquals(null, findFirstTabbedPane(customerRef[0]),
                        "Standalone CustomerAppFrame must NOT contain staff/admin tabs");
            });
            Thread.sleep(500L);
        } finally {
            SwingUtilities.invokeAndWait(() -> {
                if (customerRef[0] != null) customerRef[0].dispose();
                if (mainRef[0] != null) mainRef[0].dispose();
                if (loginRef[0] != null) loginRef[0].dispose();
                if (monitorRef[0] != null) monitorRef[0].dispose();
            });
            guestClient.disconnect();
            if (ctxRef[0] != null) ctxRef[0].shutdown();
            rmiServer.stopAndUnexport();
            httpServer.stop();
            tcpServer.stop();
        }
    }

    private static JTabbedPane findFirstTabbedPane(Container root) {
        for (Component c : root.getComponents()) {
            if (c instanceof JTabbedPane tp) {
                return tp;
            }
            if (c instanceof Container child) {
                JTabbedPane found = findFirstTabbedPane(child);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
