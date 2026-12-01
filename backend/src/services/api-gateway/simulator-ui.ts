/** Giao diện Web mô phỏng tài xế đối tác 3PL (AhaMove/Lalamove) phục vụ kiểm thử luồng Webhook giao hàng. */
export const SIMULATOR_HTML = `<!DOCTYPE html>
<html lang="vi">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Mộc Bánh Mì • 3PL Driver Simulator (AhaMove / Lalamove Webhook)</title>
  <style>
    body { font-family: system-ui, -apple-system, sans-serif; background: #f8f7f4; color: #111827; margin: 0; padding: 24px; }
    .wrap { max-width: 980px; margin: 0 auto; }
    h1 { color: #111827; margin-bottom: 6px; font-weight: 800; letter-spacing: -0.02em; }
    .brand { color: #c2410c; }
    .sub { color: #6b7280; margin-bottom: 20px; }
    .card { background: #fff; border: 1px solid #e7e5e4; border-radius: 16px; padding: 18px; margin-bottom: 16px; box-shadow: 0 1px 4px rgba(17,24,39,0.04); }
    .row { display: flex; flex-wrap: wrap; gap: 10px; align-items: center; justify-content: space-between; }
    .badge { padding: 4px 10px; border-radius: 999px; font-weight: 700; font-size: 12px; background: #fff7ed; color: #c2410c; border: 1px solid #fed7aa; }
    .meta { font-size: 14px; color: #374151; margin: 10px 0; line-height: 1.55; }
    .actions { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 12px; }
    button { border: none; border-radius: 10px; padding: 10px 14px; font-weight: 700; cursor: pointer; font-size: 13px; }
    .btn-primary { background: #c2410c; color: #fff; }
    .btn-step { background: #1e293b; color: #fff; }
    .btn-done { background: #15803d; color: #fff; }
    .btn-warn { background: #b45309; color: #fff; }
    .btn-refresh { background: #111827; color: #fff; }
    button:disabled { opacity: 0.45; cursor: not-allowed; }
    code { background: #f3f4f6; padding: 2px 6px; border-radius: 4px; }
  </style>
</head>
<body>
  <div class="wrap">
    <div class="row">
      <div>
        <h1><span class="brand">Mộc Bánh Mì</span> • 3PL Driver Simulator</h1>
        <div class="sub">Chủ động ghép tài xế &amp; bắn Webhook tiến độ giao hàng theo thời gian thực tới App Khách &amp; Bếp KDS</div>
      </div>
      <button class="btn-refresh" onclick="loadDeliveries()">Làm mới danh sách</button>
    </div>
    <div id="list">Đang tải vận đơn...</div>
  </div>
  <script>
    async function loadDeliveries() {
      const res = await fetch('/api/delivery/list');
      const items = await res.json();
      const el = document.getElementById('list');
      if (!items.length) {
        el.innerHTML = '<div class="card">Chưa có vận đơn nào. Hãy bấm <b>"Gọi Shipper"</b> trên App Chủ quán!</div>';
        return;
      }
      el.innerHTML = items.map(d => \`
        <div class="card">
          <div class="row">
            <div><b>\${d.orderCode || d.orderId}</b> &bull; <code>\${d.providerOrderId}</code> (\${d.providerCode})</div>
            <span class="badge">\${d.status}</span>
          </div>
          <div class="meta">
            <div><b>Lấy hàng:</b> \${d.pickupAddress} (\${d.pickupPhone})</div>
            <div><b>Giao đến:</b> \${d.recipientName} — \${d.dropoffAddress} (\${d.dropoffPhone})</div>
            <div><b>Khoảng cách:</b> \${d.distanceKm} km &bull; <b>Phí ship:</b> \${Number(d.quotedFee).toLocaleString('vi-VN')}đ &bull; <b>Thu hộ (COD):</b> <b style="color:#dc2626">\${Number(d.codAmount).toLocaleString('vi-VN')}đ</b></div>
            <div><b>Ghi chú:</b> \${d.deliveryNote || '(không)'}</div>
            <div><b>Tài xế:</b> \${d.driverName ? d.driverName + ' — ' + d.driverPhone + ' — ' + d.licensePlate : 'Chưa ghép tài xế'}</div>
          </div>
          <div class="actions">
            <button class="btn-primary" onclick="sendWebhook('\${d.providerCode}', '\${d.providerOrderId}', 'DRIVER_ASSIGNED', true)">1. Ghép Tài xế</button>
            <button class="btn-step" onclick="sendWebhook('\${d.providerCode}', '\${d.providerOrderId}', 'DRIVER_ARRIVED')">2. Đã đến quán</button>
            <button class="btn-step" onclick="sendWebhook('\${d.providerCode}', '\${d.providerOrderId}', 'PICKED_UP')">3. Đã lấy món</button>
            <button class="btn-step" onclick="sendWebhook('\${d.providerCode}', '\${d.providerOrderId}', 'IN_TRANSIT')">4. Đang giao</button>
            <button class="btn-done" onclick="sendWebhook('\${d.providerCode}', '\${d.providerOrderId}', 'DELIVERED')">5. Hoàn thành</button>
            <button class="btn-warn" onclick="simulateOverdue('\${d.orderId}')">Demo SLA Giao quá lâu (45p)</button>
          </div>
        </div>
      \`).join('');
    }

    async function sendWebhook(provider, providerOrderId, status, includeDriver = false) {
      const payload = {
        eventId: 'evt-' + providerOrderId + '-' + status + '-' + Date.now(),
        providerOrderId,
        status,
        ...(includeDriver ? {
          driverName: 'Nguyễn Văn Hùng',
          driverPhone: '0938777888',
          licensePlate: '59-X3 886.99'
        } : {})
      };
      await fetch('/webhooks/delivery/' + provider.toLowerCase(), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
      });
      await loadDeliveries();
    }

    async function simulateOverdue(orderId) {
      await fetch('/api/orders/' + orderId + '/simulate-sla-overdue', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ minutesAgo: 45 })
      });
      alert('Đã mô phỏng đơn giao quá 45 phút! Hãy mở tab Đang giao trên App Chủ quán để xem cảnh báo đỏ.');
    }

    loadDeliveries();
    setInterval(loadDeliveries, 4000);
  </script>
</body>
</html>`;
