# CaféFlow — Hệ thống Quản lý & Gọi món Quán Cà phê (Java Lập trình Mạng)

**CaféFlow** là hệ thống Client–Server quản lý quy trình phục vụ tại quán cà phê:
`Mở bàn → Chọn món & Tùy chỉnh → Chuyển đơn đến Pha chế → Giao món → Thanh toán & Xuất hóa đơn → Đóng/Dọn bàn → Báo cáo Doanh thu`.

Toàn bộ phần lập trình mạng trong dự án được thiết kế và cài đặt **100% dựa trên giáo trình *Lập trình Mạng* (TS. Văn Thiên Hoàng — HUTECH, Bài 1–Bài 9)** và chạy thuần **Java 21 SE** (không phụ thuộc thư viện bên ngoài).

---

## 1. Cách chạy nhanh trên Windows

Yêu cầu: **JDK 17 / JDK 21** (`java` và `javac` có sẵn trên `PATH`).

### Chạy kiểm thử tự động (Unit + Integration + Network + UI)
```powershell
.\scripts\run-tests.bat
```
*(hoặc bằng PowerShell: `.\scripts\run-tests.ps1`)*

### Chạy ứng dụng để demo / bảo vệ
1. **Khởi động Server trên Laptop** (mở trung tâm quản lý Mã QR 12 bàn, cổng Web HTTP `8080`, TCP `8888`, Multicast `9876`, RMI `1099`):
   ```powershell
   .\scripts\run-server.bat
   ```
   *(Tùy chọn dòng lệnh: `.\scripts\run-server.ps1 --http-port=8080 --domain=https://order.tenquan.vn` hoặc `--nogui`)*
2. **Khách hàng quét mã QR riêng của từng bàn trên điện thoại**:
   - Ngay trên cửa sổ **CaféFlow Server** (tab **Mã QR 12 Bàn & Tên miền**), mỗi bàn `B01`..`B12` có một mã QR độc lập gắn khóa riêng (`/q/B01?k=<qrToken>`).
   - Có thể quét trực tiếp từ màn hình laptop bằng điện thoại cùng Wi-Fi, bấm **Trang In 12 Mã QR** (`/qr-sheet`) để in thẻ để bàn A4, hoặc nhập **tên miền riêng** rồi bấm **Áp dụng cho 12 QR**.
   - **Khóa độc quyền thiết bị:** Bàn nào đang có khách quét gọi món sẽ tự khóa cho đúng thiết bị đó, chặn điện thoại khác quét trùng. Nếu chưa gọi món và không tương tác sau 5 phút sẽ tự nhả khóa; khi đã gọi món sẽ giữ khóa đến lúc thanh toán/đóng bàn (nhân viên có nút **Mở khóa QR / Đổi mã QR** nếu khách cần đổi máy).
3. **Nhân viên & Quản lý đăng nhập trên Laptop hoặc Thiết bị khác**:
   - **Từ điện thoại / iPad / máy tính khác trên trình duyệt Web:** mở `http://<IP-LAN-hoặc-tên-miền>:8080/staff` để dùng Web POS đa thiết bị.
   - **Từ App Desktop trên laptop (hoặc máy tính khác có JDK):** bấm `App Nhân viên` trên Server hoặc chạy:
     ```powershell
     .\scripts\run-client.bat
     ```
4. **App Khách tự đặt món dạng Kiosk Desktop (`CafeCustomerApp`)** (tùy chọn khi dùng màn hình đặt tại bàn):
   ```powershell
   .\scripts\run-customer.bat
   ```

---

## 2. Tài khoản mẫu & Phân quyền (App Nhân viên)

Mật khẩu mặc định cho tất cả tài khoản demo là **`123456`** (được băm bằng SHA-256 + salt, không lưu chữ thường):

| Tên đăng nhập | Họ tên | Vai trò được cấp |
| :--- | :--- | :--- |
| `admin` | Chủ quán / Admin | Đủ 4 vai trò (`Quản lý`, `Phục vụ`, `Pha chế`, `Thu ngân`) |
| `phucvu` | Phục vụ Lan | `Phục vụ` (Mở bàn, tạo đơn/gọi thêm lượt mới, giao món, hủy món `Mới`, yêu cầu TT, dọn bàn) |
| `phache` | Pha chế Hùng | `Pha chế` (Hàng chờ FIFO, nhận pha `Đang pha chế` → `Sẵn sàng`) |
| `thungan` | Thu ngân Thảo | `Thu ngân` (Tính tiền, tiền mặt/chuyển khoản, tính tiền thừa, xuất hóa đơn `.txt`, dọn bàn) |
| `thungan2` | Thu ngân Huy | `Thu ngân` (Tài khoản thu ngân thứ 2 phục vụ đổi ca / kiểm thử) |
| `quanly` | Quản lý Minh | `Quản lý` (Báo cáo doanh thu, Top món, Món hủy, Thực đơn, Nhân viên đa vai trò, Hoàn tiền, Audit Log) |

---

## 3. Đối chiếu nội dung Giáo trình Lập trình Mạng (Phục vụ Bảo vệ Cuối kỳ)

| Bài trong giáo trình | Kiến thức áp dụng trong CaféFlow | Tệp cài đặt chính |
| :--- | :--- | :--- |
| **Bài 1. Tổng quan Lập trình Mạng** | Mô hình Client–Server; phân biệt TCP (tin cậy cho đơn hàng/thanh toán) vs. UDP (nhanh, 1-nhiều cho discovery/thông báo); địa chỉ IP nội bộ & cổng người dùng (`8888` TCP, `9876` Multicast, `1099` RMI). | [NetworkConstants.java](src/com/cafeflow/common/protocol/NetworkConstants.java) |
| **Bài 2. Quản lý luồng nhập xuất (`java.io`)** | `BufferedInputStream`/`BufferedOutputStream`, `FileInputStream`/`FileOutputStream` lưu dữ liệu bền vững; `PrintWriter` + `OutputStreamWriter` (UTF-8) xuất hóa đơn ra `data/receipts/*.txt` và ghi log `data/server-audit.log`. | [PersistenceManager.java](src/com/cafeflow/server/PersistenceManager.java) |
| **Bài 3. Lập trình đa tuyến** | `Thread` riêng cho từng client; từ khóa `synchronized` trên `CafeStore` và luồng ghi socket để tránh ghi đè đồng thời; `wait()` / `notifyAll()` khớp phản hồi theo `correlationId`; `sleep()` / `interrupt()` cho vòng lặp kết nối lại & beacon. | [CafeStore.java](src/com/cafeflow/server/CafeStore.java), [CafeNetworkClient.java](src/com/cafeflow/client/net/CafeNetworkClient.java) |
| **Bài 4. Quản lý địa chỉ kết nối mạng** | `InetAddress`, `NetworkInterface` tự nhận diện đúng IPv4 Wi-Fi LAN của laptop; `URL` và `URLConnection` định vị tài nguyên và kiểm thử giao tiếp HTTP. | [LanAddressUtil.java](src/com/cafeflow/common/util/LanAddressUtil.java), [CafeServerApp.java](src/com/cafeflow/server/CafeServerApp.java) |
| **Bài 5. Socket cho giao thức TCP** | Hai `ServerSocket` đa tuyến chạy song song: `TcpServerEngine` (kết nối song công liên tục cho Desktop) và `HttpSocketServer` (giao thức HTTP đóng kết nối sau mỗi yêu cầu phục vụ điện thoại quét QR & Web POS, đúng mô tả mục 5.3 trang 53 giáo trình). | [TcpServerEngine.java](src/com/cafeflow/server/TcpServerEngine.java), [HttpSocketServer.java](src/com/cafeflow/server/HttpSocketServer.java) |
| **Bài 6. Đa tiến trình & Tuần tự hóa đối tượng** | Concurrent Server tạo `ClientHandlerThread` cho mỗi kết nối; truyền gói `RequestPacket`/`ResponsePacket`/`PushEventPacket` qua `ObjectOutputStream`/`ObjectInputStream`; dùng `transient` và `oos.reset()` để cập nhật trạng thái mới nhất; lưu đối tượng xuống đĩa (persistence). | [ClientHandlerThread.java](src/com/cafeflow/server/ClientHandlerThread.java), [RequestPacket.java](src/com/cafeflow/common/protocol/RequestPacket.java) |
| **Bài 7 & 8. UDP & Lập trình Multicast** | `DatagramPacket`, `MulticastSocket`, `joinGroup()`, `leaveGroup()`, `setTimeToLive(1)` trên dải địa chỉ quản trị `239.255.10.10:9876` để tự tìm Server trong LAN và phát xung thông báo 1-nhiều. | [MulticastBroadcaster.java](src/com/cafeflow/server/MulticastBroadcaster.java), [MulticastDiscoveryClient.java](src/com/cafeflow/client/net/MulticastDiscoveryClient.java) |
| **Bài 9. Phân tán đối tượng bằng Java RMI** | Giao diện `CafeAdminRemote extends Remote`, lớp cài đặt `CafeAdminRemoteImpl extends UnicastRemoteObject`, nhúng `LocateRegistry.createRegistry(1099)` + `Naming.rebind(...)` và `Naming.lookup(...)` cho phân hệ Quản lý & Báo cáo từ xa. | [CafeAdminRemote.java](src/com/cafeflow/common/rmi/CafeAdminRemote.java), [CafeAdminRemoteImpl.java](src/com/cafeflow/server/CafeAdminRemoteImpl.java), [CafeRmiClient.java](src/com/cafeflow/client/net/CafeRmiClient.java) |

---

## 4. Kịch bản Demo khi Bảo vệ

1. **Khởi động Server (`run-server.bat`)**: Cho giảng viên xem cửa sổ *CaféFlow Server Engine* hiển thị IP LAN (`InetAddress`), cổng TCP `8888`, Multicast `239.255.10.10:9876`, và RMI `1099`.
2. **Mở App Nhân viên & App Khách hàng riêng biệt**:
   - App Nhân viên (`phucvu`, `phache`, `thungan` / `thungan2`) qua `+ Mở App Nhân viên` (có thể vào `Cấu hình mạng` → **"Tìm Server LAN (Multicast)"** để tự điền IP/Port).
   - App Khách hàng (`run-customer.bat` hoặc `+ Mở App Khách đặt món` trên Server): giao diện riêng hoàn toàn cho khách tự chọn bàn ngồi (VD: `B01`), xem thực đơn dạng thẻ trực quan và gọi món không cần đăng nhập.
3. **Phối hợp thời gian thực đa tuyến TCP (bao gồm Khách tự đặt món)**:
   - Khách tại bàn `B01` chọn món + tùy chỉnh Size/Đá/Đường/Topping → bấm **Gửi đơn gọi món**.
   - `phache` thấy món mới xuất hiện ngay lập tức (nhờ `PushEventPacket`), bấm **Bắt đầu pha chế → Hoàn tất (Sẵn sàng)**; màn hình Khách và Phục vụ cùng cập nhật trạng thái tức thì.
   - Khách có thể gọi thêm món ở lượt kế tiếp rồi bấm **Gọi nhân viên thanh toán**; `thungan` hoặc `thungan2` thu tiền và xuất hóa đơn.
   - Để trình diễn **Idempotency (chống gửi trùng)** cho giảng viên, tab **Phục vụ** vẫn có sẵn nút **`Test gửi trùng mã`** và `ServerMonitorFrame` hiển thị log `IDEMPOTENCY`.
4. **Kiểm tra mất mạng & đồng bộ lại**: Bấm **Mô phỏng rớt mạng** trên 1 client, thao tác từ client khác, rồi bấm **Kết nối lại ngay** → Client tự khôi phục phiên và kéo lại snapshot mới nhất.
5. **Thanh toán & Báo cáo Java RMI**:
   - `thungan` thu tiền mặt (tính tiền thừa) và mở **Xem / In hóa đơn** (đã lưu file UTF-8 tại `data/receipts/`).
   - Đăng nhập `quanly` (hoặc `admin`) vào tab **Quản lý (Java RMI)** để xem doanh thu thực nhận (không tính bàn chưa thanh toán), Top món bán chạy, đổi trạng thái Còn/Hết món (đẩy real-time sang Phục vụ), và xem `AuditLog`.
6. **Kiểm tra bền vững dữ liệu**: Tắt Server và bật lại → Toàn bộ bàn, đơn hàng, hóa đơn và lịch sử vẫn còn nguyên.
