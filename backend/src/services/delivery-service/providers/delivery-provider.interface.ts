import { DeliveryProviderCode, DeliveryStatus } from '@prisma/client';

export interface QuoteInput {
  pickupLat: number;
  pickupLng: number;
  dropoffLat: number;
  dropoffLng: number;
  dropoffAddress: string;
}

export interface QuoteOutput {
  providerCode: DeliveryProviderCode;
  distanceKm: number;
  estimatedDurationMin: number;
  shippingFee: number;
}

export interface DispatchInput {
  orderId: string;
  orderCode: string;
  pickupAddress: string;
  pickupLat: number;
  pickupLng: number;
  pickupPhone: string;
  dropoffAddress: string;
  dropoffLat: number;
  dropoffLng: number;
  dropoffPhone: string;
  recipientName: string;
  codAmount: number;
  quotedFee: number;
  distanceKm: number;
  deliveryNote: string;
}

export interface DispatchOutput {
  providerOrderId: string;
  trackingUrl: string;
}

export interface CanonicalWebhookEvent {
  providerEventId: string;
  providerOrderId: string;
  status: DeliveryStatus;
  driverName?: string;
  driverPhone?: string;
  licensePlate?: string;
  note?: string;
  occurredAt: Date;
}

/**
 * Strategy / Adapter Pattern cho đa đối tác vận chuyển (AhaMove, Lalamove, Simulator).
 * Giúp dễ dàng thêm đối tác mới mà không sửa Order Service hay Delivery Service core.
 */
export interface IDeliveryProvider {
  readonly providerCode: DeliveryProviderCode;
  getQuote(input: QuoteInput): Promise<QuoteOutput>;
  createOrder(input: DispatchInput): Promise<DispatchOutput>;
  parseWebhook(payload: any): CanonicalWebhookEvent;
}
