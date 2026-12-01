import { describe, expect, it } from 'vitest';
import {
  buildCartConfigHash,
  canonicalizeOptionIds,
  normalizeCartNote,
} from '../src/shared/domain/cart-signature';
import {
  calculateOrderPricing,
  evaluateVoucher,
  VoucherRule,
} from '../src/shared/domain/pricing-engine';
import { evaluateStoreAvailability } from '../src/shared/domain/store-availability';
import {
  analyzeKitchenNote,
  assertValidOrderTransition,
  calculateCodAmount,
  canTransitionOrderStatus,
  evaluateDeliverySlaRisk,
} from '../src/shared/domain/order-state-machine';
import {
  calculateEstimatedDeliveryFee,
  calculateRoadDistanceKm,
} from '../src/shared/domain/geo-distance';

describe('Cart Signature (Tách dòng giỏ hàng theo cấu hình & ghi chú)', () => {
  it('separates identical loaves with different notes ("không hành ngò" vs "nhiều ớt")', () => {
    const hashNoHerb = buildCartConfigHash('item-banh-mi-thit', ['size-L', 'top-cha'], 'không hành ngò');
    const hashSpicy = buildCartConfigHash(
      'item-banh-mi-thit',
      ['size-L', 'top-cha'],
      'nhiều ớt',
    );
    expect(hashNoHerb).not.toBe(hashSpicy);
  });

  it('merges identical loaves regardless of modifier selection order or extra whitespace', () => {
    const hashA = buildCartConfigHash('item-banh-mi-thit', ['top-trung', 'size-L'], '  Không   Hành  Ngò ');
    const hashB = buildCartConfigHash('item-banh-mi-thit', ['size-L', 'top-trung'], 'không hành ngò');
    expect(hashA).toBe(hashB);
    expect(normalizeCartNote('  Không   Hành  Ngò ')).toBe('không hành ngò');
    expect(canonicalizeOptionIds(['b', 'a', 'b'])).toEqual(['a', 'b']);
  });
});

describe('Pricing & Voucher Engine (Công thức hóa đơn minh bạch)', () => {
  const baseVoucher: VoucherRule = {
    code: 'GIAM10',
    discountType: 'PERCENT',
    discountValue: 10,
    maxDiscountAmount: 30000,
    minOrderValue: 100000,
    maxTotalUsage: 100,
    usedCount: 5,
    maxUsagePerUser: 2,
    userUsedCount: 0,
    validFrom: new Date('2026-01-01T00:00:00Z'),
    validTo: new Date('2027-01-01T00:00:00Z'),
    isActive: true,
  };

  it('applies percentage voucher ONLY to (food + toppings) and NEVER to shippingFee', () => {
    const result = calculateOrderPricing({
      lines: [
        { basePrice: 45000, modifierPriceDeltas: [12000, 15000], quantity: 1 }, // 72.000
        { basePrice: 48000, modifierPriceDeltas: [0], quantity: 1 }, // 48.000 -> subtotal 120.000
      ],
      shippingFee: 25000,
      voucher: baseVoucher,
      now: new Date('2026-06-01T05:00:00Z'),
    });

    expect(result.itemsSubtotal).toBe(120000);
    expect(result.discountAmount).toBe(12000); // 10% of 120.000, NOT 10% of 145.000
    expect(result.shippingFee).toBe(25000);
    expect(result.finalTotal).toBe(133000); // 120.000 - 12.000 + 25.000
    expect(result.voucherApplied).toBe(true);
  });

  it('caps fixed voucher at itemsSubtotal so shipping fee is never reduced', () => {
    const bigFixedVoucher: VoucherRule = {
      ...baseVoucher,
      code: 'GIAM100K',
      discountType: 'FIXED',
      discountValue: 100000,
      minOrderValue: 0,
    };
    const result = calculateOrderPricing({
      lines: [{ basePrice: 45000, modifierPriceDeltas: [], quantity: 1 }],
      shippingFee: 20000,
      voucher: bigFixedVoucher,
      now: new Date('2026-06-01T05:00:00Z'),
    });

    expect(result.discountAmount).toBe(45000);
    expect(result.finalTotal).toBe(20000); // Customer still pays full shipping fee
  });

  it('rejects voucher when below minOrderValue, expired, or usage exhausted', () => {
    const belowMin = evaluateVoucher(baseVoucher, 80000, new Date('2026-06-01T05:00:00Z'));
    expect(belowMin.valid).toBe(false);

    const expired = evaluateVoucher(baseVoucher, 120000, new Date('2028-01-01T00:00:00Z'));
    expect(expired.valid).toBe(false);

    const exhausted = evaluateVoucher(
      { ...baseVoucher, usedCount: 100 },
      120000,
      new Date('2026-06-01T05:00:00Z'),
    );
    expect(exhausted.valid).toBe(false);
  });
});

describe('Store 3-Tier Availability Engine (Mở/Bận hẹn giờ/Đóng & Lịch)', () => {
  // 2026-11-30 is Monday (dayOfWeek = 1). 10:00 VN = 03:00 UTC.
  const mon10amVN = new Date('2026-11-30T03:00:00Z');
  const mon14pmVN = new Date('2026-11-30T07:00:00Z');

  const weeklyTwoShifts = [
    { dayOfWeek: 1, openTime: '06:30', closeTime: '13:30', isClosed: false },
    { dayOfWeek: 1, openTime: '16:30', closeTime: '21:00', isClosed: false },
  ];

  it('blocks orders when BUSY timer is still active and auto-resets once expired', () => {
    const activeBusy = evaluateStoreAvailability(
      {
        manualStatus: 'BUSY',
        busyUntil: new Date(mon10amVN.getTime() + 15 * 60000),
        operatingHours: weeklyTwoShifts,
        specialSchedules: [],
      },
      mon10amVN,
    );
    expect(activeBusy.isOpen).toBe(false);
    expect(activeBusy.effectiveStatus).toBe('BUSY');
    expect(activeBusy.busyRemainingMinutes).toBe(15);

    const expiredBusy = evaluateStoreAvailability(
      {
        manualStatus: 'BUSY',
        busyUntil: new Date(mon10amVN.getTime() - 60000),
        operatingHours: weeklyTwoShifts,
        specialSchedules: [],
      },
      mon10amVN,
    );
    expect(expiredBusy.isOpen).toBe(true);
    expect(expiredBusy.shouldAutoResetBusy).toBe(true);
  });

  it('gives Special Holiday Schedule priority over Weekly Operating Hours', () => {
    const holiday = evaluateStoreAvailability(
      {
        manualStatus: 'OPEN',
        operatingHours: weeklyTwoShifts,
        specialSchedules: [{ date: '2026-11-30', isClosed: true, reason: 'Nghỉ lễ bảo trì bếp' }],
      },
      mon10amVN,
    );
    expect(holiday.isOpen).toBe(false);
    expect(holiday.reason).toContain('Nghỉ lễ');

    const betweenShifts = evaluateStoreAvailability(
      {
        manualStatus: 'OPEN',
        operatingHours: weeklyTwoShifts,
        specialSchedules: [],
      },
      mon14pmVN,
    );
    expect(betweenShifts.isOpen).toBe(false);
  });
});

describe('Order State Machine, Kitchen Notes, COD & SLA Risk', () => {
  it('enforces valid lifecycle transitions and blocks illegal jumps', () => {
    expect(canTransitionOrderStatus('PENDING_CONFIRMATION', 'PREPARING')).toBe(true);
    expect(canTransitionOrderStatus('PREPARING', 'FINDING_DRIVER')).toBe(true);
    expect(canTransitionOrderStatus('PREPARING', 'DELIVERED')).toBe(true); // Pickup at counter
    expect(canTransitionOrderStatus('DELIVERED', 'REJECTED')).toBe(false);
    expect(() => assertValidOrderTransition('DELIVERED', 'PREPARING')).toThrow();
  });

  it('sets COD amount to 0 for prepaid orders so driver never double-charges', () => {
    expect(calculateCodAmount('COD', 135000)).toBe(135000);
    expect(calculateCodAmount('PREPAID_WALLET', 135000)).toBe(0);
    expect(calculateCodAmount('VNPAY_SANDBOX', 135000)).toBe(0);
  });

  it('flags special instructions and allergy alerts prominently for KDS', () => {
    expect(analyzeKitchenNote('Không ớt, dị ứng đậu phộng')).toEqual({
      hasSpecialNote: true,
      isAllergyAlert: true,
    });
    expect(analyzeKitchenNote('Nướng giòn, không hành ngò')).toEqual({
      hasSpecialNote: true,
      isAllergyAlert: false,
    });
    expect(analyzeKitchenNote('')).toEqual({
      hasSpecialNote: false,
      isAllergyAlert: false,
    });
  });

  it('raises SLA overdue warning when order stays in transit beyond threshold', () => {
    const now = new Date('2026-11-30T05:00:00Z');
    const pickedUp42MinAgo = new Date(now.getTime() - 42 * 60000);
    const alert = evaluateDeliverySlaRisk({
      status: 'IN_TRANSIT',
      pickedUpAt: pickedUp42MinAgo,
      warningThresholdMinutes: 35,
      now,
    });
    expect(alert.isOverdue).toBe(true);
    expect(alert.elapsedMinutes).toBe(42);
  });
});

describe('Geo Distance & 3PL Fee Estimation', () => {
  it('computes realistic District 7 road distance & motorbike fees', () => {
    // Mộc Bánh Mì (Nguyễn Thị Thập Q7) -> TDTU (Nguyễn Hữu Thọ Q7)
    const km = calculateRoadDistanceKm(10.7392, 106.7155, 10.732668, 106.699769);
    expect(km).toBeGreaterThanOrEqual(1.5);
    expect(km).toBeLessThanOrEqual(4.0);

    const aha = calculateEstimatedDeliveryFee(km, 'AHAMOVE');
    const lala = calculateEstimatedDeliveryFee(km, 'LALAMOVE');
    expect(aha.shippingFee).toBeGreaterThanOrEqual(15000);
    expect(lala.shippingFee).toBeGreaterThanOrEqual(16000);
  });
});
