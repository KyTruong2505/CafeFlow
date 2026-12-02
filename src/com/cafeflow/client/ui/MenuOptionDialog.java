package com.cafeflow.client.ui;

import com.cafeflow.common.model.MenuItem;
import com.cafeflow.common.model.MenuOption;
import com.cafeflow.common.model.MenuOptionGroup;
import com.cafeflow.common.model.SelectedOption;
import com.cafeflow.common.util.FormatUtil;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;

public final class MenuOptionDialog {
    public static class Result {
        public final int quantity;
        public final List<SelectedOption> selectedOptions;
        public final String note;

        public Result(int quantity, List<SelectedOption> selectedOptions, String note) {
            this.quantity = quantity;
            this.selectedOptions = selectedOptions;
            this.note = note;
        }
    }

    private MenuOptionDialog() {
    }

    public static Result show(Component parent, MenuItem item) {
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(parent),
                "Tùy chỉnh: " + item.getName(), Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setSize(430, 480);
        dialog.setLocationRelativeTo(parent);

        JPanel content = new JPanel(new BorderLayout(10, 10));
        content.setBackground(CafeTheme.BG_CREAM);
        CafeTheme.addPadding(content, 12, 14, 12, 14);

        JPanel optionsPanel = new JPanel();
        optionsPanel.setLayout(new BoxLayout(optionsPanel, BoxLayout.Y_AXIS));
        optionsPanel.setBackground(CafeTheme.BG_CARD);
        CafeTheme.addPadding(optionsPanel, 10, 12, 10, 12);

        List<Runnable> collectSelections = new ArrayList<>();
        List<SelectedOption> chosen = new ArrayList<>();

        for (MenuOptionGroup group : item.getOptionGroups()) {
            JLabel gLabel = new JLabel(group.getName() + (group.isMultiSelect() ? " (Chọn nhiều)" : ""));
            gLabel.setFont(CafeTheme.FONT_BODY_BOLD);
            optionsPanel.add(gLabel);

            JPanel groupBox = new JPanel(new GridLayout(0, 2, 6, 4));
            groupBox.setOpaque(false);
            if (group.isMultiSelect()) {
                for (MenuOption opt : group.getOptions()) {
                    JCheckBox cb = new JCheckBox(opt.getName()
                            + (opt.getExtraPrice() > 0 ? " (+" + FormatUtil.formatVnd(opt.getExtraPrice()) + ")" : ""));
                    cb.setOpaque(false);
                    collectSelections.add(() -> {
                        if (cb.isSelected()) {
                            chosen.add(new SelectedOption(group.getName(), opt.getName(), opt.getExtraPrice()));
                        }
                    });
                    groupBox.add(cb);
                }
            } else {
                ButtonGroup bg = new ButtonGroup();
                List<JRadioButton> radios = new ArrayList<>();
                for (int i = 0; i < group.getOptions().size(); i++) {
                    MenuOption opt = group.getOptions().get(i);
                    JRadioButton rb = new JRadioButton(opt.getName()
                            + (opt.getExtraPrice() > 0 ? " (+" + FormatUtil.formatVnd(opt.getExtraPrice()) + ")" : ""));
                    rb.setOpaque(false);
                    if (i == 0) rb.setSelected(true);
                    bg.add(rb);
                    radios.add(rb);
                    groupBox.add(rb);
                }
                collectSelections.add(() -> {
                    for (int i = 0; i < radios.size(); i++) {
                        if (radios.get(i).isSelected()) {
                            MenuOption opt = group.getOptions().get(i);
                            chosen.add(new SelectedOption(group.getName(), opt.getName(), opt.getExtraPrice()));
                        }
                    }
                });
            }
            optionsPanel.add(groupBox);
            optionsPanel.add(Box.createVerticalStrut(8));
        }

        JPanel qtyNotePanel = new JPanel(new GridLayout(2, 2, 8, 8));
        qtyNotePanel.setOpaque(false);
        JSpinner spQty = new JSpinner(new SpinnerNumberModel(1, 1, 50, 1));
        JTextField txtNote = new JTextField();
        qtyNotePanel.add(new JLabel("Số lượng:"));
        qtyNotePanel.add(spQty);
        qtyNotePanel.add(new JLabel("Ghi chú (ít ngọt, ít đá...):"));
        qtyNotePanel.add(txtNote);

        final Result[] resultHolder = new Result[1];
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        JButton btnCancel = CafeTheme.secondaryButton("Đóng");
        btnCancel.addActionListener(e -> dialog.dispose());
        JButton btnConfirm = CafeTheme.primaryButton("Thêm vào giỏ");
        btnConfirm.addActionListener(e -> {
            chosen.clear();
            for (Runnable r : collectSelections) {
                r.run();
            }
            resultHolder[0] = new Result((Integer) spQty.getValue(), new ArrayList<>(chosen), txtNote.getText().trim());
            dialog.dispose();
        });
        btns.add(btnCancel);
        btns.add(btnConfirm);

        JPanel bottom = new JPanel(new BorderLayout(0, 10));
        bottom.setOpaque(false);
        bottom.add(qtyNotePanel, BorderLayout.NORTH);
        bottom.add(btns, BorderLayout.SOUTH);

        content.add(new JScrollPane(optionsPanel), BorderLayout.CENTER);
        content.add(bottom, BorderLayout.SOUTH);
        dialog.setContentPane(content);
        dialog.setVisible(true);
        return resultHolder[0];
    }
}
