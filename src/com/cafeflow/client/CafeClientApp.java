package com.cafeflow.client;

import com.cafeflow.client.ui.CafeTheme;
import com.cafeflow.client.ui.LoginFrame;

import javax.swing.SwingUtilities;

/**
 * Ứng dụng POS dành riêng cho Nhân viên & Quản lý.
 */
public class CafeClientApp {
    public static void main(String[] args) {
        CafeTheme.ensureUtf8Console();
        SwingUtilities.invokeLater(() -> {
            CafeTheme.applyGlobalLookAndFeel();
            new LoginFrame().setVisible(true);
        });
    }
}
