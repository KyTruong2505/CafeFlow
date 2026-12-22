package com.cafeflow.server;

import com.cafeflow.common.model.NetworkMonitorSnapshot.ConnectedClientInfo;
import com.cafeflow.common.model.Order;
import com.cafeflow.common.model.BankAccountConfig;
import com.cafeflow.common.model.Payment;
import com.cafeflow.common.model.Voucher;
import com.cafeflow.common.model.UserAccount;
import com.cafeflow.common.protocol.ActionType;
import com.cafeflow.common.protocol.ProtocolPayloads.CancelItemRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.CreateOrderRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.CustomerCallStaffRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.CustomerJoinRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.CustomerJoinResult;
import com.cafeflow.common.protocol.ProtocolPayloads.LoginRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.LoginResult;
import com.cafeflow.common.protocol.ProtocolPayloads.ProcessPaymentRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.RefundPaymentRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.TransferTableRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.UnlockQrRequest;
import com.cafeflow.common.protocol.ProtocolPayloads.UpdateItemStatusRequest;
import com.cafeflow.common.protocol.PushEventPacket;
import com.cafeflow.common.protocol.PushEventType;
import com.cafeflow.common.protocol.RequestPacket;
import com.cafeflow.common.protocol.ResponsePacket;
import com.cafeflow.server.CafeStore.StoreActionResult;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.net.Socket;

/**
 * Tuyến đoạn xử lý riêng cho từng kết nối TCP Client (Bài 3, Bài 5, Bài 6 - Lập trình mạng).
 */
public class ClientHandlerThread extends Thread {
    private final Socket socket;
    private final CafeStore store;
    private final TcpServerEngine engine;
    private final Object writeLock = new Object();
    private final long connectedAt = System.currentTimeMillis();

    private ObjectOutputStream oos;
    private ObjectInputStream ois;
    private volatile boolean running = true;
    private volatile String username = "(Chưa đăng nhập)";
    private volatile String rolesLabel = "-";
    private volatile boolean authenticated = false;
    private volatile String guestTableId = null;

    public ClientHandlerThread(Socket socket, CafeStore store, TcpServerEngine engine, int seq) {
        super("TCP-Client-" + seq);
        this.socket = socket;
        this.store = store;
        this.engine = engine;
    }

    @Override
    public void run() {
        try {
            socket.setTcpNoDelay(true);
            oos = new ObjectOutputStream(new BufferedOutputStream(socket.getOutputStream()));
            oos.flush();
            ois = new ObjectInputStream(new BufferedInputStream(socket.getInputStream()));

            engine.log("TCP", "Kết nối mới từ " + getRemoteEndpoint() + " trên thread " + getName());
            engine.notifyMonitor();

            while (running) {
                Object raw = ois.readObject();
                if (raw instanceof RequestPacket req) {
                    handleRequest(req);
                }
            }
        } catch (EOFException e) {
            engine.log("TCP", "Client ngắt kết nối gọn: " + getRemoteEndpoint() + " (" + username + ")");
        } catch (IOException | ClassNotFoundException e) {
            if (running) {
                engine.log("TCP", "Mất kết nối " + getRemoteEndpoint() + ": " + e.getMessage());
            }
        } finally {
            closeQuietly();
            engine.removeClient(this);
        }
    }

    private void handleRequest(RequestPacket req) {
        engine.incrementTotalTcpRequests();
        ResponsePacket response;
        PushEventType pushType = null;
        String pushSummary = null;

        try {
            ActionType action = req.getAction();
            String reqId = req.getRequestId();
            String corrId = req.getCorrelationId();
            String token = req.getAuthToken();

            switch (action) {
                case LOGIN -> {
                    LoginRequest loginReq = (LoginRequest) req.getPayload();
                    LoginResult result = store.login(loginReq.username, loginReq.password);
                    this.username = result.user.getUsername();
                    this.rolesLabel = result.user.getRolesLabel();
                    this.authenticated = true;
                    engine.log("AUTH", username + " đăng nhập [" + rolesLabel + "] từ " + getRemoteEndpoint());
                    engine.notifyMonitor();
                    response = ResponsePacket.ok(corrId, reqId, false, "Đăng nhập thành công", result,
                            result.snapshot.getStateVersion());
                }
                case LOGOUT -> {
                    store.logout(token);
                    this.authenticated = false;
                    this.username = "(Đã đăng xuất)";
                    this.rolesLabel = "-";
                    engine.notifyMonitor();
                    response = ResponsePacket.ok(corrId, reqId, false, "Đã đăng xuất", null, store.getStateVersion());
                }
                case PING -> response = ResponsePacket.ok(corrId, reqId, false, "PONG",
                        System.currentTimeMillis(), store.getStateVersion());
                case SYNC_STATE -> {
                    var snapshot = store.getSnapshot(token);
                    UserAccount u = store.findAuthenticatedUser(token);
                    if (u != null) {
                        this.username = u.getUsername();
                        this.rolesLabel = u.getRolesLabel();
                        this.authenticated = true;
                        engine.notifyMonitor();
                    }
                    response = ResponsePacket.ok(corrId, reqId, false, "Đã đồng bộ dữ liệu mới nhất",
                            snapshot, snapshot.getStateVersion());
                }
                case OPEN_TABLE -> {
                    String tableId = (String) req.getPayload();
                    var res = store.openTable(token, reqId, tableId);
                    response = toResponse(corrId, reqId, res);
                    pushType = res.pushType;
                    pushSummary = res.message;
                }
                case CREATE_ORDER -> {
                    CreateOrderRequest orderReq = (CreateOrderRequest) req.getPayload();
                    StoreActionResult<Order> res = store.createOrder(token, reqId, orderReq);
                    if (res.duplicate) {
                        engine.log("IDEMPOTENCY", "Chặn gửi trùng đơn reqId=" + reqId + " từ " + username);
                    } else {
                        engine.log("ORDER", res.message + " (bởi " + username + ")");
                    }
                    response = toResponse(corrId, reqId, res);
                    pushType = res.pushType;
                    pushSummary = res.message;
                }
                case UPDATE_ITEM_STATUS -> {
                    UpdateItemStatusRequest stReq = (UpdateItemStatusRequest) req.getPayload();
                    var res = store.updateItemStatus(token, reqId, stReq);
                    response = toResponse(corrId, reqId, res);
                    pushType = res.pushType;
                    pushSummary = res.message;
                }
                case CANCEL_ORDER_ITEM -> {
                    CancelItemRequest cancelReq = (CancelItemRequest) req.getPayload();
                    var res = store.cancelOrderItem(token, reqId, cancelReq);
                    response = toResponse(corrId, reqId, res);
                    pushType = res.pushType;
                    pushSummary = res.message;
                }
                case REQUEST_PAYMENT -> {
                    String tableId = (String) req.getPayload();
                    var res = store.requestPayment(token, reqId, tableId);
                    response = toResponse(corrId, reqId, res);
                    pushType = res.pushType;
                    pushSummary = res.message;
                }
                case PROCESS_PAYMENT -> {
                    ProcessPaymentRequest payReq = (ProcessPaymentRequest) req.getPayload();
                    StoreActionResult<Payment> res = store.processPayment(token, reqId, payReq);
                    if (res.duplicate) {
                        engine.log("IDEMPOTENCY", "Chặn thanh toán trùng reqId=" + reqId);
                    } else {
                        engine.log("PAYMENT", res.message + " (bởi " + username + ")");
                    }
                    response = toResponse(corrId, reqId, res);
                    pushType = res.pushType;
                    pushSummary = res.message;
                }
                case MARK_TABLE_CLEANED -> {
                    String tableId = (String) req.getPayload();
                    var res = store.markTableCleaned(token, reqId, tableId);
                    response = toResponse(corrId, reqId, res);
                    pushType = res.pushType;
                    pushSummary = res.message;
                }
                case REFUND_PAYMENT -> {
                    RefundPaymentRequest refReq = (RefundPaymentRequest) req.getPayload();
                    var res = store.refundPayment(token, reqId, refReq);
                    response = toResponse(corrId, reqId, res);
                    pushType = res.pushType;
                    pushSummary = res.message;
                }
                case GET_NETWORK_MONITOR -> {
                    store.requireAuthenticated(token);
                    response = ResponsePacket.ok(corrId, reqId, false, "OK",
                            engine.buildMonitorSnapshot(), store.getStateVersion());
                }
                case CUSTOMER_LIST_TABLES -> {
                    var list = store.listTablesForCustomer();
                    response = ResponsePacket.ok(corrId, reqId, false, "OK", list, store.getStateVersion());
                }
                case CUSTOMER_JOIN_TABLE -> {
                    CustomerJoinResult join;
                    if (req.getPayload() instanceof CustomerJoinRequest joinReq) {
                        if (joinReq.qrToken != null && !joinReq.qrToken.isBlank()) {
                            join = store.joinTableViaQr(
                                    joinReq.tableCodeOrId, joinReq.qrToken, joinReq.deviceId, joinReq.deviceHint);
                        } else {
                            join = store.joinTableAsCustomer(
                                    joinReq.tableCodeOrId, joinReq.deviceId, joinReq.deviceHint);
                        }
                    } else {
                        String tableCodeOrId = (String) req.getPayload();
                        join = store.joinTableAsCustomer(tableCodeOrId);
                    }
                    this.guestTableId = join.table.getId();
                    this.authenticated = false;
                    this.username = "Khách@" + join.table.getCode();
                    this.rolesLabel = "Khách tự gọi món";
                    engine.log("GUEST", "Khách kết nối " + join.table.getName() + " từ " + getRemoteEndpoint());
                    engine.notifyMonitor();
                    response = ResponsePacket.ok(corrId, reqId, false, "Đã kết nối " + join.table.getName(),
                            join, join.customerSnapshot.getStateVersion());
                    pushType = PushEventType.TABLE_UPDATED;
                    pushSummary = "Khách đang sử dụng QR tại " + join.table.getName();
                }
                case CUSTOMER_SYNC_TABLE -> {
                    var custSnap = store.getCustomerTableSnapshot(token);
                    this.guestTableId = custSnap.getTable().getId();
                    this.authenticated = false;
                    this.username = "Khách@" + custSnap.getTable().getCode();
                    this.rolesLabel = "Khách tự gọi món";
                    engine.notifyMonitor();
                    response = ResponsePacket.ok(corrId, reqId, false, "Đã đồng bộ bàn " + custSnap.getTable().getName(),
                            custSnap, custSnap.getStateVersion());
                }
                case CUSTOMER_CREATE_ORDER -> {
                    CreateOrderRequest orderReq = (CreateOrderRequest) req.getPayload();
                    StoreActionResult<Order> res = store.customerCreateOrder(token, reqId, orderReq);
                    if (res.duplicate) {
                        engine.log("IDEMPOTENCY", "Chặn khách gửi trùng đơn reqId=" + reqId + " (" + username + ")");
                    } else {
                        engine.log("GUEST-ORDER", res.message);
                    }
                    response = toResponse(corrId, reqId, res);
                    pushType = res.pushType;
                    pushSummary = res.message;
                }
                case CUSTOMER_REQUEST_PAYMENT -> {
                    var res = store.customerRequestPayment(token, reqId);
                    response = toResponse(corrId, reqId, res);
                    pushType = res.pushType;
                    pushSummary = res.message;
                }
                case CUSTOMER_CALL_STAFF -> {
                    String reason = req.getPayload() instanceof CustomerCallStaffRequest cReq
                            ? cReq.reason
                            : String.valueOf(req.getPayload());
                    var res = store.customerCallStaff(token, reqId, reason);
                    engine.log("CALL", res.message);
                    response = toResponse(corrId, reqId, res);
                    pushType = res.pushType;
                    pushSummary = res.message;
                }
                case UNLOCK_TABLE_QR -> {
                    UnlockQrRequest uReq = (UnlockQrRequest) req.getPayload();
                    var res = store.unlockTableQr(token, reqId, uReq.tableId, uReq.rotateToken);
                    engine.log("QR", res.message + " (bởi " + username + ")");
                    response = toResponse(corrId, reqId, res);
                    pushType = res.pushType;
                    pushSummary = res.message;
                }
                case RESOLVE_SERVICE_CALL -> {
                    String callId = (String) req.getPayload();
                    var res = store.resolveServiceCall(token, reqId, callId);
                    response = toResponse(corrId, reqId, res);
                    pushType = res.pushType;
                    pushSummary = res.message;
                }
                case TRANSFER_TABLE -> {
                    TransferTableRequest tReq = (TransferTableRequest) req.getPayload();
                    var res = store.transferTable(token, reqId, tReq);
                    engine.log("TABLE", res.message + " (bởi " + username + ")");
                    response = toResponse(corrId, reqId, res);
                    pushType = res.pushType;
                    pushSummary = res.message;
                }
                case SAVE_VOUCHER -> {
                    Voucher saved = store.saveVoucher(token, (Voucher) req.getPayload());
                    String msg = "Đã lưu mã giảm giá " + saved.getCode();
                    engine.log("PROMO", msg + " (bởi " + username + ")");
                    response = ResponsePacket.ok(corrId, reqId, false, msg, saved, store.getStateVersion());
                    pushType = PushEventType.MENU_UPDATED;
                    pushSummary = msg;
                }
                case SAVE_BANK_CONFIG -> {
                    BankAccountConfig saved = store.saveBankConfig(token, (BankAccountConfig) req.getPayload());
                    String msg = "Đã cập nhật tài khoản nhận chuyển khoản " + saved.getBankShortName();
                    engine.log("VIETQR", msg + " (bởi " + username + ")");
                    response = ResponsePacket.ok(corrId, reqId, false, msg, saved, store.getStateVersion());
                    pushType = PushEventType.MENU_UPDATED;
                    pushSummary = msg;
                }
                default -> response = ResponsePacket.fail(
                        corrId, reqId, "UNSUPPORTED_ACTION", "Thao tác không được hỗ trợ", store.getStateVersion());
            }
        } catch (StoreException ex) {
            engine.log("DENIED", req.getAction() + " [" + ex.getErrorCode() + "]: " + ex.getMessage());
            response = ResponsePacket.fail(
                    req.getCorrelationId(), req.getRequestId(), ex.getErrorCode(), ex.getMessage(), store.getStateVersion());
        } catch (Exception ex) {
            engine.log("ERROR", "Lỗi xử lý " + req.getAction() + ": " + ex.getMessage());
            response = ResponsePacket.fail(
                    req.getCorrelationId(), req.getRequestId(), "INTERNAL_ERROR",
                    "Lỗi hệ thống: " + ex.getMessage(), store.getStateVersion());
        }

        sendPacket(response);
        if (pushType != null) {
            engine.broadcastStateUpdate(pushType, pushSummary);
        }
    }

    private <T extends Serializable> ResponsePacket toResponse(
            String corrId, String reqId, StoreActionResult<T> res) {
        return ResponsePacket.ok(corrId, reqId, res.duplicate, res.message, res.data, res.stateVersion);
    }

    public void sendPushIfAuthenticated(PushEventPacket pushPacket) {
        if (authenticated && running) {
            sendPacket(pushPacket);
        }
    }

    public String getGuestTableId() {
        return guestTableId;
    }

    public void sendCustomerPushIfGuest(PushEventPacket customerPush) {
        if (guestTableId != null && !authenticated && running) {
            sendPacket(customerPush);
        }
    }

    private void sendPacket(Serializable packet) {
        synchronized (writeLock) {
            if (!running || oos == null) {
                return;
            }
            try {
                oos.writeObject(packet);
                oos.reset();
                oos.flush();
            } catch (IOException e) {
                closeQuietly();
            }
        }
    }

    public ConnectedClientInfo toClientInfo() {
        return new ConnectedClientInfo(
                getName(),
                socket.getInetAddress().getHostAddress(),
                socket.getPort(),
                username,
                rolesLabel,
                connectedAt);
    }

    public String getRemoteEndpoint() {
        return socket.getInetAddress().getHostAddress() + ":" + socket.getPort();
    }

    public void closeQuietly() {
        running = false;
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }
}
