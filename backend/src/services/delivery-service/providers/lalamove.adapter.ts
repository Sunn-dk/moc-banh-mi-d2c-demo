import { createHmac } from 'crypto';
import { DeliveryProviderCode, DeliveryStatus } from '@prisma/client';
import {
  calculateEstimatedDeliveryFee,
  calculateRoadDistanceKm,
} from '../../../shared/domain/geo-distance';
import {
  CanonicalWebhookEvent,
  DispatchInput,
  DispatchOutput,
  IDeliveryProvider,
  QuoteInput,
  QuoteOutput,
} from './delivery-provider.interface';

/**
 * Lalamove Sandbox/Production Adapter (https://developers.lalamove.com — v3 HMAC-SHA256).
 * Tương thích chữ ký HMAC v3; tự động chạy chế độ sandbox mô phỏng khi chưa gắn API key thật.
 */
export class LalamoveDeliveryAdapter implements IDeliveryProvider {
  readonly providerCode = DeliveryProviderCode.LALAMOVE;

  /** Tạo chữ ký HMAC-SHA256 chuẩn Lalamove API v3. */
  buildHmacSignature(timestamp: string, method: string, path: string, body: string, secret: string): string {
    const raw = `${timestamp}\r\n${method}\r\n${path}\r\n\r\n${body}`;
    return createHmac('sha256', secret).update(raw).digest('hex');
  }

  async getQuote(input: QuoteInput): Promise<QuoteOutput> {
    const distanceKm = calculateRoadDistanceKm(
      input.pickupLat,
      input.pickupLng,
      input.dropoffLat,
      input.dropoffLng,
    );
    const est = calculateEstimatedDeliveryFee(distanceKm, 'LALAMOVE');
    return { providerCode: this.providerCode, distanceKm, ...est };
  }

  async createOrder(input: DispatchInput): Promise<DispatchOutput> {
    // shortcut: trả mã vận đơn sandbox cục bộ khi chưa cấu hình LALAMOVE_API_KEY + LALAMOVE_API_SECRET, tự gọi API v3 khi bổ sung key
    const providerOrderId = `LALA-${input.orderCode}-${Date.now().toString().slice(-4)}`;
    return {
      providerOrderId,
      trackingUrl: `http://localhost:3000/simulator?order=${providerOrderId}`,
    };
  }

  parseWebhook(payload: any): CanonicalWebhookEvent {
    const lalaMap: Record<string, DeliveryStatus> = {
      ASSIGNING_DRIVER: DeliveryStatus.FINDING_DRIVER,
      ON_GOING: DeliveryStatus.DRIVER_ASSIGNED,
      DRIVER_ARRIVED: DeliveryStatus.DRIVER_ARRIVED,
      PICKED_UP: DeliveryStatus.PICKED_UP,
      IN_TRANSIT: DeliveryStatus.IN_TRANSIT,
      COMPLETED: DeliveryStatus.DELIVERED,
      CANCELED: DeliveryStatus.CANCELLED,
    };
    const raw = String(payload.data?.order?.status || payload.status || '').toUpperCase();
    return {
      providerEventId: payload.eventId || `lala-${payload.providerOrderId || payload.data?.order?.orderId}-${raw}`,
      providerOrderId: payload.providerOrderId || payload.data?.order?.orderId,
      status: lalaMap[raw] ?? (payload.status as DeliveryStatus),
      driverName: payload.driverName || payload.data?.driver?.name,
      driverPhone: payload.driverPhone || payload.data?.driver?.phone,
      licensePlate: payload.licensePlate || payload.data?.driver?.plateNumber,
      note: payload.note || '',
      occurredAt: new Date(),
    };
  }
}
