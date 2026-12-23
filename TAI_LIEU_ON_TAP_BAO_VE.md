# Tài Liệu Tổng Hợp Kiến Thức, Giao Thức, Mô Hình & Bản Đồ Mã Nguồn — CaféFlow

> **Phiên bản mã nguồn tham chiếu:** Commit `8f3c2c9` (nhánh `main`)  
> **Bản đồ trực quan tương tác (HTML):** [MO_HINH_TONG_THE_CAFEFLOW.html](MO_HINH_TONG_THE_CAFEFLOW.html) · **Bản in PDF ngang A4:** [MO_HINH_TONG_THE_CAFEFLOW.pdf](MO_HINH_TONG_THE_CAFEFLOW.pdf)  
> **Bản đồ trực quan tương tác (HTML):** [MO_HINH_TONG_THE_CAFEFLOW.html](MO_HINH_TONG_THE_CAFEFLOW.html) · **Bản in PDF ngang A4:** [MO_HINH_TONG_THE_CAFEFLOW.pdf](MO_HINH_TONG_THE_CAFEFLOW.pdf)  
> **Kho GitHub:** https://github.com/duy145289/CafeFlow  
> **Giảng viên hướng dẫn:** Nguyễn Văn Cẩn  
> **Nhóm thực hiện:** Nguyễn Trường Duy (`2380614664`) · Trương Gia Kỳ (`2283003029`)  
> **Nền tảng:** Java 21 SE thuần (**0 thư viện bên ngoài**, **0 import ngoài JDK**)  
> **Quy mô:** `76` tệp `src/` (`17.884` dòng) · `8` tệp `test/` (`1.924` dòng) · **`41/41 PASS`** (`0 FAIL`) · `15` script chạy (`win-*` / `mac-*`)

---

## 0. Diễn giải mô hình bằng lời (đọc 60 giây là hiểu ngay)

Hãy hình dung **CaféFlow giống một quán cà phê ngoài đời thật**:

- **Laptop chạy Server (`CafeServerApp`)** đóng vai **quầy điều phối trung tâm**. Bên trong chỉ có duy nhất một cuốn sổ gốc là `CafeStore` (ghi bàn nào có khách, món nào đang pha, hóa đơn nào đã thu) và két lưu trữ `data/cafeflow.dat`. Nhờ khóa `synchronized`, dù nhiều khách và nhân viên cùng thao tác một lúc thì từng yêu cầu vẫn được xử lý tuần tự, không ghi đè mất đơn của nhau.
- **4 giao thức = 4 đường dây liên lạc tách bạch:**
  1. **`HTTP/1.1 :8080` (như phiếu gọi món trên trình duyệt):** Khách quét QR hoặc nhân viên mở `/staff` gửi 1 yêu cầu ngắn, Server trả lời xong là ngắt kết nối cho gọn nhẹ — không cần cài app.
  2. **`TCP Socket :8888` (như bộ đàm mở sẵn 2 chiều):** Giữ kết nối liên tục với App Desktop (Phục vụ, Pha chế, Thu ngân, Kiosk) nên có đơn mới hay món làm xong là báo ngay lập tức.
  3. **`UDP Multicast :9876` (như loa phát thanh trong Wi-Fi quán):** Cứ mỗi giây Server tự đọc địa chỉ IP và cổng của mình để máy mới bật tự dò thấy Server, không cần gõ IP thủ công.
  4. **`Java RMI :1099` (như cổng làm việc riêng của chủ quán):** Cho phép máy Quản lý gọi thẳng các hàm lấy biểu đồ doanh thu, sửa giá món, tạo mã giảm giá và đổi tài khoản VietQR từ xa.
- **3 chốt bảo vệ dễ nhớ nhất:**
  - **Khóa QR 1 thiết bị:** giống *chìa khóa bàn tạm thời* — ai quét trước cầm chìa; máy khác quét trùng bị chặn `HTTP 409`. Chưa đặt món mà bỏ đi quá 5 phút tự nhả chìa; đã đặt giữ đến lúc thanh toán xong.
  - **Chống tạo đơn trùng (`Idempotency`):** giống *số thứ tự trên phiếu* — rớt Wi-Fi gửi lại đúng số phiếu cũ thì Server trả lại kết quả cũ, không tạo đơn thứ 2.
  - **Chốt giá & lưu an toàn:** giá món lưu cứng ngay lúc đặt để sau này tăng giá không sai hóa đơn cũ; ghi ra tệp tạm `.tmp` rồi mới tráo nguyên tử (`ATOMIC_MOVE`) vào sổ chính để mất điện không hỏng dữ liệu.

> **Đoạn nói mẫu 45 giây khi trình bày trước GVHD Nguyễn Văn Cẩn:**  
> *“Thưa thầy, CaféFlow dùng một laptop làm máy chủ trung tâm theo mô hình Client–Server đa tuyến bằng Java 21 SE thuần. Toàn bộ 4 giao thức trong giáo trình đều có vai trò rõ ràng: khách quét mã QR và nhân viên dùng Web POS đi qua HTTP/1.1 tự viết trên cổng 8080; các máy Desktop giữ kết nối TCP Socket cổng 8888 để nhận đơn và đẩy trạng thái tức thời; UDP Multicast cổng 9876 giúp các máy tự tìm Server trong mạng Wi-Fi LAN; còn phân hệ Quản lý dùng Java RMI cổng 1099 để lấy báo cáo doanh thu và cấu hình thực đơn, voucher, VietQR. Tất cả đều đi chung vào lõi đồng bộ CafeStore và lưu nguyên tử xuống file cafeflow.dat.”*

---

## 1. Tổng hợp kiến thức giáo trình Lập trình Mạng đã áp dụng

Toàn bộ phần mạng bám sát **Bài 1 → Bài 9** giáo trình *Lập trình Mạng* (TS. Văn Thiên Hoàng — HUTECH, 2021):

| Bài | Kiến thức cốt lõi | Ứng dụng thực tế trong CaféFlow | Tệp cài đặt chính |
| :--- | :--- | :--- | :--- |
| **Bài 1** | Tổng quan Client–Server, phân biệt TCP vs UDP, cổng dịch vụ | Chọn **TCP** cho dữ liệu cần tin cậy (đơn hàng, thanh toán, trạng thái), chọn **UDP Multicast** cho khám phá Server LAN và phát xung thông báo 1-nhiều. Quy hoạch 4 cổng: `8080`, `8888`, `9876`, `1099`. | [NetworkConstants.java](src/com/cafeflow/common/protocol/NetworkConstants.java) |
| **Bài 2** | Luồng nhập xuất (`java.io`) | `BufferedInputStream`/`BufferedOutputStream` + `FileInputStream`/`FileOutputStream` đọc/ghi nhị phân; `PrintWriter` + `OutputStreamWriter` (UTF-8) xuất hóa đơn `.txt` và ghi nối `server-audit.log`. | [PersistenceManager.java](src/com/cafeflow/server/PersistenceManager.java) |
| **Bài 3** | Lập trình đa tuyến (Multithreading & Synchronization) | Mỗi client TCP/HTTP chạy trên 1 `Thread` riêng. Dùng `synchronized` bảo vệ `CafeStore`, `clients` và luồng ghi socket (`writeLock`); dùng `wait()`/`notifyAll()` ghép phản hồi theo `correlationId`; `sleep()`/`interrupt()` cho vòng lặp beacon và tự kết nối lại. | [CafeStore.java](src/com/cafeflow/server/CafeStore.java), [CafeNetworkClient.java](src/com/cafeflow/client/net/CafeNetworkClient.java) |
| **Bài 4** | Địa chỉ mạng (`InetAddress`, `NetworkInterface`, `URL`) | Duyệt `NetworkInterface` tự lọc loopback & card ảo (WSL, VMware, VirtualBox, Hyper-V, Docker) để tìm đúng IPv4 Wi-Fi/Ethernet của laptop; `URI`/`URL`/`HttpURLConnection` phục vụ kiểm thử HTTP. | [LanAddressUtil.java](src/com/cafeflow/common/util/LanAddressUtil.java), [CafeServerApp.java](src/com/cafeflow/server/CafeServerApp.java) |
| **Bài 5** | Socket cho giao thức TCP (`ServerSocket`, `Socket`) | **2 `ServerSocket` song song:** `TcpServerEngine` (giữ kết nối song công liên tục cho App Desktop) và `HttpSocketServer` (giao thức HTTP/1.1 tự viết, đóng socket sau mỗi phản hồi — đúng mục 5.3 giáo trình). | [TcpServerEngine.java](src/com/cafeflow/server/TcpServerEngine.java), [HttpSocketServer.java](src/com/cafeflow/server/HttpSocketServer.java) |
| **Bài 6** | Đa tiến trình & Tuần tự hóa đối tượng (`Serializable`) | Concurrent Server tạo `ClientHandlerThread` cho từng socket; truyền `RequestPacket`, `ResponsePacket`, `PushEventPacket` qua `ObjectOutputStream`/`ObjectInputStream`; dùng `transient` ẩn `passwordHash`; gọi `oos.reset()` để tránh cache tham chiếu cũ; lưu toàn bộ `CafeDatabaseSnapshot` ra `cafeflow.dat`. | [ClientHandlerThread.java](src/com/cafeflow/server/ClientHandlerThread.java), [RequestPacket.java](src/com/cafeflow/common/protocol/RequestPacket.java), [UserAccount.java](src/com/cafeflow/common/model/UserAccount.java) |
| **Bài 7 & 8** | UDP (`DatagramPacket`) & Multicast (`MulticastSocket`) | Nhóm `239.255.10.10:9876`, `setTimeToLive(1)` (giới hạn trong LAN quán), `joinGroup()`/`leaveGroup()`. Phát beacon mỗi 1 giây (`CAFEFLOW_SERVER|...`) để client tự tìm IP Server và phát xung sự kiện (`CAFEFLOW_EVENT|...`). | [MulticastBroadcaster.java](src/com/cafeflow/server/MulticastBroadcaster.java), [MulticastDiscoveryClient.java](src/com/cafeflow/client/net/MulticastDiscoveryClient.java) |
| **Bài 9** | Phân tán đối tượng bằng Java RMI | Interface `CafeAdminRemote extends Remote`, lớp cài đặt `UnicastRemoteObject`, nhúng `LocateRegistry.createRegistry(1099)` + `Naming.rebind(...)`, client gọi `Naming.lookup(...)` để lấy báo cáo, sửa thực đơn, voucher, tài khoản VietQR, nhân sự từ xa. | [CafeAdminRemote.java](src/com/cafeflow/common/rmi/CafeAdminRemote.java), [CafeAdminRemoteImpl.java](src/com/cafeflow/server/CafeAdminRemoteImpl.java), [CafeRmiClient.java](src/com/cafeflow/client/net/CafeRmiClient.java) |

---

## 2. Hệ thống mô hình & sơ đồ luồng hoạt động

> Toàn bộ mô hình dưới đây tập trung vào kiến trúc, giao thức, trạng thái và dữ liệu (không sử dụng sơ đồ Use Case).

### 2.1. Mô hình kiến trúc tổng thể (Laptop làm Server trung tâm)

```mermaid
flowchart LR
    subgraph CUS["Kênh Khách hàng"]
        QR["Điện thoại quét QR (/q/B01?k=...)"]
        KIOSK["App Kiosk Desktop (CafeCustomerApp)"]
    end

    subgraph SRV["Laptop = CaféFlow Server (Java 21 SE thuần)"]
        direction TB
        HTTP["HttpSocketServer (TCP :8080)"]
        TCP["TcpServerEngine (TCP :8888)"]
        MC["MulticastBroadcaster (UDP :9876)"]
        RMI["CafeAdminRemoteImpl (RMI :1099)"]
        STORE["CafeStore (synchronized - Thread-safe)"]
        DB["PersistenceManager (cafeflow.dat / .txt / .log)"]
        HTTP --> STORE
        TCP --> STORE
        RMI --> STORE
        TCP -.-> MC
        STORE --> DB
    end

    subgraph STF["Kênh Nhân viên / Quản lý"]
        WEB["Web POS đa thiết bị (/staff)"]
        DESK["App Desktop POS (CafeClientApp)"]
    end

    QR <-->|"HTTP/1.1 + JSON"| HTTP
    KIOSK <-->|"TCP Object + Push"| TCP
    HTTP <-->|"HTTP/1.1 + JSON"| WEB
    TCP <-->|"TCP Object + Push"| DESK
    MC -.->|"UDP Beacon & Pulse"| DESK
    RMI <-->|"Java RMI"| DESK
```

### 2.2. Cách hoạt động của TCP Object Socket & Push 2 chiều (`:8888`)

```mermaid
sequenceDiagram
    participant C as CafeNetworkClient (Desktop)
    participant H as ClientHandlerThread (Server)
    participant S as CafeStore (synchronized)
    participant B as Barista Client (TCP khác)

    C->>H: Connect TCP :8888 (mở ObjectOutputStream trước)
    Note over C,H: Client mở ReaderThread nền, Server tạo 1 Thread riêng
    C->>H: RequestPacket(correlationId, requestId, authToken, CREATE_ORDER, payload)
    Note over C: Gọi wait() trên correlationLock theo correlationId
    H->>S: createOrder(authToken, requestId, req)
    S-->>H: StoreActionResult (stateVersion++, lưu .dat)
    H->>C: ResponsePacket(correlationId, success=true, data)
    Note over H: Dùng writeLock + oos.reset() để gửi dữ liệu mới nhất
    C->>C: ReaderThread nhận -> notifyAll() đánh thức hàm gửi
    H->>B: PushEventPacket(ORDER_CREATED, stateVersion, CafeStateSnapshot)
    Note over B: Tự động cập nhật hàng chờ Pha chế tức thời
```

### 2.3. Cách hoạt động của HTTP/1.1 Web QR & Khóa độc quyền thiết bị (`:8080`)

```mermaid
sequenceDiagram
    participant A as Điện thoại A (Khách 1)
    participant B as Điện thoại B (Khách khác)
    participant HTTP as HttpSocketServer (:8080)
    participant S as CafeStore (tableQrLocks)
    participant P as Quầy Pha chế (TCP / Web POS)

    A->>HTTP: GET /q/B01?k=<qrToken>
    HTTP-->>A: 200 HTML (giao diện di động, tự tạo deviceId trong localStorage)
    A->>HTTP: POST /api/customer/join (tableCode, qrToken, deviceId=A)
    HTTP->>S: joinTableViaQr("B01", qrToken, "A", hint)
    S-->>HTTP: Cấp guestToken & khóa bàn B01 cho deviceId=A
    HTTP-->>A: 200 JSON (guestToken + menu + đơn của bàn)

    Note over A,S: Nếu A tải lại trang (cùng deviceId=A) -> vào lại bình thường

    B->>HTTP: POST /api/customer/join (tableCode, qrToken, deviceId=B)
    HTTP->>S: Kiểm tra tableQrLocks["T01"] -> khác deviceId!
    S-->>HTTP: StoreException("TABLE_QR_LOCKED")
    HTTP-->>B: 409 Conflict (màn hình báo bàn đang có thiết bị khác gọi món)

    A->>HTTP: POST /api/customer/order (X-Guest-Token, requestId, items)
    HTTP->>S: Lưu đơn + đặt hasPlacedOrder=true (giữ khóa đến lúc thanh toán)
    HTTP->>P: Broadcast TCP Push + UDP Multicast Pulse
    HTTP-->>A: 200 JSON (snapshot mới của bàn B01)

    Note over S: Chưa đặt món & rỗi > 5p tự nhả khóa; Thanh toán / Đóng bàn / Mở khóa cũng nhả khóa
```

### 2.4. Cách hoạt động của UDP Multicast (`239.255.10.10:9876`)

```mermaid
sequenceDiagram
    participant S as MulticastBroadcaster (Server)
    participant G as Nhóm LAN 239.255.10.10:9876 (TTL=1)
    participant C as MulticastDiscoveryClient (Client)

    loop Mỗi 1 giây (daemon thread)
        S->>G: DatagramPacket "CAFEFLOW_SERVER|IP|tcpPort|rmiPort|CaféFlow Coffee House"
    end
    C->>G: joinGroup() khi bấm "Tìm Server LAN"
    G-->>C: Nhận gói beacon -> tách chuỗi theo dấu "|"
    C->>G: leaveGroup() & tự điền IP/Port vào form đăng nhập

    Note over S,C: Khi có đơn hàng / đổi trạng thái / thanh toán:
    S->>G: DatagramPacket "CAFEFLOW_EVENT|ORDER_CREATED|stateVersion"
    G-->>C: Client đang lắng nghe nhận xung sự kiện 1-nhiều
```

### 2.5. Cách hoạt động của Java RMI Quản trị từ xa (`:1099`)

```mermaid
sequenceDiagram
    participant M as ManagerPanel (CafeRmiClient)
    participant Reg as RMI Registry (:1099)
    participant Impl as CafeAdminRemoteImpl (Server)
    participant S as CafeStore

    Note over Reg,Impl: Khi khởi động, Server tạo LocateRegistry(1099) & rebind("CafeAdminService")
    M->>Reg: Naming.lookup("rmi://<host>:1099/CafeAdminService")
    Reg-->>M: Trả về Stub triển khai CafeAdminRemote
    M->>Impl: getDashboardReport(authToken, fromDate, toDate)
    Impl->>S: requireRole(authToken, Role.MANAGER) & tính doanh thu
    S-->>Impl: DashboardReport (theo giờ, theo ngày, Top món, giảm giá)
    Impl-->>M: Serialized DashboardReport qua RMI
    Note over M,Impl: Khi Quản lý sửa món / voucher / VietQR qua RMI, Impl gọi tcpServer.broadcastStateUpdate() đẩy tới mọi máy
```

### 2.6. Lưu đồ Chống tạo đơn trùng (`Idempotency`)

```mermaid
flowchart TD
    REQ["Client gửi yêu cầu ghi kèm requestId duy nhất"] --> HASH["Server băm SHA-256 nội dung payload"]
    HASH --> CHK{"Tìm requestId trong requestRecords (synchronized)"}
    CHK -- "Chưa tồn tại (mã mới)" --> EXEC["Thực thi nghiệp vụ + Lưu RequestRecord xuống cafeflow.dat"]
    EXEC --> PUSH["Phát TCP Push + UDP Multicast & trả duplicate=false"]
    CHK -- "Đã tồn tại & trùng actionType + payloadHash" --> RET["Không tạo đơn thứ 2! Trả lại kết quả cũ (duplicate=true) & idempotencyHits++"]
    CHK -- "Đã tồn tại nhưng KHÁC nội dung/action" --> ERR["Ném lỗi CONFLICT (HTTP 409) - chống giả mạo mã cũ"]
```

### 2.7. Lưu đồ Chuyển / Gộp bàn (`TRANSFER_TABLE`) & Bảo toàn `ServiceCall`

```mermaid
flowchart LR
    START["Nhân viên chọn Bàn nguồn -> Bàn đích"] --> VAL{"Hợp lệ? (khác nhau, nguồn có khách, không CLEANING)"}
    VAL -- "Không" --> REJ["Từ chối INVALID_STATE / VALIDATION_ERROR"]
    VAL -- "Đích trống (TRANSFER)" --> TR["Di chuyển TableSession + mọi Order sang bàn đích"]
    VAL -- "Đích có khách (MERGE)" --> MG["Nối tiếp roundNumber (#1,#2,#3...) vào phiên đích, đóng phiên nguồn"]
    TR --> SC["Di chuyển các ServiceCall chưa xử lý sang bàn đích"]
    MG --> SC
    SC --> REL["Đưa bàn nguồn về AVAILABLE + nhả khóa QR bàn nguồn + ghi AuditLog"]
```

### 2.8. Vòng đời trạng thái Bàn & Dòng món

```mermaid
stateDiagram-v2
    direction LR
    state "Trạng thái Bàn (TableStatus)" as TS {
        AVAILABLE --> SERVING : Mở bàn / Đặt đơn
        SERVING --> WAITING_PAYMENT : Yêu cầu thanh toán
        WAITING_PAYMENT --> SERVING : Gộp thêm bàn / Gọi thêm món
        WAITING_PAYMENT --> CLEANING : Thu tiền (giữ chờ dọn)
        SERVING --> CLEANING : Thu tiền (giữ chờ dọn)
        WAITING_PAYMENT --> AVAILABLE : Thu tiền (đóng ngay + nhả QR)
        CLEANING --> AVAILABLE : Dọn xong (+ nhả QR)
    }
```

```mermaid
stateDiagram-v2
    direction LR
    state "Trạng thái Dòng món (OrderItemStatus)" as IS {
        NEW --> IN_PROGRESS : Pha chế nhận làm
        IN_PROGRESS --> READY : Pha chế hoàn tất
        READY --> SERVED : Phục vụ giao món
        NEW --> CANCELLED : PV / QL hủy (có lý do)
        IN_PROGRESS --> CANCELLED : Chỉ Quản lý hủy (có lý do)
        READY --> CANCELLED : Chỉ Quản lý hủy (có lý do)
    }
```

### 2.9. Sơ đồ Thực thể Dữ liệu Chính (`erDiagram`)

```mermaid
erDiagram
    CafeTable ||--o{ TableSession : "mo phien"
    TableSession ||--o{ Order : "gom luot goi"
    Order ||--|{ OrderItem : "chua dong mon"
    TableSession ||--o| Payment : "thanh toan"
    CafeTable ||--o{ ServiceCall : "gui yeu cau"
    MenuCategory ||--|{ MenuItem : "phan nhom"
    MenuItem ||--o{ OrderItem : "snapshot gia"
    Voucher ||--o{ Payment : "ap ma giam"
    UserAccount ||--o{ AuditLogEntry : "ghi vet"
    RequestRecord ||--o| Order : "chong gui trung"
```

---

## 3. Chi tiết kỹ thuật từng giao thức

### 3.1. So sánh 4 giao thức chạy song song trên Server

| Giao thức | Cổng mặc định | Giữ kết nối? | Định dạng dữ liệu | Độ tin cậy | Dùng khi nào? |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **TCP Object Socket** | `8888` | Có (song công liên tục) | Đối tượng Java (`Serializable`) | Rất cao (TCP + `Idempotency`) | App Desktop POS & Kiosk Khách cần **push tức thời 2 chiều**. |
| **HTTP/1.1 tự viết** | `8080` | Không (đóng sau mỗi phản hồi) | HTML/SVG/JSON UTF-8 (`SimpleJson`) | Cao (TCP + `Idempotency`) | Điện thoại quét QR & Web POS (`/staff`) — không cần cài app, chạy đa thiết bị. |
| **UDP Multicast** | `9876` (`239.255.10.10`) | Không kết nối (datagram) | Chuỗi UTF-8 ngăn cách bởi `\|` | Best-effort (LAN `TTL=1`) | Tự tìm IP Server trong Wi-Fi LAN & phát xung sự kiện 1-nhiều. |
| **Java RMI** | `1099` (`CafeAdminService`) | Theo phiên gọi phương thức | Đối tượng Java (`Serializable`) | Cao (TCP bên dưới) | Phân hệ Quản lý từ xa: báo cáo biểu đồ, menu, voucher, VietQR, nhân sự, log. |

> **Lưu ý kỹ thuật quan trọng:**
> - **Thứ tự mở stream TCP:** Luôn tạo & `flush()` `ObjectOutputStream` trước khi tạo `ObjectInputStream` ở cả client lẫn server để tránh deadlock bắt tay header stream.
> - **`oos.reset()`:** Bắt buộc gọi trước khi gửi gói cập nhật, vì `ObjectOutputStream` mặc định cache đối tượng cũ và sẽ không truyền giá trị mới nếu gửi lại cùng tham chiếu.
> - **`writeLock`:** Do nhiều luồng có thể vừa trả `ResponsePacket` vừa phát `PushEventPacket` cùng lúc trên một socket, mọi thao tác `writeObject()` được bọc trong `synchronized (writeLock)` để tránh hỏng khung dữ liệu.
> - **Polling Web 2.5s:** Phiên bản Web QR và Web POS không dùng WebSocket (để giữ phạm vi giáo trình Lập trình Mạng), mà gọi lại `/api/customer/state` và `/api/staff/state` định kỳ.

### 3.2. Danh sách 24 `ActionType` (kênh TCP Object)

| Nhóm | Các hành động (`ActionType`) |
| :--- | :--- |
| **Kết nối & Phiên** | `LOGIN`, `LOGOUT`, `SYNC_STATE`, `PING`, `GET_NETWORK_MONITOR` |
| **Quản lý bàn & Đơn** | `OPEN_TABLE`, `CREATE_ORDER`, `UPDATE_ITEM_STATUS`, `CANCEL_ORDER_ITEM`, `TRANSFER_TABLE`, `REQUEST_PAYMENT`, `MARK_TABLE_CLEANED` |
| **Thanh toán & Cấu hình** | `PROCESS_PAYMENT`, `REFUND_PAYMENT`, `SAVE_VOUCHER`, `SAVE_BANK_CONFIG` |
| **Khách tự gọi & Hỗ trợ** | `CUSTOMER_LIST_TABLES`, `CUSTOMER_JOIN_TABLE`, `CUSTOMER_SYNC_TABLE`, `CUSTOMER_CREATE_ORDER`, `CUSTOMER_REQUEST_PAYMENT`, `CUSTOMER_CALL_STAFF`, `UNLOCK_TABLE_QR`, `RESOLVE_SERVICE_CALL` |

**8 loại `PushEventType`:** `TABLE_UPDATED`, `ORDER_CREATED`, `ITEM_STATUS_CHANGED`, `PAYMENT_RECORDED`, `MENU_UPDATED`, `USER_UPDATED`, `SERVICE_CALL_UPDATED`, `FULL_SYNC`.

### 3.3. Danh sách đầy đủ điểm cuối HTTP/1.1 (`HttpSocketServer :8080`)

| Method | Đường dẫn | Xác thực | Chức năng |
| :--- | :--- | :--- | :--- |
| `GET` | `/` | Công khai | Trang hướng dẫn quét mã QR |
| `GET` | `/q/{code}?k={qrToken}` (hoặc `/table/{code}`) | Token bàn | Trang đặt món di động riêng từng bàn |
| `GET` | `/staff` (hoặc `/staff/`) | Công khai (API kiểm tra token) | Giao diện Web POS đa thiết bị |
| `GET` | `/qr-sheet` | Loopback hoặc `X-Auth-Token` | Bảng in 12 thẻ QR chuẩn A4 |
| `GET` | `/api/qr.svg?text=...` | Công khai | Sinh mã QR dạng vector SVG |
| `GET` | `/api/vietqr.svg?amount=...&info=...` | Công khai | Sinh mã VietQR động EMVCo/NAPAS 247 (SVG) |
| `GET` | `/api/customer/state` | `X-Guest-Token` | Trạng thái menu, đơn và hỗ trợ của bàn |
| `GET` | `/api/staff/state` | `X-Auth-Token` | Toàn bộ snapshot (kèm báo cáo hôm nay & 7 ngày nếu là Quản lý) |
| `POST` | `/api/customer/join` | `qrToken` + `deviceId` | Xác thực QR, cấp `guestToken`, khóa độc quyền thiết bị (`409` nếu trùng) |
| `POST` | `/api/customer/order` | `X-Guest-Token` | Gửi lượt gọi món mới (có `requestId`) |
| `POST` | `/api/customer/call-staff` | `X-Guest-Token` | Gọi hỗ trợ (thêm đá, khăn giấy, Wi-Fi...) |
| `POST` | `/api/customer/request-payment` | `X-Guest-Token` | Báo thu ngân thanh toán (kèm gợi ý phương thức) |
| `POST` | `/api/staff/login` | Tài khoản NV | Đăng nhập Web POS, trả `authToken` |
| `POST` | `/api/staff/logout` | `X-Auth-Token` | Đăng xuất Web POS |
| `POST` | `/api/staff/open-table` | `X-Auth-Token` | Mở bàn trống |
| `POST` | `/api/staff/item-status` | `X-Auth-Token` | Đổi trạng thái dòng món (`NEW → IN_PROGRESS → READY → SERVED`) |
| `POST` | `/api/staff/cancel-item` | `X-Auth-Token` | Hủy món có bắt buộc lý do |
| `POST` | `/api/staff/request-payment` | `X-Auth-Token` | Chuyển bàn sang chờ thanh toán |
| `POST` | `/api/staff/process-payment` | `CASHIER` / `MANAGER` | Áp voucher/giảm tay, thu tiền mặt/VietQR, xuất `.txt`, nhả QR |
| `POST` | `/api/staff/transfer-table` | `WAITER` / `CASHIER` / `MANAGER` | Chuyển bàn trống hoặc gộp hóa đơn (giữ `ServiceCall`) |
| `POST` | `/api/staff/clean-table` | `X-Auth-Token` | Xác nhận dọn bàn xong → `AVAILABLE` |
| `POST` | `/api/staff/unlock-qr` | `WAITER` / `CASHIER` / `MANAGER` | Mở khóa thiết bị QR hoặc xoay vòng tạo `qrToken` mới |
| `POST` | `/api/staff/resolve-call` | `X-Auth-Token` | Đánh dấu đã xử lý `ServiceCall` |
| `POST` | `/api/staff/toggle-menu` | `MANAGER` | Bật/tắt trạng thái còn/hết món |

**Ánh xạ mã lỗi HTTP:** `UNAUTHORIZED` → `401` · `FORBIDDEN`/`INVALID_QR` → `403` · `NOT_FOUND` → `404` · `TABLE_QR_LOCKED`/`CONFLICT` → `409` · các lỗi nghiệp vụ/validation khác → `400`.

### 3.4. Giao diện Java RMI (`CafeAdminRemote :1099`)

10 phương thức từ xa (tất cả yêu cầu `authToken` và kiểm tra vai trò phía Server):
- `getDashboardReport(authToken, fromDate, toDate)` — Doanh thu thực nhận, theo giờ, theo ngày, giảm giá, Top món giảm dần, đơn hủy.
- `getAuditLogs(authToken, limit)` — Nhật ký thao tác hệ thống.
- `getNetworkMonitor(authToken)` — Số kết nối TCP, cache/hit Idempotency, gói Multicast, số lượt gọi RMI.
- `saveMenuItem(authToken, request)` & `toggleMenuAvailability(authToken, menuItemId, available)` — Thêm/sửa/bật-tắt món.
- `listUsers(authToken)` & `saveUser(authToken, request)` — Quản lý tài khoản đa vai trò.
- `getFullSnapshot(authToken)` — Lấy snapshot đầy đủ.
- `saveVoucher(authToken, voucher)` — Thêm/sửa/tạm dừng mã giảm giá.
- `saveBankConfig(authToken, config)` — Đổi tài khoản ngân hàng nhận VietQR.

---

## 4. Thuật toán & cơ chế kỹ thuật tự cài đặt (0 thư viện ngoài)

- **Sinh mã QR (`QrCodeGenerator.java`):** Chuẩn **ISO/IEC 18004** (Model 2, Byte Mode UTF-8, Version 1–10, ECC Level L). Tự tính đa thức dư **Reed-Solomon** trên trường hữu hạn `GF(256)` (`0x11D`), đặt mẫu định vị 7×7, mẫu căn chỉnh, format/version info, chấm điểm phạt chọn mask tối ưu (`0–7`), xuất ra `BufferedImage` (Swing) và vector `<svg>` (Web/in ấn).
- **Sinh mã VietQR (`VietQrUtil.java`):** Chuẩn **EMVCo Merchant-Presented QR / NAPAS 247** (`GUID A000000727`, mã dịch vụ `QRIBFTTA`, tiền tệ `704` VNĐ, quốc gia `VN`). Tự bỏ dấu tiếng Việt ở nội dung chuyển khoản (tối đa 25 ký tự) và tính checksum **CRC-16/CCITT-FALSE** (đa thức `0x1021`, khởi tạo `0xFFFF`), tái sử dụng `QrCodeGenerator` để vẽ QR.
- **Parser/Writer JSON (`SimpleJson.java`):** Tự đọc/ghi JSON lồng nhau (`Map`/`List`/số/boolean/null/chuỗi UTF-8 escape `\uXXXX`) không dùng Jackson/Gson.
- **Tự nhận diện IP Wi-Fi (`LanAddressUtil.java`):** Duyệt `NetworkInterface`, ưu tiên IPv4 LAN thực, loại loopback và card ảo (WSL, VMware, VirtualBox, Hyper-V, Docker); chuẩn hóa URL tên miền riêng (`--domain=...`).
- **Bảo mật mật khẩu (`PasswordUtil.java`):** Salt ngẫu nhiên 16 byte (`SecureRandom`), băm **SHA-256** dạng `salt:hash`, so sánh thời gian hằng (`MessageDigest.isEqual`).
- **Lưu trữ nguyên tử & migration (`PersistenceManager.java` & `CafeStore.java`):** Ghi ra `cafeflow.dat.tmp` rồi `Files.move(..., REPLACE_EXISTING, ATOMIC_MOVE)` sang `cafeflow.dat` tránh hỏng file khi tắt đột ngột. Khi đọc DB cũ thiếu `thungan2`, `qrToken`, `vouchers`, hoặc `bankConfig`, hệ thống tự bổ sung và không làm mất hóa đơn cũ.
- **Fix font tiếng Việt & UI (`CafeTheme.java` & `ChartComponents.java`):** Dùng `CrossPlatformLookAndFeel`, quét font hệ thống bằng `canDisplayUpTo(...) == -1` để chọn font đủ dấu tiếng Việt, vẽ nút/thẻ/icon và biểu đồ cột/đường/donut bằng **Java2D** thuần.

---

## 5. Bản đồ chức năng từng tệp trong dự án (`76` `src/` + `8` `test/` + `15` scripts)

### 5.1. `src/com/cafeflow/server/` (14 tệp — Tầng Máy chủ)

| Tệp | Dòng | Chức năng chính |
| :--- | ---: | :--- |
| [CafeServerApp.java](src/com/cafeflow/server/CafeServerApp.java) | 127 | Điểm khởi chạy Server: đọc tham số `--nogui`, `--port`, `--http-port`, `--rmi-port`, `--mcast-port`, `--domain`, `--data-dir`; khởi động đồng thời TCP, HTTP, Multicast, RMI và mở GUI giám sát. |
| [CafeStore.java](src/com/cafeflow/server/CafeStore.java) | 1899 | **Bộ não nghiệp vụ `synchronized`:** đăng nhập/token, RBAC, bàn/phiên/đơn/lượt gọi, snapshot giá, khóa độc quyền QR + timeout 5 phút rỗi, gọi hỗ trợ `ServiceCall`, chuyển/gộp bàn (`transferTable` di chuyển kèm `ServiceCall`), voucher & giảm tay (`quoteDiscount`), thanh toán/hoàn tiền, chống gửi trùng `Idempotency`, báo cáo & biểu đồ `DashboardReport`, tự migration DB cũ. |
| [TcpServerEngine.java](src/com/cafeflow/server/TcpServerEngine.java) | 191 | `ServerSocket :8888`, vòng lặp `accept()` tạo `ClientHandlerThread`, phát `PushEventPacket` tới toàn bộ client và gọi `MulticastBroadcaster`. |
| [ClientHandlerThread.java](src/com/cafeflow/server/ClientHandlerThread.java) | 391 | Thread xử lý 1 kết nối TCP Desktop: giải tuần tự `RequestPacket`, điều phối đủ 24 `ActionType`, giữ `writeLock` + gọi `oos.reset()` khi gửi phản hồi/push. |
| [HttpSocketServer.java](src/com/cafeflow/server/HttpSocketServer.java) | 610 | HTTP/1.1 Server thuần trên `ServerSocket :8080`: đọc header/query/body, định tuyến 24 endpoint Web QR, Web POS, `/qr-sheet`, `/api/qr.svg`, `/api/vietqr.svg`, ánh xạ mã lỗi `400/401/403/404/409`. |
| [WebTemplates.java](src/com/cafeflow/server/WebTemplates.java) | 1691 | Sinh HTML/CSS/JS thuần (không CDN ngoài) cho trang chủ `/`, trang khách quét QR `/q/...`, trang Web POS `/staff`, và bảng in 12 thẻ QR A4 `/qr-sheet`. |
| [WebJsonMapper.java](src/com/cafeflow/server/WebJsonMapper.java) | 338 | Chuyển đối tượng Java (`CafeStateSnapshot`, `CustomerTableSnapshot`, `DashboardReport`, `Voucher`, `BankAccountConfig`,...) sang `Map`/`List` JSON (ẩn thông tin nhạy cảm). |
| [MulticastBroadcaster.java](src/com/cafeflow/server/MulticastBroadcaster.java) | 146 | Phát beacon định danh mỗi 1 giây và xung sự kiện 1-nhiều qua `MulticastSocket` (`239.255.10.10:9876`, `TTL=1`). |
| [CafeAdminRemoteImpl.java](src/com/cafeflow/server/CafeAdminRemoteImpl.java) | 213 | Cài đặt `CafeAdminRemote` (`UnicastRemoteObject`), khởi tạo RMI Registry `:1099`, chuyển tiếp thao tác vào `CafeStore` và phát push khi có thay đổi. |
| [PersistenceManager.java](src/com/cafeflow/server/PersistenceManager.java) | 134 | Lưu/đọc nguyên tử `data/cafeflow.dat` (`ATOMIC_MOVE`), xuất biên lai UTF-8 `data/receipts/INV-xxxx.txt`, ghi nối `data/server-audit.log`. |
| [SeedData.java](src/com/cafeflow/server/SeedData.java) | 158 | Dữ liệu khởi tạo mẫu: 6 tài khoản (gồm `thungan2`), 12 bàn/3 khu vực, 4 danh mục, 13 món kèm tùy chỉnh, 4 voucher mẫu (`GIAM10`, `GIAM20K`, `SINHVIEN`, `HAPPYHOUR`). |
| [ServerMonitorFrame.java](src/com/cafeflow/server/ServerMonitorFrame.java) | 580 | Cửa sổ trung tâm điều phối Server: tab Quản lý 12 mã QR & đổi tên miền động, tab Kết nối TCP & chống gửi trùng, tab Nhật ký mạng. |
| [ServerEventListener.java](src/com/cafeflow/server/ServerEventListener.java) | 7 | Interface callback đẩy log & thay đổi kết nối lên GUI Server. |
| [StoreException.java](src/com/cafeflow/server/StoreException.java) | 16 | Ngoại lệ nghiệp vụ mang `errorCode` chuẩn (`UNAUTHORIZED`, `FORBIDDEN`, `TABLE_QR_LOCKED`, `CONFLICT`...). |

### 5.2. `src/com/cafeflow/client/` (19 tệp — Ứng dụng trạm, mạng & UI)

| Nhóm / Tệp | Dòng | Chức năng chính |
| :--- | ---: | :--- |
| [CafeClientApp.java](src/com/cafeflow/client/CafeClientApp.java) | 19 | Main App Desktop POS (nhân viên & quản lý). |
| [CafeCustomerApp.java](src/com/cafeflow/client/CafeCustomerApp.java) | 40 | Main App Kiosk Khách tự đặt món độc lập (không đăng nhập, hỗ trợ `--table=B01`). |
| [CafeNetworkClient.java](src/com/cafeflow/client/net/CafeNetworkClient.java) | 401 | TCP Client liên tục: `ReaderThread` nền, `wait()`/`notifyAll()` theo `correlationId`, `writeLock`, giữ `authToken` và tự kết nối lại (`SYNC_STATE`). |
| [CafeRmiClient.java](src/com/cafeflow/client/net/CafeRmiClient.java) | 92 | Bọc `Naming.lookup()` gọi 10 phương thức `CafeAdminRemote` (báo cáo, menu, voucher, VietQR, nhân sự, log). |
| [MulticastDiscoveryClient.java](src/com/cafeflow/client/net/MulticastDiscoveryClient.java) | 118 | Quét beacon tìm IP/Port Server LAN và lắng nghe xung sự kiện Multicast. |
| [CafeTheme.java](src/com/cafeflow/client/ui/CafeTheme.java) | 732 | Design system Swing: bảng màu, fix font tiếng Việt đa máy, thành phần tự vẽ `CafeButton`, `RoundedPanel`, `PillLabel`, icon đồ uống Java2D. |
| [ClientContext.java](src/com/cafeflow/client/ui/ClientContext.java) | 245 | Giữ trạng thái dùng chung của App Desktop (client TCP, client RMI, user hiện tại, helper gửi lệnh/mở lỗi). |
| [LoginFrame.java](src/com/cafeflow/client/ui/LoginFrame.java) | 368 | Màn hình đăng nhập nhân viên, nút **Tìm Server LAN (Multicast)** và cấu hình host/port. |
| [MainAppFrame.java](src/com/cafeflow/client/ui/MainAppFrame.java) | 262 | Khung chính App POS: hiển thị tab theo đúng quyền RBAC, thanh cảnh báo `ServiceCall`, nút Đồng bộ & Mô phỏng rớt mạng. |
| [CustomerAppFrame.java](src/com/cafeflow/client/ui/CustomerAppFrame.java) | 1031 | Giao diện Kiosk 2 bước cho khách: chọn bàn theo khu vực, đặt món/tùy chỉnh, theo dõi tiến độ real-time & gọi thanh toán. |
| [WaiterPanel.java](src/com/cafeflow/client/ui/WaiterPanel.java) | 750 | Phân hệ Phục vụ: sơ đồ bàn, mở/dọn bàn, gọi món, giao món, hủy món Mới, mở khóa/đổi QR, chuyển/gộp bàn, nút **Test gửi trùng mã**. |
| [BaristaPanel.java](src/com/cafeflow/client/ui/BaristaPanel.java) | 219 | Phân hệ Pha chế: hàng chờ FIFO kèm tùy chỉnh/ghi chú, chuyển `Mới → Đang pha chế → Sẵn sàng`. |
| [CashierPanel.java](src/com/cafeflow/client/ui/CashierPanel.java) | 967 | Phân hệ Thu ngân: tổng hợp lượt gọi, áp voucher/giảm tay, tiền mặt (tiền thừa) / VietQR, xuất hóa đơn `.txt`, chuyển/gộp & dọn bàn. |
| [ManagerPanel.java](src/com/cafeflow/client/ui/ManagerPanel.java) | 856 | Phân hệ Quản lý (Java RMI): tổng quan & biểu đồ doanh thu (Hôm nay/7 ngày/30 ngày), thực đơn, voucher & VietQR, nhân sự đa vai trò, hoàn tiền & Audit Log. |
| [NetworkInspectorPanel.java](src/com/cafeflow/client/ui/NetworkInspectorPanel.java) | 191 | Giám sát kết nối TCP, cache Idempotency, gói Multicast, nhật ký traffic & mô phỏng rớt mạng. |
| [ChartComponents.java](src/com/cafeflow/client/ui/ChartComponents.java) | 331 | Tự vẽ biểu đồ doanh thu cột/đường/theo giờ/donut/thanh Top món bằng **Java2D**. |
| [TableTransferDialog.java](src/com/cafeflow/client/ui/TableTransferDialog.java) | 170 | Hộp thoại chọn bàn đích để chuyển phiên hoặc gộp hóa đơn. |
| [VietQrPanel.java](src/com/cafeflow/client/ui/VietQrPanel.java) | 164 | Hộp hiển thị mã VietQR động đúng số tiền cần trả kèm thông tin ngân hàng/nội dung CK. |
| [MenuOptionDialog.java](src/com/cafeflow/client/ui/MenuOptionDialog.java) | 225 | Hộp chọn Size, Nhiệt độ, Mức đường, Topping và ghi chú nhanh khi thêm món. |

### 5.3. `src/com/cafeflow/common/` (43 tệp — Dùng chung Client & Server)

- **`common/protocol/` (7 tệp):** [NetworkConstants.java](src/com/cafeflow/common/protocol/NetworkConstants.java) (15), [ActionType.java](src/com/cafeflow/common/protocol/ActionType.java) (28), [PushEventType.java](src/com/cafeflow/common/protocol/PushEventType.java) (12), [RequestPacket.java](src/com/cafeflow/common/protocol/RequestPacket.java) (52), [ResponsePacket.java](src/com/cafeflow/common/protocol/ResponsePacket.java) (86), [PushEventPacket.java](src/com/cafeflow/common/protocol/PushEventPacket.java) (63), [ProtocolPayloads.java](src/com/cafeflow/common/protocol/ProtocolPayloads.java) (276 — các DTO yêu cầu/phản hồi gồm `TransferTableRequest`, `ProcessPaymentRequest`...).
- **`common/rmi/` (1 tệp):** [CafeAdminRemote.java](src/com/cafeflow/common/rmi/CafeAdminRemote.java) (42).
- **`common/util/` (7 tệp):** [QrCodeGenerator.java](src/com/cafeflow/common/util/QrCodeGenerator.java) (496), [SimpleJson.java](src/com/cafeflow/common/util/SimpleJson.java) (307), [LanAddressUtil.java](src/com/cafeflow/common/util/LanAddressUtil.java) (115), [VietQrUtil.java](src/com/cafeflow/common/util/VietQrUtil.java) (92), [FormatUtil.java](src/com/cafeflow/common/util/FormatUtil.java) (81 — format VNĐ, ngày giờ, `sha256Hex`), [PasswordUtil.java](src/com/cafeflow/common/util/PasswordUtil.java) (55), [ValidationUtil.java](src/com/cafeflow/common/util/ValidationUtil.java) (27).
- **`common/model/` (28 tệp — toàn bộ `Serializable`):**
  - *Bàn, Phiên & QR:* `CafeTable.java` (129), `TableStatus.java` (23), `TableSession.java` (119), `SessionStatus.java` (18), `ServiceCall.java` (90).
  - *Thực đơn & Tùy chỉnh:* `MenuCategory.java` (42), `MenuItem.java` (94), `MenuOptionGroup.java` (56), `MenuOption.java` (38), `SelectedOption.java` (38).
  - *Đơn hàng & Dòng món:* `Order.java` (155), `OrderStatus.java` (24), `OrderItem.java` (144), `OrderItemStatus.java` (24).
  - *Thanh toán, Giảm giá & VietQR:* `Payment.java` (186), `PaymentMethod.java` (21), `PaymentStatus.java` (16), `Voucher.java` (148), `BankAccountConfig.java` (92).
  - *Phân quyền, Hệ thống & Báo cáo:* `UserAccount.java` (113 — `transient passwordHash`), `Role.java` (23), `RequestRecord.java` (65), `AuditLogEntry.java` (64), `DashboardReport.java` (250), `NetworkMonitorSnapshot.java` (153).
  - *Gói snapshot:* `CafeDatabaseSnapshot.java` (137 — lưu đĩa), `CafeStateSnapshot.java` (119 — gửi nhân viên), `CustomerTableSnapshot.java` (74 — cô lập dữ liệu riêng 1 bàn khách).

### 5.4. `test/com/cafeflow/` (8 tệp — `41/41 PASS`)

| Tệp | Dòng | Số ca test | Nội dung kiểm chứng |
| :--- | ---: | :---: | :--- |
| [TestRunner.java](test/com/cafeflow/TestRunner.java) | 49 | — | Bộ chạy test tự viết (in `[PASS]`/`[FAIL]` và tổng kết exit code). |
| [TestAssert.java](test/com/cafeflow/TestAssert.java) | 70 | — | Các hàm assertion (`assertEquals`, `assertTrue`, `assertThrows`...). |
| [ModelAndUtilTest.java](test/com/cafeflow/ModelAndUtilTest.java) | 188 | 8 | `PasswordUtil`, `FormatUtil`, `OrderItem`/`Order`, `UserAccount` (`transient`), `QrCodeGenerator` Reed-Solomon, `SimpleJson`, `LanAddressUtil`. |
| [CafeStoreTest.java](test/com/cafeflow/CafeStoreTest.java) | 463 | 11 | RBAC đa vai trò, nhiều lượt gọi + snapshot giá, hết hàng/chặn giả giá, hủy món, Idempotency/CONFLICT, thanh toán/hoàn tiền, khách cô lập bàn, `thungan2`, khóa QR 1 thiết bị, timeout rỗi & mở khóa, `ServiceCall`. |
| [FeatureTest.java](test/com/cafeflow/FeatureTest.java) | 395 | 9 | Chuyển bàn trống, gộp hóa đơn, kiểm tra quyền/trạng thái chuyển bàn, **di chuyển `ServiceCall` chưa xử lý**, voucher/giảm tay, lưu bền vững voucher/ngân hàng, báo cáo giờ/ngày & Top món giảm dần, VietQR CRC-16, tích hợp TCP `TRANSFER_TABLE` & HTTP `/api/vietqr.svg`. |
| [PersistenceTest.java](test/com/cafeflow/PersistenceTest.java) | 109 | 3 | Lưu/đọc qua restart, xuất biên lai UTF-8, tự migration DB cũ thiếu `qrToken`. |
| [NetworkIntegrationTest.java](test/com/cafeflow/NetworkIntegrationTest.java) | 531 | 8 | Đa client TCP push & chống trùng trên wire, mất mạng reconnect `SYNC_STATE`, UDP Multicast, Java RMI phân quyền, burst 4 luồng đồng thời, khách TCP → Pha chế push, danh sách bàn công khai, HTTP QR + khóa 409 + đồng bộ TCP + Web POS. |
| [UiSmokeTest.java](test/com/cafeflow/UiSmokeTest.java) | 119 | 2 | Font tiếng Việt đủ glyph và khởi tạo sạch các Frame Swing chính. |

### 5.5. Bộ script chạy (`scripts/` — 15 tệp tách rõ HĐH)

- **Windows CMD / double-click (`win-*.bat`, CRLF):** `win-build.bat`, `win-run-server.bat`, `win-run-client.bat`, `win-run-customer.bat`, `win-run-tests.bat`.
- **Windows PowerShell (`win-*.ps1`):** `win-build.ps1` (hỗ trợ `-NoTests` và `-IncludeTests`), `win-run-server.ps1`, `win-run-client.ps1`, `win-run-customer.ps1`, `win-run-tests.ps1`.
- **macOS / Linux (`mac-*.sh`, chuẩn LF nhờ `.gitattributes`, quyền `100755`):** `mac-build.sh` (hỗ trợ `--no-tests`), `mac-run-server.sh`, `mac-run-client.sh`, `mac-run-customer.sh`, `mac-run-tests.sh`.

---

## 6. Tài khoản mẫu & Ma trận phân quyền nhanh

Mật khẩu mặc định mọi tài khoản demo: **`123456`** (băm SHA-256 + salt):

| Tài khoản | Họ tên | Vai trò (`EnumSet<Role>`) | Quyền chính |
| :--- | :--- | :--- | :--- |
| `admin` | Chủ quán / Admin | Đủ 4 vai trò | Toàn quyền mọi phân hệ |
| `quanly` | Quản lý Minh | `MANAGER` | Biểu đồ doanh thu RMI, menu, voucher, VietQR, nhân sự, hoàn tiền, Audit Log |
| `phucvu` | Phục vụ Lan | `WAITER` | Mở/dọn bàn, gọi món, giao món, hủy món `Mới`, chuyển/gộp bàn, mở khóa/đổi QR |
| `phache` | Pha chế Hùng | `BARISTA` | Hàng chờ FIFO, `Mới → Đang pha chế → Sẵn sàng` |
| `thungan` | Thu ngân Thảo | `CASHIER` | Áp voucher/giảm tay (có lý do), tiền mặt/VietQR, hóa đơn `.txt`, chuyển/gộp & dọn bàn |
| `thungan2` | Thu ngân Huy | `CASHIER` | Tài khoản thu ngân thứ 2 phục vụ đổi ca / kiểm thử |

---

## 7. 12 câu hỏi vấn đáp hay gặp khi bảo vệ cuối kỳ

1. **Chỉ dùng TCP rồi, tại sao vẫn cần chống gửi trùng (`Idempotency`)?**  
   → TCP chỉ đảm bảo không mất gói tin ở tầng giao vận. Nếu Server đã lưu đơn xong nhưng rớt mạng trước khi trả `ResponsePacket`, client gửi lại sẽ bị coi là 1 đơn mới. `requestId` + `SHA-256(payload)` giúp trả lại kết quả cũ (`duplicate = true`), không tạo đơn thứ 2.
2. **Tại sao có cả TCP `:8888` lẫn HTTP `:8080`?**  
   → App Desktop giữ kết nối TCP song công liên tục để nhận `PushEventPacket` tức thời. Điện thoại khách & Web POS dùng HTTP/1.1 thuần (đóng socket sau mỗi phản hồi — đúng mục 5.3 giáo trình) để không phải cài ứng dụng.
3. **Làm sao `CafeNetworkClient` biết gói `ResponsePacket` nào thuộc lời gọi nào khi server đẩy xen `PushEventPacket`?**  
   → Mỗi `RequestPacket` gắn `correlationId` duy nhất. `ReaderThread` đọc mọi gói: nếu là `PushEventPacket` thì giao cho listener UI; nếu là `ResponsePacket` thì lưu vào `pendingResponses` theo `correlationId` và gọi `notifyAll()` để đánh thức luồng đang `wait()`.
4. **Vì sao phải gọi `oos.reset()` trước khi ghi gói đối tượng?**  
   → `ObjectOutputStream` mặc định cache đồ thị đối tượng đã gửi; nếu không gọi `reset()`, lần gửi sau cùng tham chiếu sẽ chỉ gửi con trỏ cũ làm UI không thấy trạng thái mới.
5. **Tại sao trường `passwordHash` trong `UserAccount` đánh dấu `transient`?**  
   → Để khi tuần tự hóa gửi qua socket TCP/RMI, JVM bỏ qua trường này nên mật khẩu băm không bao giờ rời khỏi Server. Riêng khi lưu xuống đĩa (`CafeDatabaseSnapshot`), Server giữ bản riêng để còn xác thực sau khi restart.
6. **Tại sao `MulticastBroadcaster` đặt `TTL = 1`?**  
   → Để gói UDP Multicast (`239.255.10.10:9876`) chỉ phát trong đúng mạng LAN của quán, không lan qua router sang mạng khác.
7. **Nhiều nhân viên/khách cùng bấm thao tác một lúc thì xử lý thế nào?**  
   → Mọi phương thức ghi/đọc nghiệp vụ trong `CafeStore` đều có từ khóa `synchronized`, kết hợp kiểm tra trạng thái hợp lệ (VD: không hủy món đã `SERVED`, không thanh toán 2 lần cùng 1 phiên) và khóa ghi `writeLock` trên từng socket.
8. **Khóa mã QR theo thiết bị hoạt động ra sao và chống kẹt bàn thế nào?**  
   → Bàn gắn `qrToken` ngẫu nhiên; thiết bị quét đầu tiên giữ khóa bằng `deviceId` (khác máy trả `HTTP 409 TABLE_QR_LOCKED`). Chưa đặt món & rỗi quá 5 phút tự nhả khóa; đã đặt món giữ đến khi thanh toán hoặc nhân viên bấm **Mở khóa / Đổi mã QR**.
9. **Khi khách đổi bàn mà trước đó đã bấm gọi nhân viên (`ServiceCall`), chuyện gì xảy ra?**  
   → Trong `CafeStore.transferTable()`, trước khi gọi `releaseTableQrLockInternal(source)` để nhả khóa bàn cũ, hệ thống tạo bản `ServiceCall` mới chuyển sang `tableId`/`tableCode`/`tableName` của bàn đích nên nhân viên không bị mất cảnh báo.
10. **Tại sao đổi giá món trên menu không làm sai hóa đơn cũ?**  
    → Vì mỗi `OrderItem` chụp **snapshot** `unitBasePrice`, `selectedOptions`, `unitFinalPrice`, `lineTotal` ngay tại thời điểm đặt đơn.
11. **Nếu mất điện đột ngột khi Server đang lưu file `cafeflow.dat` thì có hỏng dữ liệu không?**  
    → `PersistenceManager.save()` ghi toàn bộ vào `cafeflow.dat.tmp` trước rồi mới đổi tên nguyên tử (`StandardCopyOption.ATOMIC_MOVE`) sang `cafeflow.dat`.
12. **Điểm khác nhau giữa TCP Socket, UDP Multicast và Java RMI trong đồ án?**  
    → TCP Socket (`:8888`): giao tiếp tin cậy 1-1 giữ kết nối để gửi lệnh và đẩy push real-time; UDP Multicast (`:9876`): phát không kết nối 1-nhiều để tìm IP Server và phát xung thông báo trong LAN; Java RMI (`:1099`): triệu gọi hàm từ xa hướng đối tượng cho nghiệp vụ Quản lý (báo cáo, menu, voucher, VietQR, nhân sự).
