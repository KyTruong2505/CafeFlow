package com.cafeflow.client.ui;

import com.cafeflow.common.model.MenuItem;
import com.cafeflow.common.model.MenuOption;
import com.cafeflow.common.model.MenuOptionGroup;
import com.cafeflow.common.model.SelectedOption;
import com.cafeflow.common.util.FormatUtil;

import javax.swing.BorderFactory;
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
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Dimension;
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
                "Tùy chỉnh món", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setSize(470, 560);
        dialog.setMinimumSize(new Dimension(420, 480));
        dialog.setLocationRelativeTo(parent);

        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBackground(CafeTheme.BG_CREAM);
        CafeTheme.addPadding(root, 14, 16, 14, 16);

        // Top item header
        JPanel itemHeader = CafeTheme.createCardPanel();
        itemHeader.setLayout(new BorderLayout(12, 4));
        JLabel iconLbl = new JLabel(CafeTheme.categoryIcon(item.getCategoryId()));
        JPanel titleBox = new JPanel(new GridLayout(2, 1, 2, 2));
        titleBox.setOpaque(false);
        JLabel lblName = new JLabel(item.getName());
        lblName.setFont(CafeTheme.FONT_TITLE);
        lblName.setForeground(CafeTheme.ACCENT_ESPRESSO);
        JLabel lblDesc = new JLabel(item.getDescription() + "  (" + FormatUtil.formatVnd(item.getPrice()) + ")");
        lblDesc.setFont(CafeTheme.FONT_SMALL);
        lblDesc.setForeground(CafeTheme.TEXT_MUTED);
        titleBox.add(lblName);
        titleBox.add(lblDesc);
        itemHeader.add(iconLbl, BorderLayout.WEST);
        itemHeader.add(titleBox, BorderLayout.CENTER);

        // Options list
        JPanel optionsPanel = new JPanel();
        optionsPanel.setLayout(new BoxLayout(optionsPanel, BoxLayout.Y_AXIS));
        optionsPanel.setBackground(CafeTheme.BG_CARD);
        CafeTheme.addPadding(optionsPanel, 10, 12, 10, 12);

        List<Runnable> collectSelections = new ArrayList<>();
        List<SelectedOption> chosen = new ArrayList<>();
        final int[] quantity = {1};
        final JButton btnConfirm = CafeTheme.caramelButton("Thêm vào đơn - " + FormatUtil.formatVnd(item.getPrice()));

        Runnable updateLivePrice = () -> {
            chosen.clear();
            for (Runnable r : collectSelections) {
                r.run();
            }
            long extra = chosen.stream().mapToLong(SelectedOption::getExtraPrice).sum();
            long total = (item.getPrice() + extra) * quantity[0];
            btnConfirm.setText("Thêm vào đơn - " + FormatUtil.formatVnd(total));
        };

        for (MenuOptionGroup group : item.getOptionGroups()) {
            JLabel gLabel = new JLabel(group.getName() + (group.isMultiSelect() ? " (Chọn nhiều)" : " (Chọn 1)"));
            gLabel.setFont(CafeTheme.FONT_BODY_BOLD);
            gLabel.setForeground(CafeTheme.ACCENT_ESPRESSO);
            optionsPanel.add(gLabel);
            optionsPanel.add(Box.createVerticalStrut(4));

            JPanel groupBox = new JPanel(new GridLayout(0, 2, 8, 6));
            groupBox.setOpaque(false);
            if (group.isMultiSelect()) {
                for (MenuOption opt : group.getOptions()) {
                    String label = opt.getName()
                            + (opt.getExtraPrice() > 0 ? " (+" + FormatUtil.formatVnd(opt.getExtraPrice()) + ")" : "");
                    JCheckBox cb = new JCheckBox(label);
                    cb.setFont(CafeTheme.FONT_BODY);
                    cb.setBackground(Color.WHITE);
                    cb.addActionListener(e -> updateLivePrice.run());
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
                    String label = opt.getName()
                            + (opt.getExtraPrice() > 0 ? " (+" + FormatUtil.formatVnd(opt.getExtraPrice()) + ")" : "");
                    JRadioButton rb = new JRadioButton(label);
                    rb.setFont(CafeTheme.FONT_BODY);
                    rb.setBackground(Color.WHITE);
                    if (i == 0) rb.setSelected(true);
                    rb.addActionListener(e -> updateLivePrice.run());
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
            optionsPanel.add(Box.createVerticalStrut(10));
        }

        if (item.getOptionGroups().isEmpty()) {
            JLabel noOpt = new JLabel("Món này dùng theo công thức chuẩn của quán.");
            noOpt.setForeground(CafeTheme.TEXT_MUTED);
            optionsPanel.add(noOpt);
        }

        JScrollPane optScroll = new JScrollPane(optionsPanel);
        CafeTheme.styleScrollPane(optScroll);
        optScroll.setBorder(BorderFactory.createLineBorder(CafeTheme.BORDER_WARM, 1));

        // Quantity stepper & Note
        JPanel bottomCard = CafeTheme.createCardPanel();
        bottomCard.setLayout(new BorderLayout(8, 10));

        JPanel qtyNotePanel = new JPanel(new GridLayout(2, 2, 8, 8));
        qtyNotePanel.setOpaque(false);

        JPanel stepper = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        stepper.setOpaque(false);
        JButton btnMinus = CafeTheme.secondaryButton("-");
        JLabel lblQty = new JLabel("1", SwingConstants.CENTER);
        lblQty.setFont(CafeTheme.FONT_SECTION);
        lblQty.setPreferredSize(new Dimension(32, 28));
        JButton btnPlus = CafeTheme.secondaryButton("+");

        btnMinus.addActionListener(e -> {
            if (quantity[0] > 1) {
                quantity[0]--;
                lblQty.setText(String.valueOf(quantity[0]));
                updateLivePrice.run();
            }
        });
        btnPlus.addActionListener(e -> {
            if (quantity[0] < 50) {
                quantity[0]++;
                lblQty.setText(String.valueOf(quantity[0]));
                updateLivePrice.run();
            }
        });
        stepper.add(btnMinus);
        stepper.add(lblQty);
        stepper.add(btnPlus);

        JTextField txtNote = CafeTheme.createStyledInput("", 18);

        qtyNotePanel.add(new JLabel("Số lượng:"));
        qtyNotePanel.add(stepper);
        qtyNotePanel.add(new JLabel("Ghi chú riêng:"));
        qtyNotePanel.add(txtNote);

        final Result[] resultHolder = new Result[1];
        JPanel btns = new JPanel(new BorderLayout(8, 0));
        btns.setOpaque(false);
        JButton btnCancel = CafeTheme.secondaryButton("Hủy bỏ");
        btnCancel.addActionListener(e -> dialog.dispose());
        btnConfirm.addActionListener(e -> {
            updateLivePrice.run();
            resultHolder[0] = new Result(quantity[0], new ArrayList<>(chosen), txtNote.getText().trim());
            dialog.dispose();
        });
        btns.add(btnCancel, BorderLayout.WEST);
        btns.add(btnConfirm, BorderLayout.CENTER);

        bottomCard.add(qtyNotePanel, BorderLayout.CENTER);
        bottomCard.add(btns, BorderLayout.SOUTH);

        root.add(itemHeader, BorderLayout.NORTH);
        root.add(optScroll, BorderLayout.CENTER);
        root.add(bottomCard, BorderLayout.SOUTH);
        dialog.setContentPane(root);
        updateLivePrice.run();
        dialog.setVisible(true);
        return resultHolder[0];
    }
}
