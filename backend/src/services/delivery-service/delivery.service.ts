import { Injectable, Logger, NotFoundException } from '@nestjs/common';
import { DeliveryProviderCode, DeliveryStatus } from '@prisma/client';
import { InternalHttpClient, SERVICE_URLS } from '../../shared/http/internal-client';
import { PrismaService } from '../../shared/prisma/prisma.service';
import { AhaMoveDeliveryAdapter } from './providers/ahamove.adapter';
import { IDeliveryProvider } from './providers/delivery-provider.interface';
import { LalamoveDeliveryAdapter } from './providers/lalamove.adapter';
import { SimulatorDeliveryAdapter } from './providers/simulator.adapter';

@Injectable()
export class DeliveryService {
  private readonly logger = new Logger(DeliveryService.name);
  private readonly providers: Record<DeliveryProviderCode, IDeliveryProvider>;

  constructor(
    private readonly prisma: PrismaService,
    private readonly http: InternalHttpClient,
  ) {
    this.providers = {
      [DeliveryProviderCode.SIMULATOR]: new SimulatorDeliveryAdapter(),
      [DeliveryProviderCode.AHAMOVE]: new AhaMoveDeliveryAdapter(),
      [DeliveryProviderCode.LALAMOVE]: new LalamoveDeliveryAdapter(),
    };
  }

  private getProvider(code?: DeliveryProviderCode): IDeliveryProvider {
    const resolved = code ?? DeliveryProviderCode.SIMULATOR;
    return this.providers[resolved] ?? this.providers[DeliveryProviderCode.SIMULATOR];
  }

  /** Báo giá cước vận chuyển theo km thực tế và lưu quote có hạn 5 phút. */
  async createQuote(dto: {
    storeId: string;
    userId: string;
    providerCode?: DeliveryProviderCode;
    pickupLat: number;
    pickupLng: number;
    dropoffLat: number;
    dropoffLng: number;
    dropoffAddress: string;
  }) {
    const provider = this.getProvider(dto.providerCode);
    const quoted = await provider.getQuote(dto);
    const expiresAt = new Date(Date.now() + 5 * 60 * 1000);

    const saved = await this.prisma.deliveryQuote.create({
      data: {
        storeId: dto.storeId,
        userId: dto.userId,
        providerCode: quoted.providerCode,
        pickupLat: dto.pickupLat,
        pickupLng: dto.pickupLng,
        dropoffLat: dto.dropoffLat,
        dropoffLng: dto.dropoffLng,
        dropoffAddress: dto.dropoffAddress,
        distanceKm: quoted.distanceKm,
        estimatedDurationMin: quoted.estimatedDurationMin,
        shippingFee: quoted.shippingFee,
        expiresAt,
      },
    });
    this.logger.log(`Quote ${saved.providerCode}: ${saved.distanceKm} km -> ${saved.shippingFee}đ`);
    return saved;
  }

  /** So sánh nhanh báo giá AhaMove vs Lalamove cho khách chọn. */
  async compareProviderQuotes(dto: {
    pickupLat: number;
    pickupLng: number;
    dropoffLat: number;
    dropoffLng: number;
    dropoffAddress: string;
  }) {
    const [ahamove, lalamove, simulator] = await Promise.all([
      this.providers.AHAMOVE.getQuote(dto),
      this.providers.LALAMOVE.getQuote(dto),
      this.providers.SIMULATOR.getQuote(dto),
    ]);
    return { providers: [ahamove, lalamove, simulator] };
  }

  /** Tạo vận đơn tự động sang 3PL khi chủ quán bấm "Gọi Shipper". */
  async dispatchDelivery(dto: any) {
    const provider = this.getProvider(dto.providerCode);
    const created = await provider.createOrder(dto);

    const delivery = await this.prisma.delivery.create({
      data: {
        orderId: dto.orderId,
        orderCode: dto.orderCode ?? '',
        storeId: dto.storeId,
        customerId: dto.customerId,
        providerCode: provider.providerCode,
        providerOrderId: created.providerOrderId,
        status: DeliveryStatus.FINDING_DRIVER,
        distanceKm: dto.distanceKm ?? 2.5,
        quotedFee: dto.quotedFee ?? 18000,
        codAmount: dto.codAmount ?? 0,
        pickupAddress: dto.pickupAddress,
        pickupPhone: dto.pickupPhone ?? '',
        dropoffAddress: dto.dropoffAddress,
        dropoffPhone: dto.dropoffPhone ?? '',
        recipientName: dto.recipientName ?? '',
        deliveryNote: dto.deliveryNote ?? '',
        trackingUrl: created.trackingUrl,
      },
    });

    this.logger.log(
      `Dispatched ${delivery.providerOrderId} (${delivery.providerCode}) | COD=${delivery.codAmount}đ`,
    );
    await this.http.emitRealtimeEvent({
      rooms: ['simulator:dashboard', `store:${delivery.storeId}`],
      eventName: 'delivery.created',
      payload: { delivery },
    });
    return delivery;
  }

  /**
   * Webhook Receiver (Idempotent):
   * Đồng bộ Tên/SĐT/Biển số tài xế và 4 mốc giao hàng (Đến quán -> Đã lấy -> Đang giao -> Hoàn thành)
   * về Order Service và đẩy Push/WebSocket cho App Khách + App Quán.
   */
  async processWebhook(providerCode: DeliveryProviderCode, payload: any) {
    const provider = this.getProvider(providerCode);
    const event = provider.parseWebhook(payload);

    // Chống xử lý trùng sự kiện Webhook bằng khóa unique providerEventId
    const duplicate = await this.prisma.deliveryEvent.findUnique({
      where: { providerEventId: event.providerEventId },
    });
    if (duplicate) {
      this.logger.warn(`Duplicate webhook ignored: ${event.providerEventId}`);
      return { ignored: true, reason: 'duplicate_event', providerEventId: event.providerEventId };
    }

    const delivery = await this.prisma.delivery.findUnique({
      where: { providerOrderId: event.providerOrderId },
    });
    if (!delivery) {
      throw new NotFoundException(`Không tìm thấy vận đơn ${event.providerOrderId}.`);
    }

    const now = event.occurredAt;
    const updated = await this.prisma.$transaction(async (tx) => {
      await tx.deliveryEvent.create({
        data: {
          deliveryId: delivery.id,
          providerEventId: event.providerEventId,
          status: event.status,
          note: event.note ?? '',
          rawPayload: payload,
          occurredAt: now,
        },
      });

      return tx.delivery.update({
        where: { id: delivery.id },
        data: {
          status: event.status,
          ...(event.driverName ? { driverName: event.driverName } : {}),
          ...(event.driverPhone ? { driverPhone: event.driverPhone } : {}),
          ...(event.licensePlate ? { licensePlate: event.licensePlate } : {}),
          ...(event.status === DeliveryStatus.DRIVER_ASSIGNED && !delivery.assignedAt
            ? { assignedAt: now }
            : {}),
          ...(event.status === DeliveryStatus.DRIVER_ARRIVED && !delivery.arrivedAt
            ? { arrivedAt: now }
            : {}),
          ...(event.status === DeliveryStatus.PICKED_UP && !delivery.pickedUpAt
            ? { pickedUpAt: now }
            : {}),
          ...(event.status === DeliveryStatus.DELIVERED && !delivery.deliveredAt
            ? { deliveredAt: now }
            : {}),
        },
        include: { events: { orderBy: { occurredAt: 'asc' } } },
      });
    });

    // Gọi sang Order Service để đồng bộ trạng thái & bắn thông báo báo rung tới App Khách
    await this.http.request(
      SERVICE_URLS.ORDER,
      `/api/orders/internal/${delivery.orderId}/delivery-sync`,
      {
        method: 'POST',
        body: {
          deliveryStatus: updated.status,
          driverName: updated.driverName,
          driverPhone: updated.driverPhone,
          licensePlate: updated.licensePlate,
          providerCode: updated.providerCode,
          trackingUrl: updated.trackingUrl,
          note: event.note,
        },
      },
    );

    this.logger.log(`Webhook processed: ${updated.providerOrderId} -> ${updated.status}`);
    return updated;
  }

  listDeliveries() {
    return this.prisma.delivery.findMany({
      orderBy: { createdAt: 'desc' },
      take: 30,
      include: { events: { orderBy: { occurredAt: 'asc' } } },
    });
  }

  getByOrderId(orderId: string) {
    return this.prisma.delivery.findUnique({
      where: { orderId },
      include: { events: { orderBy: { occurredAt: 'asc' } } },
    });
  }
}
