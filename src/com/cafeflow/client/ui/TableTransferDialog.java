package com.cafeflow.client.ui;

import com.cafeflow.common.model.CafeStateSnapshot;
import com.cafeflow.common.model.CafeTable;
import com.cafeflow.common.model.Order;
import com.cafeflow.common.model.TableStatus;
import com.cafeflow.common.protocol.ActionType;
import com.cafeflow.common.protocol.ProtocolPayloads.TransferTableRequest;
import com.cafeflow.common.util.FormatUtil;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dialog;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Hộp thoại Chuyển bàn (sang bàn trống) / Gộp bàn (vào bàn đang phục vụ).
 */
public final class TableTransferDialog {
    private TableTransferDialog() {
    }

    public static boolean canTransfer(CafeTable t) {
        return t != null && t.getCurrentSessionId() != null
                && (t.getStatus() == TableStatus.SERVING || t.getStatus() == TableStatus.WAITING_PAYMENT);
    }

    public static void show(Component parent, ClientContext context, String sourceTableId, Consumer<String> onDone) {
        CafeStateSnapshot snap = context.getSnapshot();
        if (snap == null) return;
        CafeTable source = snap.getTables().stream()
                .filter(t -> t.getId().equals(sourceTableId)).findFirst().orElse(null);
        if (!canTransfer(source)) {
            JOptionPane.showMessageDialog(parent, "Chỉ chuyển / gộp được bàn đang phục vụ hoặc chờ thanh toán.",
                    "Không thể chuyển bàn", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        JDialog dlg = new JDialog(SwingUtilities.getWindowAncestor(parent),
                "Chuyển / Gộp " + source.getName(), Dialog.ModalityType.APPLICATION_MODAL);
        dlg.setSize(640, 520);
        dlg.setLocationRelativeTo(parent);

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(CafeTheme.BG_CREAM);
        root.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));

        JPanel head = new JPanel(new GridLayout(2, 1, 0, 4));
        head.setOpaque(false);
        JLabel title = new JLabel("Chuyển khách của " + source.getName() + " sang bàn khác");
        title.setFont(CafeTheme.FONT_TITLE);
        JLabel hint = CafeTheme.mutedLabel(
                "Bàn TRỐNG → chuyển nguyên phiên.  Bàn ĐANG PHỤC VỤ → gộp chung hóa đơn.  Bàn nguồn sẽ được giải phóng.");
        head.add(title);
        head.add(hint);

        JPanel grid = new JPanel(new GridLayout(0, 3, 10, 10));
        grid.setOpaque(false);
        final String[] chosen = {null};
        JButton btnConfirm = CafeTheme.primaryButton("Chọn bàn đích");
        btnConfirm.setEnabled(false);

        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            grid.removeAll();
            for (CafeTable t : snap.getTables()) {
                if (t.getId().equals(source.getId())) continue;
                boolean selectable = t.getStatus() != TableStatus.CLEANING;
                boolean isMerge = t.getCurrentSessionId() != null && t.getStatus() != TableStatus.AVAILABLE;
                boolean sel = t.getId().equals(chosen[0]);
                CafeTheme.RoundedPanel card = new CafeTheme.RoundedPanel(12,
                        sel ? CafeTheme.ACCENT_CARAMEL_SOFT : (selectable ? Color.WHITE : CafeTheme.BG_SUBTLE),
                        sel ? CafeTheme.ACCENT_CARAMEL : CafeTheme.BORDER_WARM);
                card.setLayout(new BorderLayout(0, 6));
                card.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
                JLabel name = new JLabel(t.getName());
                name.setFont(CafeTheme.FONT_BODY_BOLD);
                JLabel area = CafeTheme.mutedLabel(t.getArea() + " · " + t.getSeats() + " chỗ");
                JPanel top = new JPanel(new BorderLayout());
                top.setOpaque(false);
                top.add(name, BorderLayout.WEST);
                top.add(area, BorderLayout.EAST);
                long due = sessionDue(snap, t.getCurrentSessionId());
                String action = !selectable ? "Đang chờ dọn" : (isMerge ? "Gộp · " + FormatUtil.formatVnd(due) : "Chuyển sang");
                JLabel badge = CafeTheme.createBadge(
                        selectable ? action : t.getStatus().getDisplayName(),
                        CafeTheme.tableForeground(t.getStatus()),
                        CafeTheme.tableBackground(t.getStatus()), true);
                JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
                bottom.setOpaque(false);
                bottom.add(badge);
                card.add(top, BorderLayout.NORTH);
                card.add(bottom, BorderLayout.SOUTH);
                if (selectable) {
                    card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                    card.addMouseListener(new MouseAdapter() {
                        @Override
                        public void mouseClicked(MouseEvent e) {
                            chosen[0] = t.getId();
                            btnConfirm.setEnabled(true);
                            btnConfirm.setText(isMerge
                                    ? "Gộp " + source.getName() + " vào " + t.getName()
                                    : "Chuyển sang " + t.getName());
                            rebuild[0].run();
                        }
                    });
                }
                grid.add(card);
            }
            grid.revalidate();
            grid.repaint();
        };
        rebuild[0].run();

        JScrollPane scroll = new JScrollPane(grid);
        CafeTheme.styleScrollPane(scroll);
        scroll.getViewport().setBackground(CafeTheme.BG_CREAM);

        JButton btnCancel = CafeTheme.secondaryButton("Hủy");
        btnCancel.addActionListener(e -> dlg.dispose());
        btnConfirm.addActionListener(e -> {
            if (chosen[0] == null) return;
            dlg.dispose();
            context.sendAsync(parent, ActionType.TRANSFER_TABLE,
                    "TRF-" + UUID.randomUUID().toString().substring(0, 8),
                    new TransferTableRequest(source.getId(), chosen[0]),
                    res -> {
                        if (onDone != null) onDone.accept(chosen[0]);
                        JOptionPane.showMessageDialog(parent, res.getMessage(), "Đã cập nhật bàn",
                                JOptionPane.INFORMATION_MESSAGE);
                    });
        });
        JPanel foot = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        foot.setOpaque(false);
        foot.add(btnCancel);
        foot.add(btnConfirm);

        root.add(head, BorderLayout.NORTH);
        root.add(scroll, BorderLayout.CENTER);
        root.add(foot, BorderLayout.SOUTH);
        dlg.setContentPane(root);
        dlg.setVisible(true);
    }

    static long sessionDue(CafeStateSnapshot snap, String sessionId) {
        if (sessionId == null) return 0L;
        long sum = 0L;
        for (Order o : snap.getOrders()) {
            if (sessionId.equals(o.getSessionId())) {
                sum += o.computeActiveTotal();
            }
        }
        return sum;
    }
}
