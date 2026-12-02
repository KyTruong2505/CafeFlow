# CaféFlow — Thiết kế Hệ thống Quản lý & Gọi món Quán Cà phê (Lập trình Mạng Java)

## 1. Mục tiêu & Ràng buộc
- **Mục tiêu:** Xây dựng hệ thống **CaféFlow** hoàn chỉnh (Client–Server) phục vụ quy trình quán cà phê:
  `Chọn bàn → Xem thực đơn → Tạo đơn / Gọi thêm món → Pha chế → Giao món → Thanh toán → Đóng bàn / Chờ dọn → Báo cáo`.
- **Ràng buộc học phần Lập trình Mạng (HUTECH — TS. Văn Thiên Hoàng):** Toàn bộ phần mạng chỉ sử dụng đúng các kỹ thuật trong giáo trình (Bài 1–Bài 9), không dùng thư viện mạng/web bên ngoài:
  - **Bài 1 & 4:** Mô hình Client–Server, TCP vs. UDP, IP/Port, `InetAddress` (`getLocalHost`, `getByName`, `isReachable`).
  - **Bài 2:** Luồng `InputStream`/`OutputStream`, `BufferedInputStream`/`BufferedOutputStream`, `FileInputStream`/`FileOutputStream`, `PrintWriter`, `OutputStreamWriter`.
  - **Bài 3:** Đa tuyến (`Thread`, `Runnable`), đồng bộ (`synchronized`), giao tiếp giữa các tuyến (`wait()`, `notifyAll()`, `sleep()`, `interrupt()`).
  - **Bài 5 & 6:** TCP `ServerSocket` & `Socket`, Server tương tranh (mỗi client một `Thread`), tuần tự hóa đối tượng (`Serializable`, `transient`, `ObjectInputStream`, `ObjectOutputStream`, `reset()`).
  - **Bài 7 & 8:** UDP `DatagramPacket`, `DatagramSocket`, `MulticastSocket` (`239.255.10.10:9876`, `joinGroup`, `leaveGroup`, `setTimeToLive(1)`) cho LAN Server Discovery Beacon & phát xung thông báo 1-nhiều.
  - **Bài 9:** Java RMI (`Remote`, `RemoteException`, `UnicastRemoteObject`, `LocateRegistry`, `Naming`) cho phân hệ Quản trị & Báo cáo từ xa.

## 2. Kiến trúc tổng thể
```
+-------------------------------------------------------------------+
|                      CaféFlow Clients (Swing)                     |
|  [Phục vụ]      [Pha chế]      [Thu ngân]      [Quản lý]          |
|    |               |               |               |              |
|    +--- TCP Socket + Serializable (Bài 5, 6) ------+              |
|    +--- MulticastSocket 239.255.10.10:9876 (Bài 8) +              |
|    +--- Java RMI rmi://host:1099/CafeAdminService (Bài 9) --------+
+-------------------------------------------------------------------+
                                 |
                                 v
+-------------------------------------------------------------------+
|                      CaféFlow Server (Java 21)                    |
|  - TcpServerEngine (ServerSocket :8888, ClientHandlerThread)      |
|  - MulticastBroadcaster (MulticastSocket 239.255.10.10:9876)      |
|  - CafeAdminRemoteImpl (UnicastRemoteObject + Registry :1099)     |
|  - CafeStore (synchronized in-memory state + Idempotency + RBAC)  |
|  - PersistenceManager (ObjectOutputStream + PrintWriter UTF-8)    |
|  - ServerMonitorFrame (GUI giám sát kết nối, thread, log mạng)    |
+-------------------------------------------------------------------+
```

### Quy ước giao thức & đồng bộ
1. **TCP Packet Framing bằng Object Serialization:**
   - Cả Server và Client khởi tạo `ObjectOutputStream` + `flush()` trước khi tạo `ObjectInputStream` để tránh deadlock bắt tay luồng.
   - Sau mỗi lần ghi gói chứa dữ liệu biến đổi (`CafeStateSnapshot`, `ResponsePacket`), gọi `oos.reset()` để client luôn nhận trạng thái mới nhất, không bị cache tham chiếu cũ.
   - Client có 1 luồng `ReaderThread` duy nhất đọc `ResponsePacket` (đánh thức luồng gọi đang `wait()` qua `correlationId` + `notifyAll()`) và `PushEventPacket` (đẩy ngay lên UI via `SwingUtilities.invokeLater`).
2. **Idempotency (Chống gửi trùng):**
   - Mỗi yêu cầu ghi (`CREATE_ORDER`, `PROCESS_PAYMENT`, `OPEN_TABLE`, ...) mang `requestId` duy nhất (`UUID`) và được kiểm tra bên trong khối `synchronized` của `CafeStore`.
   - Cùng `requestId` + cùng `payloadHash` → trả về kết quả đã lưu kèm cờ `duplicate = true`, không tạo đơn/hóa đơn thứ 2.
   - Cùng `requestId` + khác `payloadHash` → trả về lỗi xung đột (`CONFLICT`).
3. **Mất mạng & Đồng bộ lại:**
   - Client tự phát hiện ngắt kết nối TCP, thử kết nối lại định kỳ, và gửi `SYNC_STATE` (kèm `authToken`) ngay khi kết nối lại để nhận `CafeStateSnapshot` đầy đủ.
4. **Dữ liệu bền vững:**
   - Lưu `CafeDatabaseSnapshot` bằng `ObjectOutputStream` qua tệp tạm `cafeflow.dat.tmp` rồi đổi tên thay thế `cafeflow.dat`.
   - Xuất hóa đơn thanh toán và nhật ký kiểm toán bằng `PrintWriter` + `OutputStreamWriter(..., UTF_8)`.

## 3. Mô hình dữ liệu & Nghiệp vụ
- **Người dùng & Quyền (`Role`):** `MANAGER`, `WAITER`, `BARISTA`, `CASHIER`. Mỗi `UserAccount` hỗ trợ `EnumSet<Role>` (kiêm nhiều vai trò). Mật khẩu băm `SHA-256` kèm salt (`transient`/ẩn khi gửi DTO về client).
- **Bàn & Phiên (`CafeTable`, `TableSession`):**
  - Bàn có 4 trạng thái: `AVAILABLE`, `SERVING`, `WAITING_PAYMENT`, `CLEANING`.
  - Mở bàn tạo `TableSession` (`OPEN`). Khách gọi thêm tạo `Order` mới (lượt 2, 3...) gắn vào cùng `TableSession`.
  - Thu ngân thanh toán `TableSession` (`CASH` hoặc `BANK_TRANSFER`, tính tiền thừa), xuất hóa đơn, chuyển bàn sang `CLEANING` hoặc `AVAILABLE`. Hoàn tiền/hủy hóa đơn chỉ dành cho `MANAGER` và bắt buộc có lý do.
- **Thực đơn & Tùy chỉnh (`MenuCategory`, `MenuItem`, `MenuOptionGroup`, `MenuOption`):**
  - Tùy chỉnh hỗ trợ cộng giá theo Size/Topping (`extraPrice`).
  - `OrderItem` snapshot cả giá gốc, các option đã chọn, đơn giá cuối và thành tiền tại thời điểm đặt.
- **Trạng thái món & đơn (`OrderItemStatus`):**
  - `NEW → IN_PROGRESS → READY → SERVED` (hoặc `CANCELLED`).
  - Hủy món `NEW`: `WAITER` hoặc `MANAGER`. Hủy món `IN_PROGRESS`/`READY`: chỉ `MANAGER`, bắt buộc nhập lý do.
  - Trạng thái `Order` tự tổng hợp từ danh sách `OrderItem`.
- **Báo cáo (`DashboardReport` qua Java RMI):**
  - Chỉ tính doanh thu từ các `Payment` có trạng thái `PAID` (loại trừ `REFUNDED` và đơn đang phục vụ).
  - Thống kê theo khoảng ngày: tổng doanh thu, số hóa đơn, tiền mặt vs. chuyển khoản, top món bán chạy, danh sách món/đơn hủy kèm lý do, `AuditLogEntry`.
