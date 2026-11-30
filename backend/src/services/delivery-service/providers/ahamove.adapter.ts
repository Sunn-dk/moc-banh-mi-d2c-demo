import { Logger } from '@nestjs/common';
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
 * AhaMove Staging/Production Adapter (https://developers.ahamove.com).
 * Tự động gọi API thật khi có AHAMOVE_API_TOKEN trong .env; fallback sang công thức chuẩn khi chạy local dev.
 */
export class AhaMoveDeliveryAdapter implements IDeliveryProvider {
  readonly providerCode = DeliveryProviderCode.AHAMOVE;
  private readonly logger = new Logger(AhaMoveDeliveryAdapter.name);

  async getQuote(input: QuoteInput): Promise<QuoteOutput> {
    const token = process.env.AHAMOVE_API_TOKEN;
    const distanceKm = calculateRoadDistanceKm(
      input.pickupLat,
      input.pickupLng,
      input.dropoffLat,
      input.dropoffLng,
    );

    if (token) {
      try {
        const apiUrl = process.env.AHAMOVE_API_URL || 'https://apistg.ahamove.com/v1';
        const path = JSON.stringify([
          { lat: input.pickupLat, lng: input.pickupLng, address: 'Pickup Store' },
          { lat: input.dropoffLat, lng: input.dropoffLng, address: input.dropoffAddress },
        ]);
        const res = await fetch(
          `${apiUrl}/order/estimated_fee?token=${encodeURIComponent(token)}&service_id=SGN-BIKE&path=${encodeURIComponent(path)}`,
        );
        if (res.ok) {
          const data: any = await res.json();
          return {
            providerCode: this.providerCode,
            distanceKm: Math.round(((data.distance ?? distanceKm * 1000) / 1000) * 10) / 10,
            estimatedDurationMin: Math.max(12, Math.round((data.duration ?? 900) / 60)),
            shippingFee: Math.round(data.total_price ?? 20000),
          };
        }
      } catch (err) {
        this.logger.warn(`AhaMove quote fallback: ${(err as Error).message}`);
      }
    }

    const est = calculateEstimatedDeliveryFee(distanceKm, 'AHAMOVE');
    return { providerCode: this.providerCode, distanceKm, ...est };
  }

  async createOrder(input: DispatchInput): Promise<DispatchOutput> {
    // shortcut: calls real AhaMove /order/create when AHAMOVE_API_TOKEN is configured; otherwise returns staging mock ID for demo
    const token = process.env.AHAMOVE_API_TOKEN;
    if (token) {
      const apiUrl = process.env.AHAMOVE_API_URL || 'https://apistg.ahamove.com/v1';
      const path = [
        {
          lat: input.pickupLat,
          lng: input.pickupLng,
          address: input.pickupAddress,
          name: 'Quán Bún Riêu Cô Ba',
          mobile: input.pickupPhone,
        },
        {
          lat: input.dropoffLat,
          lng: input.dropoffLng,
          address: input.dropoffAddress,
          name: input.recipientName,
          mobile: input.dropoffPhone,
          cod: input.codAmount,
          remarks: input.deliveryNote,
        },
      ];
      const res = await fetch(`${apiUrl}/order/create`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({
          token,
          service_id: 'SGN-BIKE',
          path: JSON.stringify(path),
          remarks: input.deliveryNote,
        }),
      });
      if (res.ok) {
        const data: any = await res.json();
        return {
          providerOrderId: data.order_id,
          trackingUrl: data.shared_link || `https://ahamove.com/track/${data.order_id}`,
        };
      }
    }

    const providerOrderId = `AHA-${input.orderCode}-${Date.now().toString().slice(-4)}`;
    return {
      providerOrderId,
      trackingUrl: `http://localhost:3000/simulator?order=${providerOrderId}`,
    };
  }

  parseWebhook(payload: any): CanonicalWebhookEvent {
    const ahaStatusMap: Record<string, DeliveryStatus> = {
      ACCEPTED: DeliveryStatus.DRIVER_ASSIGNED,
      ARRIVED: DeliveryStatus.DRIVER_ARRIVED,
      IN_PROCESS: DeliveryStatus.IN_TRANSIT,
      PICKED_UP: DeliveryStatus.PICKED_UP,
      COMPLETED: DeliveryStatus.DELIVERED,
      CANCELLED: DeliveryStatus.CANCELLED,
    };
    const rawStatus = String(payload.status || '').toUpperCase();
    return {
      providerEventId: payload.event_id || `aha-${payload._id || payload.providerOrderId}-${rawStatus}`,
      providerOrderId: payload._id || payload.providerOrderId,
      status: ahaStatusMap[rawStatus] ?? (payload.status as DeliveryStatus),
      driverName: payload.supplier_name || payload.driverName,
      driverPhone: payload.supplier_id || payload.driverPhone,
      licensePlate: payload.license_plate || payload.licensePlate,
      note: payload.cancel_comment || payload.note || '',
      occurredAt: new Date(),
    };
  }
}
