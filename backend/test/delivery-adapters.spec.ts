import { describe, expect, it, vi } from 'vitest';
import { DeliveryProviderCode, DeliveryStatus } from '@prisma/client';
import { AhaMoveDeliveryAdapter } from '../src/services/delivery-service/providers/ahamove.adapter';
import { LalamoveDeliveryAdapter } from '../src/services/delivery-service/providers/lalamove.adapter';
import { SimulatorDeliveryAdapter } from '../src/services/delivery-service/providers/simulator.adapter';
import { DeliveryService } from '../src/services/delivery-service/delivery.service';

describe('3PL Delivery Adapters (Strategy / Adapter Pattern)', () => {
  const sampleRoute = {
    pickupLat: 10.7392,
    pickupLng: 106.7155,
    dropoffLat: 10.732668,
    dropoffLng: 106.699769,
    dropoffAddress: '19 Nguyễn Hữu Thọ, Quận 7, TP.HCM',
  };

  it('produces valid km-based quotes for Simulator, AhaMove and Lalamove', async () => {
    const sim = await new SimulatorDeliveryAdapter().getQuote(sampleRoute);
    const aha = await new AhaMoveDeliveryAdapter().getQuote(sampleRoute);
    const lala = await new LalamoveDeliveryAdapter().getQuote(sampleRoute);

    expect(sim.providerCode).toBe(DeliveryProviderCode.SIMULATOR);
    expect(aha.providerCode).toBe(DeliveryProviderCode.AHAMOVE);
    expect(lala.providerCode).toBe(DeliveryProviderCode.LALAMOVE);
    expect(sim.distanceKm).toBeGreaterThan(0);
    expect(lala.shippingFee).toBeGreaterThanOrEqual(aha.shippingFee);
  });

  it('maps AhaMove & Lalamove raw webhook statuses into canonical DeliveryStatus', () => {
    const ahaEvent = new AhaMoveDeliveryAdapter().parseWebhook({
      event_id: 'aha-evt-1',
      _id: 'AHA-001',
      status: 'ACCEPTED',
      supplier_name: 'Trần Văn Tài',
      supplier_id: '0909111222',
      license_plate: '59-C1 123.45',
    });
    expect(ahaEvent.status).toBe(DeliveryStatus.DRIVER_ASSIGNED);
    expect(ahaEvent.driverName).toBe('Trần Văn Tài');

    const lalaAdapter = new LalamoveDeliveryAdapter();
    const lalaEvent = lalaAdapter.parseWebhook({
      eventId: 'lala-evt-1',
      data: {
        order: { orderId: 'LALA-001', status: 'COMPLETED' },
        driver: { name: 'Lê Minh', phone: '0912333444', plateNumber: '59-X2 999.88' },
      },
    });
    expect(lalaEvent.status).toBe(DeliveryStatus.DELIVERED);
    expect(lalaEvent.licensePlate).toBe('59-X2 999.88');

    const sig = lalaAdapter.buildHmacSignature('1700000000', 'POST', '/v3/quotations', '{}', 'secret');
    expect(sig).toHaveLength(64);
  });

  it('ignores duplicate webhook events idempotently via providerEventId', async () => {
    const mockPrisma: any = {
      deliveryEvent: {
        findUnique: vi.fn().mockResolvedValue({ id: 'existing-evt', providerEventId: 'dup-1' }),
      },
    };
    const mockHttp: any = { request: vi.fn() };
    const service = new DeliveryService(mockPrisma, mockHttp);

    const res: any = await service.processWebhook(DeliveryProviderCode.SIMULATOR, {
      eventId: 'dup-1',
      providerOrderId: 'SIM-001',
      status: DeliveryStatus.PICKED_UP,
    });

    expect(res.ignored).toBe(true);
    expect(res.reason).toBe('duplicate_event');
    expect(mockHttp.request).not.toHaveBeenCalled();
  });
});
