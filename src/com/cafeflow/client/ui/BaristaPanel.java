package com.cafeflow.client.ui;

import com.cafeflow.common.model.CafeStateSnapshot;
import com.cafeflow.common.model.Order;
import com.cafeflow.common.model.OrderItem;
import com.cafeflow.common.model.OrderItemStatus;
import com.cafeflow.common.protocol.ActionType;
import com.cafeflow.common.protocol.ProtocolPayloads.UpdateItemStatusRequest;
import com.cafeflow.common.util.FormatUtil;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public class BaristaPanel extends JPanel implements ClientContext.StateObserver {
    private static class QueueEntry {
        final Order order;
        final OrderItem item;

        QueueEntry(Order order, OrderItem item) {
            this.order = order;
            this.item = item;
        }
    }

    private final ClientContext context;
    private final JLabel lblQueueStats = new JLabel();
    private final JCheckBox chkShowReady = new JCheckBox("Hiển thị cả món đã Sẵn sàng chờ phục vụ lấy");
    private final JPanel queueContainer = new JPanel();

    public BaristaPanel(ClientContext context) {
        this.context = context;
        setLayout(new BorderLayout(10, 10));
        setBackground(CafeTheme.BG_CREAM);
        CafeTheme.addPadding(this, 10, 10, 10, 10);

        JPanel topCard = CafeTheme.createCardPanel();
        topCard.setLayout(new BorderLayout(10, 4));
        JPanel titleLeft = new JPanel(new GridLayout(2, 1, 2, 2));
        titleLeft.setOpaque(false);
        JLabel title = new JLabel("Hàng chờ Pha chế");
        title.setFont(CafeTheme.FONT_TITLE);
        title.setForeground(CafeTheme.ACCENT_ESPRESSO);
        lblQueueStats.setFont(CafeTheme.FONT_BODY_BOLD);
        lblQueueStats.setForeground(CafeTheme.TEXT_MUTED);
        titleLeft.add(title);
        titleLeft.add(lblQueueStats);

        chkShowReady.setOpaque(false);
        chkShowReady.setSelected(true);
        chkShowReady.addActionListener(e -> onStateUpdated(context.getSnapshot()));

        topCard.add(titleLeft, BorderLayout.WEST);
        topCard.add(chkShowReady, BorderLayout.EAST);

        queueContainer.setLayout(new BoxLayout(queueContainer, BoxLayout.Y_AXIS));
        queueContainer.setBackground(CafeTheme.BG_CREAM);
        JScrollPane scroll = new JScrollPane(queueContainer);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(16);

        add(topCard, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);

        onStateUpdated(context.getSnapshot());
    }

    @Override
    public void onStateUpdated(CafeStateSnapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        List<Order> sortedOrders = new ArrayList<>(snapshot.getOrders());
        sortedOrders.sort(Comparator.comparingLong(Order::getCreatedAt));

        List<QueueEntry> entries = new ArrayList<>();
        int countNew = 0;
        int countInProgress = 0;
        int countReady = 0;

        for (Order o : sortedOrders) {
            for (OrderItem item : o.getItems()) {
                OrderItemStatus st = item.getStatus();
                if (st == OrderItemStatus.NEW) countNew++;
                else if (st == OrderItemStatus.IN_PROGRESS) countInProgress++;
                else if (st == OrderItemStatus.READY) countReady++;

                if (st == OrderItemStatus.NEW || st == OrderItemStatus.IN_PROGRESS
                        || (chkShowReady.isSelected() && st == OrderItemStatus.READY)) {
                    entries.add(new QueueEntry(o, item));
                }
            }
        }

        lblQueueStats.setText(String.format(
                "FIFO theo giờ nhận đơn  ·  %d mới  ·  %d đang pha  ·  %d sẵn sàng chờ giao",
                countNew, countInProgress, countReady));

        queueContainer.removeAll();
        if (entries.isEmpty()) {
            JPanel emptyCard = CafeTheme.createCardPanel();
            emptyCard.setLayout(new FlowLayout(FlowLayout.CENTER));
            JLabel emptyLbl = new JLabel("Hiện không có món nào trong hàng chờ pha chế.");
            emptyLbl.setFont(CafeTheme.FONT_SECTION);
            emptyLbl.setForeground(CafeTheme.TEXT_MUTED);
            emptyCard.add(emptyLbl);
            queueContainer.add(emptyCard);
        } else {
            for (QueueEntry entry : entries) {
                queueContainer.add(buildTicketRow(entry));
                queueContainer.add(Box.createVerticalStrut(8));
            }
        }
        queueContainer.revalidate();
        queueContainer.repaint();
    }

    private JPanel buildTicketRow(QueueEntry entry) {
        Order o = entry.order;
        OrderItem item = entry.item;

        Color fg = CafeTheme.itemStatusForeground(item.getStatus());
        Color bg = switch (item.getStatus()) {
            case NEW -> CafeTheme.AMBER_BG;
            case IN_PROGRESS -> CafeTheme.BLUE_BG;
            case READY, SERVED -> CafeTheme.GREEN_BG;
            case CANCELLED -> CafeTheme.RED_BG;
        };

        JPanel card = new CafeTheme.AccentCard(fg);
        card.setLayout(new BorderLayout(14, 4));
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));

        long waitMin = Math.max(0, (System.currentTimeMillis() - o.getCreatedAt()) / 60_000L);
        boolean late = waitMin >= 10 && item.getStatus() != OrderItemStatus.READY;

        // Cột trái: số bàn nổi bật để pha chế nhìn từ xa
        JPanel tableBox = new JPanel(new GridLayout(2, 1, 0, 0));
        tableBox.setOpaque(false);
        tableBox.setPreferredSize(new Dimension(92, 60));
        JLabel tableLbl = new JLabel(o.getTableName(), JLabel.CENTER);
        tableLbl.setFont(new java.awt.Font(CafeTheme.FONT_UI_FAMILY, java.awt.Font.BOLD, 17));
        tableLbl.setForeground(CafeTheme.TEXT_DARK);
        JLabel waitLbl = new JLabel(waitMin + " phút", JLabel.CENTER);
        waitLbl.setFont(CafeTheme.FONT_SMALL_BOLD);
        waitLbl.setForeground(late ? CafeTheme.RED_FG : CafeTheme.TEXT_MUTED);
        tableBox.add(tableLbl);
        tableBox.add(waitLbl);

        JPanel left = new JPanel(new GridLayout(3, 1, 0, 1));
        left.setOpaque(false);
        JLabel itemLbl = new JLabel(item.getMenuItemName() + "  ×" + item.getQuantity());
        itemLbl.setFont(new java.awt.Font(CafeTheme.FONT_UI_FAMILY, java.awt.Font.BOLD, 16));
        itemLbl.setForeground(CafeTheme.ACCENT_ESPRESSO);

        String custom = item.getCustomizationSummary();
        String notePart = item.getNote().isEmpty() ? "" : "   ·   Ghi chú: " + item.getNote();
        JLabel detailLbl = new JLabel(
                (custom.isEmpty() ? "Mặc định" : custom) + notePart);
        detailLbl.setFont(item.getNote().isEmpty() ? CafeTheme.FONT_BODY : CafeTheme.FONT_BODY_BOLD);
        detailLbl.setForeground(item.getNote().isEmpty() ? CafeTheme.TEXT_DARK : CafeTheme.AMBER_FG);

        JLabel metaLbl = new JLabel(String.format("Lượt #%d · %s · nhận lúc %s · %s",
                o.getRoundNumber(),
                o.getId(),
                FormatUtil.formatTime(o.getCreatedAt()),
                o.getCreatedByName()));
        metaLbl.setFont(CafeTheme.FONT_SMALL);
        metaLbl.setForeground(CafeTheme.TEXT_MUTED);

        left.add(itemLbl);
        left.add(detailLbl);
        left.add(metaLbl);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 14));
        right.setOpaque(false);
        if (late) {
            right.add(CafeTheme.createBadge("Chờ lâu", CafeTheme.RED_FG, CafeTheme.RED_BG, true));
        }
        right.add(CafeTheme.createBadge(item.getStatus().getDisplayName(), fg, bg, true));

        if (item.getStatus() == OrderItemStatus.NEW) {
            JButton btnStart = CafeTheme.primaryButton("Bắt đầu pha chế");
            btnStart.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
            btnStart.addActionListener(e -> transitionItem(o.getId(), item.getId(), OrderItemStatus.IN_PROGRESS));
            right.add(btnStart);
        } else if (item.getStatus() == OrderItemStatus.IN_PROGRESS) {
            JButton btnReady = CafeTheme.successButton("Hoàn tất (Sẵn sàng)");
            btnReady.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
            btnReady.addActionListener(e -> transitionItem(o.getId(), item.getId(), OrderItemStatus.READY));
            right.add(btnReady);
        }

        card.add(tableBox, BorderLayout.WEST);
        card.add(left, BorderLayout.CENTER);
        card.add(right, BorderLayout.EAST);
        return card;
    }

    private void transitionItem(String orderId, String itemId, OrderItemStatus target) {
        String reqId = "BAR-" + UUID.randomUUID().toString().substring(0, 8);
        context.sendAsync(this, ActionType.UPDATE_ITEM_STATUS, reqId,
                new UpdateItemStatusRequest(orderId, itemId, target), null);
    }
}
