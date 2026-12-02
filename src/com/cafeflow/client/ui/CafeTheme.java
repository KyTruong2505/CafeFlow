package com.cafeflow.client.ui;

import com.cafeflow.common.model.OrderItemStatus;
import com.cafeflow.common.model.TableStatus;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.table.JTableHeader;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Insets;

public final class CafeTheme {
    public static final Color BG_CREAM = new Color(250, 246, 240);
    public static final Color BG_CARD = Color.WHITE;
    public static final Color BG_SIDEBAR = new Color(46, 29, 20);
    public static final Color BG_SUBTLE = new Color(243, 236, 227);
    public static final Color ACCENT_CARAMEL = new Color(184, 107, 53);
    public static final Color ACCENT_ESPRESSO = new Color(74, 44, 29);
    public static final Color TEXT_DARK = new Color(36, 26, 21);
    public static final Color TEXT_MUTED = new Color(115, 100, 92);
    public static final Color BORDER_WARM = new Color(224, 213, 200);

    public static final Color GREEN_FG = new Color(21, 115, 71);
    public static final Color GREEN_BG = new Color(226, 246, 235);
    public static final Color BLUE_FG = new Color(29, 78, 137);
    public static final Color BLUE_BG = new Color(227, 238, 252);
    public static final Color AMBER_FG = new Color(180, 83, 9);
    public static final Color AMBER_BG = new Color(254, 243, 199);
    public static final Color RED_FG = new Color(185, 28, 28);
    public static final Color RED_BG = new Color(254, 226, 226);

    public static final Font FONT_TITLE = new Font("Segoe UI", Font.BOLD, 20);
    public static final Font FONT_SECTION = new Font("Segoe UI", Font.BOLD, 15);
    public static final Font FONT_BODY = new Font("Segoe UI", Font.PLAIN, 13);
    public static final Font FONT_BODY_BOLD = new Font("Segoe UI", Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font("Segoe UI", Font.PLAIN, 12);
    public static final Font FONT_MONO = new Font("Consolas", Font.PLAIN, 12);

    private CafeTheme() {
    }

    public static void applyGlobalLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        UIManager.put("Panel.background", BG_CREAM);
        UIManager.put("Label.font", FONT_BODY);
        UIManager.put("Button.font", FONT_BODY_BOLD);
        UIManager.put("TextField.font", FONT_BODY);
        UIManager.put("PasswordField.font", FONT_BODY);
        UIManager.put("ComboBox.font", FONT_BODY);
        UIManager.put("Table.font", FONT_BODY);
        UIManager.put("TabbedPane.font", FONT_BODY_BOLD);
    }

    public static Border cardBorder() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_WARM, 1),
                BorderFactory.createEmptyBorder(12, 14, 12, 14));
    }

    public static JPanel createCardPanel() {
        JPanel p = new JPanel();
        p.setBackground(BG_CARD);
        p.setBorder(cardBorder());
        return p;
    }

    public static JButton primaryButton(String text) {
        JButton b = new JButton(text);
        styleButton(b, ACCENT_ESPRESSO, Color.WHITE);
        return b;
    }

    public static JButton caramelButton(String text) {
        JButton b = new JButton(text);
        styleButton(b, ACCENT_CARAMEL, Color.WHITE);
        return b;
    }

    public static JButton successButton(String text) {
        JButton b = new JButton(text);
        styleButton(b, GREEN_FG, Color.WHITE);
        return b;
    }

    public static JButton dangerButton(String text) {
        JButton b = new JButton(text);
        styleButton(b, RED_FG, Color.WHITE);
        return b;
    }

    public static JButton secondaryButton(String text) {
        JButton b = new JButton(text);
        styleButton(b, BG_SUBTLE, TEXT_DARK);
        b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_WARM, 1),
                BorderFactory.createEmptyBorder(7, 13, 7, 13)));
        return b;
    }

    private static void styleButton(JButton b, Color bg, Color fg) {
        b.setBackground(bg);
        b.setForeground(fg);
        b.setFont(FONT_BODY_BOLD);
        b.setFocusPainted(false);
        b.setOpaque(true);
        b.setContentAreaFilled(true);
        b.setBorderPainted(true);
        b.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        b.setMargin(new Insets(6, 12, 6, 12));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    public static JLabel createBadge(String text, Color fg, Color bg) {
        JLabel label = new JLabel(text);
        label.setOpaque(true);
        label.setForeground(fg);
        label.setBackground(bg);
        label.setFont(new Font("Segoe UI", Font.BOLD, 11));
        label.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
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

    public static void styleTable(JTable table) {
        table.setRowHeight(30);
        table.setFont(FONT_BODY);
        table.setGridColor(BORDER_WARM);
        table.setSelectionBackground(new Color(235, 217, 200));
        table.setSelectionForeground(TEXT_DARK);
        table.setShowVerticalLines(false);
        JTableHeader header = table.getTableHeader();
        if (header != null) {
            header.setFont(FONT_BODY_BOLD);
            header.setBackground(BG_SUBTLE);
            header.setForeground(TEXT_DARK);
        }
    }

    public static void addPadding(JComponent comp, int top, int left, int bottom, int right) {
        comp.setBorder(BorderFactory.createEmptyBorder(top, left, bottom, right));
    }
}
