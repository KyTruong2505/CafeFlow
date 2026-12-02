package com.cafeflow.server;

import com.cafeflow.common.protocol.NetworkConstants;
import com.cafeflow.common.protocol.PushEventType;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.InetAddress;
import java.net.MulticastSocket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Phát quảng bá UDP Multicast trong mạng LAN (Bài 7 & Bài 8 - Lập trình mạng):
 * 1) Gói tin định danh Server (LAN Discovery Beacon)
 * 2) Gói tin thông báo sự kiện 1-nhiều (Multicast Event Pulse)
 */
public class MulticastBroadcaster {
    private final String advertisedHost;
    private final int tcpPort;
    private final int rmiPort;
    private final String multicastGroup;
    private final int multicastPort;
    private final ServerEventListener listener;
    private final AtomicLong packetsSent = new AtomicLong(0);

    private volatile boolean running = false;
    private MulticastSocket socket;
    private InetAddress groupAddress;
    private Thread beaconThread;

    public MulticastBroadcaster(
            String advertisedHost,
            int tcpPort,
            int rmiPort,
            String multicastGroup,
            int multicastPort) {
        this(advertisedHost, tcpPort, rmiPort, multicastGroup, multicastPort, null);
    }

    public MulticastBroadcaster(
            String advertisedHost,
            int tcpPort,
            int rmiPort,
            String multicastGroup,
            int multicastPort,
            ServerEventListener listener) {
        this.advertisedHost = advertisedHost;
        this.tcpPort = tcpPort;
        this.rmiPort = rmiPort;
        this.multicastGroup = multicastGroup;
        this.multicastPort = multicastPort;
        this.listener = listener;
    }

    @SuppressWarnings("deprecation")
    public void start() {
        try {
            groupAddress = InetAddress.getByName(multicastGroup);
            socket = new MulticastSocket();
            socket.setTimeToLive(1);
            socket.joinGroup(groupAddress);
            running = true;

            beaconThread = new Thread(this::beaconLoop, "UDP-Multicast-Beacon");
            beaconThread.setDaemon(true);
            beaconThread.start();
            log("MULTICAST", "Đang phát beacon khám phá Server tại " + multicastGroup + ":" + multicastPort);
        } catch (IOException e) {
            log("MULTICAST", "Cảnh báo: không khởi động được Multicast (" + e.getMessage() + ")");
        }
    }

    private void beaconLoop() {
        while (running) {
            String msg = NetworkConstants.MULTICAST_DISCOVERY_PREFIX
                    + "|" + advertisedHost
                    + "|" + tcpPort
                    + "|" + rmiPort
                    + "|CaféFlow Coffee House";
            sendMulticastMessage(msg);
            try {
                Thread.sleep(1000L);
            } catch (InterruptedException e) {
                break;
            }
        }
    }

    public void broadcastEventPulse(PushEventType type, long stateVersion) {
        if (!running) {
            return;
        }
        String msg = NetworkConstants.MULTICAST_EVENT_PREFIX + "|" + type.name() + "|" + stateVersion;
        sendMulticastMessage(msg);
        log("MULTICAST", "Phát xung 1-nhiều: " + msg);
    }

    private synchronized void sendMulticastMessage(String payload) {
        if (!running || socket == null || groupAddress == null) {
            return;
        }
        try {
            byte[] data = payload.getBytes(StandardCharsets.UTF_8);
            DatagramPacket packet = new DatagramPacket(data, data.length, groupAddress, multicastPort);
            socket.send(packet);
            packetsSent.incrementAndGet();
        } catch (IOException ignored) {
        }
    }

    public String getMulticastGroup() {
        return multicastGroup;
    }

    public int getMulticastPort() {
        return multicastPort;
    }

    public long getPacketsSent() {
        return packetsSent.get();
    }

    private void log(String cat, String msg) {
        if (listener != null) {
            listener.onNetworkLog(cat, msg);
        }
    }

    @SuppressWarnings("deprecation")
    public void stop() {
        running = false;
        if (beaconThread != null) {
            beaconThread.interrupt();
        }
        if (socket != null) {
            try {
                if (groupAddress != null) {
                    socket.leaveGroup(groupAddress);
                }
            } catch (IOException ignored) {
            }
            socket.close();
        }
    }
}
