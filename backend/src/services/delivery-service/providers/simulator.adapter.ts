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

/** Built-in Simulator Adapter dùng cho test tự động & demo video chủ động 100%. */
export class SimulatorDeliveryAdapter implements IDeliveryProvider {
  readonly providerCode = DeliveryProviderCode.SIMULATOR;

  async getQuote(input: QuoteInput): Promise<QuoteOutput> {
    const distanceKm = calculateRoadDistanceKm(
      input.pickupLat,
      input.pickupLng,
      input.dropoffLat,
      input.dropoffLng,
    );
    const { shippingFee, estimatedDurationMin } = calculateEstimatedDeliveryFee(
      distanceKm,
      'SIMULATOR',
    );
    return {
      providerCode: this.providerCode,
      distanceKm,
      estimatedDurationMin,
      shippingFee,
    };
  }

  async createOrder(input: DispatchInput): Promise<DispatchOutput> {
    const providerOrderId = `SIM-${input.orderCode}-${Date.now().toString().slice(-4)}`;
    return {
      providerOrderId,
      trackingUrl: `http://localhost:3000/simulator?order=${providerOrderId}`,
    };
  }

  parseWebhook(payload: any): CanonicalWebhookEvent {
    return {
      providerEventId: payload.eventId || `sim-${payload.providerOrderId}-${payload.status}-${Date.now()}`,
      providerOrderId: payload.providerOrderId,
      status: payload.status as DeliveryStatus,
      driverName: payload.driverName,
      driverPhone: payload.driverPhone,
      licensePlate: payload.licensePlate,
      note: payload.note ?? '',
      occurredAt: payload.occurredAt ? new Date(payload.occurredAt) : new Date(),
    };
  }
}
