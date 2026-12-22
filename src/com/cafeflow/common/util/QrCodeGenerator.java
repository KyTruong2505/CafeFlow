package com.cafeflow.common.util;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Bộ tạo mã QR chuẩn ISO/IEC 18004 (Model 2, Byte Mode UTF-8, ECC Level L, Version 1..10)
 * viết hoàn toàn bằng Java thuần — không dùng bất kỳ thư viện bên ngoài nào.
 */
public final class QrCodeGenerator {
    private static final int[][] VERSION_SPEC = {
            // {version, totalData, eccPerBlock, numBlocksG1, dataG1, numBlocksG2, dataG2}
            {},
            {1, 19, 7, 1, 19, 0, 0},
            {2, 34, 10, 1, 34, 0, 0},
            {3, 55, 15, 1, 55, 0, 0},
            {4, 80, 20, 1, 80, 0, 0},
            {5, 108, 26, 1, 108, 0, 0},
            {6, 136, 18, 2, 68, 0, 0},
            {7, 156, 20, 2, 78, 0, 0},
            {8, 194, 24, 2, 97, 0, 0},
            {9, 232, 30, 2, 116, 0, 0},
            {10, 274, 18, 2, 68, 2, 69}
    };

    private static final int[][] ALIGNMENT_CENTERS = {
            {},
            {},
            {6, 18},
            {6, 22},
            {6, 26},
            {6, 30},
            {6, 34},
            {6, 22, 38},
            {6, 24, 42},
            {6, 26, 46},
            {6, 28, 50}
    };

    private QrCodeGenerator() {
    }

    public static boolean[][] encodeText(String text) {
        if (text == null) {
            throw new IllegalArgumentException("QR text must not be null");
        }
        byte[] payload = text.getBytes(StandardCharsets.UTF_8);
        int version = chooseVersion(payload.length);
        int[] spec = VERSION_SPEC[version];
        int totalDataBytes = spec[1];

        byte[] dataCodewords = buildByteModeDataCodewords(payload, version, totalDataBytes);
        byte[] allCodewords = addEccAndInterleave(dataCodewords, spec);

        int size = 17 + 4 * version;
        boolean[][] baseModules = new boolean[size][size];
        boolean[][] isFunction = new boolean[size][size];

        drawFunctionPatterns(version, baseModules, isFunction);
        drawCodewords(allCodewords, baseModules, isFunction);

        boolean[][] bestMatrix = null;
        int bestPenalty = Integer.MAX_VALUE;
        for (int mask = 0; mask < 8; mask++) {
            boolean[][] candidate = copyGrid(baseModules);
            applyMask(candidate, isFunction, mask);
            drawFormatBits(candidate, isFunction, mask);
            int penalty = computePenaltyScore(candidate);
            if (penalty < bestPenalty) {
                bestPenalty = penalty;
                bestMatrix = candidate;
            }
        }
        return bestMatrix;
    }

    public static String toSvg(String text, int quietZoneModules) {
        boolean[][] m = encodeText(text);
        int q = Math.max(2, quietZoneModules);
        int n = m.length;
        int view = n + q * 2;
        StringBuilder sb = new StringBuilder(view * view * 2);
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 ")
                .append(view).append(' ').append(view)
                .append("\" shape-rendering=\"crispEdges\">");
        sb.append("<rect width=\"100%\" height=\"100%\" fill=\"#FFFFFF\"/>");
        sb.append("<path fill=\"#1C1917\" d=\"");
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                if (m[r][c]) {
                    sb.append('M').append(c + q).append(',').append(r + q).append("h1v1h-1z");
                }
            }
        }
        sb.append("\"/></svg>");
        return sb.toString();
    }

    public static BufferedImage toBufferedImage(String text, int scalePx, int quietZoneModules) {
        boolean[][] m = encodeText(text);
        int scale = Math.max(1, scalePx);
        int q = Math.max(2, quietZoneModules);
        int n = m.length;
        int dim = (n + q * 2) * scale;
        BufferedImage img = new BufferedImage(dim, dim, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = img.createGraphics();
        g2.setColor(Color.WHITE);
        g2.fillRect(0, 0, dim, dim);
        g2.setColor(new Color(28, 25, 23));
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                if (m[r][c]) {
                    g2.fillRect((c + q) * scale, (r + q) * scale, scale, scale);
                }
            }
        }
        g2.dispose();
        return img;
    }

    private static int chooseVersion(int byteLen) {
        for (int v = 1; v <= 10; v++) {
            int countBits = v <= 9 ? 8 : 16;
            int neededBits = 4 + countBits + byteLen * 8;
            int capacityBits = VERSION_SPEC[v][1] * 8;
            if (neededBits <= capacityBits) {
                return v;
            }
        }
        throw new IllegalArgumentException("Chuỗi URL quá dài cho mã QR (tối đa ~270 ký tự UTF-8)");
    }

    private static byte[] buildByteModeDataCodewords(byte[] payload, int version, int totalDataBytes) {
        int capacityBits = totalDataBytes * 8;
        BitBuffer bb = new BitBuffer();
        bb.appendBits(0b0100, 4); // Byte mode
        bb.appendBits(payload.length, version <= 9 ? 8 : 16);
        for (byte b : payload) {
            bb.appendBits(b & 0xFF, 8);
        }
        int terminator = Math.min(4, capacityBits - bb.bitLength);
        bb.appendBits(0, terminator);
        int padZeroBits = (8 - (bb.bitLength % 8)) % 8;
        bb.appendBits(0, padZeroBits);

        int padByteToggle = 0;
        while (bb.bitLength < capacityBits) {
            bb.appendBits(padByteToggle % 2 == 0 ? 0xEC : 0x11, 8);
            padByteToggle++;
        }
        return bb.toBytes();
    }

    private static byte[] addEccAndInterleave(byte[] data, int[] spec) {
        int eccLen = spec[2];
        int numG1 = spec[3];
        int lenG1 = spec[4];
        int numG2 = spec[5];
        int lenG2 = spec[6];

        List<byte[]> dataBlocks = new ArrayList<>();
        List<byte[]> eccBlocks = new ArrayList<>();
        int offset = 0;
        for (int i = 0; i < numG1; i++) {
            byte[] blk = new byte[lenG1];
            System.arraycopy(data, offset, blk, 0, lenG1);
            offset += lenG1;
            dataBlocks.add(blk);
            eccBlocks.add(computeReedSolomonRemainder(blk, eccLen));
        }
        for (int i = 0; i < numG2; i++) {
            byte[] blk = new byte[lenG2];
            System.arraycopy(data, offset, blk, 0, lenG2);
            offset += lenG2;
            dataBlocks.add(blk);
            eccBlocks.add(computeReedSolomonRemainder(blk, eccLen));
        }

        int maxDataLen = Math.max(lenG1, lenG2);
        int totalOut = data.length + eccLen * (numG1 + numG2);
        byte[] out = new byte[totalOut];
        int pos = 0;
        for (int col = 0; col < maxDataLen; col++) {
            for (byte[] blk : dataBlocks) {
                if (col < blk.length) {
                    out[pos++] = blk[col];
                }
            }
        }
        for (int col = 0; col < eccLen; col++) {
            for (byte[] ecc : eccBlocks) {
                out[pos++] = ecc[col];
            }
        }
        return out;
    }

    private static void drawFunctionPatterns(int version, boolean[][] modules, boolean[][] isFunction) {
        int n = modules.length;
        // Timing patterns along row 6 and col 6
        for (int i = 0; i < n; i++) {
            setFunctionModule(modules, isFunction, 6, i, i % 2 == 0);
            setFunctionModule(modules, isFunction, i, 6, i % 2 == 0);
        }

        // Three 7x7 finder patterns + 1-module white separators
        drawFinderPattern(modules, isFunction, 3, 3);
        drawFinderPattern(modules, isFunction, 3, n - 4);
        drawFinderPattern(modules, isFunction, n - 4, 3);

        // Alignment patterns
        int[] centers = ALIGNMENT_CENTERS[version];
        for (int i = 0; i < centers.length; i++) {
            for (int j = 0; j < centers.length; j++) {
                boolean overlapsFinder = (i == 0 && j == 0)
                        || (i == 0 && j == centers.length - 1)
                        || (i == centers.length - 1 && j == 0);
                if (!overlapsFinder) {
                    drawAlignmentPattern(modules, isFunction, centers[i], centers[j]);
                }
            }
        }

        // Reserve format bits (and dark module) before placing data
        drawFormatBits(modules, isFunction, 0);

        // Version info blocks for Version >= 7
        if (version >= 7) {
            int rem = version;
            for (int i = 0; i < 12; i++) {
                rem = (rem << 1) ^ (((rem >> 11) & 1) * 0x1F25);
            }
            int bits = (version << 12) | rem;
            for (int i = 0; i < 18; i++) {
                boolean dark = ((bits >> i) & 1) != 0;
                int a = n - 11 + (i % 3);
                int b = i / 3;
                setFunctionModule(modules, isFunction, a, b, dark);
                setFunctionModule(modules, isFunction, b, a, dark);
            }
        }
    }

    private static void drawFinderPattern(boolean[][] modules, boolean[][] isFunction, int centerR, int centerC) {
        int n = modules.length;
        for (int dr = -4; dr <= 4; dr++) {
            for (int dc = -4; dc <= 4; dc++) {
                int r = centerR + dr;
                int c = centerC + dc;
                if (r >= 0 && r < n && c >= 0 && c < n) {
                    int dist = Math.max(Math.abs(dr), Math.abs(dc));
                    setFunctionModule(modules, isFunction, r, c, dist != 2 && dist != 4);
                }
            }
        }
    }

    private static void drawAlignmentPattern(boolean[][] modules, boolean[][] isFunction, int centerR, int centerC) {
        for (int dr = -2; dr <= 2; dr++) {
            for (int dc = -2; dc <= 2; dc++) {
                int dist = Math.max(Math.abs(dr), Math.abs(dc));
                setFunctionModule(modules, isFunction, centerR + dr, centerC + dc, dist != 1);
            }
        }
    }

    private static void drawFormatBits(boolean[][] modules, boolean[][] isFunction, int mask) {
        int n = modules.length;
        // ECC Level L indicator = 01 (1)
        int data = (0b01 << 3) | mask;
        int rem = data;
        for (int i = 0; i < 10; i++) {
            rem = (rem << 1) ^ (((rem >> 9) & 1) * 0x537);
        }
        int bits = ((data << 10) | rem) ^ 0x5412;

        // Top-left copy: bit 0 is at (0,8), ..., bit 14 is at (8,0)
        for (int i = 0; i <= 5; i++) {
            setFunctionModule(modules, isFunction, i, 8, getBit(bits, i));
        }
        setFunctionModule(modules, isFunction, 7, 8, getBit(bits, 6));
        setFunctionModule(modules, isFunction, 8, 8, getBit(bits, 7));
        setFunctionModule(modules, isFunction, 8, 7, getBit(bits, 8));
        for (int i = 9; i < 15; i++) {
            setFunctionModule(modules, isFunction, 8, 14 - i, getBit(bits, i));
        }

        // Split second copy: top-right (row 8) for bits 0..7, bottom-left (col 8) for bits 8..14
        for (int i = 0; i < 8; i++) {
            setFunctionModule(modules, isFunction, 8, n - 1 - i, getBit(bits, i));
        }
        for (int i = 8; i < 15; i++) {
            setFunctionModule(modules, isFunction, n - 15 + i, 8, getBit(bits, i));
        }
        // Always-dark module at (4*V + 9, 8) == (n - 8, 8)
        setFunctionModule(modules, isFunction, n - 8, 8, true);
    }

    private static void drawCodewords(byte[] codewords, boolean[][] modules, boolean[][] isFunction) {
        int n = modules.length;
        int bitIdx = 0;
        int totalBits = codewords.length * 8;
        boolean upward = true;

        for (int right = n - 1; right >= 1; right -= 2) {
            if (right == 6) {
                right = 5;
            }
            for (int vert = 0; vert < n; vert++) {
                int r = upward ? (n - 1 - vert) : vert;
                for (int j = 0; j < 2; j++) {
                    int c = right - j;
                    if (!isFunction[r][c]) {
                        boolean dark = false;
                        if (bitIdx < totalBits) {
                            dark = ((codewords[bitIdx >>> 3] >>> (7 - (bitIdx & 7))) & 1) != 0;
                            bitIdx++;
                        }
                        modules[r][c] = dark;
                    }
                }
            }
            upward = !upward;
        }
    }

    private static void applyMask(boolean[][] modules, boolean[][] isFunction, int mask) {
        int n = modules.length;
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                if (!isFunction[r][c] && maskCondition(mask, r, c)) {
                    modules[r][c] = !modules[r][c];
                }
            }
        }
    }

    private static boolean maskCondition(int mask, int r, int c) {
        return switch (mask) {
            case 0 -> (r + c) % 2 == 0;
            case 1 -> r % 2 == 0;
            case 2 -> c % 3 == 0;
            case 3 -> (r + c) % 3 == 0;
            case 4 -> ((r / 2) + (c / 3)) % 2 == 0;
            case 5 -> (r * c) % 2 + (r * c) % 3 == 0;
            case 6 -> (((r * c) % 2) + ((r * c) % 3)) % 2 == 0;
            case 7 -> (((r + c) % 2) + ((r * c) % 3)) % 2 == 0;
            default -> throw new IllegalArgumentException("Invalid mask: " + mask);
        };
    }

    private static int computePenaltyScore(boolean[][] m) {
        int n = m.length;
        int score = 0;
        // Rule 1: runs of 5+ identical modules in rows and columns
        for (int r = 0; r < n; r++) {
            int runLen = 1;
            for (int c = 1; c < n; c++) {
                if (m[r][c] == m[r][c - 1]) {
                    runLen++;
                    if (runLen == 5) score += 3;
                    else if (runLen > 5) score += 1;
                } else {
                    runLen = 1;
                }
            }
        }
        for (int c = 0; c < n; c++) {
            int runLen = 1;
            for (int r = 1; r < n; r++) {
                if (m[r][c] == m[r - 1][c]) {
                    runLen++;
                    if (runLen == 5) score += 3;
                    else if (runLen > 5) score += 1;
                } else {
                    runLen = 1;
                }
            }
        }
        // Rule 2: 2x2 blocks
        for (int r = 0; r < n - 1; r++) {
            for (int c = 0; c < n - 1; c++) {
                boolean v = m[r][c];
                if (v == m[r][c + 1] && v == m[r + 1][c] && v == m[r + 1][c + 1]) {
                    score += 3;
                }
            }
        }
        // Rule 4: dark ratio balance
        int dark = 0;
        for (boolean[] row : m) {
            for (boolean cell : row) {
                if (cell) dark++;
            }
        }
        int total = n * n;
        int k = Math.abs(dark * 20 - total * 10) / total;
        score += k * 10;
        return score;
    }

    public static byte[] computeReedSolomonRemainder(byte[] data, int degree) {
        byte[] gen = new byte[degree];
        gen[degree - 1] = 1;
        int root = 1;
        for (int i = 0; i < degree; i++) {
            for (int j = 0; j < degree; j++) {
                gen[j] = (byte) gfMultiply(gen[j] & 0xFF, root);
                if (j + 1 < degree) {
                    gen[j] ^= gen[j + 1];
                }
            }
            root = gfMultiply(root, 0x02);
        }

        byte[] rem = new byte[degree];
        for (byte b : data) {
            int factor = (b ^ rem[0]) & 0xFF;
            System.arraycopy(rem, 1, rem, 0, degree - 1);
            rem[degree - 1] = 0;
            for (int j = 0; j < degree; j++) {
                rem[j] ^= (byte) gfMultiply(gen[j] & 0xFF, factor);
            }
        }
        return rem;
    }

    public static int gfEvalPoly(byte[] codeword, int rootExp) {
        int x = 1;
        for (int i = 0; i < rootExp; i++) {
            x = gfMultiply(x, 0x02);
        }
        int acc = 0;
        for (byte b : codeword) {
            acc = gfMultiply(acc, x) ^ (b & 0xFF);
        }
        return acc;
    }

    private static int gfMultiply(int x, int y) {
        int z = 0;
        for (int i = 7; i >= 0; i--) {
            z = (z << 1) ^ ((z >>> 7) * 0x11D);
            z ^= ((y >>> i) & 1) * x;
        }
        return z;
    }

    private static void setFunctionModule(boolean[][] modules, boolean[][] isFunction, int r, int c, boolean dark) {
        modules[r][c] = dark;
        isFunction[r][c] = true;
    }

    private static boolean getBit(int x, int i) {
        return ((x >>> i) & 1) != 0;
    }

    private static boolean[][] copyGrid(boolean[][] src) {
        boolean[][] copy = new boolean[src.length][];
        for (int i = 0; i < src.length; i++) {
            copy[i] = src[i].clone();
        }
        return copy;
    }

    private static final class BitBuffer {
        private final List<Integer> bytes = new ArrayList<>();
        private int bitLength = 0;

        void appendBits(int val, int len) {
            for (int i = len - 1; i >= 0; i--) {
                int bit = (val >>> i) & 1;
                int byteIdx = bitLength >>> 3;
                if (byteIdx >= bytes.size()) {
                    bytes.add(0);
                }
                if (bit != 0) {
                    bytes.set(byteIdx, bytes.get(byteIdx) | (1 << (7 - (bitLength & 7))));
                }
                bitLength++;
            }
        }

        byte[] toBytes() {
            byte[] out = new byte[bytes.size()];
            for (int i = 0; i < bytes.size(); i++) {
                out[i] = (byte) (int) bytes.get(i);
            }
            return out;
        }
    }
}
