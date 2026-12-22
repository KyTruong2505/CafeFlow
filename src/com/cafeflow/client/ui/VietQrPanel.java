package com.cafeflow.client.ui;

import com.cafeflow.common.model.BankAccountConfig;
import com.cafeflow.common.util.FormatUtil;
import com.cafeflow.common.util.QrCodeGenerator;
import com.cafeflow.common.util.VietQrUtil;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Ô hiển thị mã VietQR chuyển khoản đúng số tiền, khách quét bằng app ngân hàng bất kỳ.
 */
public class VietQrPanel extends JPanel {
    private BankAccountConfig bank;
    private long amount;
    private String purpose = "";
    private boolean[][] modules;
    private String error;

    public VietQrPanel() {
        setOpaque(false);
        setPreferredSize(new Dimension(250, 330));
    }

    public void update(BankAccountConfig bank, long amount, String purpose) {
        this.bank = bank;
        this.amount = amount;
        this.purpose = VietQrUtil.sanitizePurpose(purpose);
        this.modules = null;
        this.error = null;
        if (bank == null || !bank.isUsable()) {
            error = "Chưa cấu hình tài khoản nhận chuyển khoản.\nQuản lý vào tab Quản lý › Khuyến mãi & VietQR.";
        } else if (amount <= 0) {
            error = "Chọn bàn có hóa đơn để tạo mã";
        } else {
            try {
                modules = QrCodeGenerator.encodeText(VietQrUtil.buildPayload(bank, amount, purpose));
            } catch (Exception ex) {
                error = "Không tạo được mã: " + ex.getMessage();
            }
        }
        repaint();
    }

    public String getPurpose() {
        return purpose;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth();
        int h = getHeight();

        g2.setColor(Color.WHITE);
        g2.fillRoundRect(0, 0, w - 1, h - 1, 16, 16);
        g2.setColor(CafeTheme.BORDER_WARM);
        g2.drawRoundRect(0, 0, w - 1, h - 1, 16, 16);

        // Header strip
        g2.setColor(new Color(0, 92, 168));
        g2.fillRoundRect(0, 0, w - 1, 34, 16, 16);
        g2.fillRect(0, 18, w - 1, 16);
        g2.setColor(Color.WHITE);
        g2.setFont(CafeTheme.FONT_SMALL_BOLD);
        String head = "VietQR  ·  Chuyển khoản nhanh 24/7";
        FontMetrics hfm = g2.getFontMetrics();
        g2.drawString(head, (w - hfm.stringWidth(head)) / 2, 22);

        int infoH = 92;
        int qrArea = Math.max(80, Math.min(w - 36, h - 34 - infoH - 16));
        int qx = (w - qrArea) / 2;
        int qy = 44;

        if (modules == null) {
            g2.setColor(CafeTheme.BG_SUBTLE);
            g2.fillRoundRect(qx, qy, qrArea, qrArea, 12, 12);
            g2.setColor(CafeTheme.TEXT_MUTED);
            g2.setFont(CafeTheme.FONT_SMALL);
            FontMetrics fm = g2.getFontMetrics();
            String[] lines = (error == null ? "" : error).split("\n");
            int ty = qy + qrArea / 2 - (lines.length - 1) * 9;
            for (String line : lines) {
                drawWrapped(g2, line, qx + 10, qrArea - 20, ty, fm);
                ty += 18;
            }
        } else {
            int n = modules.length;
            int quiet = 2;
            int cell = Math.max(1, qrArea / (n + quiet * 2));
            int size = cell * (n + quiet * 2);
            int ox = (w - size) / 2;
            int oy = qy + (qrArea - size) / 2;
            g2.setColor(Color.WHITE);
            g2.fillRect(ox, oy, size, size);
            g2.setColor(new Color(20, 20, 20));
            for (int r = 0; r < n; r++) {
                for (int c = 0; c < n; c++) {
                    if (modules[r][c]) {
                        g2.fillRect(ox + (c + quiet) * cell, oy + (r + quiet) * cell, cell, cell);
                    }
                }
            }
        }

        int y = qy + qrArea + 18;
        g2.setFont(new Font(CafeTheme.FONT_UI_FAMILY, Font.BOLD, 19));
        g2.setColor(CafeTheme.ACCENT_CARAMEL);
        String amt = amount > 0 ? FormatUtil.formatVnd(amount) : "—";
        FontMetrics afm = g2.getFontMetrics();
        g2.drawString(amt, (w - afm.stringWidth(amt)) / 2, y);

        if (bank != null) {
            g2.setFont(CafeTheme.FONT_SMALL_BOLD);
            g2.setColor(CafeTheme.TEXT_DARK);
            FontMetrics fm = g2.getFontMetrics();
            String l1 = bank.getBankShortName() + " · " + bank.getAccountNumber();
            g2.drawString(l1, (w - fm.stringWidth(l1)) / 2, y + 20);
            g2.setFont(CafeTheme.FONT_SMALL);
            g2.setColor(CafeTheme.TEXT_MUTED);
            fm = g2.getFontMetrics();
            String l2 = bank.getAccountName();
            g2.drawString(l2, (w - fm.stringWidth(l2)) / 2, y + 38);
            if (!purpose.isEmpty()) {
                String l3 = "Nội dung: " + purpose;
                g2.drawString(l3, Math.max(6, (w - fm.stringWidth(l3)) / 2), y + 56);
            }
        }
        g2.dispose();
    }

    private static void drawWrapped(Graphics2D g2, String text, int x, int maxW, int y, FontMetrics fm) {
        if (fm.stringWidth(text) <= maxW) {
            g2.drawString(text, x + (maxW - fm.stringWidth(text)) / 2, y);
            return;
        }
        String[] words = text.split(" ");
        StringBuilder line = new StringBuilder();
        int yy = y - 9;
        for (String word : words) {
            String probe = line.isEmpty() ? word : line + " " + word;
            if (fm.stringWidth(probe) > maxW && !line.isEmpty()) {
                g2.drawString(line.toString(), x + (maxW - fm.stringWidth(line.toString())) / 2, yy);
                yy += 16;
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(probe);
            }
        }
        if (!line.isEmpty()) {
            g2.drawString(line.toString(), x + (maxW - fm.stringWidth(line.toString())) / 2, yy);
        }
    }
}
