package com.cafeflow.client.net;

import com.cafeflow.common.protocol.NetworkConstants;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.InetAddress;
import java.net.MulticastSocket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

/**
 * Khám phá Server & lắng nghe thông báo UDP Multicast (Bài 7 & Bài 8 - Lập trình mạng).
 */
public class MulticastDiscoveryClient {
    public static class DiscoveredServer {
        public final String host;
        public final int tcpPort;
        public final int rmiPort;
        public final String serverName;

        public DiscoveredServer(String host, int tcpPort, int rmiPort, String serverName) {
            this.host = host;
            this.tcpPort = tcpPort;
            this.rmiPort = rmiPort;
            this.serverName = serverName;
        }
    }

    private volatile boolean listening = false;
    private MulticastSocket listenerSocket;
    private InetAddress groupAddress;
    private Thread listenerThread;

    @SuppressWarnings("deprecation")
    public static DiscoveredServer discoverServer(String groupAddr, int multicastPort, int timeoutMs)
            throws IOException {
        InetAddress group = InetAddress.getByName(groupAddr);
        try (MulticastSocket socket = new MulticastSocket(multicastPort)) {
            socket.setSoTimeout(timeoutMs);
            socket.joinGroup(group);
            long deadline = System.currentTimeMillis() + timeoutMs;
            byte[] buf = new byte[1024];

            while (System.currentTimeMillis() < deadline) {
                DatagramPacket packet = new DatagramPacket(buf, buf.length);
                try {
                    socket.receive(packet);
                } catch (SocketTimeoutException timeout) {
                    break;
                }
                String msg = new String(packet.getData(), 0, packet.getLength(), StandardCharsets.UTF_8).trim();
                if (msg.startsWith(NetworkConstants.MULTICAST_DISCOVERY_PREFIX + "|")) {
                    String[] parts = msg.split("\\|");
                    if (parts.length >= 5) {
                        String ip = parts[1];
                        int tcpPort = Integer.parseInt(parts[2]);
                        int rmiPort = Integer.parseInt(parts[3]);
                        String name = parts[4];
                        socket.leaveGroup(group);
                        return new DiscoveredServer(ip, tcpPort, rmiPort, name);
                    }
                }
            }
            socket.leaveGroup(group);
            return null;
        }
    }

    @SuppressWarnings("deprecation")
    public void startEventListener(String groupAddr, int multicastPort, Consumer<String> onMessage) {
        stopEventListener();
        try {
            groupAddress = InetAddress.getByName(groupAddr);
            listenerSocket = new MulticastSocket(multicastPort);
            listenerSocket.joinGroup(groupAddress);
            listening = true;
            listenerThread = new Thread(() -> {
                byte[] buf = new byte[1024];
                while (listening) {
                    try {
                        DatagramPacket pkt = new DatagramPacket(buf, buf.length);
                        listenerSocket.receive(pkt);
                        String msg = new String(pkt.getData(), 0, pkt.getLength(), StandardCharsets.UTF_8).trim();
                        if (msg.startsWith(NetworkConstants.MULTICAST_EVENT_PREFIX + "|") && onMessage != null) {
                            onMessage.accept(msg);
                        }
                    } catch (IOException e) {
                        if (listening) {
                            break;
                        }
                    }
                }
            }, "Client-Multicast-Listener");
            listenerThread.setDaemon(true);
            listenerThread.start();
        } catch (IOException ignored) {
        }
    }

    @SuppressWarnings("deprecation")
    public void stopEventListener() {
        listening = false;
        if (listenerSocket != null) {
            try {
                if (groupAddress != null) {
                    listenerSocket.leaveGroup(groupAddress);
                }
            } catch (IOException ignored) {
            }
            listenerSocket.close();
        }
        if (listenerThread != null) {
            listenerThread.interrupt();
        }
    }
}
