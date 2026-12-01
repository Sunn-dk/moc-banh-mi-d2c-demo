import {
  BadRequestException,
  Injectable,
  Logger,
  NotFoundException,
} from '@nestjs/common';
import {
  OrderStatus,
  PaymentMethod,
  PaymentStatus,
  RefundStatus,
} from '@prisma/client';
import {
  analyzeKitchenNote,
  assertValidOrderTransition,
  calculateCodAmount,
  evaluateDeliverySlaRisk,
  OrderStatusType,
} from '../../shared/domain/order-state-machine';
import { InternalHttpClient, SERVICE_URLS } from '../../shared/http/internal-client';
import { PrismaService } from '../../shared/prisma/prisma.service';
import { CartService } from './cart.service';

@Injectable()
export class OrderService {
  private readonly logger = new Logger(OrderService.name);

  constructor(
    private readonly prisma: PrismaService,
    private readonly http: InternalHttpClient,
    private readonly cartService: CartService,
  ) {}

  private generateOrderCode(): string {
    const now = new Date();
    const ymd = `${now.getFullYear()}${String(now.getMonth() + 1).padStart(2, '0')}${String(now.getDate()).padStart(2, '0')}`;
    const rand = Math.floor(1000 + Math.random() * 9000);
    return `BM-${ymd}-${rand}`;
  }

  private async fetchStore(storeId: string) {
    return this.http.request<any>(SERVICE_URLS.CATALOG, `/api/stores/${storeId}`);
  }

  /**
   * Xem trước hóa đơn Checkout: (Tiền món + Topping) - Giảm giá voucher + Phí ship 3PL (0đ nếu ghé quán lấy).
   */
  async previewCheckout(
    userId: string,
    dto: {
      storeId: string;
      fulfillmentType?: 'DELIVERY' | 'PICKUP';
      dropoffAddress?: string;
      dropoffLat?: number;
      dropoffLng?: number;
      voucherCode?: string;
      providerCode?: 'SIMULATOR' | 'AHAMOVE' | 'LALAMOVE';
    },
  ) {
    const [store, cart] = await Promise.all([
      this.fetchStore(dto.storeId),
      this.cartService.getCart(userId, dto.storeId),
    ]);

    if (cart.items.length === 0) {
      throw new BadRequestException('Giỏ hàng đang trống.');
    }

    const isPickup = dto.fulfillmentType === 'PICKUP';

    // Nếu khách Ghé quán lấy -> miễn phí ship & dự kiến 10 phút tại quầy
    const quote = isPickup
      ? {
          id: null,
          providerCode: 'SIMULATOR',
          distanceKm: 0,
          estimatedDurationMin: 10,
          shippingFee: 0,
          expiresAt: null,
        }
      : await this.http.request<any>(SERVICE_URLS.DELIVERY, '/api/delivery/quote', {
          method: 'POST',
          body: {
            storeId: store.id,
            userId,
            providerCode: dto.providerCode || process.env.DEFAULT_DELIVERY_PROVIDER || 'SIMULATOR',
            pickupLat: store.lat,
            pickupLng: store.lng,
            dropoffLat: dto.dropoffLat ?? store.lat,
            dropoffLng: dto.dropoffLng ?? store.lng,
            dropoffAddress: dto.dropoffAddress || store.address,
          },
        });

    // Kiểm tra voucher bên Catalog Service (chỉ áp dụng lên itemsSubtotal, không trừ phí ship)
    let discountAmount = 0;
    let voucherApplied = false;
    let voucherError: string | undefined;

    if (dto.voucherCode?.trim()) {
      const voucherPreview = await this.http.request<any>(
        SERVICE_URLS.CATALOG,
        '/api/vouchers/internal/preview',
        {
          method: 'POST',
          body: {
            storeId: store.id,
            code: dto.voucherCode.trim(),
            userId,
            itemsSubtotal: cart.itemsSubtotal,
          },
        },
      );
      if (voucherPreview.valid) {
        discountAmount = Math.min(voucherPreview.discountAmount, cart.itemsSubtotal);
        voucherApplied = true;
      } else {
        voucherError = voucherPreview.reason;
      }
    }

    const finalTotal = cart.itemsSubtotal - discountAmount + quote.shippingFee;

    return {
      storeAvailability: store.availability,
      items: cart.items,
      itemsSubtotal: cart.itemsSubtotal,
      discountAmount,
      shippingFee: quote.shippingFee,
      finalTotal,
      voucherApplied,
      voucherCode: voucherApplied ? dto.voucherCode?.trim().toUpperCase() : null,
      voucherError: voucherError ?? null,
      quote,
    };
  }

  /**
   * Tạo đơn hàng chính thức: kiểm tra lịch mở cửa 3 tầng & giờ hẹn (scheduledAt),
   * lưu snapshot bất biến, xử lý thanh toán / khóa lượt voucher atomic và phát sự kiện KDS.
   */
  async createOrder(
    userId: string,
    dto: {
      storeId: string;
      fulfillmentType?: 'DELIVERY' | 'PICKUP';
      recipientName: string;
      recipientPhone: string;
      dropoffAddress?: string;
      dropoffLat?: number;
      dropoffLng?: number;
      deliveryNote?: string;
      customerNote?: string;
      scheduledAt?: string;
      voucherCode?: string;
      paymentMethod?: PaymentMethod;
      providerCode?: 'SIMULATOR' | 'AHAMOVE' | 'LALAMOVE';
      idempotencyKey?: string;
    },
  ) {
    if (dto.idempotencyKey) {
      const existing = await this.prisma.order.findUnique({
        where: { idempotencyKey: dto.idempotencyKey },
        include: { items: { include: { modifiers: true } }, payment: true },
      });
      if (existing) return existing;
    }

    const isPickup = dto.fulfillmentType === 'PICKUP';
    const scheduledSlot = dto.scheduledAt?.trim() || null;
    const preview = await this.previewCheckout(userId, {
      storeId: dto.storeId,
      fulfillmentType: isPickup ? 'PICKUP' : 'DELIVERY',
      dropoffAddress: dto.dropoffAddress,
      dropoffLat: dto.dropoffLat,
      dropoffLng: dto.dropoffLng,
      voucherCode: dto.voucherCode,
      providerCode: dto.providerCode,
    });

    if (!preview.storeAvailability?.isOpen && !scheduledSlot) {
      throw new BadRequestException(
        preview.storeAvailability?.reason || 'Quán hiện đang bận hoặc đóng cửa, vui lòng chọn Hẹn giờ nhận bánh.',
      );
    }

    const unavailable = preview.items.find((i: any) => !i.isAvailable);
    if (unavailable) {
      throw new BadRequestException(
        `Giỏ hàng có món tạm hết hàng (${unavailable.unavailableReason || unavailable.name}). Vui lòng cập nhật giỏ hàng.`,
      );
    }

    const [store, customer] = await Promise.all([
      this.fetchStore(dto.storeId),
      this.http.request<any>(SERVICE_URLS.CATALOG, `/api/auth/internal/users/${userId}`),
    ]);

    const paymentMethod = dto.paymentMethod ?? PaymentMethod.COD;
    const codAmount = calculateCodAmount(paymentMethod, preview.finalTotal);
    const orderCode = this.generateOrderCode();

    // Nếu thanh toán trước qua Ví giả lập -> trừ số dư ngay bên Catalog Service
    let paymentStatus: PaymentStatus = PaymentStatus.UNPAID;
    if (paymentMethod === PaymentMethod.PREPAID_WALLET || paymentMethod === PaymentMethod.VNPAY_SANDBOX) {
      await this.http.request(
        SERVICE_URLS.CATALOG,
        `/api/auth/internal/users/${userId}/wallet-adjust`,
        { method: 'POST', body: { delta: -preview.finalTotal } },
      );
      paymentStatus = PaymentStatus.PAID;
    }

    // Lưu Order + OrderItems + OrderItemModifiers Snapshot trong 1 transaction
    const order = await this.prisma.order.create({
      data: {
        orderCode,
        customerId: userId,
        customerNameSnapshot: dto.recipientName || customer.fullName,
        customerPhoneSnapshot: dto.recipientPhone || customer.phone,
        storeId: store.id,
        storeNameSnapshot: store.name,
        status: OrderStatus.PENDING_CONFIRMATION,
        itemsSubtotal: preview.itemsSubtotal,
        discountAmount: preview.discountAmount,
        shippingFee: preview.shippingFee,
        finalTotal: preview.finalTotal,
        codAmount,
        voucherCode: preview.voucherApplied ? preview.voucherCode : null,
        paymentMethod,
        paymentStatus,
        deliveryAddressSnapshot: {
          fulfillmentType: isPickup ? 'PICKUP' : 'DELIVERY',
          recipientName: dto.recipientName || customer.fullName,
          recipientPhone: dto.recipientPhone || customer.phone,
          addressText: isPickup
            ? `Nhận tại quầy • ${store.address}`
            : (dto.dropoffAddress || store.address),
          lat: isPickup ? store.lat : (dto.dropoffLat ?? store.lat),
          lng: isPickup ? store.lng : (dto.dropoffLng ?? store.lng),
          deliveryNote: dto.deliveryNote ?? '',
          scheduledAt: scheduledSlot,
          distanceKm: preview.quote.distanceKm,
          providerCode: preview.quote.providerCode,
        },
        customerNote: dto.customerNote ?? '',
        idempotencyKey: dto.idempotencyKey ?? null,
        items: {
          create: preview.items.map((item: any) => {
            const noteFlags = analyzeKitchenNote(item.note);
            return {
              menuItemId: item.menuItemId,
              itemNameSnapshot: item.name,
              basePriceSnapshot: item.basePrice,
              quantity: item.quantity,
              note: item.note ?? '',
              hasSpecialNote: noteFlags.hasSpecialNote,
              isAllergyAlert: noteFlags.isAllergyAlert,
              lineTotal: item.lineTotal,
              modifiers: {
                create: (item.selectedModifiers ?? []).map((m: any) => ({
                  modifierGroupId: m.modifierGroupId,
                  modifierOptionId: m.modifierOptionId,
                  groupNameSnapshot: m.groupName,
                  optionNameSnapshot: m.optionName,
                  priceDeltaSnapshot: m.priceDelta,
                })),
              },
            };
          }),
        },
        payment: {
          create: {
            method: paymentMethod,
            amount: preview.finalTotal,
            status: paymentStatus,
            externalTransactionId:
              paymentStatus === PaymentStatus.PAID ? `TX-${Date.now()}` : null,
            paidAt: paymentStatus === PaymentStatus.PAID ? new Date() : null,
          },
        },
      },
      include: { items: { include: { modifiers: true } }, payment: true },
    });

    // Tiêu thụ lượt voucher atomic bên Catalog Service (rollback ví & đơn nếu voucher vừa hết lượt)
    if (preview.voucherApplied && preview.voucherCode) {
      try {
        await this.http.request(SERVICE_URLS.CATALOG, '/api/vouchers/internal/consume', {
          method: 'POST',
          body: {
            storeId: store.id,
            code: preview.voucherCode,
            userId,
            orderId: order.id,
            itemsSubtotal: preview.itemsSubtotal,
          },
        });
      } catch (err) {
        if (paymentStatus === PaymentStatus.PAID) {
          await this.http.request(
            SERVICE_URLS.CATALOG,
            `/api/auth/internal/users/${userId}/wallet-adjust`,
            { method: 'POST', body: { delta: preview.finalTotal } },
          );
        }
        await this.prisma.order.delete({ where: { id: order.id } });
        throw new BadRequestException((err as Error).message);
      }
    }

    await this.cartService.clearCart(userId, store.id);
    this.logger.log(`Order created: ${order.orderCode} | total=${order.finalTotal}đ | COD=${order.codAmount}đ`);

    // Bắn chuông báo đơn mới tới thiết bị Quán (Merchant KDS)
    await this.http.emitRealtimeEvent({
      rooms: [`store:${store.id}`],
      eventName: 'order.created',
      payload: {
        orderId: order.id,
        orderCode: order.orderCode,
        finalTotal: order.finalTotal,
        itemCount: order.items.length,
        hasAllergyAlert: order.items.some((i) => i.isAllergyAlert),
        scheduledAt: scheduledSlot,
        alarmBell: true,
        order,
      },
    });

    return order;
  }

  /** Chủ quán bấm "Xác nhận nhận đơn" -> báo khách "Quán đang chuẩn bị món". */
  async acceptOrder(orderId: string) {
    const order = await this.prisma.order.findUnique({ where: { id: orderId } });
    if (!order) throw new NotFoundException('Không tìm thấy đơn hàng.');
    assertValidOrderTransition(order.status as OrderStatusType, 'PREPARING');

    const updated = await this.prisma.order.update({
      where: { id: orderId },
      data: { status: OrderStatus.PREPARING, acceptedAt: new Date() },
      include: { items: { include: { modifiers: true } }, payment: true, refunds: true },
    });

    this.logger.log(`Order ${updated.orderCode} accepted by merchant -> PREPARING`);
    await this.http.emitRealtimeEvent({
      rooms: [`user:${updated.customerId}`, `order:${updated.id}`, `store:${updated.storeId}`],
      eventName: 'order.status_updated',
      payload: {
        orderId: updated.id,
        orderCode: updated.orderCode,
        status: updated.status,
        title: 'Quán đang chuẩn bị món',
        message: `Đơn ${updated.orderCode} đã được quán xác nhận và đang nấu!`,
        vibrate: true,
        order: updated,
      },
    });
    return updated;
  }

  /**
   * Kiểm soát tồn kho đột xuất: Chủ quán từ chối đơn (VD: hết nguyên liệu đột xuất),
   * tùy chọn tắt nhanh món/tùy chọn liên quan, hoàn lượt voucher và hoàn tiền nếu đã trả trước.
   */
  async rejectOrder(
    orderId: string,
    dto: { reason: string; disableItemIds?: string[]; disableOptionIds?: string[] },
    authHeader?: string,
  ) {
    const order = await this.prisma.order.findUnique({
      where: { id: orderId },
      include: { payment: true },
    });
    if (!order) throw new NotFoundException('Không tìm thấy đơn hàng.');
    assertValidOrderTransition(order.status as OrderStatusType, 'REJECTED');

    const reason = dto.reason?.trim() || 'Quán tạm hết nguyên liệu đột xuất';

    // Hoàn tiền tự động nếu khách đã thanh toán trước
    let refundedAmount = 0;
    if (order.paymentStatus === PaymentStatus.PAID && order.payment) {
      await this.http.request(
        SERVICE_URLS.CATALOG,
        `/api/auth/internal/users/${order.customerId}/wallet-adjust`,
        { method: 'POST', body: { delta: order.finalTotal } },
      );
      await this.prisma.refund.create({
        data: {
          paymentId: order.payment.id,
          orderId: order.id,
          amount: order.finalTotal,
          reason,
          status: RefundStatus.REFUNDED,
          externalRefundId: `RF-${Date.now()}`,
          refundedAt: new Date(),
        },
      });
      await this.prisma.payment.update({
        where: { id: order.payment.id },
        data: { status: PaymentStatus.REFUNDED },
      });
      refundedAmount = order.finalTotal;
    }

    // Hoàn trả lượt dùng voucher nếu đơn có áp voucher
    if (order.voucherCode) {
      await this.http
        .request(SERVICE_URLS.CATALOG, `/api/vouchers/internal/release/${order.id}`, {
          method: 'POST',
        })
        .catch(() => null);
    }

    // Tắt nhanh món/topping hết hàng nếu chủ quán chọn
    if (authHeader && dto.disableItemIds?.length) {
      for (const itemId of dto.disableItemIds) {
        await this.http
          .request(SERVICE_URLS.CATALOG, `/api/menu/items/${itemId}/availability`, {
            method: 'PATCH',
            body: { isAvailable: false },
            authHeader,
          })
          .catch(() => null);
      }
    }
    if (authHeader && dto.disableOptionIds?.length) {
      for (const optionId of dto.disableOptionIds) {
        await this.http
          .request(SERVICE_URLS.CATALOG, `/api/menu/modifier-options/${optionId}/availability`, {
            method: 'PATCH',
            body: { isAvailable: false },
            authHeader,
          })
          .catch(() => null);
      }
    }

    const updated = await this.prisma.order.update({
      where: { id: orderId },
      data: {
        status: OrderStatus.REJECTED,
        rejectReason: reason,
        paymentStatus: refundedAmount > 0 ? PaymentStatus.REFUNDED : order.paymentStatus,
      },
      include: { items: { include: { modifiers: true } }, payment: true, refunds: true },
    });

    this.logger.log(`Order ${updated.orderCode} REJECTED (${reason}) | refunded=${refundedAmount}đ`);
    const refundText =
      refundedAmount > 0
        ? ` Hệ thống đã tự động hoàn ${refundedAmount.toLocaleString('vi-VN')}đ vào tài khoản của bạn.`
        : '';

    await this.http.emitRealtimeEvent({
      rooms: [`user:${updated.customerId}`, `order:${updated.id}`, `store:${updated.storeId}`],
      eventName: 'order.rejected',
      payload: {
        orderId: updated.id,
        orderCode: updated.orderCode,
        status: updated.status,
        reason,
        refundedAmount,
        title: 'Đơn hàng bị từ chối',
        message: `Đơn ${updated.orderCode} bị từ chối: ${reason}.${refundText}`,
        vibrate: true,
        order: updated,
      },
    });
    return updated;
  }

  /**
   * Bếp đóng gói xong -> Bấm "Gọi Shipper":
   * Tự động gửi địa chỉ quán, địa chỉ khách, số tiền COD và ghi chú sang Delivery 3PL Microservice.
   */
  async dispatchShipper(
    orderId: string,
    dto?: { providerCode?: 'SIMULATOR' | 'AHAMOVE' | 'LALAMOVE' },
  ) {
    const order = await this.prisma.order.findUnique({
      where: { id: orderId },
      include: { items: true },
    });
    if (!order) throw new NotFoundException('Không tìm thấy đơn hàng.');
    assertValidOrderTransition(order.status as OrderStatusType, 'FINDING_DRIVER');

    const store = await this.fetchStore(order.storeId);
    const addr = order.deliveryAddressSnapshot as any;
    const providerCode =
      dto?.providerCode ||
      addr?.providerCode ||
      process.env.DEFAULT_DELIVERY_PROVIDER ||
      'SIMULATOR';

    const itemsSummary = order.items
      .map((i) => `${i.quantity}x ${i.itemNameSnapshot}${i.note ? ` (${i.note})` : ''}`)
      .join(', ');

    const delivery = await this.http.request<any>(SERVICE_URLS.DELIVERY, '/api/delivery/dispatch', {
      method: 'POST',
      body: {
        orderId: order.id,
        orderCode: order.orderCode,
        storeId: order.storeId,
        customerId: order.customerId,
        providerCode,
        pickupAddress: store.address,
        pickupLat: store.lat,
        pickupLng: store.lng,
        pickupPhone: store.phone,
        dropoffAddress: addr.addressText,
        dropoffLat: addr.lat,
        dropoffLng: addr.lng,
        dropoffPhone: addr.recipientPhone || order.customerPhoneSnapshot,
        recipientName: addr.recipientName || order.customerNameSnapshot,
        codAmount: order.codAmount,
        quotedFee: order.shippingFee,
        distanceKm: addr.distanceKm ?? 2.5,
        deliveryNote: [addr.deliveryNote, order.customerNote, itemsSummary].filter(Boolean).join(' | '),
      },
    });

    const updated = await this.prisma.order.update({
      where: { id: orderId },
      data: {
        status: OrderStatus.FINDING_DRIVER,
        deliveryId: delivery.id,
        dispatchedAt: new Date(),
      },
      include: { items: { include: { modifiers: true } }, payment: true },
    });

    this.logger.log(`Order ${updated.orderCode} dispatched to ${providerCode} (${delivery.providerOrderId}) | COD=${order.codAmount}đ`);
    await this.http.emitRealtimeEvent({
      rooms: [`user:${updated.customerId}`, `order:${updated.id}`, `store:${updated.storeId}`],
      eventName: 'order.status_updated',
      payload: {
        orderId: updated.id,
        orderCode: updated.orderCode,
        status: updated.status,
        title: 'Đang tìm tài xế giao hàng',
        message: `Quán đã đóng gói xong đơn ${updated.orderCode} và đang gọi shipper ${providerCode}.`,
        vibrate: true,
        order: updated,
      },
    });
    return { order: updated, delivery };
  }

  /** Khách ghé quán lấy bánh tại quầy -> Chủ quán xác nhận đã giao trực tiếp. */
  async completePickupOrder(orderId: string) {
    const order = await this.prisma.order.findUnique({ where: { id: orderId } });
    if (!order) throw new NotFoundException('Không tìm thấy đơn hàng.');
    assertValidOrderTransition(order.status as OrderStatusType, 'DELIVERED');

    const now = new Date();
    const updated = await this.prisma.order.update({
      where: { id: orderId },
      data: {
        status: OrderStatus.DELIVERED,
        deliveredAt: now,
        paymentStatus: PaymentStatus.PAID,
      },
      include: { items: { include: { modifiers: true } }, payment: true, refunds: true, review: true },
    });

    await this.prisma.payment.updateMany({
      where: { orderId },
      data: { status: PaymentStatus.PAID, paidAt: now },
    });

    this.logger.log(`Pickup order ${updated.orderCode} completed at counter -> DELIVERED`);
    await this.http.emitRealtimeEvent({
      rooms: [`user:${updated.customerId}`, `order:${updated.id}`, `store:${updated.storeId}`],
      eventName: 'order.status_updated',
      payload: {
        orderId: updated.id,
        orderCode: updated.orderCode,
        status: updated.status,
        title: 'Đã nhận bánh tại quầy!',
        message: `Cảm ơn bạn đã ghé Mộc Bánh Mì! Hãy đánh giá đơn ${updated.orderCode} nhé.`,
        vibrate: true,
        order: updated,
      },
    });
    return updated;
  }

  /** Internal callback từ Delivery Service mỗi khi nhận Webhook tài xế / tiến độ giao hàng. */
  async syncFromDeliveryWebhook(
    orderId: string,
    payload: {
      deliveryStatus: string;
      driverName?: string;
      driverPhone?: string;
      licensePlate?: string;
      providerCode?: string;
      trackingUrl?: string;
      note?: string;
    },
  ) {
    const order = await this.prisma.order.findUnique({ where: { id: orderId } });
    if (!order) throw new NotFoundException('Không tìm thấy đơn hàng để đồng bộ.');

    const statusMap: Record<string, OrderStatus> = {
      DRIVER_ASSIGNED: OrderStatus.DRIVER_ASSIGNED,
      DRIVER_ARRIVED: OrderStatus.DRIVER_ARRIVED,
      PICKED_UP: OrderStatus.PICKED_UP,
      IN_TRANSIT: OrderStatus.IN_TRANSIT,
      DELIVERED: OrderStatus.DELIVERED,
      FAILED: OrderStatus.DELIVERY_FAILED,
      CANCELLED: OrderStatus.PREPARING,
    };
    const nextStatus = statusMap[payload.deliveryStatus] ?? order.status;

    const existingDriver = (order.driverSnapshot as any) ?? {};
    const driverSnapshot: any = payload.driverName
      ? {
          driverName: payload.driverName,
          driverPhone: payload.driverPhone ?? existingDriver.driverPhone ?? '',
          licensePlate: payload.licensePlate ?? existingDriver.licensePlate ?? '',
          providerCode: payload.providerCode ?? existingDriver.providerCode ?? 'SIMULATOR',
          trackingUrl: payload.trackingUrl ?? existingDriver.trackingUrl ?? '',
        }
      : order.driverSnapshot;

    const now = new Date();
    const updated = await this.prisma.order.update({
      where: { id: orderId },
      data: {
        status: nextStatus,
        driverSnapshot: driverSnapshot ?? undefined,
        ...(nextStatus === OrderStatus.PICKED_UP && !order.pickedUpAt ? { pickedUpAt: now } : {}),
        ...(nextStatus === OrderStatus.DELIVERED
          ? { deliveredAt: now, paymentStatus: PaymentStatus.PAID }
          : {}),
      },
      include: { items: { include: { modifiers: true } }, payment: true, review: true },
    });

    if (nextStatus === OrderStatus.DELIVERED) {
      await this.prisma.payment.updateMany({
        where: { orderId },
        data: { status: PaymentStatus.PAID, paidAt: now },
      });
    }

    const labelMap: Record<string, { title: string; message: string }> = {
      DRIVER_ASSIGNED: {
        title: 'Đã tìm thấy tài xế!',
        message: `Tài xế ${payload.driverName} (${payload.licensePlate}) đang đến quán nhận món.`,
      },
      DRIVER_ARRIVED: {
        title: 'Tài xế đã đến quán',
        message: `Tài xế ${driverSnapshot?.driverName ?? ''} đã có mặt tại quán lấy món.`,
      },
      PICKED_UP: {
        title: 'Tài xế đã lấy món',
        message: `Đơn ${updated.orderCode} đã được tài xế nhận và chuẩn bị xuất phát.`,
      },
      IN_TRANSIT: {
        title: 'Đơn hàng đang trên đường giao',
        message: `Tài xế ${driverSnapshot?.driverName ?? ''} đang giao đơn ${updated.orderCode} đến bạn!`,
      },
      DELIVERED: {
        title: 'Giao hàng thành công!',
        message: `Chúc bạn ngon miệng! Hãy đánh giá đơn ${updated.orderCode} nhé.`,
      },
      DELIVERY_FAILED: {
        title: 'Giao hàng gặp sự cố',
        message: payload.note || `Đơn ${updated.orderCode} giao chưa thành công.`,
      },
    };
    const notif = labelMap[nextStatus] ?? {
      title: 'Cập nhật đơn hàng',
      message: `Trạng thái đơn ${updated.orderCode}: ${nextStatus}`,
    };

    this.logger.log(`Webhook synced order ${updated.orderCode} -> ${nextStatus}`);
    await this.http.emitRealtimeEvent({
      rooms: [`user:${updated.customerId}`, `order:${updated.id}`, `store:${updated.storeId}`],
      eventName: 'order.delivery_updated',
      payload: {
        orderId: updated.id,
        orderCode: updated.orderCode,
        status: updated.status,
        driver: driverSnapshot,
        title: notif.title,
        message: notif.message,
        vibrate: true,
        order: updated,
      },
    });
    return updated;
  }

  async listCustomerOrders(userId: string) {
    return this.prisma.order.findMany({
      where: { customerId: userId },
      orderBy: { createdAt: 'desc' },
      include: { items: { include: { modifiers: true } }, payment: true, refunds: true, review: true },
    });
  }

  async listMerchantOrders(storeId: string, status?: OrderStatus) {
    const store = await this.fetchStore(storeId).catch(() => ({ slaDeliveryWarningMinutes: 35 }));
    const orders = await this.prisma.order.findMany({
      where: { storeId, ...(status ? { status } : {}) },
      orderBy: { createdAt: 'desc' },
      include: { items: { include: { modifiers: true } }, payment: true, refunds: true, review: true },
    });

    // Tính cảnh báo SLA rủi ro (đơn giao quá lâu) ngay trên danh sách Chủ quán
    return orders.map((order) => ({
      ...order,
      slaAlert: evaluateDeliverySlaRisk({
        status: order.status as OrderStatusType,
        dispatchedAt: order.dispatchedAt,
        pickedUpAt: order.pickedUpAt,
        warningThresholdMinutes: store.slaDeliveryWarningMinutes ?? 35,
      }),
    }));
  }

  async getOrderById(orderId: string) {
    const order = await this.prisma.order.findUnique({
      where: { id: orderId },
      include: { items: { include: { modifiers: true } }, payment: true, refunds: true, review: true },
    });
    if (!order) throw new NotFoundException('Không tìm thấy đơn hàng.');
    const slaAlert = evaluateDeliverySlaRisk({
      status: order.status as OrderStatusType,
      dispatchedAt: order.dispatchedAt,
      pickedUpAt: order.pickedUpAt,
      warningThresholdMinutes: 35,
    });
    return { ...order, slaAlert };
  }

  /** Lùi mốc pickedUpAt vượt ngưỡng quy định để kiểm thử logic cảnh báo đơn giao trễ (SLA). */
  async simulateOverdueSla(orderId: string, minutesAgo = 45) {
    const past = new Date(Date.now() - minutesAgo * 60000);
    const updated = await this.prisma.order.update({
      where: { id: orderId },
      data: { pickedUpAt: past, dispatchedAt: past },
    });
    return this.getOrderById(updated.id);
  }
}
