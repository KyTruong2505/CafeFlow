package com.cafeflow.client.ui;

import com.cafeflow.common.util.FormatUtil;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongFunction;

/**
 * Biểu đồ vẽ thuần Java2D (không dùng thư viện ngoài) cho phân hệ Báo cáo doanh thu.
 */
public final class ChartComponents {
    private ChartComponents() {
    }

    static final Color GRID = new Color(238, 233, 226);
    static final Color BAR = CafeTheme.ACCENT_CARAMEL;
    static final Color BAR_SOFT = new Color(226, 196, 172);
    static final Color BAR_HOVER = CafeTheme.ACCENT_ESPRESSO;

    private static Graphics2D smooth(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g2;
    }

    private static long niceCeiling(long max) {
        if (max <= 0) return 100_000L;
        double exp = Math.pow(10, Math.floor(Math.log10(max)));
        double f = max / exp;
        double nice = f <= 1 ? 1 : f <= 2 ? 2 : f <= 2.5 ? 2.5 : f <= 5 ? 5 : 10;
        return (long) (nice * exp);
    }

    private static void drawEmpty(Graphics2D g2, int w, int h, String text) {
        g2.setFont(CafeTheme.FONT_BODY);
        g2.setColor(CafeTheme.TEXT_MUTED);
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(text, (w - fm.stringWidth(text)) / 2, h / 2);
    }

    /** Biểu đồ cột dọc: doanh thu theo ngày hoặc theo giờ. Rê chuột để xem giá trị. */
    public static class BarChart extends JPanel {
        private String[] labels = new String[0];
        private long[] values = new long[0];
        private String[] tooltips = new String[0];
        private int highlightIndex = -1;
        private int hoverIndex = -1;
        private String emptyText = "Chưa có dữ liệu trong khoảng thời gian này";
        private LongFunction<String> axisFormatter = FormatUtil::formatVndShort;

        public BarChart() {
            setOpaque(false);
            setPreferredSize(new Dimension(520, 240));
            MouseAdapter hover = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    int idx = indexAt(e.getX());
                    if (idx != hoverIndex) {
                        hoverIndex = idx;
                        setToolTipText(idx >= 0 && idx < tooltips.length ? tooltips[idx] : null);
                        repaint();
                    }
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hoverIndex = -1;
                    repaint();
                }
            };
            addMouseListener(hover);
            addMouseMotionListener(hover);
        }

        public void setData(String[] labels, long[] values, String[] tooltips, int highlightIndex) {
            this.labels = labels == null ? new String[0] : labels;
            this.values = values == null ? new long[0] : values;
            this.tooltips = tooltips == null ? new String[0] : tooltips;
            this.highlightIndex = highlightIndex;
            this.hoverIndex = -1;
            repaint();
        }

        public void setEmptyText(String emptyText) {
            this.emptyText = emptyText;
        }

        public void setAxisFormatter(LongFunction<String> axisFormatter) {
            this.axisFormatter = axisFormatter;
        }

        private int leftPad() {
            return 52;
        }

        private int indexAt(int x) {
            if (values.length == 0) return -1;
            int plotW = getWidth() - leftPad() - 8;
            double slot = plotW / (double) values.length;
            int idx = (int) ((x - leftPad()) / slot);
            return (idx >= 0 && idx < values.length) ? idx : -1;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = smooth(g);
            int w = getWidth();
            int h = getHeight();
            long max = 0;
            for (long v : values) max = Math.max(max, v);
            if (values.length == 0 || max == 0) {
                drawEmpty(g2, w, h, emptyText);
                g2.dispose();
                return;
            }
            long top = niceCeiling(max);
            int left = leftPad();
            int bottom = 26;
            int topPad = 12;
            int plotH = h - bottom - topPad;
            int plotW = w - left - 8;

            g2.setFont(CafeTheme.FONT_SMALL);
            FontMetrics fm = g2.getFontMetrics();
            for (int i = 0; i <= 4; i++) {
                int y = topPad + plotH - (int) (plotH * i / 4.0);
                g2.setColor(GRID);
                g2.setStroke(new BasicStroke(1f));
                g2.drawLine(left, y, w - 8, y);
                String lbl = axisFormatter.apply(top * i / 4);
                g2.setColor(CafeTheme.TEXT_MUTED);
                g2.drawString(lbl, left - 8 - fm.stringWidth(lbl), y + fm.getAscent() / 2 - 1);
            }

            double slot = plotW / (double) values.length;
            int barW = (int) Math.max(4, Math.min(38, slot * 0.62));
            int labelEvery = Math.max(1, (int) Math.ceil(values.length / (plotW / 46.0)));
            for (int i = 0; i < values.length; i++) {
                int cx = left + (int) (slot * i + slot / 2);
                int bh = (int) Math.round(plotH * (values[i] / (double) top));
                int x = cx - barW / 2;
                int y = topPad + plotH - bh;
                Color c = (i == hoverIndex) ? BAR_HOVER : (i == highlightIndex || highlightIndex < 0 ? BAR : BAR_SOFT);
                if (bh > 0) {
                    g2.setColor(c);
                    g2.fillRoundRect(x, y, barW, bh + 6, 8, 8);
                    g2.fillRect(x, topPad + plotH - 3, barW, 3);
                }
                if (i < labels.length && (i % labelEvery == 0 || i == values.length - 1)) {
                    g2.setColor(i == highlightIndex ? CafeTheme.TEXT_DARK : CafeTheme.TEXT_MUTED);
                    g2.setFont(i == highlightIndex ? CafeTheme.FONT_SMALL_BOLD : CafeTheme.FONT_SMALL);
                    FontMetrics lfm = g2.getFontMetrics();
                    g2.drawString(labels[i], cx - lfm.stringWidth(labels[i]) / 2, h - 8);
                }
            }
            if (hoverIndex >= 0 && hoverIndex < values.length) {
                String v = FormatUtil.formatVnd(values[hoverIndex]);
                int cx = left + (int) (slot * hoverIndex + slot / 2);
                int bh = (int) Math.round(plotH * (values[hoverIndex] / (double) top));
                g2.setFont(CafeTheme.FONT_SMALL_BOLD);
                FontMetrics vfm = g2.getFontMetrics();
                int tw = vfm.stringWidth(v) + 14;
                int tx = Math.max(left, Math.min(w - tw - 4, cx - tw / 2));
                int ty = Math.max(2, topPad + plotH - bh - 28);
                g2.setColor(CafeTheme.ACCENT_ESPRESSO);
                g2.fillRoundRect(tx, ty, tw, 22, 8, 8);
                g2.setColor(Color.WHITE);
                g2.drawString(v, tx + 7, ty + 15);
            }
            g2.dispose();
        }
    }

    /** Biểu đồ thanh ngang: Top món bán chạy. */
    public static class HorizontalBarChart extends JPanel {
        private final List<String> names = new ArrayList<>();
        private final List<Long> values = new ArrayList<>();
        private final List<String> captions = new ArrayList<>();

        public HorizontalBarChart() {
            setOpaque(false);
            setPreferredSize(new Dimension(360, 240));
        }

        public void setData(List<String> names, List<Long> values, List<String> captions) {
            this.names.clear();
            this.values.clear();
            this.captions.clear();
            this.names.addAll(names);
            this.values.addAll(values);
            this.captions.addAll(captions);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = smooth(g);
            int w = getWidth();
            int h = getHeight();
            if (values.isEmpty()) {
                drawEmpty(g2, w, h, "Chưa có món nào được thanh toán");
                g2.dispose();
                return;
            }
            long max = 1;
            for (long v : values) max = Math.max(max, v);
            int rows = values.size();
            int rowH = Math.max(26, Math.min(40, (h - 4) / Math.max(1, rows)));
            Font nameFont = CafeTheme.FONT_SMALL_BOLD;
            Font capFont = CafeTheme.FONT_SMALL;
            for (int i = 0; i < rows; i++) {
                int y = i * rowH;
                g2.setFont(nameFont);
                g2.setColor(CafeTheme.TEXT_DARK);
                FontMetrics fm = g2.getFontMetrics();
                String rank = (i + 1) + ". ";
                String name = names.get(i);
                String cap = captions.get(i);
                g2.setFont(capFont);
                int capW = g2.getFontMetrics().stringWidth(cap);
                g2.setFont(nameFont);
                int maxNameW = w - capW - 16;
                while (fm.stringWidth(rank + name) > maxNameW && name.length() > 4) {
                    name = name.substring(0, name.length() - 2);
                }
                if (!name.equals(names.get(i))) name = name + "…";
                g2.drawString(rank + name, 0, y + fm.getAscent());
                g2.setFont(capFont);
                g2.setColor(CafeTheme.TEXT_MUTED);
                g2.drawString(cap, w - capW, y + fm.getAscent());
                int barY = y + fm.getHeight() + 2;
                int barH = 7;
                g2.setColor(CafeTheme.BG_SUBTLE);
                g2.fillRoundRect(0, barY, w, barH, barH, barH);
                int bw = (int) Math.max(barH, (w * (values.get(i) / (double) max)));
                g2.setColor(i == 0 ? CafeTheme.ACCENT_CARAMEL : BAR_SOFT);
                g2.fillRoundRect(0, barY, bw, barH, barH, barH);
            }
            g2.dispose();
        }
    }

    /** Biểu đồ vòng: cơ cấu doanh thu theo phương thức thanh toán. */
    public static class DonutChart extends JPanel {
        private String[] labels = new String[0];
        private long[] values = new long[0];
        private Color[] colors = new Color[0];
        private String centerTitle = "";

        public DonutChart() {
            setOpaque(false);
            setPreferredSize(new Dimension(260, 240));
        }

        public void setData(String centerTitle, String[] labels, long[] values, Color[] colors) {
            this.centerTitle = centerTitle;
            this.labels = labels;
            this.values = values;
            this.colors = colors;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = smooth(g);
            int w = getWidth();
            int h = getHeight();
            long total = 0;
            for (long v : values) total += v;
            int legendH = labels.length * 22 + 6;
            int d = Math.max(60, Math.min(w - 20, h - legendH - 10));
            int cx = (w - d) / 2;
            int cy = 4;
            float stroke = Math.max(14f, d * 0.16f);
            g2.setStroke(new BasicStroke(stroke, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            double inset = stroke / 2.0;
            if (total <= 0) {
                g2.setColor(CafeTheme.BG_SUBTLE);
                g2.draw(new Arc2D.Double(cx + inset, cy + inset, d - stroke, d - stroke, 0, 360, Arc2D.OPEN));
            } else {
                double start = 90;
                for (int i = 0; i < values.length; i++) {
                    double extent = -360.0 * values[i] / total;
                    g2.setColor(colors[i % colors.length]);
                    g2.draw(new Arc2D.Double(cx + inset, cy + inset, d - stroke, d - stroke, start, extent, Arc2D.OPEN));
                    start += extent;
                }
            }
            g2.setFont(CafeTheme.FONT_SMALL);
            g2.setColor(CafeTheme.TEXT_MUTED);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(centerTitle, (w - fm.stringWidth(centerTitle)) / 2, cy + d / 2 - 4);
            String totalTxt = FormatUtil.formatVndShort(total);
            g2.setFont(new Font(CafeTheme.FONT_UI_FAMILY, Font.BOLD, 18));
            g2.setColor(CafeTheme.TEXT_DARK);
            fm = g2.getFontMetrics();
            g2.drawString(totalTxt, (w - fm.stringWidth(totalTxt)) / 2, cy + d / 2 + 16);

            int ly = cy + d + 12;
            g2.setFont(CafeTheme.FONT_SMALL);
            for (int i = 0; i < labels.length; i++) {
                int pct = total == 0 ? 0 : (int) Math.round(values[i] * 100.0 / total);
                g2.setColor(colors[i % colors.length]);
                g2.fillRoundRect(8, ly + i * 22, 10, 10, 4, 4);
                g2.setColor(CafeTheme.TEXT_DARK);
                g2.drawString(labels[i] + "  " + pct + "%", 26, ly + i * 22 + 10);
                String v = FormatUtil.formatVnd(values[i]);
                g2.setColor(CafeTheme.TEXT_MUTED);
                g2.drawString(v, w - 8 - g2.getFontMetrics().stringWidth(v), ly + i * 22 + 10);
            }
            g2.dispose();
        }
    }
}
