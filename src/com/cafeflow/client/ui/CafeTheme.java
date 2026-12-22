package com.cafeflow.client.ui;

import com.cafeflow.common.model.OrderItemStatus;
import com.cafeflow.common.model.TableStatus;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.plaf.FontUIResource;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.Set;

public final class CafeTheme {
    private static final String VIETNAMESE_PROBE = "Cà phê Sữa Đá - Đang pha chế - Sẵn sàng - 35.000 đ";

    public static final String FONT_UI_FAMILY = resolveFontFamily(
            new String[]{"Segoe UI", "SF Pro Text", "Helvetica Neue", "Inter", "Roboto", "Tahoma", "Arial",
                    "DejaVu Sans", "SansSerif"}, Font.PLAIN);
    public static final String FONT_MONO_FAMILY = resolveFontFamily(
            new String[]{"Consolas", "SF Mono", "Menlo", "Courier New", "DejaVu Sans Mono", "Monospaced"}, Font.PLAIN);

    public static final Color BG_CREAM = new Color(246, 243, 238);
    public static final Color BG_CARD = Color.WHITE;
    public static final Color BG_SIDEBAR = new Color(33, 26, 22);
    public static final Color BG_SUBTLE = new Color(240, 235, 228);
    public static final Color ACCENT_CARAMEL = new Color(176, 98, 48);
    public static final Color ACCENT_CARAMEL_SOFT = new Color(250, 238, 228);
    public static final Color ACCENT_ESPRESSO = new Color(42, 33, 28);
    public static final Color TEXT_DARK = new Color(33, 26, 22);
    public static final Color TEXT_MUTED = new Color(122, 112, 105);
    public static final Color BORDER_WARM = new Color(231, 225, 215);
    public static final Color HEADER_MUTED = new Color(196, 186, 176);

    public static final Color GREEN_FG = new Color(22, 101, 52);
    public static final Color GREEN_BG = new Color(220, 252, 231);
    public static final Color BLUE_FG = new Color(29, 78, 216);
    public static final Color BLUE_BG = new Color(219, 234, 254);
    public static final Color AMBER_FG = new Color(180, 83, 9);
    public static final Color AMBER_BG = new Color(254, 243, 199);
    public static final Color RED_FG = new Color(185, 28, 28);
    public static final Color RED_BG = new Color(254, 226, 226);

    public static final Font FONT_DISPLAY = new Font(FONT_UI_FAMILY, Font.BOLD, 28);
    public static final Font FONT_HERO = new Font(FONT_UI_FAMILY, Font.BOLD, 25);
    public static final Font FONT_TITLE = new Font(FONT_UI_FAMILY, Font.BOLD, 18);
    public static final Font FONT_SECTION = new Font(FONT_UI_FAMILY, Font.BOLD, 14);
    public static final Font FONT_BODY = new Font(FONT_UI_FAMILY, Font.PLAIN, 13);
    public static final Font FONT_BODY_BOLD = new Font(FONT_UI_FAMILY, Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font(FONT_UI_FAMILY, Font.PLAIN, 12);
    public static final Font FONT_SMALL_BOLD = new Font(FONT_UI_FAMILY, Font.BOLD, 12);
    public static final Font FONT_MONO = new Font(FONT_MONO_FAMILY, Font.PLAIN, 12);

    private CafeTheme() {
    }

    private static String resolveFontFamily(String[] candidates, int style) {
        try {
            Set<String> available = Set.of(
                    GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
            for (String candidate : candidates) {
                if (available.contains(candidate)) {
                    Font probe = new Font(candidate, style, 13);
                    if (probe.canDisplayUpTo(VIETNAMESE_PROBE) == -1) {
                        return candidate;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return Font.SANS_SERIF;
    }

    public static void ensureUtf8Console() {
        try {
            System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
            System.setErr(new PrintStream(System.err, true, StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
    }

    public static void applyGlobalLookAndFeel() {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        try {
            // CrossPlatform L&F prevents Windows native theme from overriding custom button/tab colors and fonts
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {
        }

        Enumeration<Object> keys = UIManager.getDefaults().keys();
        while (keys.hasMoreElements()) {
            Object key = keys.nextElement();
            Object val = UIManager.get(key);
            if (val instanceof Font f) {
                String targetFamily = key.toString().toLowerCase().contains("textarea")
                        ? FONT_UI_FAMILY : FONT_UI_FAMILY;
                UIManager.put(key, new FontUIResource(targetFamily, f.getStyle(), Math.max(12, f.getSize())));
            }
        }

        UIManager.put("Panel.background", BG_CREAM);
        UIManager.put("OptionPane.background", BG_CREAM);
        UIManager.put("OptionPane.messageForeground", TEXT_DARK);
        UIManager.put("OptionPane.messageFont", FONT_BODY);
        UIManager.put("OptionPane.buttonFont", FONT_BODY_BOLD);
        UIManager.put("Label.font", FONT_BODY);
        UIManager.put("Label.foreground", TEXT_DARK);
        UIManager.put("Button.font", FONT_BODY_BOLD);
        UIManager.put("TextField.font", FONT_BODY);
        UIManager.put("PasswordField.font", FONT_BODY);
        UIManager.put("ComboBox.font", FONT_BODY);
        UIManager.put("ComboBox.background", Color.WHITE);
        UIManager.put("CheckBox.font", FONT_BODY);
        UIManager.put("CheckBox.background", BG_CREAM);
        UIManager.put("RadioButton.font", FONT_BODY);
        UIManager.put("RadioButton.background", BG_CREAM);
        UIManager.put("Spinner.font", FONT_BODY_BOLD);
        UIManager.put("Table.font", FONT_BODY);
        UIManager.put("Table.background", Color.WHITE);
        UIManager.put("Table.foreground", TEXT_DARK);
        UIManager.put("TableHeader.font", FONT_BODY_BOLD);
        UIManager.put("TabbedPane.font", FONT_BODY_BOLD);
        UIManager.put("TabbedPane.background", BG_CREAM);
        UIManager.put("TabbedPane.selected", Color.WHITE);
        UIManager.put("TabbedPane.contentAreaColor", BG_CREAM);
        UIManager.put("TabbedPane.focus", ACCENT_CARAMEL);
        UIManager.put("TabbedPane.tabInsets", new Insets(10, 18, 10, 18));
        UIManager.put("ToolTip.background", ACCENT_ESPRESSO);
        UIManager.put("ToolTip.foreground", Color.WHITE);
        UIManager.put("ToolTip.font", FONT_SMALL_BOLD);
        UIManager.put("ToolTip.border", BorderFactory.createEmptyBorder(6, 9, 6, 9));
        UIManager.put("SplitPane.background", BG_CREAM);
        UIManager.put("SplitPane.dividerSize", 8);
        UIManager.put("SplitPaneDivider.border", BorderFactory.createEmptyBorder());
        UIManager.put("ScrollPane.border", BorderFactory.createEmptyBorder());
    }

    /** Tab phẳng kiểu hiện đại: gạch chân màu caramel cho tab đang chọn, không viền nội dung. */
    public static void styleTabs(javax.swing.JTabbedPane tabs, boolean primary) {
        tabs.setUI(new CafeTabbedPaneUI(primary));
        tabs.setFont(primary ? FONT_SECTION : FONT_BODY_BOLD);
        tabs.setBackground(primary ? BG_CARD : BG_CREAM);
        tabs.setForeground(TEXT_DARK);
        tabs.setOpaque(false);
        tabs.setFocusable(false);
    }

    public static JLabel sectionTitle(String text) {
        JLabel l = new JLabel(text);
        l.setFont(FONT_SECTION);
        l.setForeground(TEXT_DARK);
        return l;
    }

    public static JLabel mutedLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(FONT_SMALL);
        l.setForeground(TEXT_MUTED);
        return l;
    }

    /** Thẻ KPI: nhãn nhỏ, số lớn, dòng phụ; có vạch màu nhấn bên trái. */
    public static JPanel kpiCard(String label, JLabel valueLbl, JLabel subLbl, Color accent) {
        JPanel card = new AccentCard(accent);
        card.setLayout(new java.awt.GridLayout(subLbl == null ? 2 : 3, 1, 0, 2));
        JLabel title = new JLabel(label);
        title.setFont(FONT_SMALL_BOLD);
        title.setForeground(TEXT_MUTED);
        valueLbl.setFont(new Font(FONT_UI_FAMILY, Font.BOLD, 21));
        valueLbl.setForeground(TEXT_DARK);
        card.add(title);
        card.add(valueLbl);
        if (subLbl != null) {
            subLbl.setFont(FONT_SMALL);
            subLbl.setForeground(TEXT_MUTED);
            card.add(subLbl);
        }
        return card;
    }

    public static JButton smallButton(JButton b) {
        b.setFont(FONT_SMALL_BOLD);
        b.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
        return b;
    }

    public static javax.swing.JToggleButton chipToggle(String text) {
        return new ChipToggle(text);
    }

    /** Nút chọn dạng chip: nền tối khi đang chọn, viền nhạt khi không chọn. */
    public static class ChipToggle extends javax.swing.JToggleButton {
        public ChipToggle(String text) {
            super(text);
            setFont(FONT_BODY_BOLD);
            setFocusPainted(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(9, 14, 9, 14));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            boolean sel = isSelected();
            g2.setColor(sel ? ACCENT_ESPRESSO : (getModel().isRollover() ? BG_SUBTLE : BG_CARD));
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            if (!sel) {
                g2.setColor(BORDER_WARM);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            }
            g2.dispose();
            setForeground(sel ? Color.WHITE : TEXT_DARK);
            super.paintComponent(g);
        }
    }

    /** Thẻ trắng bo góc với vạch màu nhấn bên trái. */
    public static class AccentCard extends JPanel {
        private final Color accent;

        public AccentCard(Color accent) {
            this.accent = accent;
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(12, 18, 12, 14));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(BG_CARD);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
            g2.setColor(BORDER_WARM);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
            if (accent != null) {
                g2.setColor(accent);
                g2.fillRoundRect(0, 10, 4, Math.max(10, getHeight() - 20), 4, 4);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static class CafeTabbedPaneUI extends javax.swing.plaf.basic.BasicTabbedPaneUI {
        private final boolean primary;

        CafeTabbedPaneUI(boolean primary) {
            this.primary = primary;
        }

        @Override
        protected void installDefaults() {
            super.installDefaults();
            tabInsets = primary ? new Insets(12, 20, 12, 20) : new Insets(8, 14, 8, 14);
            selectedTabPadInsets = new Insets(0, 0, 0, 0);
            tabAreaInsets = primary ? new Insets(0, 14, 0, 14) : new Insets(0, 0, 6, 0);
            contentBorderInsets = new Insets(0, 0, 0, 0);
        }

        @Override
        protected void paintTabArea(Graphics g, int tabPlacement, int selectedIndex) {
            if (primary) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setColor(BG_CARD);
                g2.fillRect(0, 0, tabPane.getWidth(), calculateTabAreaHeight(tabPlacement, runCount, maxTabHeight));
                g2.setColor(BORDER_WARM);
                int h = calculateTabAreaHeight(tabPlacement, runCount, maxTabHeight);
                g2.drawLine(0, h - 1, tabPane.getWidth(), h - 1);
                g2.dispose();
            }
            super.paintTabArea(g, tabPlacement, selectedIndex);
        }

        @Override
        protected void paintTabBackground(Graphics g, int tabPlacement, int tabIndex, int x, int y, int w, int h, boolean isSelected) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (primary) {
                if (isSelected) {
                    g2.setColor(ACCENT_CARAMEL);
                    g2.fillRoundRect(x + 10, y + h - 3, w - 20, 3, 3, 3);
                } else if (getRolloverTab() == tabIndex) {
                    g2.setColor(BG_SUBTLE);
                    g2.fillRoundRect(x + 4, y + 6, w - 8, h - 12, 10, 10);
                }
            } else {
                g2.setColor(isSelected ? ACCENT_ESPRESSO : (getRolloverTab() == tabIndex ? BG_SUBTLE : new Color(0, 0, 0, 0)));
                g2.fillRoundRect(x + 2, y + 3, w - 4, h - 6, 10, 10);
            }
            g2.dispose();
        }

        @Override
        protected void paintText(Graphics g, int tabPlacement, Font font, java.awt.FontMetrics metrics, int tabIndex,
                                 String title, Rectangle textRect, boolean isSelected) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setFont(font);
            Color c;
            if (primary) {
                c = isSelected ? TEXT_DARK : TEXT_MUTED;
            } else {
                c = isSelected ? Color.WHITE : TEXT_MUTED;
            }
            g2.setColor(c);
            g2.drawString(title, textRect.x, textRect.y + metrics.getAscent());
            g2.dispose();
        }

        @Override
        protected void paintTabBorder(Graphics g, int tabPlacement, int tabIndex, int x, int y, int w, int h, boolean isSelected) {
        }

        @Override
        protected void paintFocusIndicator(Graphics g, int tabPlacement, Rectangle[] rects, int tabIndex,
                                           Rectangle iconRect, Rectangle textRect, boolean isSelected) {
        }

        @Override
        protected void paintContentBorder(Graphics g, int tabPlacement, int selectedIndex) {
        }

        @Override
        protected int calculateTabHeight(int tabPlacement, int tabIndex, int fontHeight) {
            return super.calculateTabHeight(tabPlacement, tabIndex, fontHeight) + (primary ? 4 : 0);
        }
    }

    public static Border cardBorder() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_WARM, 1),
                BorderFactory.createEmptyBorder(14, 16, 14, 16));
    }

    public static JPanel createCardPanel() {
        RoundedPanel p = new RoundedPanel(16, BG_CARD, BORDER_WARM);
        p.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        return p;
    }

    public static JTextField createStyledInput(String initialValue, int columns) {
        JTextField tf = new JTextField(initialValue, columns);
        styleInput(tf);
        return tf;
    }

    public static void styleInput(JComponent field) {
        field.setFont(FONT_BODY);
        field.setBackground(Color.WHITE);
        field.setForeground(TEXT_DARK);
        field.setBorder(BorderFactory.createCompoundBorder(
                new javax.swing.border.LineBorder(BORDER_WARM, 1, true),
                BorderFactory.createEmptyBorder(7, 10, 7, 10)));
    }

    public static JButton primaryButton(String text) {
        return new CafeButton(text, ACCENT_ESPRESSO, Color.WHITE, null);
    }

    public static JButton caramelButton(String text) {
        return new CafeButton(text, ACCENT_CARAMEL, Color.WHITE, null);
    }

    public static JButton successButton(String text) {
        return new CafeButton(text, GREEN_FG, Color.WHITE, null);
    }

    public static JButton dangerButton(String text) {
        return new CafeButton(text, RED_FG, Color.WHITE, null);
    }

    public static JButton secondaryButton(String text) {
        return new CafeButton(text, BG_SUBTLE, TEXT_DARK, BORDER_WARM);
    }

    public static JButton ghostDarkButton(String text) {
        return new CafeButton(text, new Color(46, 42, 39), Color.WHITE, new Color(82, 76, 71));
    }

    public static JLabel createBadge(String text, Color fg, Color bg) {
        return createBadge(text, fg, bg, false);
    }

    public static JLabel createBadge(String text, Color fg, Color bg, boolean withDot) {
        JLabel label = new PillLabel(text, fg, bg, withDot);
        return label;
    }

    public static Color tableForeground(TableStatus status) {
        return switch (status) {
            case AVAILABLE -> GREEN_FG;
            case SERVING -> BLUE_FG;
            case WAITING_PAYMENT -> AMBER_FG;
            case CLEANING -> RED_FG;
        };
    }

    public static Color tableBackground(TableStatus status) {
        return switch (status) {
            case AVAILABLE -> GREEN_BG;
            case SERVING -> BLUE_BG;
            case WAITING_PAYMENT -> AMBER_BG;
            case CLEANING -> RED_BG;
        };
    }

    public static Color itemStatusForeground(OrderItemStatus status) {
        return switch (status) {
            case NEW -> AMBER_FG;
            case IN_PROGRESS -> BLUE_FG;
            case READY, SERVED -> GREEN_FG;
            case CANCELLED -> RED_FG;
        };
    }

    public static Color itemStatusBackground(OrderItemStatus status) {
        return switch (status) {
            case NEW -> AMBER_BG;
            case IN_PROGRESS -> BLUE_BG;
            case READY, SERVED -> GREEN_BG;
            case CANCELLED -> RED_BG;
        };
    }

    public static void styleTable(JTable table) {
        table.setRowHeight(36);
        table.setFont(FONT_BODY);
        table.setForeground(TEXT_DARK);
        table.setBackground(Color.WHITE);
        table.setGridColor(new Color(241, 238, 232));
        table.setSelectionBackground(new Color(247, 239, 234));
        table.setSelectionForeground(TEXT_DARK);
        table.setShowVerticalLines(false);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setFillsViewportHeight(true);

        JTableHeader header = table.getTableHeader();
        if (header != null) {
            header.setFont(FONT_SMALL_BOLD);
            header.setBackground(BG_CREAM);
            header.setForeground(TEXT_MUTED);
            header.setPreferredSize(new Dimension(0, 34));
            header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_WARM));
        }

        DefaultTableCellRenderer cellRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(
                    JTable tbl, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                JLabel c = (JLabel) super.getTableCellRendererComponent(tbl, value, isSelected, hasFocus, row, column);
                c.setFont(FONT_BODY);
                c.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
                if (!isSelected) {
                    c.setBackground(row % 2 == 0 ? Color.WHITE : new Color(251, 249, 246));
                }
                return c;
            }
        };
        table.setDefaultRenderer(Object.class, cellRenderer);
    }

    public static void styleScrollPane(JScrollPane scroll) {
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(BG_CARD);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        scroll.getHorizontalScrollBar().setUI(new ModernScrollBarUI());
    }

    public static void addPadding(JComponent comp, int top, int left, int bottom, int right) {
        comp.setBorder(BorderFactory.createEmptyBorder(top, left, bottom, right));
    }

    public static Icon categoryIcon(String categoryId) {
        return new CategoryArtIcon(categoryId);
    }

    public static class RoundedPanel extends JPanel {
        private final int arc;
        private final Color fillColor;
        private final Color strokeColor;

        public RoundedPanel(int arc, Color fillColor, Color strokeColor) {
            this.arc = arc;
            this.fillColor = fillColor;
            this.strokeColor = strokeColor;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            g2.setColor(fillColor);
            g2.fillRoundRect(0, 0, w - 1, h - 1, arc, arc);
            if (strokeColor != null) {
                g2.setColor(strokeColor);
                g2.drawRoundRect(0, 0, w - 1, h - 1, arc, arc);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    public static class CafeButton extends JButton {
        private final Color baseBg;
        private final Color baseFg;
        private final Color borderCol;
        private boolean hovered = false;
        private boolean pressed = false;

        public CafeButton(String text, Color bg, Color fg, Color borderCol) {
            super(text);
            this.baseBg = bg;
            this.baseFg = fg;
            this.borderCol = borderCol;
            setFont(FONT_BODY_BOLD);
            setForeground(fg);
            setFocusPainted(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(9, 16, 9, 16));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hovered = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hovered = false; pressed = false; repaint(); }
                @Override public void mousePressed(MouseEvent e) { pressed = true; repaint(); }
                @Override public void mouseReleased(MouseEvent e) { pressed = false; repaint(); }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color fill = baseBg;
            if (!isEnabled()) {
                fill = new Color(220, 215, 209);
                setForeground(new Color(145, 136, 128));
            } else {
                setForeground(baseFg);
                if (pressed) {
                    fill = shiftColor(baseBg, -22);
                } else if (hovered) {
                    fill = shiftColor(baseBg, -12);
                }
            }
            g2.setColor(fill);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            if (borderCol != null) {
                g2.setColor(isEnabled() ? borderCol : new Color(210, 204, 198));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            }
            g2.dispose();
            super.paintComponent(g);
        }

        private static Color shiftColor(Color c, int delta) {
            int r = Math.max(0, Math.min(255, c.getRed() + delta));
            int g = Math.max(0, Math.min(255, c.getGreen() + delta));
            int b = Math.max(0, Math.min(255, c.getBlue() + delta));
            return new Color(r, g, b);
        }
    }

    public static class PillLabel extends JLabel {
        private Color pillFg;
        private Color pillBg;
        private final boolean withDot;

        public PillLabel(String text, Color fg, Color bg, boolean withDot) {
            super(text, SwingConstants.CENTER);
            this.pillFg = fg;
            this.pillBg = bg;
            this.withDot = withDot;
            setOpaque(false);
            setFont(FONT_SMALL_BOLD);
            setForeground(fg);
            setBorder(BorderFactory.createEmptyBorder(4, withDot ? 18 : 10, 4, 10));
        }

        @Override
        public void setForeground(Color fg) {
            this.pillFg = fg;
            super.setForeground(fg);
        }

        @Override
        public void setBackground(Color bg) {
            this.pillBg = bg;
            super.setBackground(bg);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(pillBg != null ? pillBg : BG_SUBTLE);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            if (withDot && pillFg != null) {
                g2.setColor(pillFg);
                int y = (getHeight() - 7) / 2;
                g2.fillOval(7, y, 7, 7);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static class ModernScrollBarUI extends BasicScrollBarUI {
        @Override
        protected void configureScrollBarColors() {
            this.thumbColor = new Color(203, 190, 176);
            this.trackColor = BG_CREAM;
        }

        @Override
        protected JButton createDecreaseButton(int orientation) {
            return zeroButton();
        }

        @Override
        protected JButton createIncreaseButton(int orientation) {
            return zeroButton();
        }

        private JButton zeroButton() {
            JButton b = new JButton();
            b.setPreferredSize(new Dimension(0, 0));
            return b;
        }

        @Override
        protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            if (!c.isEnabled() || r.width <= 0 || r.height <= 0) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(thumbColor);
            g2.fillRoundRect(r.x + 2, r.y + 2, r.width - 4, r.height - 4, 6, 6);
            g2.dispose();
        }
    }

    private static class CategoryArtIcon implements Icon {
        private final String categoryId;

        CategoryArtIcon(String categoryId) {
            this.categoryId = categoryId == null ? "" : categoryId;
        }

        @Override
        public int getIconWidth() {
            return 42;
        }

        @Override
        public int getIconHeight() {
            return 42;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color bg;
            Color fg;
            switch (categoryId) {
                case "CAT-1" -> { bg = new Color(245, 232, 220); fg = ACCENT_ESPRESSO; }
                case "CAT-2" -> { bg = new Color(227, 243, 232); fg = GREEN_FG; }
                case "CAT-3" -> { bg = new Color(226, 239, 250); fg = BLUE_FG; }
                default -> { bg = new Color(254, 242, 214); fg = AMBER_FG; }
            }
            g2.setColor(bg);
            g2.fillRoundRect(x, y, 42, 42, 12, 12);
            g2.setColor(fg);
            g2.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            if ("CAT-1".equals(categoryId)) {
                g2.fillRoundRect(x + 11, y + 17, 16, 14, 5, 5);
                g2.drawArc(x + 25, y + 19, 6, 8, -90, 180);
                g2.drawLine(x + 15, y + 11, x + 15, y + 14);
                g2.drawLine(x + 21, y + 10, x + 21, y + 14);
            } else if ("CAT-2".equals(categoryId)) {
                g2.drawRect(x + 13, y + 14, 16, 18);
                g2.drawLine(x + 21, y + 14, x + 26, y + 8);
                g2.fillRect(x + 15, y + 20, 12, 10);
            } else if ("CAT-3".equals(categoryId)) {
                g2.drawArc(x + 13, y + 11, 16, 14, 0, 180);
                g2.fillRoundRect(x + 13, y + 18, 16, 14, 4, 4);
                g2.drawLine(x + 21, y + 8, x + 21, y + 14);
            } else {
                g2.fillPolygon(new int[]{x + 10, x + 32, x + 28}, new int[]{y + 29, y + 29, y + 15}, 3);
                g2.drawLine(x + 10, y + 29, x + 32, y + 29);
            }
            g2.dispose();
        }
    }
}
