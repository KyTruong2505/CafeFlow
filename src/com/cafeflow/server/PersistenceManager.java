package com.cafeflow.server;

import com.cafeflow.common.model.AuditLogEntry;
import com.cafeflow.common.model.CafeDatabaseSnapshot;
import com.cafeflow.common.model.Order;
import com.cafeflow.common.model.OrderItem;
import com.cafeflow.common.model.OrderItemStatus;
import com.cafeflow.common.model.Payment;
import com.cafeflow.common.util.FormatUtil;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/**
 * Lưu trữ dữ liệu bền vững dùng Java I/O Stream & Object Serialization (Bài 2 & Bài 6).
 */
public class PersistenceManager {
    private final Path dataDir;
    private final Path dbFile;
    private final Path tmpFile;
    private final Path receiptsDir;
    private final Path auditLogFile;

    public PersistenceManager(Path dataDir) {
        this.dataDir = dataDir;
        this.dbFile = dataDir.resolve("cafeflow.dat");
        this.tmpFile = dataDir.resolve("cafeflow.dat.tmp");
        this.receiptsDir = dataDir.resolve("receipts");
        this.auditLogFile = dataDir.resolve("server-audit.log");
    }

    public synchronized CafeDatabaseSnapshot loadOrNull() throws IOException, ClassNotFoundException {
        if (!Files.exists(dbFile)) {
            return null;
        }
        try (ObjectInputStream ois = new ObjectInputStream(
                new BufferedInputStream(new FileInputStream(dbFile.toFile())))) {
            return (CafeDatabaseSnapshot) ois.readObject();
        }
    }

    public synchronized void save(CafeDatabaseSnapshot snapshot) throws IOException {
        Files.createDirectories(dataDir);
        try (ObjectOutputStream oos = new ObjectOutputStream(
                new BufferedOutputStream(new FileOutputStream(tmpFile.toFile())))) {
            oos.writeObject(snapshot);
            oos.flush();
        }
        Files.move(tmpFile, dbFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    public synchronized void appendAuditLine(AuditLogEntry entry) {
        try {
            Files.createDirectories(dataDir);
            try (PrintWriter pw = new PrintWriter(new OutputStreamWriter(
                    new FileOutputStream(auditLogFile.toFile(), true), StandardCharsets.UTF_8))) {
                pw.printf("[%s] (%s) %s -> %s : %s%n",
                        FormatUtil.formatDateTime(entry.getTimestamp()),
                        entry.getActorName(),
                        entry.getAction(),
                        entry.getTarget(),
                        entry.getDetail());
                pw.flush();
            }
        } catch (IOException ignored) {
        }
    }

    public synchronized Path saveReceipt(Payment payment, List<Order> sessionOrders) {
        try {
            Files.createDirectories(receiptsDir);
            Path receiptFile = getReceiptFile(payment.getId());
            try (PrintWriter pw = new PrintWriter(new OutputStreamWriter(
                    new FileOutputStream(receiptFile.toFile(), false), StandardCharsets.UTF_8))) {
                pw.println("==========================================");
                pw.println("           CAFEFLOW COFFEE HOUSE          ");
                pw.println("==========================================");
                pw.println("Hóa đơn    : " + payment.getId());
                pw.println("Bàn        : " + payment.getTableName() + " (" + payment.getTableId() + ")");
                pw.println("Thời gian  : " + FormatUtil.formatDateTime(payment.getPaidAt()));
                pw.println("Thu ngân   : " + payment.getCashierName());
                pw.println("Phương thức: " + payment.getMethod().getDisplayName());
                pw.println("------------------------------------------");
                for (Order ord : sessionOrders) {
                    pw.println("Lượt gọi #" + ord.getRoundNumber() + " (" + ord.getId() + "):");
                    for (OrderItem item : ord.getItems()) {
                        if (item.getStatus() == OrderItemStatus.CANCELLED) {
                            continue;
                        }
                        pw.printf("  %-24s x%d  %10s%n",
                                item.getMenuItemName(),
                                item.getQuantity(),
                                FormatUtil.formatVnd(item.getLineTotal()));
                        if (!item.getCustomizationSummary().isEmpty()) {
                            pw.println("    + " + item.getCustomizationSummary());
                        }
                        if (!item.getNote().isEmpty()) {
                            pw.println("    * Ghi chú: " + item.getNote());
                        }
                    }
                }
                pw.println("------------------------------------------");
                pw.printf("TỔNG CỘNG  : %s%n", FormatUtil.formatVnd(payment.getTotalAmount()));
                pw.printf("KHÁCH ĐƯA  : %s%n", FormatUtil.formatVnd(payment.getAmountTendered()));
                pw.printf("TIỀN THỪA  : %s%n", FormatUtil.formatVnd(payment.getChangeAmount()));
                if (!payment.getNote().isBlank()) {
                    pw.println("Ghi chú TT : " + payment.getNote());
                }
                pw.println("==========================================");
                pw.println("      Cảm ơn quý khách & Hẹn gặp lại!     ");
                pw.flush();
            }
            return receiptFile;
        } catch (IOException e) {
            throw new StoreException("IO_ERROR", "Không thể xuất hóa đơn: " + e.getMessage());
        }
    }

    public Path getReceiptFile(String paymentId) {
        return receiptsDir.resolve(paymentId + ".txt");
    }
}
