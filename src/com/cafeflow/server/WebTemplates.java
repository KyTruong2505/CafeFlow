package com.cafeflow.server;

import com.cafeflow.common.model.CafeTable;
import com.cafeflow.common.util.QrCodeGenerator;
import com.cafeflow.common.util.SimpleJson;

import java.util.List;

/**
 * Giao diện Web tối giản, sát thực tế quán cà phê hiện đại:
 * 1) Trang Khách quét QR đặt món tại bàn (Mobile-first Specialty Coffee Menu)
 * 2) Trang Web POS đa thiết bị cho Nhân viên & Quản lý (Phục vụ, Pha chế, Thu ngân, Admin)
 * 3) Trang In thẻ QR để bàn (12 bàn A4 / Standee)
 */
public final class WebTemplates {
    private WebTemplates() {
    }

    private static final String SHARED_BASE_CSS = """
            :root {
              --bg: #F7F6F3;
              --surface: #FFFFFF;
              --surface-2: #EFECE6;
              --border: #E5E1D8;
              --ink: #1C1917;
              --muted: #78716C;
              --accent: #8C4A27;
              --accent-hover: #733B1E;
              --accent-soft: #F7EFEA;
              --ok-fg: #166534; --ok-bg: #DCFCE7;
              --warn-fg: #B45309; --warn-bg: #FEF3C7;
              --info-fg: #1D4ED8; --info-bg: #DBEAFE;
              --err-fg: #B91C1C; --err-bg: #FEE2E2;
            }
            * { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
            html, body {
              margin: 0; padding: 0;
              background: var(--bg); color: var(--ink);
              font-family: 'Segoe UI', -apple-system, BlinkMacSystemFont, Roboto, Helvetica, Arial, sans-serif;
              font-size: 15px; line-height: 1.45;
              -webkit-font-smoothing: antialiased;
            }
            .num { font-variant-numeric: tabular-nums; }
            button, input, select, textarea { font: inherit; color: inherit; }
            button { cursor: pointer; border: none; background: none; }
            .btn {
              display: inline-flex; align-items: center; justify-content: center; gap: 8px;
              min-height: 42px; padding: 0 16px; border-radius: 10px;
              font-weight: 600; font-size: 14px; transition: background .15s, opacity .15s;
            }
            .btn:disabled { opacity: .48; cursor: not-allowed; }
            .btn-primary { background: var(--accent); color: #FFF; }
            .btn-primary:hover:not(:disabled) { background: var(--accent-hover); }
            .btn-secondary { background: var(--surface); color: var(--ink); border: 1px solid var(--border); }
            .btn-secondary:hover:not(:disabled) { background: var(--surface-2); }
            .btn-subtle { background: var(--surface-2); color: var(--ink); }
            .btn-ok { background: var(--ok-fg); color: #FFF; }
            .btn-danger { background: var(--err-bg); color: var(--err-fg); }
            .badge {
              display: inline-flex; align-items: center; gap: 5px;
              padding: 3px 9px; border-radius: 999px;
              font-size: 12px; font-weight: 600; white-space: nowrap;
            }
            .b-ok { background: var(--ok-bg); color: var(--ok-fg); }
            .b-warn { background: var(--warn-bg); color: var(--warn-fg); }
            .b-info { background: var(--info-bg); color: var(--info-fg); }
            .b-err { background: var(--err-bg); color: var(--err-fg); }
            .b-neutral { background: var(--surface-2); color: var(--muted); }
            .input {
              width: 100%; min-height: 42px; padding: 9px 12px;
              border: 1px solid var(--border); border-radius: 10px; background: var(--surface);
              outline: none;
            }
            .input:focus { border-color: var(--accent); }
            .toast {
              position: fixed; left: 50%; bottom: 88px; transform: translateX(-50%);
              background: #1C1917; color: #FFF; padding: 10px 16px; border-radius: 10px;
              font-size: 13.5px; font-weight: 500; z-index: 200; max-width: 90vw;
              box-shadow: 0 8px 24px rgba(0,0,0,.18); display: none;
            }
            """;

    public static String landingPage(String publicBaseUrl) {
        return """
                <!DOCTYPE html>
                <html lang="vi">
                <head>
                  <meta charset="UTF-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1">
                  <title>CaféFlow — Gọi món tại bàn</title>
                  <style>
                """ + SHARED_BASE_CSS + """
                    .wrap { max-width: 460px; margin: 48px auto; padding: 0 20px; }
                    .card {
                      background: var(--surface); border: 1px solid var(--border);
                      border-radius: 16px; padding: 28px 24px;
                    }
                    .brand { font-size: 22px; font-weight: 700; letter-spacing: -0.02em; margin: 0 0 6px; }
                    .sub { color: var(--muted); margin: 0 0 20px; font-size: 14.5px; }
                    .guide {
                      background: var(--bg); border: 1px solid var(--border);
                      border-radius: 12px; padding: 16px; margin-bottom: 20px; font-size: 14px;
                    }
                    .guide p { margin: 0 0 8px; }
                    .guide p:last-child { margin-bottom: 0; color: var(--muted); font-size: 13px; }
                  </style>
                </head>
                <body>
                  <div class="wrap">
                    <div class="card">
                      <h1 class="brand">CaféFlow</h1>
                      <p class="sub">Hệ thống gọi món tại bàn & vận hành quán cà phê</p>
                      <div class="guide">
                        <p><strong>Dành cho Quý khách tại quán</strong></p>
                        <p>Vui lòng dùng camera điện thoại quét <strong>mã QR đặt trên bàn đang ngồi</strong> để mở thực đơn và gọi món trực tiếp.</p>
                        <p>Mỗi bàn có một mã QR riêng và tự động khóa cho thiết bị đang gọi món để tránh đặt nhầm.</p>
                      </div>
                      <a href="/staff" class="btn btn-secondary" style="width:100%;text-decoration:none;">
                        Đăng nhập Nhân viên / Quản lý
                      </a>
                    </div>
                  </div>
                </body>
                </html>
                """;
    }

    public static String printableQrSheetPage(List<CafeTable> tables, String baseUrl) {
        StringBuilder cards = new StringBuilder();
        for (CafeTable t : tables) {
            String url = baseUrl + "/q/" + t.getCode() + "?k=" + t.getQrToken();
            String svg = QrCodeGenerator.toSvg(url, 3);
            cards.append("<div class=\"qr-card\">")
                    .append("<div class=\"shop\">CaféFlow Coffee</div>")
                    .append("<div class=\"t-name\">").append(escapeHtml(t.getName())).append("</div>")
                    .append("<div class=\"t-meta\">").append(escapeHtml(t.getArea()))
                    .append(" · ").append(t.getSeats()).append(" chỗ</div>")
                    .append("<div class=\"qr-box\">").append(svg).append("</div>")
                    .append("<div class=\"scan-cta\">Quét mã để xem menu & gọi món</div>")
                    .append("<a class=\"qr-link\" href=\"").append(escapeHtml(url)).append("\" target=\"_blank\">")
                    .append(escapeHtml(url)).append("</a>")
                    .append("</div>");
        }

        return """
                <!DOCTYPE html>
                <html lang="vi">
                <head>
                  <meta charset="UTF-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1">
                  <title>CaféFlow — Bảng Mã QR 12 Bàn</title>
                  <style>
                """ + SHARED_BASE_CSS + """
                    .top-bar {
                      max-width: 1080px; margin: 20px auto 16px; padding: 0 20px;
                      display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap;
                    }
                    .grid {
                      max-width: 1080px; margin: 0 auto 40px; padding: 0 20px;
                      display: grid; grid-template-columns: repeat(auto-fill, minmax(230px, 1fr)); gap: 16px;
                    }
                    .qr-card {
                      background: #FFF; border: 1px solid var(--border); border-radius: 14px;
                      padding: 18px 16px; text-align: center; break-inside: avoid;
                    }
                    .shop { font-size: 12px; font-weight: 600; color: var(--accent); margin-bottom: 2px; }
                    .t-name { font-size: 20px; font-weight: 700; margin-bottom: 2px; }
                    .t-meta { font-size: 12.5px; color: var(--muted); margin-bottom: 10px; }
                    .qr-box { width: 168px; height: 168px; margin: 0 auto 10px; }
                    .qr-box svg { width: 100%; height: 100%; display: block; }
                    .scan-cta { font-size: 13px; font-weight: 600; margin-bottom: 6px; }
                    .qr-link {
                      display: block; font-size: 11px; color: var(--muted);
                      word-break: break-all; text-decoration: none;
                    }
                    .qr-link:hover { color: var(--accent); text-decoration: underline; }
                    @media print {
                      body { background: #FFF; }
                      .no-print { display: none !important; }
                      .grid { grid-template-columns: repeat(3, 1fr); gap: 12px; padding: 0; margin: 0; }
                      .qr-card { border: 1px solid #CCC; box-shadow: none; }
                    }
                  </style>
                </head>
                <body>
                  <div class="top-bar no-print">
                    <div>
                      <div style="font-size:20px;font-weight:700;">Thẻ Mã QR Đặt Món Theo Từng Bàn</div>
                      <div style="font-size:13.5px;color:var(--muted);">Địa chỉ gốc hiện tại: <strong>""" + escapeHtml(baseUrl) + """
                      </strong> (Bấm vào link dưới mã QR để mở thử trực tiếp)</div>
                    </div>
                    <div style="display:flex;gap:8px;">
                      <button class="btn btn-primary" onclick="window.print()">In bộ thẻ QR (A4)</button>
                    </div>
                  </div>
                  <div class="grid">
                """ + cards + """
                  </div>
                </body>
                </html>
                """;
    }

    public static String customerOrderPage(String tableCode, String qrToken) {
        String safeCodeJson = SimpleJson.stringify(tableCode == null ? "" : tableCode);
        String safeTokenJson = SimpleJson.stringify(qrToken == null ? "" : qrToken);

        return """
                <!DOCTYPE html>
                <html lang="vi">
                <head>
                  <meta charset="UTF-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1, user-scalable=no">
                  <title>CaféFlow — Thực đơn tại bàn</title>
                  <style>
                """ + SHARED_BASE_CSS + """
                    body { padding-bottom: calc(92px + env(safe-area-inset-bottom, 0px)); }
                    .shell { max-width: 500px; margin: 0 auto; min-height: 100vh; }
                    .topbar {
                      position: sticky; top: 0; z-index: 40;
                      background: rgba(247,246,243,0.95); backdrop-filter: blur(8px);
                      border-bottom: 1px solid var(--border);
                      padding: 12px 16px 10px;
                    }
                    .top-row { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
                    .shop-title { font-size: 18px; font-weight: 700; letter-spacing: -0.02em; }
                    .table-line { font-size: 13px; color: var(--muted); margin-top: 1px; }
                    .seg-bar {
                      display: grid; grid-template-columns: 1fr 1fr; gap: 4px;
                      background: var(--surface-2); padding: 3px; border-radius: 10px; margin-top: 10px;
                    }
                    .seg-btn {
                      padding: 7px 10px; border-radius: 8px; font-size: 13.5px; font-weight: 600;
                      color: var(--muted); display: flex; align-items: center; justify-content: center; gap: 6px;
                    }
                    .seg-btn.active { background: var(--surface); color: var(--ink); box-shadow: 0 1px 2px rgba(0,0,0,.06); }
                    .search-wrap { padding: 12px 16px 6px; }
                    .cat-rail {
                      display: flex; gap: 8px; overflow-x: auto; padding: 6px 16px 10px;
                      scrollbar-width: none;
                    }
                    .cat-rail::-webkit-scrollbar { display: none; }
                    .cat-pill {
                      padding: 7px 14px; border-radius: 999px; font-size: 13.5px; font-weight: 600;
                      background: var(--surface); border: 1px solid var(--border); color: var(--muted);
                      white-space: nowrap; flex-shrink: 0;
                    }
                    .cat-pill.active { background: var(--ink); color: #FFF; border-color: var(--ink); }
                    .menu-list { padding: 4px 16px 24px; display: flex; flex-direction: column; gap: 10px; }
                    .drink-card {
                      background: var(--surface); border: 1px solid var(--border); border-radius: 14px;
                      padding: 13px; display: flex; align-items: center; gap: 13px;
                    }
                    .drink-card.soldout { opacity: .55; }
                    .drink-art {
                      width: 58px; height: 58px; border-radius: 12px; flex-shrink: 0;
                      display: flex; align-items: center; justify-content: center;
                      background: var(--accent-soft); color: var(--accent);
                    }
                    .drink-info { flex: 1; min-width: 0; }
                    .drink-name { font-weight: 600; font-size: 15px; margin: 0 0 3px; }
                    .drink-desc {
                      font-size: 12.8px; color: var(--muted); margin: 0 0 7px;
                      display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden;
                    }
                    .drink-price { font-weight: 700; font-size: 14.5px; color: var(--ink); }
                    .add-btn {
                      width: 38px; height: 38px; border-radius: 10px; flex-shrink: 0;
                      background: var(--accent); color: #FFF; font-size: 20px; font-weight: 600;
                      display: flex; align-items: center; justify-content: center; position: relative;
                    }
                    .qty-dot {
                      position: absolute; top: -6px; right: -6px; min-width: 19px; height: 19px;
                      padding: 0 5px; border-radius: 99px; background: var(--ink); color: #FFF;
                      font-size: 11px; font-weight: 700; display: flex; align-items: center; justify-content: center;
                    }
                    .cart-float {
                      position: fixed; left: 50%; bottom: calc(14px + env(safe-area-inset-bottom, 0px));
                      transform: translateX(-50%); width: calc(100% - 32px); max-width: 468px;
                      background: var(--ink); color: #FFF; border-radius: 14px;
                      padding: 13px 16px; display: none; align-items: center; justify-content: space-between;
                      box-shadow: 0 10px 28px rgba(28,25,23,.24); z-index: 50;
                    }
                    .backdrop {
                      position: fixed; inset: 0; background: rgba(28,25,23,.48);
                      z-index: 90; display: none; align-items: flex-end; justify-content: center;
                    }
                    .backdrop.open { display: flex; }
                    .sheet {
                      background: var(--surface); width: 100%; max-width: 500px;
                      max-height: 88vh; border-radius: 20px 20px 0 0;
                      display: flex; flex-direction: column; overflow: hidden;
                    }
                    .sheet-head {
                      padding: 16px 18px 12px; border-bottom: 1px solid var(--border);
                      display: flex; align-items: center; justify-content: space-between;
                    }
                    .sheet-body { padding: 14px 18px 18px; overflow-y: auto; flex: 1; }
                    .sheet-foot {
                      padding: 12px 18px calc(14px + env(safe-area-inset-bottom, 0px));
                      border-top: 1px solid var(--border); background: var(--surface);
                    }
                    .opt-group { margin-bottom: 16px; }
                    .opt-title { font-weight: 600; font-size: 14px; margin-bottom: 8px; display: flex; justify-content: space-between; }
                    .opt-grid { display: flex; flex-wrap: wrap; gap: 8px; }
                    .opt-chip {
                      padding: 8px 12px; border-radius: 10px; border: 1px solid var(--border);
                      background: var(--surface); font-size: 13.5px; text-align: left;
                    }
                    .opt-chip.selected {
                      border-color: var(--accent); background: var(--accent-soft);
                      color: var(--accent); font-weight: 600;
                    }
                    .stepper { display: inline-flex; align-items: center; gap: 10px; background: var(--surface-2); border-radius: 10px; padding: 4px; }
                    .step-b { width: 32px; height: 32px; border-radius: 8px; background: var(--surface); font-weight: 700; font-size: 16px; }
                    .state-card {
                      margin: 36px 16px; background: var(--surface); border: 1px solid var(--border);
                      border-radius: 16px; padding: 28px 22px; text-align: center;
                    }
                    .order-box {
                      background: var(--surface); border: 1px solid var(--border);
                      border-radius: 14px; padding: 14px; margin-bottom: 12px;
                    }
                    .oi-row {
                      display: flex; justify-content: space-between; gap: 10px;
                      padding: 9px 0; border-bottom: 1px solid var(--surface-2);
                    }
                    .oi-row:last-child { border-bottom: none; }
                  </style>
                </head>
                <body>
                  <div class="shell" id="appRoot">
                    <div class="state-card" id="loadingCard">
                      <div style="font-weight:700;font-size:17px;margin-bottom:6px;">Đang mở thực đơn tại bàn...</div>
                      <div style="color:var(--muted);font-size:14px;">Vui lòng đợi trong giây lát</div>
                    </div>
                  </div>

                  <button class="cart-float" id="cartFloat" onclick="openCartSheet()">
                    <span style="font-weight:600;" id="cartFloatCount">Giỏ gọi món (0)</span>
                    <span class="num" style="font-weight:700;" id="cartFloatTotal">0 đ</span>
                  </button>

                  <div class="backdrop" id="itemModal" onclick="if(event.target===this)closeModal('itemModal')">
                    <div class="sheet" id="itemSheetContent"></div>
                  </div>

                  <div class="backdrop" id="cartModal" onclick="if(event.target===this)closeModal('cartModal')">
                    <div class="sheet" id="cartSheetContent"></div>
                  </div>

                  <div class="backdrop" id="callModal" onclick="if(event.target===this)closeModal('callModal')">
                    <div class="sheet">
                      <div class="sheet-head">
                        <div style="font-weight:700;font-size:16px;">Gọi nhân viên hỗ trợ</div>
                        <button class="btn btn-subtle" style="min-height:32px;padding:0 10px;" onclick="closeModal('callModal')">Đóng</button>
                      </div>
                      <div class="sheet-body">
                        <p style="margin:0 0 12px;color:var(--muted);font-size:13.5px;">Chọn yêu cầu để nhân viên mang tới bàn cho bạn:</p>
                        <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;margin-bottom:12px;">
                          <button class="btn btn-secondary" onclick="sendStaffCall('Xin thêm đá')">Xin thêm đá</button>
                          <button class="btn btn-secondary" onclick="sendStaffCall('Xin khăn giấy')">Xin khăn giấy</button>
                          <button class="btn btn-secondary" onclick="sendStaffCall('Hỏi mật khẩu Wi-Fi')">Mật khẩu Wi-Fi</button>
                          <button class="btn btn-secondary" onclick="sendStaffCall('Nhờ nhân viên tới bàn')">Nhờ hỗ trợ tại bàn</button>
                        </div>
                        <div style="display:flex;gap:8px;">
                          <input class="input" id="customCallInput" placeholder="Ghi chú khác cho nhân viên...">
                          <button class="btn btn-primary" onclick="sendCustomCall()">Gửi</button>
                        </div>
                      </div>
                    </div>
                  </div>

                  <div class="toast" id="toast"></div>

                  <script>
                    const TABLE_CODE = __TABLE_CODE_JSON__;
                    const QR_TOKEN = __QR_TOKEN_JSON__;

                    function uid() {
                      return 'req-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 10);
                    }
                    function getDeviceId() {
                      const key = 'cafeflow_device_id';
                      try {
                        let v = localStorage.getItem(key);
                        if (!v) { v = 'dev-' + uid(); localStorage.setItem(key, v); }
                        return v;
                      } catch (e) {
                        if (!window.__cfDevId) window.__cfDevId = 'dev-' + uid();
                        return window.__cfDevId;
                      }
                    }
                    function detectDeviceHint() {
                      const ua = navigator.userAgent || '';
                      if (/iPhone/i.test(ua)) return 'iPhone';
                      if (/iPad/i.test(ua)) return 'iPad';
                      if (/Android/i.test(ua)) return 'Điện thoại Android';
                      return 'Trình duyệt Web';
                    }
                    function fmtVnd(n) {
                      return Number(n || 0).toLocaleString('vi-VN') + ' đ';
                    }
                    function esc(s) {
                      return String(s == null ? '' : s)
                        .replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;');
                    }
                    function showToast(msg) {
                      const t = document.getElementById('toast');
                      t.textContent = msg; t.style.display = 'block';
                      clearTimeout(window.__toastT);
                      window.__toastT = setTimeout(() => t.style.display = 'none', 2800);
                    }
                    function closeModal(id) { document.getElementById(id).classList.remove('open'); }

                    let guestToken = null;
                    let snapshot = null;
                    let activeTab = 'MENU';
                    let activeCat = 'ALL';
                    let searchKw = '';
                    let cart = [];
                    let pendingOrderReqId = null;

                    function categorySvg(catId) {
                      if (catId === 'CAT-1') return '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M17 8h1a4 4 0 1 1 0 8h-1"/><path d="M3 8h14v7a4 4 0 0 1-4 4H7a4 4 0 0 1-4-4Z"/><line x1="6" y1="2" x2="6" y2="5"/><line x1="10" y1="2" x2="10" y2="5"/><line x1="14" y1="2" x2="14" y2="5"/></svg>';
                      if (catId === 'CAT-2') return '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M7 8h10l-1 12H8L7 8Z"/><path d="M6 8h12"/><path d="M12 8V3l3-1"/></svg>';
                      if (catId === 'CAT-3') return '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M8 10h8l-1 10H9L8 10Z"/><path d="M8 10a4 4 0 0 1 8 0"/><path d="M12 6V2"/></svg>';
                      return '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M4 15s1-6 8-6 8 6 8 6H4Z"/><path d="M4 15v4h16v-4"/><circle cx="12" cy="6" r="1.5"/></svg>';
                    }

                    async function api(method, path, body) {
                      const headers = { 'X-Device-Id': getDeviceId() };
                      if (guestToken) headers['X-Guest-Token'] = guestToken;
                      if (body) headers['Content-Type'] = 'application/json';
                      const res = await fetch(path, { method, headers, body: body ? JSON.stringify(body) : undefined });
                      return await res.json();
                    }

                    async function boot() {
                      if (!TABLE_CODE || !QR_TOKEN) {
                        renderLockedCard('Thiếu mã xác thực bàn', 'Vui lòng dùng camera điện thoại quét trực tiếp mã QR đặt trên bàn của bạn.');
                        return;
                      }
                      try {
                        const res = await api('POST', '/api/customer/join', {
                          tableCode: TABLE_CODE,
                          qrToken: QR_TOKEN,
                          deviceId: getDeviceId(),
                          deviceHint: detectDeviceHint()
                        });
                        if (!res.ok) {
                          renderLockedCard(
                            res.errorCode === 'TABLE_QR_LOCKED' ? 'Bàn đang có thiết bị khác gọi món' : 'Không thể mở mã QR này',
                            res.message || 'Vui lòng liên hệ nhân viên để được hỗ trợ.'
                          );
                          return;
                        }
                        guestToken = res.guestToken;
                        snapshot = res.snapshot;
                        renderShell();
                        startPolling();
                      } catch (e) {
                        renderLockedCard('Mất kết nối tới máy chủ quán', 'Vui lòng kiểm tra kết nối Wi-Fi của quán rồi bấm thử lại.');
                      }
                    }

                    function renderLockedCard(title, detail) {
                      document.getElementById('cartFloat').style.display = 'none';
                      document.getElementById('appRoot').innerHTML = `
                        <div class="state-card">
                          <div style="width:52px;height:52px;border-radius:14px;background:var(--warn-bg);color:var(--warn-fg);display:inline-flex;align-items:center;justify-content:center;margin-bottom:14px;">
                            <svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="4" y="11" width="16" height="10" rx="2"/><path d="M8 11V7a4 4 0 0 1 8 0v4"/></svg>
                          </div>
                          <div style="font-size:18px;font-weight:700;margin-bottom:8px;">${esc(title)}</div>
                          <p style="color:var(--muted);font-size:14px;margin:0 0 20px;">${esc(detail)}</p>
                          <button class="btn btn-primary" style="width:100%;" onclick="boot()">Kiểm tra lại</button>
                        </div>`;
                    }

                    function countOrderedItems() {
                      if (!snapshot || !snapshot.tableOrders) return 0;
                      let c = 0;
                      snapshot.tableOrders.forEach(o => o.items.forEach(i => { if (i.status !== 'CANCELLED') c += i.quantity; }));
                      return c;
                    }

                    function renderShell() {
                      const t = snapshot.table;
                      const ordCount = countOrderedItems();
                      let html = `
                        <div class="topbar">
                          <div class="top-row">
                            <div>
                              <div class="shop-title">CaféFlow</div>
                              <div class="table-line">${esc(t.name)} · ${esc(t.area)}</div>
                            </div>
                            <button class="btn btn-secondary" style="min-height:36px;padding:0 12px;font-size:13px;" onclick="document.getElementById('callModal').classList.add('open')">
                              Gọi nhân viên
                            </button>
                          </div>
                          <div class="seg-bar">
                            <button class="seg-btn ${activeTab==='MENU'?'active':''}" onclick="switchTab('MENU')">Thực đơn</button>
                            <button class="seg-btn ${activeTab==='ORDERS'?'active':''}" onclick="switchTab('ORDERS')">
                              Đơn của bàn ${ordCount > 0 ? `<span class="badge b-info num">${ordCount}</span>` : ''}
                            </button>
                          </div>
                        </div>`;

                      if (activeTab === 'MENU') {
                        html += `
                          <div class="search-wrap">
                            <input class="input" placeholder="Tìm cà phê, trà, bánh ngọt..." value="${esc(searchKw)}" oninput="onSearch(this.value)">
                          </div>
                          <div class="cat-rail">
                            <button class="cat-pill ${activeCat==='ALL'?'active':''}" onclick="selectCat('ALL')">Tất cả</button>
                            ${snapshot.categories.map(c => `
                              <button class="cat-pill ${activeCat===c.id?'active':''}" onclick="selectCat('${esc(c.id)}')">${esc(c.name)}</button>
                            `).join('')}
                          </div>
                          <div class="menu-list" id="menuListContainer">${buildMenuCardsHtml()}</div>`;
                      } else {
                        html += `<div style="padding:14px 16px 24px;">${buildOrdersHtml()}</div>`;
                      }

                      document.getElementById('appRoot').innerHTML = html;
                      updateCartBar();
                    }

                    function buildMenuCardsHtml() {
                      const kw = searchKw.trim().toLowerCase();
                      const items = snapshot.menuItems.filter(m =>
                        (activeCat === 'ALL' || m.categoryId === activeCat) &&
                        (!kw || m.name.toLowerCase().includes(kw) || (m.description || '').toLowerCase().includes(kw))
                      );
                      if (!items.length) {
                        return `<div style="text-align:center;color:var(--muted);padding:32px 12px;">Không tìm thấy món phù hợp</div>`;
                      }
                      return items.map(m => {
                        const inCartQty = cart.filter(c => c.item.id === m.id).reduce((s, c) => s + c.qty, 0);
                        return `
                          <div class="drink-card ${m.available ? '' : 'soldout'}" onclick="${m.available ? `openItemSheet('${esc(m.id)}')` : ''}">
                            <div class="drink-art">${categorySvg(m.categoryId)}</div>
                            <div class="drink-info">
                              <div class="drink-name">${esc(m.name)}</div>
                              <div class="drink-desc">${esc(m.description || '')}</div>
                              <div class="drink-price num">${fmtVnd(m.price)}</div>
                            </div>
                            ${m.available
                              ? `<button class="add-btn" type="button">+${inCartQty > 0 ? `<span class="qty-dot num">${inCartQty}</span>` : ''}</button>`
                              : `<span class="badge b-neutral">Tạm hết</span>`}
                          </div>`;
                      }).join('');
                    }

                    function statusBadge(st, label) {
                      if (st === 'READY') return `<span class="badge b-ok">${esc(label)}</span>`;
                      if (st === 'IN_PROGRESS') return `<span class="badge b-info">${esc(label)}</span>`;
                      if (st === 'SERVED') return `<span class="badge b-neutral">${esc(label)}</span>`;
                      if (st === 'CANCELLED') return `<span class="badge b-err">${esc(label)}</span>`;
                      return `<span class="badge b-warn">Đã gửi pha chế</span>`;
                    }

                    function buildOrdersHtml() {
                      const orders = snapshot.tableOrders || [];
                      const calls = snapshot.activeServiceCalls || [];
                      let callBanner = '';
                      if (calls.length > 0) {
                        callBanner = `<div class="order-box" style="background:var(--warn-bg);border-color:#FCD34D;">
                          <div style="font-weight:600;font-size:13.5px;color:var(--warn-fg);">Đang chờ nhân viên hỗ trợ: ${calls.map(c => esc(c.reason)).join(', ')}</div>
                        </div>`;
                      }
                      if (!orders.length) {
                        return callBanner + `
                          <div class="state-card" style="margin:12px 0;">
                            <div style="font-weight:700;font-size:16px;margin-bottom:6px;">Bàn chưa có món nào được gửi</div>
                            <p style="color:var(--muted);font-size:14px;margin:0 0 16px;">Chọn đồ uống trong thực đơn và bấm gửi đơn để quầy pha chế thực hiện ngay.</p>
                            <button class="btn btn-primary" onclick="switchTab('MENU')">Xem thực đơn</button>
                          </div>`;
                      }

                      const waitingPay = snapshot.table.status === 'WAITING_PAYMENT';
                      let html = callBanner + `
                        <div class="order-box">
                          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
                            <span style="color:var(--muted);font-size:13.5px;">Tạm tính của bàn</span>
                            <span class="num" style="font-size:20px;font-weight:700;">${fmtVnd(snapshot.totalDue)}</span>
                          </div>
                          ${waitingPay
                            ? `<div class="badge b-warn" style="width:100%;justify-content:center;padding:9px;">Đã báo thu ngân — Nhân viên đang tới hỗ trợ thanh toán</div>`
                            : `<div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;margin-top:10px;">
                                 <button class="btn btn-primary" onclick="requestPay('Tiền mặt')">Thanh toán tiền mặt</button>
                                 <button class="btn btn-secondary" onclick="requestPay('Chuyển khoản')">Chuyển khoản</button>
                               </div>`}
                        </div>`;

                      orders.slice().reverse().forEach(o => {
                        html += `<div class="order-box">
                          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px;">
                            <span style="font-weight:700;font-size:14px;">Lượt gọi #${o.roundNumber}</span>
                            <span style="font-size:12.5px;color:var(--muted);">${new Date(o.createdAt).toLocaleTimeString('vi-VN',{hour:'2-digit',minute:'2-digit'})}</span>
                          </div>
                          ${o.items.map(i => `
                            <div class="oi-row">
                              <div style="flex:1;">
                                <div style="font-weight:600;font-size:14.5px;">${i.quantity}x ${esc(i.menuItemName)}</div>
                                ${i.optionsSummary ? `<div style="font-size:12.5px;color:var(--muted);">${esc(i.optionsSummary)}</div>` : ''}
                                ${i.note ? `<div style="font-size:12.5px;color:var(--accent);">Ghi chú: ${esc(i.note)}</div>` : ''}
                              </div>
                              <div style="text-align:right;">
                                <div class="num" style="font-weight:600;font-size:14px;margin-bottom:4px;">${fmtVnd(i.lineTotal)}</div>
                                ${statusBadge(i.status, i.statusLabel)}
                              </div>
                            </div>
                          `).join('')}
                        </div>`;
                      });
                      return html;
                    }

                    function switchTab(tab) { activeTab = tab; renderShell(); }
                    function selectCat(catId) { activeCat = catId; renderShell(); }
                    function onSearch(val) {
                      searchKw = val;
                      const box = document.getElementById('menuListContainer');
                      if (box) box.innerHTML = buildMenuCardsHtml();
                    }

                    let draftItem = null;
                    let draftQty = 1;
                    let draftNote = '';
                    let draftOpts = {};

                    function openItemSheet(itemId) {
                      const item = snapshot.menuItems.find(m => m.id === itemId);
                      if (!item) return;
                      draftItem = item; draftQty = 1; draftNote = ''; draftOpts = {};
                      (item.optionGroups || []).forEach(g => {
                        if (g.required && g.options && g.options.length > 0) {
                          draftOpts[g.name] = [g.options[0]];
                        } else {
                          draftOpts[g.name] = [];
                        }
                      });
                      renderItemSheet();
                      document.getElementById('itemModal').classList.add('open');
                    }

                    function draftUnitPrice() {
                      let extra = 0;
                      Object.values(draftOpts).forEach(arr => arr.forEach(o => extra += Number(o.extraPrice || 0)));
                      return draftItem.price + extra;
                    }

                    function toggleDraftOpt(groupName, optName, multi, required) {
                      const grp = draftItem.optionGroups.find(g => g.name === groupName);
                      const opt = grp.options.find(o => o.name === optName);
                      const cur = draftOpts[groupName] || [];
                      const exists = cur.some(o => o.name === optName);
                      if (multi) {
                        draftOpts[groupName] = exists ? cur.filter(o => o.name !== optName) : [...cur, opt];
                      } else {
                        if (exists && !required) draftOpts[groupName] = [];
                        else draftOpts[groupName] = [opt];
                      }
                      renderItemSheet();
                    }

                    function appendQuickNote(txt) {
                      const inp = document.getElementById('draftNoteInp');
                      const cur = (inp ? inp.value : draftNote).trim();
                      draftNote = cur ? (cur + ', ' + txt) : txt;
                      renderItemSheet();
                    }

                    function renderItemSheet() {
                      const total = draftUnitPrice() * draftQty;
                      document.getElementById('itemSheetContent').innerHTML = `
                        <div class="sheet-head">
                          <div>
                            <div style="font-weight:700;font-size:17px;">${esc(draftItem.name)}</div>
                            <div style="font-size:13px;color:var(--muted);">${esc(draftItem.description || '')}</div>
                          </div>
                          <button class="btn btn-subtle" style="min-height:32px;padding:0 10px;" onclick="closeModal('itemModal')">Đóng</button>
                        </div>
                        <div class="sheet-body">
                          ${(draftItem.optionGroups || []).map(g => `
                            <div class="opt-group">
                              <div class="opt-title">
                                <span>${esc(g.name)}</span>
                                <span style="font-size:12px;color:var(--muted);font-weight:500;">${g.multiSelect ? 'Chọn nhiều' : (g.required ? 'Bắt buộc' : 'Tùy chọn')}</span>
                              </div>
                              <div class="opt-grid">
                                ${g.options.map(o => {
                                  const sel = (draftOpts[g.name] || []).some(x => x.name === o.name);
                                  return `<button type="button" class="opt-chip ${sel?'selected':''}"
                                    onclick="toggleDraftOpt('${esc(g.name)}','${esc(o.name)}',${g.multiSelect},${g.required})">
                                    ${esc(o.name)}${o.extraPrice > 0 ? ` <span class="num">+${fmtVnd(o.extraPrice)}</span>` : ''}
                                  </button>`;
                                }).join('')}
                              </div>
                            </div>
                          `).join('')}
                          <div class="opt-group" style="margin-bottom:4px;">
                            <div class="opt-title"><span>Ghi chú cho pha chế</span></div>
                            <div style="display:flex;gap:6px;flex-wrap:wrap;margin-bottom:8px;">
                              ${['Ít đá','Ít ngọt','Để riêng đá','Không đường'].map(q =>
                                `<button type="button" class="badge b-neutral" style="padding:5px 10px;" onclick="appendQuickNote('${q}')">+ ${q}</button>`
                              ).join('')}
                            </div>
                            <input class="input" id="draftNoteInp" placeholder="VD: Ít đá, để ly mang về..." value="${esc(draftNote)}" oninput="draftNote=this.value">
                          </div>
                        </div>
                        <div class="sheet-foot" style="display:flex;align-items:center;gap:12px;">
                          <div class="stepper">
                            <button class="step-b" onclick="if(draftQty>1){draftQty--;renderItemSheet();}">-</button>
                            <span class="num" style="min-width:22px;text-align:center;font-weight:700;">${draftQty}</span>
                            <button class="step-b" onclick="draftQty++;renderItemSheet();">+</button>
                          </div>
                          <button class="btn btn-primary num" style="flex:1;" onclick="confirmAddDraft()">
                            Thêm vào giỏ · ${fmtVnd(total)}
                          </button>
                        </div>`;
                    }

                    function confirmAddDraft() {
                      const opts = [];
                      Object.entries(draftOpts).forEach(([gName, arr]) => {
                        arr.forEach(o => opts.push({ groupName: gName, optionName: o.name, extraPrice: o.extraPrice }));
                      });
                      cart.push({
                        item: draftItem,
                        qty: draftQty,
                        options: opts,
                        note: draftNote.trim(),
                        unitPrice: draftUnitPrice()
                      });
                      pendingOrderReqId = null;
                      closeModal('itemModal');
                      renderShell();
                      showToast('Đã thêm ' + draftItem.name + ' vào giỏ');
                    }

                    function updateCartBar() {
                      const bar = document.getElementById('cartFloat');
                      const count = cart.reduce((s, c) => s + c.qty, 0);
                      const sum = cart.reduce((s, c) => s + c.unitPrice * c.qty, 0);
                      if (count > 0 && activeTab === 'MENU') {
                        bar.style.display = 'flex';
                        document.getElementById('cartFloatCount').textContent = `Xem giỏ gọi món (${count} món)`;
                        document.getElementById('cartFloatTotal').textContent = fmtVnd(sum);
                      } else {
                        bar.style.display = 'none';
                      }
                    }

                    function openCartSheet() {
                      if (!cart.length) return;
                      const sum = cart.reduce((s, c) => s + c.unitPrice * c.qty, 0);
                      document.getElementById('cartSheetContent').innerHTML = `
                        <div class="sheet-head">
                          <div style="font-weight:700;font-size:17px;">Giỏ gọi món · ${esc(snapshot.table.name)}</div>
                          <button class="btn btn-subtle" style="min-height:32px;padding:0 10px;" onclick="closeModal('cartModal')">Đóng</button>
                        </div>
                        <div class="sheet-body">
                          ${cart.map((c, idx) => `
                            <div class="oi-row" style="align-items:center;">
                              <div style="flex:1;">
                                <div style="font-weight:600;">${esc(c.item.name)}</div>
                                ${c.options.length ? `<div style="font-size:12.5px;color:var(--muted);">${esc(c.options.map(o=>o.optionName).join(', '))}</div>` : ''}
                                ${c.note ? `<div style="font-size:12.5px;color:var(--accent);">${esc(c.note)}</div>` : ''}
                                <div class="num" style="font-size:13.5px;font-weight:600;margin-top:2px;">${fmtVnd(c.unitPrice * c.qty)}</div>
                              </div>
                              <div class="stepper">
                                <button class="step-b" onclick="changeCartQty(${idx},-1)">-</button>
                                <span class="num" style="min-width:20px;text-align:center;font-weight:700;">${c.qty}</span>
                                <button class="step-b" onclick="changeCartQty(${idx},1)">+</button>
                              </div>
                            </div>
                          `).join('')}
                        </div>
                        <div class="sheet-foot">
                          <div style="display:flex;justify-content:space-between;margin-bottom:10px;font-weight:700;">
                            <span>Tổng lượt gọi này</span>
                            <span class="num">${fmtVnd(sum)}</span>
                          </div>
                          <button class="btn btn-primary" id="submitOrdBtn" style="width:100%;" onclick="submitOrder()">
                            Gửi đơn xuống quầy pha chế
                          </button>
                        </div>`;
                      document.getElementById('cartModal').classList.add('open');
                    }

                    function changeCartQty(idx, delta) {
                      cart[idx].qty += delta;
                      if (cart[idx].qty <= 0) cart.splice(idx, 1);
                      pendingOrderReqId = null;
                      renderShell();
                      if (cart.length) openCartSheet(); else closeModal('cartModal');
                    }

                    async function submitOrder() {
                      if (!cart.length) return;
                      const btn = document.getElementById('submitOrdBtn');
                      if (btn) { btn.disabled = true; btn.textContent = 'Đang gửi đơn...'; }
                      if (!pendingOrderReqId) pendingOrderReqId = uid();
                      try {
                        const res = await api('POST', '/api/customer/order', {
                          requestId: pendingOrderReqId,
                          tableId: snapshot.table.id,
                          items: cart.map(c => ({
                            menuItemId: c.item.id,
                            quantity: c.qty,
                            note: c.note,
                            selectedOptions: c.options
                          }))
                        });
                        if (!res.ok) {
                          if (res.errorCode === 'UNAUTHORIZED') { boot(); return; }
                          showToast(res.message || 'Không gửi được đơn');
                          if (btn) { btn.disabled = false; btn.textContent = 'Gửi đơn xuống quầy pha chế'; }
                          return;
                        }
                        cart = [];
                        pendingOrderReqId = null;
                        snapshot = res.snapshot;
                        closeModal('cartModal');
                        activeTab = 'ORDERS';
                        renderShell();
                        showToast('Đã gửi đơn tới quầy pha chế');
                      } catch (e) {
                        showToast('Lỗi mạng — bấm gửi lại sẽ không bị trùng đơn');
                        if (btn) { btn.disabled = false; btn.textContent = 'Thử gửi lại đơn'; }
                      }
                    }

                    async function sendStaffCall(reason) {
                      closeModal('callModal');
                      try {
                        const res = await api('POST', '/api/customer/call-staff', { requestId: uid(), reason });
                        if (res.ok) {
                          snapshot = res.snapshot;
                          renderShell();
                          showToast('Đã gửi yêu cầu: ' + reason);
                        } else {
                          showToast(res.message || 'Không gửi được yêu cầu');
                        }
                      } catch (e) { showToast('Mất kết nối mạng'); }
                    }

                    function sendCustomCall() {
                      const inp = document.getElementById('customCallInput');
                      const val = (inp.value || '').trim();
                      if (!val) return;
                      inp.value = '';
                      sendStaffCall(val);
                    }

                    async function requestPay(methodHint) {
                      try {
                        const res = await api('POST', '/api/customer/request-payment', {
                          requestId: uid(),
                          methodHint
                        });
                        if (res.ok) {
                          snapshot = res.snapshot;
                          renderShell();
                          showToast('Đã báo nhân viên thanh toán (' + methodHint + ')');
                        } else {
                          showToast(res.message || 'Không thể gửi yêu cầu');
                        }
                      } catch (e) { showToast('Mất kết nối mạng'); }
                    }

                    function startPolling() {
                      clearInterval(window.__pollTimer);
                      window.__pollTimer = setInterval(async () => {
                        if (!guestToken) return;
                        try {
                          const res = await api('GET', '/api/customer/state');
                          if (!res.ok) {
                            if (res.errorCode === 'UNAUTHORIZED') {
                              clearInterval(window.__pollTimer);
                              renderLockedCard('Phiên bàn đã đóng hoặc chuyển thiết bị', 'Cảm ơn quý khách! Nếu cần gọi thêm món, vui lòng quét lại mã QR tại bàn.');
                            }
                            return;
                          }
                          if (!snapshot || res.snapshot.stateVersion !== snapshot.stateVersion) {
                            const inpFocused = document.activeElement && document.activeElement.tagName === 'INPUT';
                            snapshot = res.snapshot;
                            if (!inpFocused) renderShell();
                          }
                        } catch (e) {}
                      }, 2500);
                    }

                    boot();
                  </script>
                </body>
                </html>
                """
                .replace("__TABLE_CODE_JSON__", safeCodeJson)
                .replace("__QR_TOKEN_JSON__", safeTokenJson);
    }

    public static String staffPosPage() {
        return """
                <!DOCTYPE html>
                <html lang="vi">
                <head>
                  <meta charset="UTF-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1">
                  <title>CaféFlow POS — Nhân viên & Quản lý</title>
                  <style>
                """ + SHARED_BASE_CSS + """
                    .login-box {
                      max-width: 420px; margin: 48px auto; background: var(--surface);
                      border: 1px solid var(--border); border-radius: 16px; padding: 28px 24px;
                    }
                    .pos-head {
                      background: var(--surface); border-bottom: 1px solid var(--border);
                      padding: 10px 18px; display: flex; align-items: center; justify-content: space-between;
                      gap: 12px; flex-wrap: wrap; position: sticky; top: 0; z-index: 40;
                    }
                    .nav-tabs { display: flex; gap: 6px; overflow-x: auto; }
                    .tab-b {
                      padding: 7px 14px; border-radius: 9px; font-weight: 600; font-size: 13.5px;
                      color: var(--muted); white-space: nowrap;
                    }
                    .tab-b.active { background: var(--ink); color: #FFF; }
                    .call-strip {
                      background: var(--warn-bg); border-bottom: 1px solid #FCD34D;
                      padding: 8px 18px; display: flex; gap: 10px; align-items: center; flex-wrap: wrap;
                    }
                    .container { max-width: 1220px; margin: 0 auto; padding: 16px 18px 40px; }
                    .grid-tables { display: grid; grid-template-columns: repeat(auto-fill, minmax(215px, 1fr)); gap: 12px; }
                    .card {
                      background: var(--surface); border: 1px solid var(--border);
                      border-radius: 13px; padding: 14px;
                    }
                    .card.sel { border-color: var(--accent); box-shadow: 0 0 0 2px rgba(140,74,39,.15); }
                    .split { display: grid; grid-template-columns: 1.25fr 1fr; gap: 16px; align-items: start; }
                    @media (max-width: 860px) { .split { grid-template-columns: 1fr; } }
                    .kpi-row { display: grid; grid-template-columns: repeat(auto-fit, minmax(190px, 1fr)); gap: 12px; margin-bottom: 16px; }
                    .modal-bg {
                      position: fixed; inset: 0; background: rgba(28,25,23,.5);
                      z-index: 100; display: none; align-items: center; justify-content: center; padding: 16px;
                    }
                    .modal-bg.open { display: flex; }
                    .modal-card {
                      background: var(--surface); border-radius: 16px; padding: 22px;
                      max-width: 380px; width: 100%; text-align: center;
                    }
                  </style>
                </head>
                <body>
                  <div id="posRoot"></div>
                  <div class="modal-bg" id="qrModal" onclick="if(event.target===this)this.classList.remove('open')">
                    <div class="modal-card" id="qrModalBody"></div>
                  </div>
                  <div class="toast" id="toast" style="bottom:24px;"></div>

                  <script>
                    function uid() { return 'sreq-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 9); }
                    function fmtVnd(n) { return Number(n || 0).toLocaleString('vi-VN') + ' đ'; }
                    function esc(s) {
                      return String(s == null ? '' : s)
                        .replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;');
                    }
                    function showToast(m) {
                      const t = document.getElementById('toast');
                      t.textContent = m; t.style.display = 'block';
                      clearTimeout(window.__tt); window.__tt = setTimeout(() => t.style.display = 'none', 2600);
                    }

                    let authToken = null;
                    let currentUser = null;
                    let state = null;
                    let tab = '';
                    let selTableId = 'T01';
                    let selSessionId = null;

                    try { authToken = sessionStorage.getItem('cf_staff_token'); } catch (e) {}

                    async function sapi(method, path, body) {
                      const headers = {};
                      if (authToken) headers['X-Auth-Token'] = authToken;
                      if (body) headers['Content-Type'] = 'application/json';
                      const r = await fetch(path, { method, headers, body: body ? JSON.stringify(body) : undefined });
                      return await r.json();
                    }

                    function hasRole(r) {
                      return currentUser && (currentUser.roles.includes(r) || currentUser.roles.includes('MANAGER'));
                    }

                    function pickDefaultTab() {
                      if (hasRole('WAITER')) return 'TABLES';
                      if (hasRole('BARISTA')) return 'BARISTA';
                      if (hasRole('CASHIER')) return 'CASHIER';
                      return 'MANAGER';
                    }

                    async function init() {
                      if (authToken) {
                        const r = await sapi('GET', '/api/staff/state');
                        if (r.ok) {
                          currentUser = r.user; state = r.snapshot;
                          if (!tab) tab = pickDefaultTab();
                          renderPos(); startPoll(); return;
                        }
                        authToken = null;
                      }
                      renderLogin();
                    }

                    function renderLogin() {
                      const demos = [
                        ['admin','Admin'],['quanly','Quản lý'],['phucvu','Phục vụ'],
                        ['phache','Pha chế'],['thungan','Thu ngân 1'],['thungan2','Thu ngân 2']
                      ];
                      document.getElementById('posRoot').innerHTML = `
                        <div style="padding:0 16px;">
                          <div class="login-box">
                            <div style="font-size:22px;font-weight:700;margin-bottom:4px;">CaféFlow POS</div>
                            <div style="color:var(--muted);font-size:14px;margin-bottom:18px;">Đăng nhập vận hành từ mọi thiết bị trong quán</div>
                            <div style="margin-bottom:12px;">
                              <label style="font-size:13px;font-weight:600;display:block;margin-bottom:5px;">Tài khoản</label>
                              <input class="input" id="uInp" value="admin">
                            </div>
                            <div style="margin-bottom:16px;">
                              <label style="font-size:13px;font-weight:600;display:block;margin-bottom:5px;">Mật khẩu</label>
                              <input class="input" id="pInp" type="password" value="123456" onkeydown="if(event.key==='Enter')doLogin()">
                            </div>
                            <button class="btn btn-primary" style="width:100%;margin-bottom:16px;" onclick="doLogin()">Đăng nhập</button>
                            <div style="font-size:12px;color:var(--muted);margin-bottom:8px;">Chọn nhanh tài khoản mẫu (mật khẩu 123456):</div>
                            <div style="display:flex;flex-wrap:wrap;gap:6px;">
                              ${demos.map(([u,lbl]) => `<button class="badge b-neutral" style="padding:6px 10px;" onclick="document.getElementById('uInp').value='${u}';document.getElementById('pInp').value='123456';doLogin();">${lbl}</button>`).join('')}
                            </div>
                          </div>
                        </div>`;
                    }

                    async function doLogin() {
                      const username = document.getElementById('uInp').value.trim();
                      const password = document.getElementById('pInp').value;
                      const res = await sapi('POST', '/api/staff/login', { username, password });
                      if (!res.ok) { showToast(res.message || 'Đăng nhập thất bại'); return; }
                      authToken = res.authToken;
                      try { sessionStorage.setItem('cf_staff_token', authToken); } catch (e) {}
                      currentUser = res.user;
                      state = res.snapshot;
                      tab = pickDefaultTab();
                      renderPos();
                      startPoll();
                    }

                    async function doLogout() {
                      await sapi('POST', '/api/staff/logout', {});
                      authToken = null; currentUser = null; clearInterval(window.__spoll);
                      try { sessionStorage.removeItem('cf_staff_token'); } catch (e) {}
                      renderLogin();
                    }

                    function sessionTotal(sessionId) {
                      if (!sessionId || !state) return 0;
                      return state.orders.filter(o => o.sessionId === sessionId).reduce((s, o) => s + Number(o.activeTotal || 0), 0);
                    }

                    function renderPos() {
                      const calls = state.activeServiceCalls || [];
                      let tabsHtml = '';
                      if (hasRole('WAITER')) tabsHtml += `<button class="tab-b ${tab==='TABLES'?'active':''}" onclick="tab='TABLES';renderPos()">Bàn & Mã QR</button>`;
                      if (hasRole('BARISTA')) tabsHtml += `<button class="tab-b ${tab==='BARISTA'?'active':''}" onclick="tab='BARISTA';renderPos()">Quầy Pha chế</button>`;
                      if (hasRole('CASHIER')) tabsHtml += `<button class="tab-b ${tab==='CASHIER'?'active':''}" onclick="tab='CASHIER';renderPos()">Thu ngân</button>`;
                      if (currentUser.roles.includes('MANAGER')) tabsHtml += `<button class="tab-b ${tab==='MANAGER'?'active':''}" onclick="tab='MANAGER';renderPos()">Quản lý & Thực đơn</button>`;

                      let body = '';
                      if (tab === 'TABLES') body = buildTablesTab();
                      else if (tab === 'BARISTA') body = buildBaristaTab();
                      else if (tab === 'CASHIER') body = buildCashierTab();
                      else body = buildManagerTab();

                      document.getElementById('posRoot').innerHTML = `
                        <div class="pos-head">
                          <div style="display:flex;align-items:center;gap:14px;flex-wrap:wrap;">
                            <span style="font-weight:700;font-size:17px;">CaféFlow</span>
                            <div class="nav-tabs">${tabsHtml}</div>
                          </div>
                          <div style="display:flex;align-items:center;gap:10px;">
                            <span style="font-size:13px;color:var(--muted);">${esc(currentUser.fullName)} (${esc(currentUser.rolesLabel)})</span>
                            <button class="btn btn-secondary" style="min-height:34px;padding:0 12px;font-size:13px;" onclick="doLogout()">Đăng xuất</button>
                          </div>
                        </div>
                        ${calls.length ? `
                          <div class="call-strip">
                            <strong style="font-size:13.5px;color:var(--warn-fg);">Khách gọi hỗ trợ:</strong>
                            ${calls.map(c => `
                              <span class="badge b-warn" style="padding:5px 10px;gap:8px;">
                                ${esc(c.tableName)}: ${esc(c.reason)}
                                <button style="background:var(--warn-fg);color:#FFF;border-radius:6px;padding:2px 7px;font-size:11.5px;font-weight:600;" onclick="resolveCall('${esc(c.id)}')">Đã hỗ trợ</button>
                              </span>
                            `).join('')}
                          </div>` : ''}
                        <div class="container">${body}</div>`;
                    }

                    function tableBadge(st, lbl) {
                      if (st === 'AVAILABLE') return `<span class="badge b-ok">${esc(lbl)}</span>`;
                      if (st === 'WAITING_PAYMENT') return `<span class="badge b-warn">${esc(lbl)}</span>`;
                      if (st === 'CLEANING') return `<span class="badge b-neutral">${esc(lbl)}</span>`;
                      return `<span class="badge b-info">${esc(lbl)}</span>`;
                    }

                    function buildTablesTab() {
                      const sel = state.tables.find(t => t.id === selTableId) || state.tables[0];
                      selTableId = sel.id;
                      const orders = sel.currentSessionId ? state.orders.filter(o => o.sessionId === sel.currentSessionId) : [];
                      const due = sessionTotal(sel.currentSessionId);

                      return `
                        <div class="split">
                          <div>
                            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
                              <div style="font-weight:700;font-size:16px;">Sơ đồ 12 bàn & Trạng thái QR</div>
                              <a class="btn btn-secondary" style="min-height:34px;font-size:13px;text-decoration:none;" href="/qr-sheet?auth=${encodeURIComponent(authToken)}" target="_blank">Trang In 12 Mã QR</a>
                            </div>
                            <div class="grid-tables">
                              ${state.tables.map(t => {
                                const tDue = sessionTotal(t.currentSessionId);
                                return `
                                  <div class="card ${t.id===sel.id?'sel':''}" style="cursor:pointer;" onclick="selTableId='${t.id}';renderPos()">
                                    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px;">
                                      <strong>${esc(t.name)}</strong>
                                      <span style="font-size:12px;color:var(--muted);">${esc(t.area)}</span>
                                    </div>
                                    <div style="display:flex;gap:5px;flex-wrap:wrap;margin-bottom:8px;">
                                      ${tableBadge(t.status, t.statusLabel)}
                                      ${t.qrLocked ? `<span class="badge b-err">Khóa QR</span>` : `<span class="badge b-neutral">QR mở</span>`}
                                    </div>
                                    <div class="num" style="font-weight:700;font-size:14px;">${tDue > 0 ? fmtVnd(tDue) : '—'}</div>
                                  </div>`;
                              }).join('')}
                            </div>
                          </div>

                          <div class="card">
                            <div style="display:flex;justify-content:space-between;align-items:start;margin-bottom:12px;">
                              <div>
                                <div style="font-size:18px;font-weight:700;">${esc(sel.name)} · ${esc(sel.area)}</div>
                                <div style="font-size:13px;color:var(--muted);">${sel.qrLocked ? 'Đang khóa QR cho: ' + esc(sel.qrLockedDeviceHint || 'Thiết bị khách') : 'Mã QR đang sẵn sàng cho khách quét'}</div>
                              </div>
                              <button class="btn btn-secondary" style="min-height:34px;padding:0 12px;font-size:13px;" onclick="showTableQr('${sel.id}')">Xem mã QR</button>
                            </div>

                            <div style="display:flex;flex-wrap:wrap;gap:8px;margin-bottom:14px;">
                              ${sel.qrLocked ? `<button class="btn btn-danger" style="min-height:36px;font-size:13px;" onclick="unlockQr('${sel.id}',false)">Mở khóa QR bàn</button>` : ''}
                              <button class="btn btn-subtle" style="min-height:36px;font-size:13px;" onclick="unlockQr('${sel.id}',true)">Đổi mã QR mới</button>
                              ${sel.status === 'CLEANING' ? `<button class="btn btn-ok" style="min-height:36px;font-size:13px;" onclick="cleanTable('${sel.id}')">Xác nhận dọn xong</button>` : ''}
                              ${due > 0 && sel.status === 'SERVING' ? `<button class="btn btn-primary" style="min-height:36px;font-size:13px;" onclick="reqTablePay('${sel.id}')">Chuyển chờ thanh toán</button>` : ''}
                            </div>

                            <div style="border-top:1px solid var(--border);padding-top:12px;">
                              <div style="display:flex;justify-content:space-between;margin-bottom:8px;">
                                <span style="font-weight:600;">Các món của bàn</span>
                                <strong class="num">${fmtVnd(due)}</strong>
                              </div>
                              ${!orders.length ? `<div style="color:var(--muted);font-size:13.5px;padding:12px 0;">Chưa có món nào trong phiên này.</div>` :
                                orders.flatMap(o => o.items.map(i => ({o, i}))).map(({o, i}) => `
                                  <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;padding:8px 0;border-bottom:1px solid var(--surface-2);">
                                    <div>
                                      <div style="font-weight:600;font-size:14px;">${i.quantity}x ${esc(i.menuItemName)}</div>
                                      ${i.optionsSummary ? `<div style="font-size:12px;color:var(--muted);">${esc(i.optionsSummary)}</div>` : ''}
                                      ${i.note ? `<div style="font-size:12px;color:var(--accent);">${esc(i.note)}</div>` : ''}
                                    </div>
                                    <div style="display:flex;align-items:center;gap:6px;">
                                      ${i.status === 'READY'
                                        ? `<button class="btn btn-ok" style="min-height:32px;padding:0 10px;font-size:12.5px;" onclick="updItem('${o.id}','${i.id}','SERVED')">Giao món</button>`
                                        : `<span class="badge b-neutral">${esc(i.statusLabel)}</span>`}
                                    </div>
                                  </div>
                                `).join('')}
                            </div>
                          </div>
                        </div>`;
                    }

                    function buildBaristaTab() {
                      const tickets = [];
                      state.orders.forEach(o => {
                        o.items.forEach(i => {
                          if (i.status === 'NEW' || i.status === 'IN_PROGRESS') tickets.push({ o, i });
                        });
                      });
                      tickets.sort((a, b) => a.o.createdAt - b.o.createdAt);

                      if (!tickets.length) {
                        return `<div class="card" style="text-align:center;padding:36px 20px;color:var(--muted);">Hiện không có món nào đang chờ pha chế.</div>`;
                      }
                      return `
                        <div style="font-weight:700;font-size:16px;margin-bottom:12px;">Hàng chờ pha chế theo thứ tự nhận (${tickets.length} món)</div>
                        <div style="display:grid;grid-template-columns:repeat(auto-fill,minmax(290px,1fr));gap:12px;">
                          ${tickets.map(({o, i}) => `
                            <div class="card">
                              <div style="display:flex;justify-content:space-between;margin-bottom:6px;">
                                <span class="badge b-info">${esc(o.tableName)} · Lượt #${o.roundNumber}</span>
                                <span style="font-size:12px;color:var(--muted);">${new Date(o.createdAt).toLocaleTimeString('vi-VN',{hour:'2-digit',minute:'2-digit'})}</span>
                              </div>
                              <div style="font-size:16px;font-weight:700;margin:6px 0 4px;">${i.quantity}x ${esc(i.menuItemName)}</div>
                              ${i.optionsSummary ? `<div style="font-size:13px;color:var(--muted);margin-bottom:4px;">${esc(i.optionsSummary)}</div>` : ''}
                              ${i.note ? `<div style="font-size:13px;color:var(--accent);font-weight:600;margin-bottom:8px;">Lưu ý: ${esc(i.note)}</div>` : ''}
                              <div style="margin-top:10px;">
                                ${i.status === 'NEW'
                                  ? `<button class="btn btn-primary" style="width:100%;" onclick="updItem('${o.id}','${i.id}','IN_PROGRESS')">Bắt đầu pha chế</button>`
                                  : `<button class="btn btn-ok" style="width:100%;" onclick="updItem('${o.id}','${i.id}','READY')">Báo món đã sẵn sàng</button>`}
                              </div>
                            </div>
                          `).join('')}
                        </div>`;
                    }

                    function buildCashierTab() {
                      const payable = state.activeSessions.filter(s => sessionTotal(s.id) > 0 && (s.status === 'OPEN' || s.status === 'WAITING_PAYMENT'));
                      if (!payable.length) {
                        return `<div class="card" style="text-align:center;padding:36px 20px;color:var(--muted);">Chưa có bàn nào cần thanh toán.</div>`;
                      }
                      const cur = payable.find(s => s.id === selSessionId) || payable[0];
                      selSessionId = cur.id;
                      const total = sessionTotal(cur.id);
                      const orders = state.orders.filter(o => o.sessionId === cur.id);

                      return `
                        <div class="split">
                          <div style="display:flex;flex-direction:column;gap:10px;">
                            <div style="font-weight:700;font-size:16px;">Bàn đang có hóa đơn (${payable.length})</div>
                            ${payable.map(s => `
                              <div class="card ${s.id===cur.id?'sel':''}" style="cursor:pointer;display:flex;justify-content:space-between;align-items:center;" onclick="selSessionId='${s.id}';renderPos()">
                                <div>
                                  <div style="font-weight:700;">${esc(s.tableName)}</div>
                                  <div style="font-size:12.5px;color:var(--muted);">${s.status==='WAITING_PAYMENT' ? 'Khách đang gọi thanh toán' : 'Đang phục vụ'}</div>
                                </div>
                                <strong class="num" style="font-size:16px;">${fmtVnd(sessionTotal(s.id))}</strong>
                              </div>
                            `).join('')}
                          </div>

                          <div class="card">
                            <div style="font-size:18px;font-weight:700;margin-bottom:10px;">Thanh toán · ${esc(cur.tableName)}</div>
                            <div style="margin-bottom:14px;max-height:240px;overflow-y:auto;">
                              ${orders.flatMap(o => o.items).filter(i => i.status !== 'CANCELLED').map(i => `
                                <div style="display:flex;justify-content:space-between;padding:6px 0;border-bottom:1px solid var(--surface-2);font-size:14px;">
                                  <span>${i.quantity}x ${esc(i.menuItemName)}</span>
                                  <span class="num">${fmtVnd(i.lineTotal)}</span>
                                </div>
                              `).join('')}
                            </div>
                            <div style="display:flex;justify-content:space-between;font-size:18px;font-weight:700;margin-bottom:14px;">
                              <span>Tổng thanh toán</span>
                              <span class="num">${fmtVnd(total)}</span>
                            </div>
                            <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">
                              <button class="btn btn-primary" onclick="paySession('${cur.id}','CASH',${total})">Thu tiền mặt</button>
                              <button class="btn btn-ok" onclick="paySession('${cur.id}','BANK_TRANSFER',${total})">Đã nhận chuyển khoản</button>
                            </div>
                          </div>
                        </div>`;
                    }

                    function buildManagerTab() {
                      const rep = state.report || {};
                      return `
                        <div class="kpi-row">
                          <div class="card"><div style="color:var(--muted);font-size:13px;">Doanh thu thực thu hôm nay</div><div class="num" style="font-size:22px;font-weight:700;margin-top:4px;">${fmtVnd(rep.totalRevenue || 0)}</div></div>
                          <div class="card"><div style="color:var(--muted);font-size:13px;">Số hóa đơn đã thanh toán</div><div class="num" style="font-size:22px;font-weight:700;margin-top:4px;">${rep.paidBillsCount || 0} đơn</div></div>
                          <div class="card"><div style="color:var(--muted);font-size:13px;">Tiền mặt / Chuyển khoản</div><div class="num" style="font-size:15px;font-weight:700;margin-top:8px;">${fmtVnd(rep.cashRevenue || 0)} / ${fmtVnd(rep.bankTransferRevenue || 0)}</div></div>
                        </div>
                        <div class="card">
                          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
                            <strong style="font-size:16px;">Quản lý nhanh trạng thái Còn món / Hết món</strong>
                            <a class="btn btn-secondary" style="min-height:34px;font-size:13px;text-decoration:none;" href="/qr-sheet?auth=${encodeURIComponent(authToken)}" target="_blank">Mở bảng In 12 Mã QR</a>
                          </div>
                          <div style="display:grid;grid-template-columns:repeat(auto-fill,minmax(260px,1fr));gap:10px;">
                            ${state.menuItems.map(m => `
                              <div style="border:1px solid var(--border);border-radius:10px;padding:10px 12px;display:flex;justify-content:space-between;align-items:center;gap:8px;">
                                <div>
                                  <div style="font-weight:600;font-size:14px;">${esc(m.name)}</div>
                                  <div class="num" style="font-size:12.5px;color:var(--muted);">${fmtVnd(m.price)}</div>
                                </div>
                                <button class="btn ${m.available?'btn-secondary':'btn-primary'}" style="min-height:32px;padding:0 10px;font-size:12.5px;"
                                  onclick="toggleMenu('${m.id}',${!m.available})">${m.available ? 'Đánh dấu Hết' : 'Mở bán lại'}</button>
                              </div>
                            `).join('')}
                          </div>
                        </div>`;
                    }

                    function showTableQr(tableId) {
                      const t = state.tables.find(x => x.id === tableId);
                      if (!t) return;
                      const url = t.qrUrl || (location.origin + '/q/' + t.code + '?k=' + t.qrToken);
                      document.getElementById('qrModalBody').innerHTML = `
                        <div style="font-size:18px;font-weight:700;margin-bottom:2px;">${esc(t.name)} · ${esc(t.area)}</div>
                        <div style="font-size:13px;color:var(--muted);margin-bottom:12px;">${t.qrLocked ? 'Đang khóa cho: ' + esc(t.qrLockedDeviceHint) : 'Sẵn sàng cho khách quét'}</div>
                        <img src="/api/qr.svg?text=${encodeURIComponent(url)}" style="width:210px;height:210px;display:block;margin:0 auto 10px;" alt="QR">
                        <a href="${esc(url)}" target="_blank" style="display:block;font-size:12px;color:var(--accent);word-break:break-all;margin-bottom:14px;">${esc(url)}</a>
                        <button class="btn btn-secondary" style="width:100%;" onclick="document.getElementById('qrModal').classList.remove('open')">Đóng</button>`;
                      document.getElementById('qrModal').classList.add('open');
                    }

                    async function act(path, body, msg) {
                      const r = await sapi('POST', path, { requestId: uid(), ...body });
                      if (!r.ok) { showToast(r.message || 'Thao tác không thành công'); return; }
                      state = r.snapshot;
                      renderPos();
                      if (msg) showToast(msg);
                    }

                    function unlockQr(tableId, rotateToken) { act('/api/staff/unlock-qr', { tableId, rotateToken }, rotateToken ? 'Đã đổi mã QR mới cho bàn' : 'Đã mở khóa QR bàn'); }
                    function cleanTable(tableId) { act('/api/staff/clean-table', { tableId }, 'Đã đóng và dọn bàn'); }
                    function reqTablePay(tableId) { act('/api/staff/request-payment', { tableId }, 'Đã chuyển sang chờ thanh toán'); }
                    function updItem(orderId, orderItemId, targetStatus) { act('/api/staff/item-status', { orderId, orderItemId, targetStatus }, 'Đã cập nhật trạng thái món'); }
                    function resolveCall(callId) { act('/api/staff/resolve-call', { callId }, 'Đã đánh dấu hỗ trợ xong'); }
                    function paySession(sessionId, method, amountTendered) {
                      act('/api/staff/process-payment', { sessionId, method, amountTendered, closeTableImmediately: true, note: '' }, 'Đã ghi nhận thanh toán & mở khóa bàn');
                    }
                    function toggleMenu(menuItemId, available) { act('/api/staff/toggle-menu', { menuItemId, available }, 'Đã cập nhật thực đơn'); }

                    function startPoll() {
                      clearInterval(window.__spoll);
                      window.__spoll = setInterval(async () => {
                        if (!authToken) return;
                        try {
                          const r = await sapi('GET', '/api/staff/state');
                          if (r.ok && (!state || r.snapshot.stateVersion !== state.stateVersion)) {
                            state = r.snapshot;
                            renderPos();
                          }
                        } catch (e) {}
                      }, 2500);
                    }

                    init();
                  </script>
                </body>
                </html>
                """;
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
