export type OrderStatusType =
  | 'PENDING_PAYMENT'
  | 'PENDING_CONFIRMATION'
  | 'PREPARING'
  | 'FINDING_DRIVER'
  | 'DRIVER_ASSIGNED'
  | 'DRIVER_ARRIVED'
  | 'PICKED_UP'
  | 'IN_TRANSIT'
  | 'DELIVERED'
  | 'REJECTED'
  | 'CANCELLED'
  | 'DELIVERY_FAILED';

/** Bảng chuyển trạng thái hợp lệ (Finite State Machine) của vòng đời đơn hàng. */
const ALLOWED_TRANSITIONS: Record<OrderStatusType, OrderStatusType[]> = {
  PENDING_PAYMENT: ['PENDING_CONFIRMATION', 'CANCELLED'],
  PENDING_CONFIRMATION: ['PREPARING', 'REJECTED', 'CANCELLED'],
  PREPARING: ['FINDING_DRIVER', 'DELIVERED', 'REJECTED'],
  FINDING_DRIVER: ['DRIVER_ASSIGNED', 'PREPARING', 'CANCELLED'],
  DRIVER_ASSIGNED: ['DRIVER_ARRIVED', 'PICKED_UP', 'CANCELLED', 'DELIVERY_FAILED'],
  DRIVER_ARRIVED: ['PICKED_UP', 'CANCELLED', 'DELIVERY_FAILED'],
  PICKED_UP: ['IN_TRANSIT', 'DELIVERED', 'DELIVERY_FAILED'],
  IN_TRANSIT: ['DELIVERED', 'DELIVERY_FAILED'],
  DELIVERED: [],
  REJECTED: [],
  CANCELLED: [],
  DELIVERY_FAILED: [],
};

export function canTransitionOrderStatus(
  from: OrderStatusType,
  to: OrderStatusType,
): boolean {
  return ALLOWED_TRANSITIONS[from]?.includes(to) ?? false;
}

export function assertValidOrderTransition(
  from: OrderStatusType,
  to: OrderStatusType,
): void {
  if (!canTransitionOrderStatus(from, to)) {
    throw new Error(`Không thể chuyển trạng thái đơn hàng từ ${from} sang ${to}.`);
  }
}

/** Đảm bảo đơn đã thanh toán trước luôn đặt codAmount = 0 để tài xế không thu tiền mặt hai lần. */
export function calculateCodAmount(
  paymentMethod: 'COD' | 'PREPAID_WALLET' | 'VNPAY_SANDBOX',
  finalTotal: number,
): number {
  return paymentMethod === 'COD' ? Math.max(0, finalTotal) : 0;
}

const ALLERGY_KEYWORDS = [
  'dị ứng',
  'di ung',
  'allergy',
  'allergic',
  'không tôm',
  'khong tom',
  'không đậu phộng',
  'khong dau phong',
  'đậu phộng',
  'dau phong',
  'mè',
  'vừng',
  'hải sản',
  'hai san',
  'dị ứng trứng',
  'gluten',
  'không mắm tôm',
  'khong mam tom',
];

const SPECIAL_KEYWORDS = [
  'không cay',
  'khong cay',
  'ít cay',
  'it cay',
  'không hành',
  'khong hanh',
  'nhiều hành',
  'nhieu hanh',
  'không ngò',
  'khong ngo',
  'không ớt',
  'khong ot',
  'nhiều ớt',
  'ít sốt',
  'không pate',
  'khong pate',
  'nướng giòn',
  'nuong gion',
  'cắt đôi',
  'cat doi',
  'trẻ em',
  'tre em',
  'để riêng',
  'de rieng',
  'không rau',
  'khong rau',
  'không huyết',
  'khong huyet',
];

/** Phân tích từ khóa trong ghi chú món để gắn cờ cảnh báo dị ứng hoặc lưu ý chế biến trên KDS. */
export function analyzeKitchenNote(note?: string | null): {
  hasSpecialNote: boolean;
  isAllergyAlert: boolean;
} {
  if (!note || note.trim().length === 0) {
    return { hasSpecialNote: false, isAllergyAlert: false };
  }
  const normalized = note.toLowerCase();
  const isAllergyAlert = ALLERGY_KEYWORDS.some((kw) => normalized.includes(kw));
  const hasSpecialKeyword = SPECIAL_KEYWORDS.some((kw) => normalized.includes(kw));
  return {
    hasSpecialNote: true || isAllergyAlert || hasSpecialKeyword,
    isAllergyAlert,
  };
}

export interface DeliverySlaAlert {
  isOverdue: boolean;
  elapsedMinutes: number;
  warningMessage?: string;
}

/** Kiểm tra thời gian giao hàng so với ngưỡng SLA để cảnh báo đơn giao quá hạn trên màn hình Chủ quán. */
export function evaluateDeliverySlaRisk(params: {
  status: OrderStatusType;
  dispatchedAt?: Date | null;
  pickedUpAt?: Date | null;
  warningThresholdMinutes: number;
  now?: Date;
}): DeliverySlaAlert {
  const now = params.now ?? new Date();
  const activeDeliveryStatuses: OrderStatusType[] = [
    'FINDING_DRIVER',
    'DRIVER_ASSIGNED',
    'DRIVER_ARRIVED',
    'PICKED_UP',
    'IN_TRANSIT',
  ];

  if (!activeDeliveryStatuses.includes(params.status)) {
    return { isOverdue: false, elapsedMinutes: 0 };
  }

  const referenceTime = params.pickedUpAt ?? params.dispatchedAt;
  if (!referenceTime) {
    return { isOverdue: false, elapsedMinutes: 0 };
  }

  const elapsedMinutes = Math.max(
    0,
    Math.floor((now.getTime() - referenceTime.getTime()) / 60000),
  );

  if (elapsedMinutes >= params.warningThresholdMinutes) {
    return {
      isOverdue: true,
      elapsedMinutes,
      warningMessage: `Cảnh báo: Đơn đang giao đã ${elapsedMinutes} phút (vượt ngưỡng ${params.warningThresholdMinutes} phút)!`,
    };
  }

  return { isOverdue: false, elapsedMinutes };
}
