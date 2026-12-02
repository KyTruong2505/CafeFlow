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
1. **Khởi động Server** (mở giao diện Giám sát Mạng của Server):
   ```powershell
   .\scripts\run-server.bat
   ```
   *(Có thể chạy chế độ terminal không GUI: `.\scripts\run-server.ps1 --nogui`)*
2. **Mở một hoặc nhiều Client POS** (nhấn nút `+ Mở 1 Client POS` ngay trên cửa sổ Server, hoặc chạy):
   ```powershell
   .\scripts\run-client.bat
   ```
3. **Mở Kiosk Khách tự đặt món tại bàn** (nhấn nút `+ Mở Kiosk Khách đặt món` trên cửa sổ Server, chọn bàn ở màn hình đăng nhập, hoặc chạy):
   ```powershell
   .\scripts\run-customer.bat B01
   ```

---

## 2. Tài khoản mẫu & Phân quyền

Mật khẩu mặc định cho tất cả tài khoản demo là **`123456`** (được băm bằng SHA-256 + salt, không lưu chữ thường):

| Tên đăng nhập | Họ tên | Vai trò được cấp |
| :--- | :--- | :--- |
| `admin` | Chủ quán / Admin | Đủ 4 vai trò (`Quản lý`, `Phục vụ`, `Pha chế`, `Thu ngân`) |
| `phucvu` | Phục vụ Lan | `Phục vụ` (Mở bàn, tạo đơn/gọi thêm lượt mới, giao món, hủy món `Mới`, yêu cầu TT, dọn bàn) |
| `phache` | Pha chế Hùng | `Pha chế` (Hàng chờ FIFO, nhận pha `Đang pha chế` → `Sẵn sàng`) |
| `thungan` | Thu ngân Thảo | `Thu ngân` (Tính tiền, tiền mặt/chuyển khoản, tính tiền thừa, xuất hóa đơn `.txt`, dọn bàn) |
| `quanly` | Quản lý Minh | `Quản lý` (Báo cáo doanh thu, Top món, Món hủy, Thực đơn, Nhân viên đa vai trò, Hoàn tiền, Audit Log) |

---

## 3. Đối chiếu nội dung Giáo trình Lập trình Mạng (Phục vụ Bảo vệ Cuối kỳ)

| Bài trong giáo trình | Kiến thức áp dụng trong CaféFlow | Tệp cài đặt chính |
| :--- | :--- | :--- |
| **Bài 1. Tổng quan Lập trình Mạng** | Mô hình Client–Server; phân biệt TCP (tin cậy cho đơn hàng/thanh toán) vs. UDP (nhanh, 1-nhiều cho discovery/thông báo); địa chỉ IP nội bộ & cổng người dùng (`8888` TCP, `9876` Multicast, `1099` RMI). | [NetworkConstants.java](src/com/cafeflow/common/protocol/NetworkConstants.java) |
| **Bài 2. Quản lý luồng nhập xuất (`java.io`)** | `BufferedInputStream`/`BufferedOutputStream`, `FileInputStream`/`FileOutputStream` lưu dữ liệu bền vững; `PrintWriter` + `OutputStreamWriter` (UTF-8) xuất hóa đơn ra `data/receipts/*.txt` và ghi log `data/server-audit.log`. | [PersistenceManager.java](src/com/cafeflow/server/PersistenceManager.java) |
| **Bài 3. Lập trình đa tuyến** | `Thread` riêng cho từng client; từ khóa `synchronized` trên `CafeStore` và luồng ghi socket để tránh ghi đè đồng thời; `wait()` / `notifyAll()` khớp phản hồi theo `correlationId`; `sleep()` / `interrupt()` cho vòng lặp kết nối lại & beacon. | [CafeStore.java](src/com/cafeflow/server/CafeStore.java), [CafeNetworkClient.java](src/com/cafeflow/client/net/CafeNetworkClient.java) |
| **Bài 4. Quản lý địa chỉ kết nối mạng** | `InetAddress.getLocalHost()`, `InetAddress.getByName(host)`, `getHostAddress()`, `getHostName()`, `isReachable(timeout)` để kiểm tra host trước khi kết nối. | [CafeServerApp.java](src/com/cafeflow/server/CafeServerApp.java), [CafeNetworkClient.java](src/com/cafeflow/client/net/CafeNetworkClient.java) |
| **Bài 5. Socket cho giao thức TCP** | `ServerSocket.accept()` lắng nghe kết nối đến; `Socket`, `setTcpNoDelay(true)`, `getInputStream()`, `getOutputStream()`, `close()`. | [TcpServerEngine.java](src/com/cafeflow/server/TcpServerEngine.java), [ClientHandlerThread.java](src/com/cafeflow/server/ClientHandlerThread.java) |
| **Bài 6. Đa tiến trình & Tuần tự hóa đối tượng** | Concurrent Server tạo `ClientHandlerThread` cho mỗi kết nối; truyền gói `RequestPacket`/`ResponsePacket`/`PushEventPacket` qua `ObjectOutputStream`/`ObjectInputStream`; dùng `transient` và `oos.reset()` để cập nhật trạng thái mới nhất; lưu đối tượng xuống đĩa (persistence). | [ClientHandlerThread.java](src/com/cafeflow/server/ClientHandlerThread.java), [RequestPacket.java](src/com/cafeflow/common/protocol/RequestPacket.java) |
| **Bài 7 & 8. UDP & Lập trình Multicast** | `DatagramPacket`, `MulticastSocket`, `joinGroup()`, `leaveGroup()`, `setTimeToLive(1)` trên dải địa chỉ quản trị `239.255.10.10:9876` để tự tìm Server trong LAN và phát xung thông báo 1-nhiều. | [MulticastBroadcaster.java](src/com/cafeflow/server/MulticastBroadcaster.java), [MulticastDiscoveryClient.java](src/com/cafeflow/client/net/MulticastDiscoveryClient.java) |
| **Bài 9. Phân tán đối tượng bằng Java RMI** | Giao diện `CafeAdminRemote extends Remote`, lớp cài đặt `CafeAdminRemoteImpl extends UnicastRemoteObject`, nhúng `LocateRegistry.createRegistry(1099)` + `Naming.rebind(...)` và `Naming.lookup(...)` cho phân hệ Quản lý & Báo cáo từ xa. | [CafeAdminRemote.java](src/com/cafeflow/common/rmi/CafeAdminRemote.java), [CafeAdminRemoteImpl.java](src/com/cafeflow/server/CafeAdminRemoteImpl.java), [CafeRmiClient.java](src/com/cafeflow/client/net/CafeRmiClient.java) |

---

## 4. Kịch bản Demo khi Bảo vệ

1. **Khởi động Server (`run-server.bat`)**: Cho giảng viên xem cửa sổ *CaféFlow Server Engine* hiển thị IP LAN (`InetAddress`), cổng TCP `8888`, Multicast `239.255.10.10:9876`, và RMI `1099`.
2. **Mở Client POS & Kiosk Khách tự đặt món**:
   - Mở `phucvu`, `phache`, `thungan` qua `+ Mở 1 Client POS` (ở màn hình đăng nhập có thể bấm **"Tìm Server LAN (UDP Multicast)"** để tự điền IP/Port từ gói beacon Multicast).
   - Mở thêm **Kiosk Khách tự đặt món** cho `B01` (nút **`+ Mở Kiosk Khách đặt món`** trên Server hoặc chọn `B01` → **`Khách tự đặt món tại bàn`** ở màn hình đăng nhập).
3. **Phối hợp thời gian thực đa tuyến TCP (bao gồm Khách tự đặt món)**:
   - Khách tại bàn `B01` tự chọn món + Size/Topping/Ghi chú → bấm **Đặt món ngay** (hoặc `phucvu` tạo đơn).
   - Bấm **"Test gửi trùng mã"** ngay bên cạnh: Server trả về `duplicate = true` và `ServerMonitorFrame` log `IDEMPOTENCY`, chỉ có **1 đơn duy nhất** được tạo.
   - `phache` thấy món mới xuất hiện ngay lập tức (nhờ `PushEventPacket`), bấm **Bắt đầu pha chế → Hoàn tất (Sẵn sàng)**; màn hình Khách và Phục vụ cùng cập nhật trạng thái tức thì.
   - Khách (hoặc `phucvu`) có thể gọi thêm **Lượt #2** cho cùng Bàn 01 (giữ nguyên Lượt #1), sau đó bấm **Gọi nhân viên / Yêu cầu thanh toán**.
4. **Kiểm tra mất mạng & đồng bộ lại**: Bấm **Mô phỏng rớt mạng** trên 1 client, thao tác từ client khác, rồi bấm **Kết nối lại ngay** → Client tự khôi phục phiên và kéo lại snapshot mới nhất.
5. **Thanh toán & Báo cáo Java RMI**:
   - `thungan` thu tiền mặt (tính tiền thừa) và mở **Xem / In hóa đơn** (đã lưu file UTF-8 tại `data/receipts/`).
   - Đăng nhập `quanly` (hoặc `admin`) vào tab **Quản lý (Java RMI)** để xem doanh thu thực nhận (không tính bàn chưa thanh toán), Top món bán chạy, đổi trạng thái Còn/Hết món (đẩy real-time sang Phục vụ), và xem `AuditLog`.
6. **Kiểm tra bền vững dữ liệu**: Tắt Server và bật lại → Toàn bộ bàn, đơn hàng, hóa đơn và lịch sử vẫn còn nguyên.
