/**
 * Kịch bản kiểm thử End-to-End trực tiếp trên 4 Microservices đang chạy thật (Ports 3000-3003 + PostgreSQL 16):
 * 1. Health check 4 Microservices qua API Gateway
 * 2. Đăng nhập Customer & Merchant
 * 3. Giỏ hàng tách dòng: 1 ổ "không hành" + 1 ổ "nhiều hành" => PHẢI là 2 dòng riêng
 * 4. Báo giá ship 3PL tự động theo km + Áp Voucher GIAM10 (chỉ trừ tiền món, KHÔNG trừ phí ship)
 * 5. Đặt đơn COD -> Chủ quán Xác nhận -> Gọi Shipper -> Webhook ghép tài xế & 4 chặng giao hàng -> DELIVERED
 * 6. Đánh giá 5 sao + Đặt lại đơn cũ (Smart Reorder)
 * 7. Đặt đơn Trả trước (Ví) -> Chủ quán Từ chối đơn (hết nguyên liệu đột xuất) -> Xác minh TỰ ĐỘNG HOÀN TIỀN 100%
 */

const GATEWAY = process.env.GATEWAY_URL || 'http://127.0.0.1:3000';

async function api<T = any>(path: string, opts: { method?: string; token?: string; body?: any } = {}): Promise<T> {
  const headers: Record<string, string> = { 'Content-Type': 'application/json' };
  if (opts.token) headers['Authorization'] = `Bearer ${opts.token}`;
  const res = await fetch(`${GATEWAY}${path}`, {
    method: opts.method ?? 'GET',
    headers,
    body: opts.body !== undefined ? JSON.stringify(opts.body) : undefined,
  });
  const text = await res.text();
  const data = text ? JSON.parse(text) : null;
  if (!res.ok) throw new Error(`HTTP ${res.status} ${opts.method ?? 'GET'} ${path}: ${JSON.stringify(data)}`);
  return data;
}

function assert(cond: unknown, msg: string) {
  if (!cond) throw new Error(`ASSERTION FAILED: ${msg}`);
}

async function main() {
  console.log('\n=== BẮT ĐẦU KIỂM THỬ END-TO-END TRỰC TIẾP 4 MICROSERVICES ===');

  // 1. Health check mesh
  const health = await api('/health');
  assert(health.gateway === 'UP', 'API Gateway must be UP');
  for (const svc of health.services) {
    assert(svc.status === 'UP', `${svc.name} must be UP`);
  }
  console.log(`[PASS 1/8] 4 Microservices Health UP: ${health.services.map((s: any) => `${s.name}(${s.status})`).join(', ')}`);

  // 2. Login Customer & Merchant
  const custLogin = await api('/api/auth/login', { method: 'POST', body: { phone: '0909000002', password: '123456' } });
  const merchLogin = await api('/api/auth/login', { method: 'POST', body: { phone: '0909000001', password: '123456' } });
  const custToken = custLogin.accessToken;
  const merchToken = merchLogin.accessToken;
  const store = await api('/api/stores/default');
  const menu = await api(`/api/menu/stores/${store.id}`);
  const mainDish = menu[0].items[0];
  const sizeLarge = mainDish.modifierGroups[0].options.find((o: any) => o.name.includes('lớn')) || mainDish.modifierGroups[0].options[0];
  const extraFilling = mainDish.modifierGroups[1].options[0];
  console.log(`[PASS 2/8] Login OK | Store="${store.name}" (${store.availability.effectiveStatus}) | Item="${mainDish.name}"`);

  // Ensure store is OPEN & cart clean
  await api(`/api/stores/${store.id}/status`, { method: 'PATCH', token: merchToken, body: { manualStatus: 'OPEN' } });
  await api(`/api/cart?storeId=${store.id}`, { method: 'DELETE', token: custToken });

  // 3. Cart line separation: 1 loaf "không hành ngò, dị ứng đậu phộng" & 1 loaf "nhiều ớt, nướng giòn"
  await api('/api/cart/items', {
    method: 'POST',
    token: custToken,
    body: { storeId: store.id, menuItemId: mainDish.id, selectedOptionIds: [sizeLarge.id, extraFilling.id], note: 'không hành ngò, dị ứng đậu phộng', quantity: 1 },
  });
  const cart = await api('/api/cart/items', {
    method: 'POST',
    token: custToken,
    body: { storeId: store.id, menuItemId: mainDish.id, selectedOptionIds: [sizeLarge.id, extraFilling.id], note: 'nhiều ớt, nướng giòn', quantity: 1 },
  });
  assert(cart.items.length === 2, `Expected 2 separate cart lines, got ${cart.items.length}`);
  assert(cart.items[0].configHash !== cart.items[1].configHash, 'Distinct notes must produce distinct configHash');
  console.log(`[PASS 3/8] Tách dòng Giỏ hàng chuẩn: ${cart.items.length} dòng riêng ("${cart.items[0].note}" vs "${cart.items[1].note}"), tạm tính=${cart.itemsSubtotal.toLocaleString('vi-VN')}đ`);

  // 4. Auto 3PL Quote + Voucher (GIAM10 only applies to food, NOT shipping)
  const preview = await api('/api/orders/preview', {
    method: 'POST',
    token: custToken,
    body: {
      storeId: store.id,
      dropoffAddress: '19 Nguyễn Hữu Thọ, Tân Phong, Quận 7, TP.HCM',
      dropoffLat: 10.732668,
      dropoffLng: 106.699769,
      voucherCode: 'GIAM10',
      providerCode: 'SIMULATOR',
    },
  });
  assert(preview.voucherApplied === true, 'GIAM10 should apply since subtotal >= 70.000đ');
  assert(preview.discountAmount === Math.floor(preview.itemsSubtotal * 0.1), 'Discount must be strictly 10% of itemsSubtotal (excluding shipping)');
  assert(preview.finalTotal === preview.itemsSubtotal - preview.discountAmount + preview.shippingFee, 'Transparent formula must hold');
  console.log(`[PASS 4/8] Báo giá Ship (${preview.quote.distanceKm} km = ${preview.shippingFee.toLocaleString('vi-VN')}đ) + Voucher GIAM10 (-${preview.discountAmount.toLocaleString('vi-VN')}đ) -> Tổng=${preview.finalTotal.toLocaleString('vi-VN')}đ`);

  // 5. Place COD order -> Merchant Accept -> Call Shipper -> 3PL Webhooks -> DELIVERED
  const order = await api('/api/orders', {
    method: 'POST',
    token: custToken,
    body: {
      storeId: store.id,
      recipientName: 'Nguyễn Minh Khang',
      recipientPhone: '0909000002',
      dropoffAddress: '19 Nguyễn Hữu Thọ, Tân Phong, Quận 7, TP.HCM',
      dropoffLat: 10.732668,
      dropoffLng: 106.699769,
      voucherCode: 'GIAM10',
      paymentMethod: 'COD',
      providerCode: 'SIMULATOR',
    },
  });
  assert(order.codAmount === order.finalTotal, 'COD order must pass full finalTotal to driver');
  assert(order.items[0].isAllergyAlert === true, 'KDS must flag allergy alert on "dị ứng đậu phộng"');

  await api(`/api/orders/${order.id}/accept`, { method: 'POST', token: merchToken });
  const dispatched = await api(`/api/orders/${order.id}/dispatch`, { method: 'POST', token: merchToken, body: { providerCode: 'SIMULATOR' } });
  const providerOrderId = dispatched.delivery.providerOrderId;

  const steps = ['DRIVER_ASSIGNED', 'DRIVER_ARRIVED', 'PICKED_UP', 'IN_TRANSIT', 'DELIVERED'];
  for (const st of steps) {
    await api('/webhooks/delivery/simulator', {
      method: 'POST',
      body: {
        eventId: `e2e-${providerOrderId}-${st}`,
        providerOrderId,
        status: st,
        ...(st === 'DRIVER_ASSIGNED' ? { driverName: 'Nguyễn Văn Hùng', driverPhone: '0938777888', licensePlate: '59-X3 886.99' } : {}),
      },
    });
  }
  const deliveredOrder = await api(`/api/orders/${order.id}`, { token: custToken });
  assert(deliveredOrder.status === 'DELIVERED', 'Order must reach DELIVERED');
  assert(deliveredOrder.driverSnapshot?.licensePlate === '59-X3 886.99', 'Driver info must sync to customer');
  console.log(`[PASS 5/8] Full Dispatch & Webhook Flow OK: ${order.orderCode} -> ${providerOrderId} -> Tài xế ${deliveredOrder.driverSnapshot.driverName} (${deliveredOrder.driverSnapshot.licensePlate}) -> DELIVERED`);

  // 6. Review 5 stars + Smart Reorder
  const rev = await api(`/api/reviews/orders/${order.id}`, {
    method: 'POST',
    token: custToken,
    body: { rating: 5, comment: 'Vỏ bánh mì giòn rụm, pate thơm, giao siêu nhanh!' },
  });
  assert(rev.rating === 5, 'Review must be 5 stars');
  const reorder = await api(`/api/cart/reorder/${order.id}`, { method: 'POST', token: custToken });
  assert(reorder.addedCount === 2 && reorder.cart.items.length === 2, 'Reorder must restore both customized lines');
  console.log(`[PASS 6/8] Đánh giá 5★ & Đặt lại đơn cũ (Reorder) khôi phục đủ ${reorder.addedCount} dòng cấu hình/ghi chú!`);

  // 7. Prepaid Order -> Merchant Reject (Out of stock) -> Verify 100% Auto-Refund
  const beforeProfile = await api('/api/auth/me', { token: custToken });
  const prepaidOrder = await api('/api/orders', {
    method: 'POST',
    token: custToken,
    body: {
      storeId: store.id,
      recipientName: 'Nguyễn Minh Khang',
      recipientPhone: '0909000002',
      dropoffAddress: '23 Nguyễn Hữu Thọ, Tân Hưng, Quận 7, TP.HCM',
      dropoffLat: 10.74115,
      dropoffLng: 106.70112,
      paymentMethod: 'PREPAID_WALLET',
      providerCode: 'SIMULATOR',
    },
  });
  assert(prepaidOrder.codAmount === 0 && prepaidOrder.paymentStatus === 'PAID', 'Prepaid order must set COD=0 and PAID');
  const rejected = await api(`/api/orders/${prepaidOrder.id}/reject`, {
    method: 'POST',
    token: merchToken,
    body: { reason: 'Hết thịt nguội xá xíu đột xuất', disableItemIds: [] },
  });
  assert(rejected.status === 'REJECTED' && rejected.paymentStatus === 'REFUNDED', 'Rejected prepaid order must auto-refund');
  const afterProfile = await api('/api/auth/me', { token: custToken });
  assert(afterProfile.walletBalance === beforeProfile.walletBalance, 'Customer wallet must be 100% restored after auto-refund');
  console.log(`[PASS 7/8] Thanh toán trước (COD=0đ) -> Từ chối hết nguyên liệu -> Hoàn tiền tự động 100% (Ví giữ nguyên ${afterProfile.walletBalance.toLocaleString('vi-VN')}đ)!`);

  // 8. D2C Pickup Order (0đ shipping) -> Accept -> Complete at counter -> DELIVERED
  await api(`/api/cart?storeId=${store.id}`, { method: 'DELETE', token: custToken });
  await api('/api/cart/items', {
    method: 'POST',
    token: custToken,
    body: { storeId: store.id, menuItemId: mainDish.id, selectedOptionIds: [sizeLarge.id], note: 'nướng giòn, cắt đôi', quantity: 1 },
  });
  const pickupPreview = await api('/api/orders/preview', {
    method: 'POST',
    token: custToken,
    body: { storeId: store.id, fulfillmentType: 'PICKUP' },
  });
  assert(pickupPreview.shippingFee === 0, 'Pickup order must have 0 shipping fee');
  const pickupOrder = await api('/api/orders', {
    method: 'POST',
    token: custToken,
    body: {
      storeId: store.id,
      fulfillmentType: 'PICKUP',
      recipientName: 'Nguyễn Minh Khang',
      recipientPhone: '0909000002',
      paymentMethod: 'COD',
    },
  });
  assert(pickupOrder.shippingFee === 0, 'Created pickup order must have 0 shipping fee');
  await api(`/api/orders/${pickupOrder.id}/accept`, { method: 'POST', token: merchToken });
  const completedPickup = await api(`/api/orders/${pickupOrder.id}/complete-pickup`, { method: 'POST', token: merchToken });
  assert(completedPickup.status === 'DELIVERED', 'Pickup order must transition to DELIVERED at counter');
  console.log(`[PASS 8/8] Ghé quán lấy (Pickup 0đ ship) -> Xác nhận bếp -> Giao tại quầy OK (${pickupOrder.orderCode})!`);

  console.log('\n🎉 TẤT CẢ 8/8 KỊCH BẢN END-TO-END TRỰC TIẾP ĐỀU PASS 100%!\n');
}

main().catch((err) => {
  console.error('\n❌ E2E FAILED:', err);
  process.exit(1);
});
