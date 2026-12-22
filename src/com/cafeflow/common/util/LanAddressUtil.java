package com.cafeflow.common.util;

import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Tiện ích phát hiện địa chỉ IPv4 LAN thực tế (Wi-Fi/Ethernet, bỏ qua card ảo WSL/VirtualBox)
 * dùng InetAddress & NetworkInterface (Bài 4 - Lập trình mạng).
 */
public final class LanAddressUtil {
    private LanAddressUtil() {
    }

    public static String detectPreferredLanIp() {
        List<String> candidates = listCandidateLanIps();
        if (!candidates.isEmpty()) {
            return candidates.get(0);
        }
        try {
            InetAddress local = InetAddress.getLocalHost();
            return local.getHostAddress();
        } catch (Exception e) {
            return "127.0.0.1";
        }
    }

    public static List<String> listCandidateLanIps() {
        List<ScoredIp> scored = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface nif = interfaces.nextElement();
                if (!nif.isUp() || nif.isLoopback() || nif.isVirtual()) {
                    continue;
                }
                String name = (nif.getName() + " " + nif.getDisplayName()).toLowerCase(Locale.ROOT);
                boolean virtualHint = name.contains("virtual")
                        || name.contains("vmware")
                        || name.contains("vbox")
                        || name.contains("wsl")
                        || name.contains("hyper-v")
                        || name.contains("vethernet")
                        || name.contains("docker")
                        || name.contains("loopback");

                Enumeration<InetAddress> addrs = nif.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr.isLoopbackAddress() || addr.getAddress().length != 4) {
                        continue;
                    }
                    String ip = addr.getHostAddress();
                    if (ip.startsWith("169.254.")) {
                        continue;
                    }
                    int score = 0;
                    if (addr.isSiteLocalAddress()) score += 50;
                    if (ip.startsWith("192.168.") && !ip.startsWith("192.168.56.")) score += 40;
                    else if (ip.startsWith("10.")) score += 30;
                    else if (ip.startsWith("172.")) score += 15;
                    if (name.contains("wi-fi") || name.contains("wlan") || name.contains("wireless")) score += 30;
                    else if (name.contains("eth") || name.contains("ethernet")) score += 20;
                    if (virtualHint) score -= 60;
                    scored.add(new ScoredIp(ip, score));
                }
            }
        } catch (Exception ignored) {
        }

        try {
            InetAddress local = InetAddress.getLocalHost();
            InetAddress[] all = InetAddress.getAllByName(local.getHostName());
            for (InetAddress a : all) {
                if (!a.isLoopbackAddress() && a.getAddress().length == 4) {
                    String ip = a.getHostAddress();
                    if (scored.stream().noneMatch(s -> s.ip.equals(ip))) {
                        scored.add(new ScoredIp(ip, a.isSiteLocalAddress() ? 20 : 5));
                    }
                }
            }
        } catch (Exception ignored) {
        }

        scored.sort((a, b) -> Integer.compare(b.score, a.score));
        Set<String> unique = new LinkedHashSet<>();
        for (ScoredIp s : scored) {
            unique.add(s.ip);
        }
        return new ArrayList<>(unique);
    }

    public static String normalizeBaseUrl(String rawInput, String fallbackHost, int httpPort) {
        String host = (fallbackHost == null || fallbackHost.isBlank()) ? detectPreferredLanIp() : fallbackHost.trim();
        if (rawInput == null || rawInput.isBlank()) {
            return httpPort == 80 ? "http://" + host : "http://" + host + ":" + httpPort;
        }
        String clean = rawInput.trim();
        while (clean.endsWith("/")) {
            clean = clean.substring(0, clean.length() - 1);
        }
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
            clean = "http://" + clean;
        }
        return clean;
    }

    private record ScoredIp(String ip, int score) {
    }
}
