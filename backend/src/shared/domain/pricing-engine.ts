export interface PricedLineInput {
  basePrice: number;
  modifierPriceDeltas: number[];
  quantity: number;
}

export interface VoucherRule {
  code: string;
  discountType: 'PERCENT' | 'FIXED';
  discountValue: number;
  maxDiscountAmount?: number | null;
  minOrderValue: number;
  maxTotalUsage: number;
  usedCount: number;
  maxUsagePerUser: number;
  userUsedCount: number;
  validFrom: Date;
  validTo: Date;
  isActive: boolean;
}

export interface VoucherEvaluationResult {
  valid: boolean;
  discountAmount: number;
  reason?: string;
}

export interface OrderPricingBreakdown {
  itemsSubtotal: number;
  discountAmount: number;
  shippingFee: number;
  finalTotal: number;
  voucherApplied: boolean;
  voucherCode?: string;
  voucherError?: string;
}

export function calculateLineTotal(line: PricedLineInput): number {
  const modifiersSum = line.modifierPriceDeltas.reduce((acc, delta) => acc + delta, 0);
  const unitPrice = Math.max(0, line.basePrice + modifiersSum);
  return unitPrice * Math.max(1, line.quantity);
}

export function calculateItemsSubtotal(lines: PricedLineInput[]): number {
  return lines.reduce((sum, line) => sum + calculateLineTotal(line), 0);
}

/**
 * Validates voucher eligibility and computes discount strictly on itemsSubtotal.
 * Rule from specification: Voucher NEVER reduces shippingFee and NEVER produces negative food subtotal.
 */
export function evaluateVoucher(
  voucher: VoucherRule,
  itemsSubtotal: number,
  now: Date = new Date(),
): VoucherEvaluationResult {
  if (!voucher.isActive) {
    return { valid: false, discountAmount: 0, reason: 'Mã giảm giá hiện đã tạm ngưng.' };
  }
  if (now < voucher.validFrom) {
    return { valid: false, discountAmount: 0, reason: 'Mã giảm giá chưa đến thời gian áp dụng.' };
  }
  if (now > voucher.validTo) {
    return { valid: false, discountAmount: 0, reason: 'Mã giảm giá đã hết hạn sử dụng.' };
  }
  if (voucher.usedCount >= voucher.maxTotalUsage) {
    return { valid: false, discountAmount: 0, reason: 'Mã giảm giá đã hết lượt sử dụng.' };
  }
  if (voucher.userUsedCount >= voucher.maxUsagePerUser) {
    return {
      valid: false,
      discountAmount: 0,
      reason: 'Bạn đã dùng hết số lần áp dụng mã giảm giá này.',
    };
  }
  if (itemsSubtotal < voucher.minOrderValue) {
    const missing = voucher.minOrderValue - itemsSubtotal;
    return {
      valid: false,
      discountAmount: 0,
      reason: `Đơn tối thiểu ${voucher.minOrderValue.toLocaleString('vi-VN')}đ (thiếu ${missing.toLocaleString('vi-VN')}đ tiền món).`,
    };
  }

  let rawDiscount = 0;
  if (voucher.discountType === 'PERCENT') {
    rawDiscount = Math.floor((itemsSubtotal * voucher.discountValue) / 100);
    if (voucher.maxDiscountAmount != null && voucher.maxDiscountAmount > 0) {
      rawDiscount = Math.min(rawDiscount, voucher.maxDiscountAmount);
    }
  } else {
    rawDiscount = voucher.discountValue;
  }

  // Strictly cap discount to itemsSubtotal so shipping fee is never touched
  const boundedDiscount = Math.max(0, Math.min(rawDiscount, itemsSubtotal));
  return { valid: true, discountAmount: boundedDiscount };
}

/**
 * Transparent pricing formula required by specification:
 * Final Total = (Food + Toppings) - Voucher Discount + Shipping Fee
 */
export function calculateOrderPricing(params: {
  lines: PricedLineInput[];
  shippingFee: number;
  voucher?: VoucherRule | null;
  now?: Date;
}): OrderPricingBreakdown {
  const itemsSubtotal = calculateItemsSubtotal(params.lines);
  const shippingFee = Math.max(0, Math.round(params.shippingFee));

  if (!params.voucher) {
    return {
      itemsSubtotal,
      discountAmount: 0,
      shippingFee,
      finalTotal: itemsSubtotal + shippingFee,
      voucherApplied: false,
    };
  }

  const evaluation = evaluateVoucher(params.voucher, itemsSubtotal, params.now);
  if (!evaluation.valid) {
    return {
      itemsSubtotal,
      discountAmount: 0,
      shippingFee,
      finalTotal: itemsSubtotal + shippingFee,
      voucherApplied: false,
      voucherCode: params.voucher.code,
      voucherError: evaluation.reason,
    };
  }

  return {
    itemsSubtotal,
    discountAmount: evaluation.discountAmount,
    shippingFee,
    finalTotal: itemsSubtotal - evaluation.discountAmount + shippingFee,
    voucherApplied: true,
    voucherCode: params.voucher.code,
  };
}
