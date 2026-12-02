# CaféFlow Implementation Plan

> **For agentic workers:** Executing inline with strict TDD (`test-driven-development`) and `verification-before-completion`.

**Goal:** Build the complete, runnable, zero-dependency Java 21 **CaféFlow** Client–Server café management system strictly using networking concepts from the HUTECH *Lập Trình Mạng* textbook.

**Architecture:** Multi-threaded TCP Server (`ServerSocket` + `Thread` per client + `ObjectOutputStream`/`ObjectInputStream` + `oos.reset()`), UDP Multicast (`239.255.10.10:9876`) for LAN discovery & event pulses, Java RMI (`LocateRegistry` :1099) for Manager reporting & admin, `synchronized` `CafeStore` with idempotency (`RequestRecord`), `ObjectOutputStream` disk persistence, and a custom warm-toned Java Swing UI.

**Tech Stack:** Java 21 SE (`java.net`, `java.io`, `java.rmi`, `javax.swing`, `java.security`), zero external JARs.

**Spec:** `docs/superpowers/specs/2026-12-02-cafeflow-design.md`

---

### Task 1: Build/Run Scripts & Test Harness
- Create `scripts/build.ps1`, `scripts/build.bat`, `scripts/run-tests.ps1`, `scripts/run-tests.bat`, `scripts/run-server.bat`, `scripts/run-client.bat`.
- Create `test/com/cafeflow/TestRunner.java` with lightweight reflection-free test registration & clear assertion helpers.

### Task 2: Common Models, Protocol & Utilities
- Write failing unit tests for `PasswordUtil`, `FormatUtil`, `Order.computeStatus()`, and `OrderItem` price snapshot calculation.
- Implement `com.cafeflow.common.model.*`, `com.cafeflow.common.protocol.*`, `com.cafeflow.common.rmi.CafeAdminRemote`, and `com.cafeflow.common.util.*`.

### Task 3: Thread-Safe `CafeStore` & `PersistenceManager`
- Write failing tests (`CafeStoreTest`, `PersistenceTest`) covering:
  - Authentication, salted SHA-256 verification, RBAC enforcement across all 4 roles & multi-role users.
  - Table lifecycle (`AVAILABLE → SERVING → WAITING_PAYMENT → CLEANING → AVAILABLE`) & multi-round ordering inside `TableSession`.
  - Price snapshot immutability when menu prices change; out-of-stock rejection.
  - State transition guards (`NEW → IN_PROGRESS → READY → SERVED`) & cancellation rules (`WAITER` vs `MANAGER` with mandatory reason).
  - Idempotency (`RequestRecord`: duplicate same payload returns cached `duplicate=true`; same ID different payload fails with conflict).
  - Payment (`CASH` change calculation & insufficient cash validation, `BANK_TRANSFER`, `REFUNDED` by manager only, exclusion of unpaid/refunded orders from revenue reports).
  - Persistence save/reload via `ObjectOutputStream`/`ObjectInputStream` & UTF-8 receipt export via `PrintWriter`.
- Implement `SeedData`, `PersistenceManager`, and `CafeStore`.

### Task 4: Network Layer (TCP + Multicast + Java RMI)
- Write failing `NetworkIntegrationTest` verifying:
  - Real `TcpServerEngine` + multiple concurrent `CafeNetworkClient` instances (`Socket`/`ServerSocket`).
  - Simultaneous multi-client push notifications (Waiter submits order -> Barista receives push event; Barista marks `READY` -> Waiter receives push event).
  - Wire-level idempotency (sending duplicate `RequestPacket` over `Socket` produces only 1 order).
  - Disconnect & reconnect + `SYNC_STATE` recovery.
  - UDP Multicast server discovery beacon (`MulticastSocket`).
  - Java RMI (`LocateRegistry` + `Naming.lookup`) remote report, menu toggle, and audit log calls + RBAC enforcement.
- Implement `TcpServerEngine`, `ClientHandlerThread`, `MulticastBroadcaster`, `CafeAdminRemoteImpl`, `CafeNetworkClient`, `MulticastDiscoveryClient`, `CafeRmiClient`.

### Task 5: Server Monitor GUI & Client POS Swing UI
- Build `CafeTheme`, `ServerMonitorFrame`, `CafeServerApp` (with `--nogui` support), `LoginFrame`, `MainAppFrame`, `WaiterPanel`, `BaristaPanel`, `CashierPanel`, `ManagerPanel`, `NetworkInspectorPanel`.
- Include built-in defense demo controls ("Tìm Server LAN (Multicast)", "Test gửi trùng mã Request ID", live TCP/Multicast/RMI monitor).

### Task 6: Full Verification, `README.md`, and Final Review
- Run complete build + full automated test suite + live headless Server & Client smoke verification.
- Write comprehensive `README.md` with setup instructions and a chapter-by-chapter mapping (Bài 1–Bài 9) for final defense.
