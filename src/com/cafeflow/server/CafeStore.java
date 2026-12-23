package com.cafeflow.server;

import com.cafeflow.common.model.AuditLogEntry;
import com.cafeflow.common.model.BankAccountConfig;
import com.cafeflow.common.model.CafeDatabaseSnapshot;
import com.cafeflow.common.model.CafeStateSnapshot;
import com.cafeflow.common.model.CafeTable;
import com.cafeflow.common.model.CustomerTableSnapshot;
import com.cafeflow.common.model.DashboardReport;
import com.cafeflow.common.model.DashboardReport.CancelledItemInfo;
import com.cafeflow.common.model.DashboardReport.DailyRevenue;
import com.cafeflow.common.model.DashboardReport.TopSellingItem;
import com.cafeflow.common.model.MenuCategory;
import com.cafeflow.common.model.MenuItem;
import com.cafeflow.common.model.MenuOption;
import com.cafeflow.common.model.MenuOptionGroup;
import com.cafeflow.common.model.Order;
import com.cafeflow.common.model.OrderItem;
import com.cafeflow.common.model.OrderItemStatus;
import com.cafeflow.common.model.Payment;
import com.cafeflow.common.model.PaymentMethod;
import com.cafeflow.common.model.PaymentStatus;
import com.cafeflow.common.model.RequestRecord;
import com.cafeflow.common.model.Role;
import com.cafeflow.common.model.SelectedOption;
import com.cafeflow.common.model.ServiceCall;
import com.cafeflow.common.model.SessionStatus;
import com.cafeflow.common.model.TableSession;
import com.cafeflow.common.model.TableStatus;
import com.cafeflow.common.model.UserAccount;
import com.cafeflow.common.model.Voucher;
import com.cafeflow.common.protocol.ProtocolPayloads.CancelItemRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.CreateOrderRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.CustomerJoinResult;
import com.cafeflow.common.protocol.ProtocolPayloads.LoginResult;
import com.cafeflow.common.protocol.ProtocolPayloads.OrderItemDraft;
import com.cafeflow.common.protocol.ProtocolPayloads.ProcessPaymentRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.RefundPaymentRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.SaveMenuItemRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.SaveUserRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.TransferTableRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.UpdateItemStatusRequest;
import com.cafeflow.common.protocol.PushEventType;
import com.cafeflow.common.util.FormatUtil;
import com.cafeflow.common.util.PasswordUtil;

import java.io.IOException;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Kho lưu trữ nghiệp vụ trung tâm phía Server.
 * Mọi thao tác đọc/ghi trạng thái đều đồng bộ hóa bằng từ khóa synchronized (Bài 3 - Lập trình mạng).
 */
public class CafeStore {
    public static class StoreActionResult<T extends Serializable> {
        public final T data;
        public final boolean duplicate;
        public final String message;
        public final PushEventType pushType;
        public final long stateVersion;

        public StoreActionResult(
                T data,
                boolean duplicate,
                String message,
                PushEventType pushType,
                long stateVersion) {
            this.data = data;
            this.duplicate = duplicate;
            this.message = message;
            this.pushType = pushType;
            this.stateVersion = stateVersion;
        }
    }

    private static class TableQrLock {
        final String tableId;
        final String deviceId;
        final String guestToken;
        final String deviceHint;
        final long lockedAt;
        long lastActiveAt;
        boolean hasPlacedOrder;

        TableQrLock(
                String tableId,
                String deviceId,
                String guestToken,
                String deviceHint,
                long lockedAt,
                long lastActiveAt,
                boolean hasPlacedOrder) {
            this.tableId = tableId;
            this.deviceId = deviceId;
            this.guestToken = guestToken;
            this.deviceHint = deviceHint;
            this.lockedAt = lockedAt;
            this.lastActiveAt = lastActiveAt;
            this.hasPlacedOrder = hasPlacedOrder;
        }
    }

    private final PersistenceManager persistenceManager;
    private final Map<String, String> activeAuthTokens = new HashMap<>();
    private final Map<String, String> guestTokens = new HashMap<>();
    private final Map<String, TableQrLock> tableQrLocks = new HashMap<>();
    private long qrIdleTimeoutMs = 5 * 60 * 1000L;

    private long stateVersion;
    private long idSequence;
    private long idempotencyHits = 0L;

    private final List<UserAccount> users = new ArrayList<>();
    private final List<CafeTable> tables = new ArrayList<>();
    private final List<TableSession> sessions = new ArrayList<>();
    private final List<MenuCategory> categories = new ArrayList<>();
    private final List<MenuItem> menuItems = new ArrayList<>();
    private final List<Order> orders = new ArrayList<>();
    private final List<Payment> payments = new ArrayList<>();
    private final Map<String, RequestRecord> requestRecords = new LinkedHashMap<>();
    private final List<AuditLogEntry> auditLogs = new ArrayList<>();
    private final List<ServiceCall> serviceCalls = new ArrayList<>();
    private final List<Voucher> vouchers = new ArrayList<>();
    private BankAccountConfig bankConfig = BankAccountConfig.defaultDemo();
    private boolean migratedOnLoad = false;

    public CafeStore(PersistenceManager persistenceManager) {
        this.persistenceManager = persistenceManager;
        loadFromDiskOrSeed();
    }

    private void loadFromDiskOrSeed() {
        try {
            CafeDatabaseSnapshot loaded = persistenceManager.loadOrNull();
            if (loaded == null) {
                CafeDatabaseSnapshot seed = SeedData.createInitialDatabase();
                applyDatabaseSnapshot(seed);
                persist();
            } else {
                applyDatabaseSnapshot(loaded);
                if (ensureAdditionalSeedUsers() | migratedOnLoad) {
                    persist();
                }
            }
        } catch (Exception e) {
            throw new StoreException("PERSIST_LOAD_ERROR", "Không thể tải dữ liệu quán: " + e.getMessage());
        }
    }

    private boolean ensureAdditionalSeedUsers() {
        boolean changed = false;
        if (users.stream().noneMatch(u -> u.getUsername().equalsIgnoreCase("thungan2"))) {
            users.add(new UserAccount(
                    nextId("U"),
                    "thungan2",
                    "Thu ngân Huy",
                    PasswordUtil.hashPassword("123456"),
                    EnumSet.of(Role.CASHIER),
                    true));
            changed = true;
        }
        for (CafeTable t : tables) {
            if (t.getQrToken() == null || t.getQrToken().isBlank()) {
                t.setQrToken(SeedData.newQrToken());
                changed = true;
            }
            if (t.isQrLocked()) {
                t.setQrLocked(false);
                t.setQrLockedDeviceHint(null);
                t.setQrLockedAt(0L);
                changed = true;
            }
        }
        return changed;
    }

    private void applyDatabaseSnapshot(CafeDatabaseSnapshot db) {
        this.stateVersion = db.getStateVersion();
        this.idSequence = db.getIdSequence();
        this.users.clear();
        this.users.addAll(db.getUsers());
        this.tables.clear();
        this.tables.addAll(db.getTables());
        this.sessions.clear();
        this.sessions.addAll(db.getSessions());
        this.categories.clear();
        this.categories.addAll(db.getCategories());
        this.menuItems.clear();
        this.menuItems.addAll(db.getMenuItems());
        this.orders.clear();
        this.orders.addAll(db.getOrders());
        this.payments.clear();
        this.payments.addAll(db.getPayments());
        this.requestRecords.clear();
        this.requestRecords.putAll(db.getRequestRecords());
        this.auditLogs.clear();
        this.auditLogs.addAll(db.getAuditLogs());
        this.serviceCalls.clear();
        if (db.getServiceCalls() != null) {
            this.serviceCalls.addAll(db.getServiceCalls());
        }
        this.vouchers.clear();
        if (db.getVouchersOrNull() == null) {
            this.vouchers.addAll(SeedData.defaultVouchers());
            migratedOnLoad = true;
        } else {
            this.vouchers.addAll(db.getVouchersOrNull());
        }
        if (db.getBankConfig() == null) {
            this.bankConfig = BankAccountConfig.defaultDemo();
            migratedOnLoad = true;
        } else {
            this.bankConfig = db.getBankConfig();
        }
    }

    private void persist() {
        try {
            CafeDatabaseSnapshot snapshot = new CafeDatabaseSnapshot(
                    stateVersion,
                    idSequence,
                    copyUsers(false),
                    copyTables(),
                    copySessions(false),
                    copyCategories(),
                    copyMenuItems(),
                    copyOrders(),
                    copyPayments(),
                    new LinkedHashMap<>(requestRecords),
                    copyAuditLogs(),
                    copyServiceCalls(false))
                    .withPaymentSettings(copyVouchers(), bankConfig.deepCopy());
            persistenceManager.save(snapshot);
        } catch (IOException e) {
            throw new StoreException("PERSIST_SAVE_ERROR", "Lỗi lưu dữ liệu: " + e.getMessage());
        }
    }

    private String nextId(String prefix) {
        idSequence++;
        return prefix + "-" + String.format("%04d", idSequence);
    }

    private void recordAudit(UserAccount actor, String action, String target, String detail) {
        AuditLogEntry entry = new AuditLogEntry(
                nextId("AUD"),
                System.currentTimeMillis(),
                actor == null ? "SYSTEM" : actor.getId(),
                actor == null ? "Hệ thống" : actor.getFullName(),
                action,
                target,
                detail);
        auditLogs.add(entry);
        persistenceManager.appendAuditLine(entry);
    }

    private String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new StoreException("VALIDATION_ERROR", message);
        }
        return value.trim();
    }

    private long requireNonNegative(long value, String message) {
        if (value < 0) {
            throw new StoreException("VALIDATION_ERROR", message);
        }
        return value;
    }

    public synchronized LoginResult login(String username, String password) {
        String cleanUser = requireText(username, "Vui lòng nhập tên đăng nhập");
        String cleanPass = requireText(password, "Vui lòng nhập mật khẩu");

        UserAccount found = users.stream()
                .filter(u -> u.getUsername().equalsIgnoreCase(cleanUser))
                .findFirst()
                .orElseThrow(() -> new StoreException("UNAUTHORIZED", "Sai tên đăng nhập hoặc mật khẩu"));

        if (!found.isActive()) {
            throw new StoreException("FORBIDDEN", "Tài khoản đã bị khóa");
        }
        if (!PasswordUtil.verifyPassword(cleanPass, found.getPasswordHash())) {
            throw new StoreException("UNAUTHORIZED", "Sai tên đăng nhập hoặc mật khẩu");
        }

        String token = UUID.randomUUID().toString();
        activeAuthTokens.put(token, found.getId());
        recordAudit(found, "LOGIN", found.getUsername(), "Đăng nhập thành công (" + found.getRolesLabel() + ")");
        persist();
        return new LoginResult(token, found.toSafeCopy(), buildSnapshot());
    }

    public synchronized void logout(String authToken) {
        if (authToken == null) {
            return;
        }
        String userId = activeAuthTokens.remove(authToken);
        if (userId != null) {
            users.stream().filter(u -> u.getId().equals(userId)).findFirst()
                    .ifPresent(u -> recordAudit(u, "LOGOUT", u.getUsername(), "Đăng xuất"));
        }
    }

    public synchronized UserAccount findAuthenticatedUser(String authToken) {
        if (authToken == null || authToken.isBlank()) {
            return null;
        }
        String userId = activeAuthTokens.get(authToken);
        if (userId == null) {
            return null;
        }
        return users.stream()
                .filter(u -> u.getId().equals(userId) && u.isActive())
                .map(UserAccount::toSafeCopy)
                .findFirst()
                .orElse(null);
    }

    public synchronized UserAccount requireAuthenticated(String authToken) {
        if (authToken == null || authToken.isBlank()) {
            throw new StoreException("UNAUTHORIZED", "Chưa đăng nhập");
        }
        String userId = activeAuthTokens.get(authToken);
        if (userId == null) {
            throw new StoreException("UNAUTHORIZED", "Phiên đăng nhập hết hạn hoặc không hợp lệ");
        }
        UserAccount user = users.stream()
                .filter(u -> u.getId().equals(userId))
                .findFirst()
                .orElseThrow(() -> new StoreException("UNAUTHORIZED", "Tài khoản không tồn tại"));
        if (!user.isActive()) {
            activeAuthTokens.remove(authToken);
            throw new StoreException("FORBIDDEN", "Tài khoản đã bị vô hiệu hóa");
        }
        return user;
    }

    public synchronized UserAccount requireRole(String authToken, Role... allowedRoles) {
        UserAccount user = requireAuthenticated(authToken);
        if (!user.hasAnyRole(allowedRoles)) {
            throw new StoreException("FORBIDDEN", "Bạn không có quyền thực hiện thao tác này");
        }
        return user;
    }

    public synchronized CafeStateSnapshot getSnapshot(String authToken) {
        requireAuthenticated(authToken);
        return buildSnapshot();
    }

    public synchronized CafeStateSnapshot getSnapshotInternal() {
        return buildSnapshot();
    }

    public synchronized long getStateVersion() {
        return stateVersion;
    }

    public synchronized int getIdempotencyCacheSize() {
        return requestRecords.size();
    }

    public synchronized long getIdempotencyHits() {
        return idempotencyHits;
    }

    public synchronized List<RequestRecord> getRecentRequestRecords(int limit) {
        List<RequestRecord> all = new ArrayList<>(requestRecords.values());
        all.sort(Comparator.comparingLong(RequestRecord::getCreatedAt).reversed());
        if (all.size() > limit) {
            return new ArrayList<>(all.subList(0, limit));
        }
        return all;
    }

    private <T extends Serializable> StoreActionResult<T> checkIdempotency(
            String requestId,
            String actionName,
            String payloadHash,
            Class<T> type) {
        if (requestId == null || requestId.isBlank()) {
            return null;
        }
        RequestRecord existing = requestRecords.get(requestId);
        if (existing == null) {
            return null;
        }
        if (!existing.getActionType().equals(actionName) || !existing.getPayloadHash().equals(payloadHash)) {
            throw new StoreException("CONFLICT",
                    "Mã yêu cầu [" + requestId + "] đã được dùng cho một thao tác/nội dung khác");
        }
        idempotencyHits++;
        T data = type.cast(existing.getResponseData());
        return new StoreActionResult<>(
                data,
                true,
                "Yêu cầu trùng mã [" + requestId + "] đã xử lý trước đó — không tạo trùng",
                null,
                stateVersion);
    }

    private void storeIdempotency(
            String requestId,
            String actionName,
            String userId,
            String payloadHash,
            Serializable data,
            String summaryMessage) {
        if (requestId == null || requestId.isBlank()) {
            return;
        }
        requestRecords.put(requestId, new RequestRecord(
                requestId,
                actionName,
                userId,
                payloadHash,
                data,
                summaryMessage,
                System.currentTimeMillis()));
    }

    public synchronized StoreActionResult<TableSession> openTable(
            String authToken,
            String requestId,
            String tableId) {
        UserAccount actor = requireRole(authToken, Role.WAITER, Role.MANAGER);
        String cleanTableId = requireText(tableId, "Thiếu mã bàn");
        String payloadHash = FormatUtil.sha256Hex("OPEN_TABLE:" + cleanTableId);

        StoreActionResult<TableSession> cached = checkIdempotency(requestId, "OPEN_TABLE", payloadHash, TableSession.class);
        if (cached != null) {
            return cached;
        }

        CafeTable table = findTableOrThrow(cleanTableId);
        if (table.getStatus() == TableStatus.CLEANING) {
            throw new StoreException("INVALID_STATE", table.getName() + " đang chờ dọn, cần xác nhận dọn xong trước khi mở");
        }
        if (table.getStatus() != TableStatus.AVAILABLE && table.getCurrentSessionId() != null) {
            TableSession current = findSessionOrThrow(table.getCurrentSessionId());
            return new StoreActionResult<>(current.deepCopy(), false, table.getName() + " đang phục vụ", null, stateVersion);
        }

        TableSession session = new TableSession(
                nextId("SES"),
                table.getId(),
                table.getName(),
                actor.getId(),
                actor.getFullName(),
                System.currentTimeMillis(),
                SessionStatus.OPEN);
        sessions.add(session);
        table.setStatus(TableStatus.SERVING);
        table.setCurrentSessionId(session.getId());
        stateVersion++;

        recordAudit(actor, "OPEN_TABLE", table.getName(), "Mở phiên " + session.getId());
        TableSession copy = session.deepCopy();
        storeIdempotency(requestId, "OPEN_TABLE", actor.getId(), payloadHash, copy, "Đã mở " + table.getName());
        persist();
        return new StoreActionResult<>(copy, false, "Đã mở " + table.getName(), PushEventType.TABLE_UPDATED, stateVersion);
    }

    public synchronized StoreActionResult<Order> createOrder(
            String authToken,
            String requestId,
            CreateOrderRequest req) {
        UserAccount actor = requireRole(authToken, Role.WAITER, Role.MANAGER);
        return createOrderInternal(actor.getId(), actor.getFullName(), actor, requestId, req);
    }

    private void cleanupExpiredQrLocks() {
        long now = System.currentTimeMillis();
        var it = tableQrLocks.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            TableQrLock lock = entry.getValue();
            CafeTable table = tables.stream().filter(t -> t.getId().equals(lock.tableId)).findFirst().orElse(null);
            boolean hasActiveSessionOrders = table != null
                    && table.getCurrentSessionId() != null
                    && table.getStatus() != TableStatus.AVAILABLE;
            if (!lock.hasPlacedOrder && !hasActiveSessionOrders && (now - lock.lastActiveAt > qrIdleTimeoutMs)) {
                it.remove();
                guestTokens.remove(lock.guestToken);
                if (table != null) {
                    table.setQrLocked(false);
                    table.setQrLockedDeviceHint(null);
                    table.setQrLockedAt(0L);
                }
            }
        }
        for (CafeTable t : tables) {
            TableQrLock lock = tableQrLocks.get(t.getId());
            if (lock != null) {
                t.setQrLocked(true);
                t.setQrLockedDeviceHint(lock.deviceHint);
                t.setQrLockedAt(lock.lockedAt);
            } else {
                t.setQrLocked(false);
                t.setQrLockedDeviceHint(null);
                t.setQrLockedAt(0L);
            }
        }
    }

    private void releaseTableQrLockInternal(CafeTable table) {
        tableQrLocks.remove(table.getId());
        guestTokens.entrySet().removeIf(e -> table.getId().equals(e.getValue()));
        table.setQrLocked(false);
        table.setQrLockedDeviceHint(null);
        table.setQrLockedAt(0L);
        long now = System.currentTimeMillis();
        for (ServiceCall call : serviceCalls) {
            if (!call.isResolved() && table.getId().equals(call.getTableId())) {
                call.setResolved(true);
                call.setResolvedBy("Hệ thống");
                call.setResolvedAt(now);
            }
        }
    }

    public synchronized ArrayList<CafeTable> listTablesForCustomer() {
        cleanupExpiredQrLocks();
        ArrayList<CafeTable> list = new ArrayList<>(tables.size());
        for (CafeTable t : tables) {
            list.add(new CafeTable(
                    t.getId(), t.getCode(), t.getName(), t.getArea(), t.getSeats(), t.getStatus(),
                    null, null, t.isQrLocked(), t.getQrLockedDeviceHint(), t.getQrLockedAt()));
        }
        return list;
    }

    public synchronized CustomerJoinResult joinTableAsCustomer(String tableCodeOrId) {
        return joinTableAsCustomer(tableCodeOrId, null, null);
    }

    public synchronized CustomerJoinResult joinTableViaQr(
            String tableCodeOrId,
            String qrToken,
            String deviceId,
            String deviceHint) {
        CafeTable table = resolveTableByCodeOrId(tableCodeOrId);
        String cleanQr = requireText(qrToken, "Thiếu khóa xác thực mã QR của bàn");
        if (table.getQrToken() == null || !table.getQrToken().equalsIgnoreCase(cleanQr)) {
            throw new StoreException("INVALID_QR",
                    "Mã QR của " + table.getName() + " không hợp lệ hoặc đã được làm mới. Vui lòng quét lại mã QR tại bàn.");
        }
        return joinTableInternal(table, deviceId, deviceHint);
    }

    public synchronized CustomerJoinResult joinTableAsCustomer(
            String tableCodeOrId,
            String deviceId,
            String deviceHint) {
        CafeTable table = resolveTableByCodeOrId(tableCodeOrId);
        return joinTableInternal(table, deviceId, deviceHint);
    }

    private CafeTable resolveTableByCodeOrId(String tableCodeOrId) {
        String raw = requireText(tableCodeOrId, "Vui lòng nhập hoặc chọn mã bàn (VD: B01)");
        String clean = raw.replace("cafeflow://table/", "").trim();
        int qIdx = clean.indexOf('?');
        if (qIdx >= 0) {
            clean = clean.substring(0, qIdx).trim();
        }
        int slashIdx = clean.lastIndexOf('/');
        if (slashIdx >= 0 && slashIdx < clean.length() - 1) {
            clean = clean.substring(slashIdx + 1).trim();
        }
        final String lookup = clean;
        return tables.stream()
                .filter(t -> t.getId().equalsIgnoreCase(lookup)
                        || t.getCode().equalsIgnoreCase(lookup)
                        || t.getName().equalsIgnoreCase(lookup))
                .findFirst()
                .orElseThrow(() -> new StoreException("NOT_FOUND", "Không tìm thấy bàn: " + lookup));
    }

    private CustomerJoinResult joinTableInternal(CafeTable table, String deviceId, String deviceHint) {
        cleanupExpiredQrLocks();
        if (table.getStatus() == TableStatus.CLEANING) {
            throw new StoreException("INVALID_STATE", table.getName() + " đang được dọn, vui lòng đợi nhân viên");
        }
        String effectiveDeviceId = (deviceId == null || deviceId.isBlank())
                ? "DEV-" + UUID.randomUUID()
                : deviceId.trim();
        String effectiveHint = (deviceHint == null || deviceHint.isBlank())
                ? "Thiết bị khách"
                : deviceHint.trim();

        long now = System.currentTimeMillis();
        TableQrLock existing = tableQrLocks.get(table.getId());
        if (existing != null) {
            if (!existing.deviceId.equals(effectiveDeviceId)) {
                throw new StoreException("TABLE_QR_LOCKED",
                        table.getName() + " đang có thiết bị khác sử dụng mã QR để gọi món. "
                                + "Vui lòng liên hệ nhân viên nếu bạn cần mở khóa đổi thiết bị.");
            }
            existing.lastActiveAt = now;
            guestTokens.put(existing.guestToken, table.getId());
            cleanupExpiredQrLocks();
            return new CustomerJoinResult(
                    existing.guestToken,
                    table.deepCopy(),
                    copyCategories(),
                    copyMenuItems(),
                    buildCustomerSnapshot(table));
        }

        String guestToken = "GUEST-" + UUID.randomUUID();
        boolean hasOrdersAlready = table.getCurrentSessionId() != null && table.getStatus() != TableStatus.AVAILABLE;
        TableQrLock lock = new TableQrLock(
                table.getId(), effectiveDeviceId, guestToken, effectiveHint, now, now, hasOrdersAlready);
        tableQrLocks.put(table.getId(), lock);
        guestTokens.put(guestToken, table.getId());
        table.setQrLocked(true);
        table.setQrLockedDeviceHint(effectiveHint);
        table.setQrLockedAt(now);
        stateVersion++;

        recordAudit(null, "CUSTOMER_JOIN_TABLE", table.getName(),
                "Khách quét QR / kết nối tại " + table.getName() + " (" + effectiveHint + ")");
        return new CustomerJoinResult(
                guestToken,
                table.deepCopy(),
                copyCategories(),
                copyMenuItems(),
                buildCustomerSnapshot(table));
    }

    public synchronized void setQrIdleTimeoutMs(long timeoutMs) {
        if (timeoutMs <= 0) {
            throw new IllegalArgumentException("timeoutMs must be > 0");
        }
        this.qrIdleTimeoutMs = timeoutMs;
    }

    public synchronized StoreActionResult<CafeTable> unlockTableQr(
            String authToken,
            String requestId,
            String tableId,
            boolean rotateToken) {
        UserAccount actor = requireRole(authToken, Role.WAITER, Role.CASHIER, Role.MANAGER);
        String cleanTableId = requireText(tableId, "Thiếu mã bàn cần mở khóa QR");
        String payloadHash = FormatUtil.sha256Hex("UNLOCK_QR:" + cleanTableId + ":" + rotateToken);

        StoreActionResult<CafeTable> cached = checkIdempotency(requestId, "UNLOCK_TABLE_QR", payloadHash, CafeTable.class);
        if (cached != null) {
            return cached;
        }

        CafeTable table = findTableOrThrow(cleanTableId);
        releaseTableQrLockInternal(table);
        if (rotateToken) {
            table.setQrToken(SeedData.newQrToken());
        }
        stateVersion++;

        String msg = rotateToken
                ? "Đã mở khóa và cấp mới mã QR cho " + table.getName()
                : "Đã mở khóa mã QR cho " + table.getName();
        recordAudit(actor, rotateToken ? "ROTATE_TABLE_QR" : "UNLOCK_TABLE_QR", table.getName(), msg);
        CafeTable copy = table.deepCopy();
        storeIdempotency(requestId, "UNLOCK_TABLE_QR", actor.getId(), payloadHash, copy, msg);
        persist();
        return new StoreActionResult<>(copy, false, msg, PushEventType.TABLE_UPDATED, stateVersion);
    }

    public synchronized StoreActionResult<CafeTable> serverUnlockTableQr(String tableId, boolean rotateToken) {
        CafeTable table = findTableOrThrow(requireText(tableId, "Thiếu mã bàn"));
        releaseTableQrLockInternal(table);
        if (rotateToken) {
            table.setQrToken(SeedData.newQrToken());
        }
        stateVersion++;
        String msg = rotateToken
                ? "Server đã đổi mã QR mới cho " + table.getName()
                : "Server đã mở khóa mã QR cho " + table.getName();
        recordAudit(null, rotateToken ? "SERVER_ROTATE_QR" : "SERVER_UNLOCK_QR", table.getName(), msg);
        persist();
        return new StoreActionResult<>(table.deepCopy(), false, msg, PushEventType.TABLE_UPDATED, stateVersion);
    }

    public synchronized StoreActionResult<ServiceCall> customerCallStaff(
            String guestToken,
            String requestId,
            String reason) {
        String boundTableId = requireGuestTable(guestToken);
        String cleanReason = requireText(reason, "Vui lòng chọn nội dung cần hỗ trợ");
        String payloadHash = FormatUtil.sha256Hex("CALL_STAFF:" + boundTableId + ":" + cleanReason);

        StoreActionResult<ServiceCall> cached = checkIdempotency(
                requestId, "CUSTOMER_CALL_STAFF", payloadHash, ServiceCall.class);
        if (cached != null) {
            return cached;
        }

        CafeTable table = findTableOrThrow(boundTableId);
        ServiceCall call = new ServiceCall(
                nextId("CALL"),
                table.getId(),
                table.getCode(),
                table.getName(),
                cleanReason,
                System.currentTimeMillis(),
                false,
                null,
                0L);
        serviceCalls.add(call);
        stateVersion++;

        String msg = table.getName() + " gọi nhân viên: " + cleanReason;
        UserAccount guestActor = new UserAccount(
                "GUEST-" + table.getId(), "guest", "Khách tại " + table.getName(), "", EnumSet.noneOf(Role.class), true);
        recordAudit(guestActor, "CUSTOMER_CALL_STAFF", table.getName(), msg);
        ServiceCall copy = call.deepCopy();
        storeIdempotency(requestId, "CUSTOMER_CALL_STAFF", guestActor.getId(), payloadHash, copy, msg);
        persist();
        return new StoreActionResult<>(copy, false, msg, PushEventType.SERVICE_CALL_UPDATED, stateVersion);
    }

    public synchronized StoreActionResult<ServiceCall> resolveServiceCall(
            String authToken,
            String requestId,
            String callId) {
        UserAccount actor = requireRole(authToken, Role.WAITER, Role.CASHIER, Role.MANAGER);
        String cleanId = requireText(callId, "Thiếu mã yêu cầu hỗ trợ");
        String payloadHash = FormatUtil.sha256Hex("RESOLVE_CALL:" + cleanId);

        StoreActionResult<ServiceCall> cached = checkIdempotency(
                requestId, "RESOLVE_SERVICE_CALL", payloadHash, ServiceCall.class);
        if (cached != null) {
            return cached;
        }

        ServiceCall call = serviceCalls.stream()
                .filter(c -> c.getId().equals(cleanId))
                .findFirst()
                .orElseThrow(() -> new StoreException("NOT_FOUND", "Không tìm thấy yêu cầu hỗ trợ " + cleanId));
        if (!call.isResolved()) {
            call.setResolved(true);
            call.setResolvedBy(actor.getFullName());
            call.setResolvedAt(System.currentTimeMillis());
            stateVersion++;
        }

        String msg = "Đã hỗ trợ " + call.getTableName() + " (" + call.getReason() + ")";
        recordAudit(actor, "RESOLVE_SERVICE_CALL", call.getTableName(), msg);
        ServiceCall copy = call.deepCopy();
        storeIdempotency(requestId, "RESOLVE_SERVICE_CALL", actor.getId(), payloadHash, copy, msg);
        persist();
        return new StoreActionResult<>(copy, false, msg, PushEventType.SERVICE_CALL_UPDATED, stateVersion);
    }

    public synchronized String findGuestTableId(String guestToken) {
        cleanupExpiredQrLocks();
        if (guestToken == null || guestToken.isBlank()) {
            return null;
        }
        String tableId = guestTokens.get(guestToken);
        if (tableId == null) {
            return null;
        }
        TableQrLock lock = tableQrLocks.get(tableId);
        if (lock == null || !guestToken.equals(lock.guestToken)) {
            guestTokens.remove(guestToken);
            return null;
        }
        return tableId;
    }

    public synchronized CustomerTableSnapshot getCustomerTableSnapshot(String guestToken) {
        String tableId = requireGuestTable(guestToken);
        return buildCustomerSnapshot(findTableOrThrow(tableId));
    }

    public synchronized CustomerTableSnapshot getCustomerTableSnapshotByTableId(String tableId) {
        return buildCustomerSnapshot(findTableOrThrow(tableId));
    }

    public synchronized StoreActionResult<Order> customerCreateOrder(
            String guestToken,
            String requestId,
            CreateOrderRequest req) {
        String boundTableId = requireGuestTable(guestToken);
        if (req == null || req.tableId == null || !boundTableId.equalsIgnoreCase(req.tableId)) {
            throw new StoreException("FORBIDDEN", "Bạn chỉ có thể đặt món cho đúng bàn đang ngồi (" + boundTableId + ")");
        }
        CafeTable table = findTableOrThrow(boundTableId);
        StoreActionResult<Order> res = createOrderInternal(
                "GUEST-" + table.getId(), "Khách tại " + table.getName(), null, requestId, req);
        TableQrLock lock = tableQrLocks.get(boundTableId);
        if (lock != null) {
            lock.hasPlacedOrder = true;
            lock.lastActiveAt = System.currentTimeMillis();
        }
        return res;
    }

    public synchronized StoreActionResult<CafeTable> customerRequestPayment(
            String guestToken,
            String requestId) {
        String boundTableId = requireGuestTable(guestToken);
        CafeTable table = findTableOrThrow(boundTableId);
        return requestPaymentInternal("GUEST-" + table.getId(), null, requestId, table.getId());
    }

    private String requireGuestTable(String guestToken) {
        cleanupExpiredQrLocks();
        if (guestToken == null || guestToken.isBlank()) {
            throw new StoreException("UNAUTHORIZED", "Thiếu mã phiên khách tại bàn");
        }
        String tableId = guestTokens.get(guestToken);
        if (tableId == null) {
            throw new StoreException("UNAUTHORIZED", "Phiên tự đặt món tại bàn không hợp lệ hoặc đã hết hạn");
        }
        TableQrLock lock = tableQrLocks.get(tableId);
        if (lock == null || !guestToken.equals(lock.guestToken)) {
            guestTokens.remove(guestToken);
            throw new StoreException("UNAUTHORIZED", "Phiên gọi món tại bàn đã kết thúc hoặc được chuyển sang thiết bị khác");
        }
        lock.lastActiveAt = System.currentTimeMillis();
        return tableId;
    }

    private CustomerTableSnapshot buildCustomerSnapshot(CafeTable table) {
        cleanupExpiredQrLocks();
        TableSession activeSession = null;
        List<Order> tableOrders = new ArrayList<>();
        if (table.getCurrentSessionId() != null) {
            for (TableSession s : sessions) {
                if (s.getId().equals(table.getCurrentSessionId())) {
                    activeSession = s.deepCopy();
                    break;
                }
            }
            for (Order o : orders) {
                if (o.getSessionId().equals(table.getCurrentSessionId())) {
                    tableOrders.add(o.deepCopy());
                }
            }
        }
        List<ServiceCall> tableCalls = new ArrayList<>();
        for (ServiceCall c : serviceCalls) {
            if (!c.isResolved() && table.getId().equals(c.getTableId())) {
                tableCalls.add(c.deepCopy());
            }
        }
        return new CustomerTableSnapshot(
                stateVersion,
                table.deepCopy(),
                activeSession,
                copyCategories(),
                copyMenuItems(),
                tableOrders,
                tableCalls);
    }

    private StoreActionResult<Order> createOrderInternal(
            String actorId,
            String actorName,
            UserAccount auditActor,
            String requestId,
            CreateOrderRequest req) {
        if (req == null || req.tableId == null || req.items == null || req.items.isEmpty()) {
            throw new StoreException("VALIDATION_ERROR", "Đơn gọi món phải có bàn và ít nhất 1 món");
        }

        StringBuilder sigBuilder = new StringBuilder(req.tableId).append("|");
        for (OrderItemDraft d : req.items) {
            sigBuilder.append(d.menuItemId).append("x").append(d.quantity).append("[");
            for (SelectedOption opt : d.selectedOptions) {
                sigBuilder.append(opt.getGroupName()).append("=").append(opt.getOptionName()).append(",");
            }
            sigBuilder.append("](").append(d.note).append(");");
        }
        String payloadHash = FormatUtil.sha256Hex(sigBuilder.toString());

        StoreActionResult<Order> cached = checkIdempotency(requestId, "CREATE_ORDER", payloadHash, Order.class);
        if (cached != null) {
            return cached;
        }

        CafeTable table = findTableOrThrow(req.tableId);
        if (table.getStatus() == TableStatus.CLEANING) {
            throw new StoreException("INVALID_STATE", table.getName() + " đang chờ dọn, không thể tạo đơn");
        }

        TableSession session;
        if (table.getStatus() == TableStatus.AVAILABLE || table.getCurrentSessionId() == null) {
            session = new TableSession(
                    nextId("SES"),
                    table.getId(),
                    table.getName(),
                    actorId,
                    actorName,
                    System.currentTimeMillis(),
                    SessionStatus.OPEN);
            sessions.add(session);
            table.setCurrentSessionId(session.getId());
        } else {
            session = findSessionOrThrow(table.getCurrentSessionId());
            if (session.getStatus() == SessionStatus.PAID || session.getStatus() == SessionStatus.CLOSED) {
                throw new StoreException("INVALID_STATE", "Phiên hiện tại đã thanh toán, vui lòng đóng/dọn bàn trước");
            }
        }

        List<OrderItem> validatedItems = new ArrayList<>();
        for (OrderItemDraft draft : req.items) {
            if (draft.quantity <= 0) {
                throw new StoreException("VALIDATION_ERROR", "Số lượng món phải lớn hơn 0");
            }
            MenuItem menuItem = menuItems.stream()
                    .filter(m -> m.getId().equals(draft.menuItemId))
                    .findFirst()
                    .orElseThrow(() -> new StoreException("NOT_FOUND", "Không tìm thấy món: " + draft.menuItemId));
            if (!menuItem.isAvailable()) {
                throw new StoreException("VALIDATION_ERROR", "Món '" + menuItem.getName() + "' hiện đã hết");
            }

            List<SelectedOption> resolvedOptions = resolveAuthoritativeOptions(menuItem, draft.selectedOptions);
            OrderItem orderItem = new OrderItem(
                    nextId("OI"),
                    menuItem.getId(),
                    menuItem.getName(),
                    menuItem.getPrice(),
                    draft.quantity,
                    resolvedOptions,
                    draft.note);
            validatedItems.add(orderItem);
        }

        int roundNumber = session.nextRoundNumber();
        Order order = new Order(
                nextId("ORD"),
                session.getId(),
                table.getId(),
                table.getName(),
                roundNumber,
                actorId,
                actorName,
                System.currentTimeMillis(),
                validatedItems);
        orders.add(order);
        session.addOrderId(order.getId());
        session.setStatus(SessionStatus.OPEN);
        table.setStatus(TableStatus.SERVING);
        stateVersion++;

        String msg = "Đã tạo đơn " + order.getId() + " (Lượt " + roundNumber + ") cho " + table.getName();
        UserAccount effectiveActor = auditActor != null
                ? auditActor
                : new UserAccount(actorId, actorId, actorName, "", EnumSet.noneOf(Role.class), true);
        recordAudit(effectiveActor, "CREATE_ORDER", table.getName(), msg + " - " + validatedItems.size() + " dòng món");
        Order copy = order.deepCopy();
        storeIdempotency(requestId, "CREATE_ORDER", actorId, payloadHash, copy, msg);
        persist();
        return new StoreActionResult<>(copy, false, msg, PushEventType.ORDER_CREATED, stateVersion);
    }

    private List<SelectedOption> resolveAuthoritativeOptions(MenuItem menuItem, List<SelectedOption> clientOptions) {
        List<SelectedOption> resolved = new ArrayList<>();
        if (clientOptions == null || clientOptions.isEmpty()) {
            return resolved;
        }
        for (SelectedOption clientOpt : clientOptions) {
            MenuOption matchedOption = null;
            String matchedGroupName = clientOpt.getGroupName();
            for (MenuOptionGroup group : menuItem.getOptionGroups()) {
                if (group.getName().equalsIgnoreCase(clientOpt.getGroupName())) {
                    for (MenuOption opt : group.getOptions()) {
                        if (opt.getName().equalsIgnoreCase(clientOpt.getOptionName())) {
                            matchedOption = opt;
                            matchedGroupName = group.getName();
                            break;
                        }
                    }
                }
                if (matchedOption != null) {
                    break;
                }
            }
            if (matchedOption == null) {
                throw new StoreException("VALIDATION_ERROR",
                        "Tùy chọn không hợp lệ cho món " + menuItem.getName() + ": " + clientOpt.getOptionName());
            }
            resolved.add(new SelectedOption(matchedGroupName, matchedOption.getName(), matchedOption.getExtraPrice()));
        }
        return resolved;
    }

    public synchronized StoreActionResult<OrderItem> updateItemStatus(
            String authToken,
            String requestId,
            UpdateItemStatusRequest req) {
        if (req == null || req.orderId == null || req.orderItemId == null || req.targetStatus == null) {
            throw new StoreException("VALIDATION_ERROR", "Thiếu thông tin cập nhật trạng thái món");
        }
        if (req.targetStatus == OrderItemStatus.CANCELLED) {
            throw new StoreException("VALIDATION_ERROR", "Vui lòng dùng thao tác hủy món kèm lý do");
        }

        UserAccount actor;
        if (req.targetStatus == OrderItemStatus.IN_PROGRESS || req.targetStatus == OrderItemStatus.READY) {
            actor = requireRole(authToken, Role.BARISTA, Role.MANAGER);
        } else if (req.targetStatus == OrderItemStatus.SERVED) {
            actor = requireRole(authToken, Role.WAITER, Role.MANAGER);
        } else {
            throw new StoreException("INVALID_STATE", "Không thể chuyển về trạng thái " + req.targetStatus);
        }

        String payloadHash = FormatUtil.sha256Hex(req.orderId + ":" + req.orderItemId + "->" + req.targetStatus.name());
        StoreActionResult<OrderItem> cached = checkIdempotency(requestId, "UPDATE_ITEM_STATUS", payloadHash, OrderItem.class);
        if (cached != null) {
            return cached;
        }

        Order order = findOrderOrThrow(req.orderId);
        OrderItem item = findOrderItemOrThrow(order, req.orderItemId);
        OrderItemStatus current = item.getStatus();

        boolean valid = (current == OrderItemStatus.NEW && req.targetStatus == OrderItemStatus.IN_PROGRESS)
                || (current == OrderItemStatus.IN_PROGRESS && req.targetStatus == OrderItemStatus.READY)
                || (current == OrderItemStatus.READY && req.targetStatus == OrderItemStatus.SERVED);

        if (!valid) {
            throw new StoreException("INVALID_STATE",
                    "Không thể chuyển món '" + item.getMenuItemName() + "' từ ["
                            + current.getDisplayName() + "] sang [" + req.targetStatus.getDisplayName() + "]");
        }

        item.setStatus(req.targetStatus);
        stateVersion++;

        String msg = order.getTableName() + " - " + item.getMenuItemName() + " → " + req.targetStatus.getDisplayName();
        recordAudit(actor, "UPDATE_ITEM_STATUS", item.getId(), msg);
        OrderItem copy = item.deepCopy();
        storeIdempotency(requestId, "UPDATE_ITEM_STATUS", actor.getId(), payloadHash, copy, msg);
        persist();
        return new StoreActionResult<>(copy, false, msg, PushEventType.ITEM_STATUS_CHANGED, stateVersion);
    }

    public synchronized StoreActionResult<OrderItem> cancelOrderItem(
            String authToken,
            String requestId,
            CancelItemRequest req) {
        if (req == null || req.orderId == null || req.orderItemId == null) {
            throw new StoreException("VALIDATION_ERROR", "Thiếu thông tin hủy món");
        }
        String reason = requireText(req.reason, "Bắt buộc nhập lý do hủy món");
        UserAccount actor = requireRole(authToken, Role.WAITER, Role.MANAGER);

        String payloadHash = FormatUtil.sha256Hex("CANCEL:" + req.orderId + ":" + req.orderItemId + ":" + reason);
        StoreActionResult<OrderItem> cached = checkIdempotency(requestId, "CANCEL_ORDER_ITEM", payloadHash, OrderItem.class);
        if (cached != null) {
            return cached;
        }

        Order order = findOrderOrThrow(req.orderId);
        OrderItem item = findOrderItemOrThrow(order, req.orderItemId);
        OrderItemStatus current = item.getStatus();

        if (current == OrderItemStatus.SERVED || current == OrderItemStatus.CANCELLED) {
            throw new StoreException("INVALID_STATE", "Không thể hủy món đang ở trạng thái " + current.getDisplayName());
        }
        if ((current == OrderItemStatus.IN_PROGRESS || current == OrderItemStatus.READY) && !actor.hasRole(Role.MANAGER)) {
            throw new StoreException("FORBIDDEN", "Món đang pha chế hoặc đã sẵn sàng chỉ Quản lý mới được phép hủy");
        }

        item.setStatus(OrderItemStatus.CANCELLED);
        item.setCancelReason(reason);
        item.setCancelledBy(actor.getFullName());
        stateVersion++;

        String msg = "Đã hủy " + item.getMenuItemName() + " (" + order.getTableName() + ") - Lý do: " + reason;
        recordAudit(actor, "CANCEL_ITEM", item.getId(), msg);
        OrderItem copy = item.deepCopy();
        storeIdempotency(requestId, "CANCEL_ORDER_ITEM", actor.getId(), payloadHash, copy, msg);
        persist();
        return new StoreActionResult<>(copy, false, msg, PushEventType.ITEM_STATUS_CHANGED, stateVersion);
    }

    public synchronized StoreActionResult<CafeTable> requestPayment(
            String authToken,
            String requestId,
            String tableId) {
        UserAccount actor = requireRole(authToken, Role.WAITER, Role.MANAGER);
        return requestPaymentInternal(actor.getId(), actor, requestId, tableId);
    }

    private StoreActionResult<CafeTable> requestPaymentInternal(
            String actorId,
            UserAccount auditActor,
            String requestId,
            String tableId) {
        String cleanTableId = requireText(tableId, "Thiếu mã bàn");
        String payloadHash = FormatUtil.sha256Hex("REQ_PAY:" + cleanTableId);

        StoreActionResult<CafeTable> cached = checkIdempotency(requestId, "REQUEST_PAYMENT", payloadHash, CafeTable.class);
        if (cached != null) {
            return cached;
        }

        CafeTable table = findTableOrThrow(cleanTableId);
        if (table.getCurrentSessionId() == null) {
            throw new StoreException("INVALID_STATE", table.getName() + " chưa có phiên phục vụ");
        }
        TableSession session = findSessionOrThrow(table.getCurrentSessionId());
        long due = computeSessionTotal(session);
        if (due <= 0) {
            throw new StoreException("INVALID_STATE", table.getName() + " chưa có món hợp lệ để tính tiền");
        }

        table.setStatus(TableStatus.WAITING_PAYMENT);
        session.setStatus(SessionStatus.WAITING_PAYMENT);
        stateVersion++;

        String msg = table.getName() + " đã chuyển sang Chờ thanh toán (" + FormatUtil.formatVnd(due) + ")";
        UserAccount effectiveActor = auditActor != null
                ? auditActor
                : new UserAccount(actorId, actorId, "Khách tại " + table.getName(), "", EnumSet.noneOf(Role.class), true);
        recordAudit(effectiveActor, "REQUEST_PAYMENT", table.getName(), msg);
        CafeTable copy = table.deepCopy();
        storeIdempotency(requestId, "REQUEST_PAYMENT", actorId, payloadHash, copy, msg);
        persist();
        return new StoreActionResult<>(copy, false, msg, PushEventType.TABLE_UPDATED, stateVersion);
    }

    public synchronized StoreActionResult<Payment> processPayment(
            String authToken,
            String requestId,
            ProcessPaymentRequest req) {
        UserAccount actor = requireRole(authToken, Role.CASHIER, Role.MANAGER);
        if (req == null || req.sessionId == null || req.method == null) {
            throw new StoreException("VALIDATION_ERROR", "Thiếu thông tin thanh toán");
        }
        String payloadHash = FormatUtil.sha256Hex(
                req.sessionId + ":" + req.method.name() + ":" + req.amountTendered + ":" + req.closeTableImmediately
                        + ":" + Voucher.normalizeCode(req.voucherCode) + ":" + req.manualDiscount);
        StoreActionResult<Payment> cached = checkIdempotency(requestId, "PROCESS_PAYMENT", payloadHash, Payment.class);
        if (cached != null) {
            return cached;
        }

        TableSession session = findSessionOrThrow(req.sessionId);
        if (session.getStatus() == SessionStatus.PAID || session.getStatus() == SessionStatus.CLOSED) {
            throw new StoreException("INVALID_STATE", "Phiên này đã được thanh toán trước đó");
        }

        long subtotal = computeSessionTotal(session);
        if (subtotal <= 0) {
            throw new StoreException("INVALID_STATE", "Không có món hợp lệ cần thanh toán");
        }

        DiscountQuote quote = quoteDiscount(subtotal, req.voucherCode, req.manualDiscount, req.note);
        long totalDue = quote.total;

        long tendered;
        long change;
        if (req.method == PaymentMethod.CASH) {
            if (req.amountTendered < totalDue) {
                throw new StoreException("VALIDATION_ERROR",
                        "Tiền khách đưa (" + FormatUtil.formatVnd(req.amountTendered)
                                + ") nhỏ hơn tổng hóa đơn (" + FormatUtil.formatVnd(totalDue) + ")");
            }
            tendered = req.amountTendered;
            change = req.amountTendered - totalDue;
        } else {
            tendered = totalDue;
            change = 0L;
        }

        CafeTable table = findTableOrThrow(session.getTableId());
        Payment payment = new Payment(
                nextId("INV"),
                session.getId(),
                table.getId(),
                table.getName(),
                totalDue,
                tendered,
                change,
                req.method,
                PaymentStatus.PAID,
                actor.getId(),
                actor.getFullName(),
                System.currentTimeMillis(),
                req.note);
        payment.applyDiscountBreakdown(subtotal, quote.discount, quote.voucherCode, quote.label);
        payments.add(payment);
        session.setPaymentId(payment.getId());

        if (req.closeTableImmediately) {
            session.setStatus(SessionStatus.CLOSED);
            session.setClosedAt(System.currentTimeMillis());
            table.setStatus(TableStatus.AVAILABLE);
            table.setCurrentSessionId(null);
        } else {
            session.setStatus(SessionStatus.PAID);
            table.setStatus(TableStatus.CLEANING);
        }
        releaseTableQrLockInternal(table);

        stateVersion++;
        List<Order> sessionOrders = findOrdersBySession(session.getId());
        persistenceManager.saveReceipt(payment, sessionOrders);

        String msg = "Thanh toán " + payment.getId() + " (" + table.getName() + "): " + FormatUtil.formatVnd(totalDue)
                + (quote.discount > 0 ? " — đã giảm " + FormatUtil.formatVnd(quote.discount) + " [" + quote.label + "]" : "");
        recordAudit(actor, "PROCESS_PAYMENT", payment.getId(), msg + " [" + req.method.getDisplayName() + "]");
        Payment copy = payment.deepCopy();
        storeIdempotency(requestId, "PROCESS_PAYMENT", actor.getId(), payloadHash, copy, msg);
        persist();
        return new StoreActionResult<>(copy, false, msg, PushEventType.PAYMENT_RECORDED, stateVersion);
    }

    private static final class DiscountQuote {
        final long discount;
        final long total;
        final String voucherCode;
        final String label;

        DiscountQuote(long discount, long total, String voucherCode, String label) {
            this.discount = discount;
            this.total = total;
            this.voucherCode = voucherCode;
            this.label = label;
        }
    }

    /** Tính giảm giá chính thức phía Server: mã voucher + giảm thủ công, không bao giờ vượt quá tạm tính. */
    private DiscountQuote quoteDiscount(long subtotal, String rawVoucherCode, long manualDiscount, String note) {
        long discount = 0L;
        List<String> labels = new ArrayList<>();
        String code = Voucher.normalizeCode(rawVoucherCode);
        String appliedCode = null;
        if (!code.isEmpty()) {
            Voucher v = vouchers.stream().filter(x -> x.getCode().equals(code)).findFirst()
                    .orElseThrow(() -> new StoreException("VALIDATION_ERROR", "Mã giảm giá " + code + " không tồn tại"));
            String reason = v.checkApplicable(subtotal);
            if (reason != null) {
                throw new StoreException("VALIDATION_ERROR", reason);
            }
            discount += v.computeDiscount(subtotal);
            appliedCode = v.getCode();
            labels.add(v.getCode());
        }
        if (manualDiscount < 0) {
            throw new StoreException("VALIDATION_ERROR", "Số tiền giảm thủ công không hợp lệ");
        }
        if (manualDiscount > 0) {
            if (note == null || note.isBlank()) {
                throw new StoreException("VALIDATION_ERROR", "Giảm giá thủ công bắt buộc nhập lý do vào ô ghi chú");
            }
            discount += manualDiscount;
            labels.add("Giảm tay " + FormatUtil.formatVnd(manualDiscount));
        }
        discount = Math.min(discount, subtotal);
        return new DiscountQuote(discount, subtotal - discount, appliedCode, String.join(" + ", labels));
    }

    public synchronized StoreActionResult<CafeTable> transferTable(
            String authToken,
            String requestId,
            TransferTableRequest req) {
        UserAccount actor = requireRole(authToken, Role.WAITER, Role.CASHIER, Role.MANAGER);
        if (req == null) {
            throw new StoreException("VALIDATION_ERROR", "Thiếu thông tin chuyển bàn");
        }
        String fromId = requireText(req.fromTableId, "Thiếu bàn nguồn");
        String toId = requireText(req.toTableId, "Thiếu bàn đích");
        if (fromId.equals(toId)) {
            throw new StoreException("VALIDATION_ERROR", "Bàn nguồn và bàn đích phải khác nhau");
        }
        String payloadHash = FormatUtil.sha256Hex("TRANSFER:" + fromId + "->" + toId);
        StoreActionResult<CafeTable> cached = checkIdempotency(requestId, "TRANSFER_TABLE", payloadHash, CafeTable.class);
        if (cached != null) {
            return cached;
        }

        CafeTable source = findTableOrThrow(fromId);
        CafeTable target = findTableOrThrow(toId);
        if (source.getCurrentSessionId() == null || source.getStatus() == TableStatus.AVAILABLE) {
            throw new StoreException("INVALID_STATE", source.getName() + " đang trống, không có khách để chuyển");
        }
        if (source.getStatus() == TableStatus.CLEANING) {
            throw new StoreException("INVALID_STATE", source.getName() + " đã thanh toán, chờ dọn — không thể chuyển");
        }
        if (target.getStatus() == TableStatus.CLEANING) {
            throw new StoreException("INVALID_STATE", target.getName() + " đang chờ dọn, vui lòng dọn xong trước");
        }
        TableSession srcSession = findSessionOrThrow(source.getCurrentSessionId());
        if (srcSession.getStatus() == SessionStatus.PAID || srcSession.getStatus() == SessionStatus.CLOSED) {
            throw new StoreException("INVALID_STATE", "Phiên của " + source.getName() + " đã thanh toán");
        }

        List<Order> movedOrders = findOrdersBySession(srcSession.getId());
        movedOrders.sort(Comparator.comparingLong(Order::getCreatedAt));
        boolean merge = target.getCurrentSessionId() != null && target.getStatus() != TableStatus.AVAILABLE;
        String msg;
        if (!merge) {
            srcSession.relocateTo(target.getId(), target.getName());
            for (Order o : movedOrders) {
                o.relocate(srcSession.getId(), target.getId(), target.getName(), o.getRoundNumber());
            }
            target.setStatus(source.getStatus());
            target.setCurrentSessionId(srcSession.getId());
            msg = "Đã chuyển khách từ " + source.getName() + " sang " + target.getName();
        } else {
            TableSession tgtSession = findSessionOrThrow(target.getCurrentSessionId());
            if (tgtSession.getStatus() == SessionStatus.PAID || tgtSession.getStatus() == SessionStatus.CLOSED) {
                throw new StoreException("INVALID_STATE", "Phiên của " + target.getName() + " đã thanh toán");
            }
            for (Order o : movedOrders) {
                int round = tgtSession.nextRoundNumber();
                o.relocate(tgtSession.getId(), target.getId(), target.getName(), round);
                tgtSession.addOrderId(o.getId());
            }
            srcSession.clearOrderIds();
            srcSession.setStatus(SessionStatus.CLOSED);
            srcSession.setClosedAt(System.currentTimeMillis());
            tgtSession.setStatus(SessionStatus.OPEN);
            target.setStatus(TableStatus.SERVING);
            msg = "Đã gộp " + source.getName() + " vào " + target.getName()
                    + " (" + movedOrders.size() + " lượt gọi, tổng mới " + FormatUtil.formatVnd(computeSessionTotal(tgtSession)) + ")";
        }

        for (int i = 0; i < serviceCalls.size(); i++) {
            ServiceCall call = serviceCalls.get(i);
            if (!call.isResolved() && source.getId().equals(call.getTableId())) {
                serviceCalls.set(i, new ServiceCall(
                        call.getId(),
                        target.getId(),
                        target.getCode(),
                        target.getName(),
                        call.getReason(),
                        call.getCreatedAt(),
                        false,
                        null,
                        0L));
            }
        }

        source.setStatus(TableStatus.AVAILABLE);
        source.setCurrentSessionId(null);
        releaseTableQrLockInternal(source);
        stateVersion++;

        recordAudit(actor, merge ? "MERGE_TABLE" : "TRANSFER_TABLE", source.getName() + " → " + target.getName(), msg);
        CafeTable copy = target.deepCopy();
        storeIdempotency(requestId, "TRANSFER_TABLE", actor.getId(), payloadHash, copy, msg);
        persist();
        return new StoreActionResult<>(copy, false, msg, PushEventType.TABLE_UPDATED, stateVersion);
    }

    public synchronized Voucher saveVoucher(String authToken, Voucher input) {
        UserAccount actor = requireRole(authToken, Role.MANAGER);
        if (input == null) {
            throw new StoreException("VALIDATION_ERROR", "Thiếu thông tin mã giảm giá");
        }
        String code = Voucher.normalizeCode(input.getCode());
        if (!code.matches("[A-Z0-9_-]{3,20}")) {
            throw new StoreException("VALIDATION_ERROR", "Mã giảm giá gồm 3–20 ký tự chữ/số (VD: GIAM10)");
        }
        if (input.getValue() <= 0) {
            throw new StoreException("VALIDATION_ERROR", "Giá trị giảm phải lớn hơn 0");
        }
        if (input.getType() == Voucher.DiscountType.PERCENT && input.getValue() > 100) {
            throw new StoreException("VALIDATION_ERROR", "Giảm theo % không được vượt quá 100%");
        }
        Voucher saved = new Voucher(code, requireText(input.getName(), "Vui lòng nhập tên chương trình"),
                input.getType(), input.getValue(), input.getMaxDiscount(), input.getMinSubtotal(), input.isActive());
        boolean exists = false;
        for (int i = 0; i < vouchers.size(); i++) {
            if (vouchers.get(i).getCode().equals(code)) {
                vouchers.set(i, saved);
                exists = true;
                break;
            }
        }
        if (!exists) {
            vouchers.add(saved);
        }
        stateVersion++;
        recordAudit(actor, exists ? "UPDATE_VOUCHER" : "CREATE_VOUCHER", code,
                saved.describe() + (saved.isActive() ? "" : " [Tạm dừng]"));
        persist();
        return saved.deepCopy();
    }

    public synchronized BankAccountConfig saveBankConfig(String authToken, BankAccountConfig input) {
        UserAccount actor = requireRole(authToken, Role.MANAGER);
        if (input == null) {
            throw new StoreException("VALIDATION_ERROR", "Thiếu thông tin tài khoản ngân hàng");
        }
        if (!input.getBankBin().matches("\\d{6}")) {
            throw new StoreException("VALIDATION_ERROR", "Mã ngân hàng (BIN) gồm 6 chữ số, VD: 970436");
        }
        if (!input.getAccountNumber().matches("[0-9A-Za-z]{4,19}")) {
            throw new StoreException("VALIDATION_ERROR", "Số tài khoản không hợp lệ (4–19 ký tự chữ/số)");
        }
        requireText(input.getAccountName(), "Vui lòng nhập tên chủ tài khoản");
        this.bankConfig = input.deepCopy();
        stateVersion++;
        recordAudit(actor, "UPDATE_BANK_CONFIG", bankConfig.getBankShortName(),
                "Tài khoản nhận CK: " + bankConfig.getBankShortName() + " · " + bankConfig.getAccountNumber()
                        + " · " + bankConfig.getAccountName() + (bankConfig.isEnabled() ? "" : " [Tắt VietQR]"));
        persist();
        return bankConfig.deepCopy();
    }

    public synchronized StoreActionResult<CafeTable> markTableCleaned(
            String authToken,
            String requestId,
            String tableId) {
        UserAccount actor = requireRole(authToken, Role.WAITER, Role.CASHIER, Role.MANAGER);
        String cleanTableId = requireText(tableId, "Thiếu mã bàn");
        String payloadHash = FormatUtil.sha256Hex("CLEAN:" + cleanTableId);

        StoreActionResult<CafeTable> cached = checkIdempotency(requestId, "MARK_TABLE_CLEANED", payloadHash, CafeTable.class);
        if (cached != null) {
            return cached;
        }

        CafeTable table = findTableOrThrow(cleanTableId);
        if (table.getStatus() == TableStatus.AVAILABLE) {
            return new StoreActionResult<>(table.deepCopy(), false, table.getName() + " đã trống", null, stateVersion);
        }

        if (table.getCurrentSessionId() != null) {
            TableSession session = findSessionOrThrow(table.getCurrentSessionId());
            boolean hasActiveItems = computeSessionTotal(session) > 0;
            if (table.getStatus() != TableStatus.CLEANING && hasActiveItems) {
                throw new StoreException("INVALID_STATE",
                        table.getName() + " đang có món chưa thanh toán, không thể đóng bàn trống");
            }
            session.setStatus(SessionStatus.CLOSED);
            session.setClosedAt(System.currentTimeMillis());
        }

        table.setStatus(TableStatus.AVAILABLE);
        table.setCurrentSessionId(null);
        releaseTableQrLockInternal(table);
        stateVersion++;

        String msg = table.getName() + " đã dọn xong và chuyển về Trống";
        recordAudit(actor, "CLOSE_TABLE", table.getName(), msg);
        CafeTable copy = table.deepCopy();
        storeIdempotency(requestId, "MARK_TABLE_CLEANED", actor.getId(), payloadHash, copy, msg);
        persist();
        return new StoreActionResult<>(copy, false, msg, PushEventType.TABLE_UPDATED, stateVersion);
    }

    public synchronized StoreActionResult<Payment> refundPayment(
            String authToken,
            String requestId,
            RefundPaymentRequest req) {
        UserAccount actor = requireRole(authToken, Role.MANAGER);
        if (req == null || req.paymentId == null) {
            throw new StoreException("VALIDATION_ERROR", "Thiếu mã hóa đơn cần hoàn tiền");
        }
        String reason = requireText(req.reason, "Bắt buộc nhập lý do hoàn tiền / hủy hóa đơn");
        String payloadHash = FormatUtil.sha256Hex("REFUND:" + req.paymentId + ":" + reason);

        StoreActionResult<Payment> cached = checkIdempotency(requestId, "REFUND_PAYMENT", payloadHash, Payment.class);
        if (cached != null) {
            return cached;
        }

        Payment payment = payments.stream()
                .filter(p -> p.getId().equals(req.paymentId))
                .findFirst()
                .orElseThrow(() -> new StoreException("NOT_FOUND", "Không tìm thấy hóa đơn " + req.paymentId));

        if (payment.getStatus() == PaymentStatus.REFUNDED) {
            throw new StoreException("INVALID_STATE", "Hóa đơn đã được hoàn tiền trước đó");
        }

        payment.setStatus(PaymentStatus.REFUNDED);
        payment.setRefundReason(reason);
        payment.setRefundedBy(actor.getFullName());
        payment.setRefundedAt(System.currentTimeMillis());
        stateVersion++;

        String msg = "Đã hoàn tiền hóa đơn " + payment.getId() + " (" + FormatUtil.formatVnd(payment.getTotalAmount()) + ")";
        recordAudit(actor, "REFUND_PAYMENT", payment.getId(), msg + " - Lý do: " + reason);
        Payment copy = payment.deepCopy();
        storeIdempotency(requestId, "REFUND_PAYMENT", actor.getId(), payloadHash, copy, msg);
        persist();
        return new StoreActionResult<>(copy, false, msg, PushEventType.PAYMENT_RECORDED, stateVersion);
    }

    public synchronized MenuItem saveMenuItem(String authToken, SaveMenuItemRequest req) {
        UserAccount actor = requireRole(authToken, Role.MANAGER);
        if (req == null) {
            throw new StoreException("VALIDATION_ERROR", "Thiếu thông tin món");
        }
        String name = requireText(req.name, "Tên món không được để trống");
        String categoryId = requireText(req.categoryId, "Danh mục không được để trống");
        requireNonNegative(req.price, "Giá món phải >= 0");
        categories.stream().filter(c -> c.getId().equals(categoryId)).findFirst()
                .orElseThrow(() -> new StoreException("NOT_FOUND", "Danh mục không tồn tại"));

        MenuItem result;
        if (req.id == null || req.id.isBlank()) {
            result = new MenuItem(
                    nextId("M"),
                    categoryId,
                    name,
                    req.price,
                    req.description == null ? "" : req.description.trim(),
                    req.available,
                    req.optionGroups);
            menuItems.add(result);
            recordAudit(actor, "CREATE_MENU_ITEM", result.getId(),
                    "Thêm món " + name + " (" + FormatUtil.formatVnd(req.price) + ")");
        } else {
            result = menuItems.stream().filter(m -> m.getId().equals(req.id)).findFirst()
                    .orElseThrow(() -> new StoreException("NOT_FOUND", "Không tìm thấy món " + req.id));
            result.setCategoryId(categoryId);
            result.setName(name);
            result.setPrice(req.price);
            result.setDescription(req.description == null ? "" : req.description.trim());
            result.setAvailable(req.available);
            if (req.optionGroups != null && !req.optionGroups.isEmpty()) {
                result.setOptionGroups(req.optionGroups);
            }
            recordAudit(actor, "UPDATE_MENU_ITEM", result.getId(),
                    "Cập nhật món " + name + " (" + FormatUtil.formatVnd(req.price) + ", còn=" + req.available + ")");
        }

        stateVersion++;
        persist();
        return result.deepCopy();
    }

    public synchronized MenuItem toggleMenuAvailability(String authToken, String menuItemId, boolean available) {
        UserAccount actor = requireRole(authToken, Role.MANAGER);
        MenuItem item = menuItems.stream().filter(m -> m.getId().equals(menuItemId)).findFirst()
                .orElseThrow(() -> new StoreException("NOT_FOUND", "Không tìm thấy món " + menuItemId));
        item.setAvailable(available);
        stateVersion++;
        recordAudit(actor, "TOGGLE_MENU_AVAILABILITY", item.getId(),
                item.getName() + " → " + (available ? "Còn món" : "Hết món"));
        persist();
        return item.deepCopy();
    }

    public synchronized List<UserAccount> listUsers(String authToken) {
        requireRole(authToken, Role.MANAGER);
        return copyUsers(true);
    }

    public synchronized UserAccount saveUser(String authToken, SaveUserRequest req) {
        UserAccount actor = requireRole(authToken, Role.MANAGER);
        if (req == null) {
            throw new StoreException("VALIDATION_ERROR", "Thiếu thông tin nhân viên");
        }
        String username = requireText(req.username, "Tên đăng nhập không được để trống");
        String fullName = requireText(req.fullName, "Họ tên không được để trống");
        if (req.roles == null || req.roles.isEmpty()) {
            throw new StoreException("VALIDATION_ERROR", "Nhân viên phải có ít nhất 1 vai trò");
        }

        UserAccount saved;
        if (req.id == null || req.id.isBlank()) {
            boolean duplicateName = users.stream().anyMatch(u -> u.getUsername().equalsIgnoreCase(username));
            if (duplicateName) {
                throw new StoreException("CONFLICT", "Tên đăng nhập '" + username + "' đã tồn tại");
            }
            String rawPass = requireText(req.rawPassword, "Mật khẩu không được để trống khi tạo mới");
            saved = new UserAccount(
                    nextId("U"),
                    username,
                    fullName,
                    PasswordUtil.hashPassword(rawPass),
                    EnumSet.copyOf(req.roles),
                    req.active);
            users.add(saved);
            recordAudit(actor, "CREATE_USER", saved.getUsername(), "Tạo nhân viên [" + saved.getRolesLabel() + "]");
        } else {
            saved = users.stream().filter(u -> u.getId().equals(req.id)).findFirst()
                    .orElseThrow(() -> new StoreException("NOT_FOUND", "Không tìm thấy nhân viên " + req.id));
            saved.setFullName(fullName);
            saved.setRoles(EnumSet.copyOf(req.roles));
            saved.setActive(req.active);
            if (req.rawPassword != null && !req.rawPassword.isBlank()) {
                saved.setPasswordHash(PasswordUtil.hashPassword(req.rawPassword));
            }
            recordAudit(actor, "UPDATE_USER", saved.getUsername(),
                    "Cập nhật nhân viên [" + saved.getRolesLabel() + "], active=" + req.active);
        }

        stateVersion++;
        persist();
        return saved.toSafeCopy();
    }

    public synchronized DashboardReport getDashboardReport(String authToken, LocalDate fromDate, LocalDate toDate) {
        requireRole(authToken, Role.MANAGER);
        LocalDate start = fromDate == null ? LocalDate.now() : fromDate;
        LocalDate end = toDate == null ? LocalDate.now() : toDate;
        if (end.isBefore(start)) {
            throw new StoreException("VALIDATION_ERROR", "Ngày kết thúc phải >= ngày bắt đầu");
        }

        long totalRevenue = 0L;
        int paidBills = 0;
        long cashRevenue = 0L;
        long bankRevenue = 0L;
        int refundedBills = 0;
        long refundedAmount = 0L;

        Map<String, TableSession> sessionById = new HashMap<>();
        for (TableSession s : sessions) {
            sessionById.put(s.getId(), s);
        }

        LinkedHashMap<LocalDate, long[]> byDay = new LinkedHashMap<>();
        LocalDate cursor = end.minusDays(Math.min(92, java.time.temporal.ChronoUnit.DAYS.between(start, end)));
        while (!cursor.isAfter(end)) {
            byDay.put(cursor, new long[2]);
            cursor = cursor.plusDays(1);
        }
        long[] hourlyRevenue = new long[24];
        int[] hourlyBills = new int[24];
        long discountTotal = 0L;
        int discountedBills = 0;

        Map<String, Integer> itemQty = new HashMap<>();
        Map<String, Long> itemRev = new HashMap<>();
        Map<String, String> itemNames = new HashMap<>();

        for (Payment p : payments) {
            LocalDate payDay = FormatUtil.toLocalDate(p.getPaidAt());
            if (payDay.isBefore(start) || payDay.isAfter(end)) {
                continue;
            }
            if (p.getStatus() == PaymentStatus.PAID) {
                paidBills++;
                totalRevenue += p.getTotalAmount();
                if (p.getMethod() == PaymentMethod.CASH) {
                    cashRevenue += p.getTotalAmount();
                } else {
                    bankRevenue += p.getTotalAmount();
                }
                if (p.getDiscountAmount() > 0) {
                    discountTotal += p.getDiscountAmount();
                    discountedBills++;
                }
                long[] dayBucket = byDay.get(payDay);
                if (dayBucket != null) {
                    dayBucket[0] += p.getTotalAmount();
                    dayBucket[1]++;
                }
                int hour = java.time.Instant.ofEpochMilli(p.getPaidAt())
                        .atZone(java.time.ZoneId.systemDefault()).getHour();
                hourlyRevenue[hour] += p.getTotalAmount();
                hourlyBills[hour]++;
                for (Order o : findOrdersBySession(p.getSessionId())) {
                    for (OrderItem item : o.getItems()) {
                        if (item.getStatus() == OrderItemStatus.CANCELLED) {
                            continue;
                        }
                        itemNames.put(item.getMenuItemId(), item.getMenuItemName());
                        itemQty.merge(item.getMenuItemId(), item.getQuantity(), Integer::sum);
                        itemRev.merge(item.getMenuItemId(), item.getLineTotal(), Long::sum);
                    }
                }
            } else if (p.getStatus() == PaymentStatus.REFUNDED) {
                refundedBills++;
                refundedAmount += p.getTotalAmount();
            }
        }

        List<TopSellingItem> topItems = new ArrayList<>();
        for (Map.Entry<String, Integer> e : itemQty.entrySet()) {
            String mid = e.getKey();
            topItems.add(new TopSellingItem(mid, itemNames.get(mid), e.getValue(), itemRev.getOrDefault(mid, 0L)));
        }
        topItems.sort(Comparator.comparingInt(TopSellingItem::getTotalQuantity)
                .thenComparingLong(TopSellingItem::getTotalRevenue)
                .reversed());

        List<CancelledItemInfo> cancelled = new ArrayList<>();
        for (Order o : orders) {
            LocalDate orderDay = FormatUtil.toLocalDate(o.getCreatedAt());
            if (orderDay.isBefore(start) || orderDay.isAfter(end)) {
                continue;
            }
            for (OrderItem item : o.getItems()) {
                if (item.getStatus() == OrderItemStatus.CANCELLED) {
                    cancelled.add(new CancelledItemInfo(
                            o.getId(),
                            o.getTableName(),
                            item.getMenuItemName(),
                            item.getQuantity(),
                            item.getCancelReason(),
                            item.getCancelledBy(),
                            item.getUpdatedAt()));
                }
            }
        }
        cancelled.sort(Comparator.comparingLong(CancelledItemInfo::getTimestamp).reversed());

        int activeServingCount = (int) tables.stream()
                .filter(t -> t.getStatus() == TableStatus.SERVING || t.getStatus() == TableStatus.WAITING_PAYMENT)
                .count();

        List<DailyRevenue> daily = new ArrayList<>();
        for (Map.Entry<LocalDate, long[]> e : byDay.entrySet()) {
            daily.add(new DailyRevenue(e.getKey(), e.getValue()[0], (int) e.getValue()[1]));
        }

        return new DashboardReport(
                start,
                end,
                totalRevenue,
                paidBills,
                cashRevenue,
                bankRevenue,
                refundedBills,
                refundedAmount,
                activeServingCount,
                topItems,
                cancelled)
                .withTrends(discountTotal, discountedBills, daily, hourlyRevenue, hourlyBills);
    }

    public synchronized List<AuditLogEntry> getAuditLogs(String authToken, int limit) {
        requireRole(authToken, Role.MANAGER);
        List<AuditLogEntry> copy = copyAuditLogs();
        copy.sort(Comparator.comparingLong(AuditLogEntry::getTimestamp).reversed());
        if (limit > 0 && copy.size() > limit) {
            return new ArrayList<>(copy.subList(0, limit));
        }
        return copy;
    }

    private long computeSessionTotal(TableSession session) {
        long sum = 0L;
        for (Order o : findOrdersBySession(session.getId())) {
            sum += o.computeActiveTotal();
        }
        return sum;
    }

    private List<Order> findOrdersBySession(String sessionId) {
        List<Order> result = new ArrayList<>();
        for (Order o : orders) {
            if (o.getSessionId().equals(sessionId)) {
                result.add(o);
            }
        }
        return result;
    }

    private CafeTable findTableOrThrow(String tableId) {
        return tables.stream()
                .filter(t -> t.getId().equals(tableId))
                .findFirst()
                .orElseThrow(() -> new StoreException("NOT_FOUND", "Không tìm thấy bàn: " + tableId));
    }

    private TableSession findSessionOrThrow(String sessionId) {
        return sessions.stream()
                .filter(s -> s.getId().equals(sessionId))
                .findFirst()
                .orElseThrow(() -> new StoreException("NOT_FOUND", "Không tìm thấy phiên bàn: " + sessionId));
    }

    private Order findOrderOrThrow(String orderId) {
        return orders.stream()
                .filter(o -> o.getId().equals(orderId))
                .findFirst()
                .orElseThrow(() -> new StoreException("NOT_FOUND", "Không tìm thấy đơn: " + orderId));
    }

    private OrderItem findOrderItemOrThrow(Order order, String itemId) {
        return order.getItems().stream()
                .filter(i -> i.getId().equals(itemId))
                .findFirst()
                .orElseThrow(() -> new StoreException("NOT_FOUND", "Không tìm thấy dòng món: " + itemId));
    }

    private CafeStateSnapshot buildSnapshot() {
        cleanupExpiredQrLocks();
        return new CafeStateSnapshot(
                stateVersion,
                System.currentTimeMillis(),
                copyTables(),
                copySessions(true),
                copyCategories(),
                copyMenuItems(),
                copyOrders(),
                copyPayments(),
                copyUsers(true),
                copyServiceCalls(true))
                .withPaymentSettings(copyVouchers(), bankConfig.deepCopy());
    }

    private List<UserAccount> copyUsers(boolean safeOnly) {
        List<UserAccount> list = new ArrayList<>(users.size());
        for (UserAccount u : users) {
            list.add(safeOnly ? u.toSafeCopy() : u.deepCopy());
        }
        return list;
    }

    private List<CafeTable> copyTables() {
        List<CafeTable> list = new ArrayList<>(tables.size());
        for (CafeTable t : tables) {
            list.add(t.deepCopy());
        }
        return list;
    }

    private List<TableSession> copySessions(boolean activeOnly) {
        List<TableSession> list = new ArrayList<>();
        for (TableSession s : sessions) {
            if (!activeOnly || s.getStatus() != SessionStatus.CLOSED) {
                list.add(s.deepCopy());
            }
        }
        return list;
    }

    private List<MenuCategory> copyCategories() {
        List<MenuCategory> list = new ArrayList<>(categories.size());
        for (MenuCategory c : categories) {
            list.add(c.deepCopy());
        }
        return list;
    }

    private List<MenuItem> copyMenuItems() {
        List<MenuItem> list = new ArrayList<>(menuItems.size());
        for (MenuItem m : menuItems) {
            list.add(m.deepCopy());
        }
        return list;
    }

    private List<Order> copyOrders() {
        List<Order> list = new ArrayList<>(orders.size());
        for (Order o : orders) {
            list.add(o.deepCopy());
        }
        return list;
    }

    private List<Payment> copyPayments() {
        List<Payment> list = new ArrayList<>(payments.size());
        for (Payment p : payments) {
            list.add(p.deepCopy());
        }
        return list;
    }

    private List<AuditLogEntry> copyAuditLogs() {
        List<AuditLogEntry> list = new ArrayList<>(auditLogs.size());
        for (AuditLogEntry entry : auditLogs) {
            list.add(entry.deepCopy());
        }
        return list;
    }

    private List<Voucher> copyVouchers() {
        List<Voucher> list = new ArrayList<>(vouchers.size());
        for (Voucher v : vouchers) {
            list.add(v.deepCopy());
        }
        return list;
    }

    public synchronized BankAccountConfig getBankConfigInternal() {
        return bankConfig.deepCopy();
    }

    private List<ServiceCall> copyServiceCalls(boolean activeOnly) {
        List<ServiceCall> list = new ArrayList<>();
        for (ServiceCall c : serviceCalls) {
            if (!activeOnly || !c.isResolved()) {
                list.add(c.deepCopy());
            }
        }
        list.sort(Comparator.comparingLong(ServiceCall::getCreatedAt).reversed());
        return list;
    }
}
