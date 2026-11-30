export interface OperatingHourSlot {
  dayOfWeek: number; // 0 = Sun .. 6 = Sat
  openTime: string; // "HH:mm"
  closeTime: string; // "HH:mm"
  isClosed: boolean;
}

export interface SpecialScheduleOverride {
  date: string; // "YYYY-MM-DD" in Asia/Ho_Chi_Minh
  isClosed: boolean;
  openTime?: string | null;
  closeTime?: string | null;
  reason?: string | null;
}

export interface StoreScheduleInput {
  manualStatus: 'OPEN' | 'BUSY' | 'CLOSED';
  busyUntil?: Date | null;
  busyReason?: string | null;
  operatingHours: OperatingHourSlot[];
  specialSchedules: SpecialScheduleOverride[];
}

export interface StoreAvailabilityResult {
  isOpen: boolean;
  effectiveStatus: 'OPEN' | 'BUSY' | 'CLOSED';
  reason: string;
  reopenAt?: string | null;
  busyRemainingMinutes?: number | null;
  shouldAutoResetBusy: boolean;
}

const VN_TZ_OFFSET_MS = 7 * 60 * 60 * 1000;

function toVietnamLocalParts(date: Date): {
  dateStr: string;
  dayOfWeek: number;
  minutesOfDay: number;
} {
  const vnTime = new Date(date.getTime() + VN_TZ_OFFSET_MS);
  const year = vnTime.getUTCFullYear();
  const month = String(vnTime.getUTCMonth() + 1).padStart(2, '0');
  const day = String(vnTime.getUTCDate()).padStart(2, '0');
  const hours = vnTime.getUTCHours();
  const minutes = vnTime.getUTCMinutes();
  return {
    dateStr: `${year}-${month}-${day}`,
    dayOfWeek: vnTime.getUTCDay(),
    minutesOfDay: hours * 60 + minutes,
  };
}

function parseMinutes(hhmm?: string | null): number | null {
  if (!hhmm || !/^\d{2}:\d{2}$/.test(hhmm)) return null;
  const [h, m] = hhmm.split(':').map(Number);
  return h * 60 + m;
}

function isWithinRange(currentMinutes: number, openTime?: string | null, closeTime?: string | null): boolean {
  const open = parseMinutes(openTime);
  const close = parseMinutes(closeTime);
  if (open == null || close == null) return false;
  if (close >= open) {
    return currentMinutes >= open && currentMinutes < close;
  }
  // Overnight shift (e.g. 18:00 - 02:00)
  return currentMinutes >= open || currentMinutes < close;
}

/**
 * 3-Tier Store Availability Engine (Asia/Ho_Chi_Minh UTC+7):
 * Priority 1: Manual Status (CLOSED, or BUSY until busyUntil; auto-resets if expired)
 * Priority 2: Special Date Override (Holiday / Custom Open-Close Date)
 * Priority 3: Weekly Operating Hours (supports multiple shifts per day)
 */
export function evaluateStoreAvailability(
  input: StoreScheduleInput,
  now: Date = new Date(),
): StoreAvailabilityResult {
  // Tier 1: Manual override
  if (input.manualStatus === 'CLOSED') {
    return {
      isOpen: false,
      effectiveStatus: 'CLOSED',
      reason: 'Quán hiện đang tạm đóng cửa.',
      reopenAt: null,
      busyRemainingMinutes: null,
      shouldAutoResetBusy: false,
    };
  }

  let shouldAutoResetBusy = false;
  if (input.manualStatus === 'BUSY') {
    if (!input.busyUntil || now < input.busyUntil) {
      const remainingMin = input.busyUntil
        ? Math.max(1, Math.ceil((input.busyUntil.getTime() - now.getTime()) / 60000))
        : null;
      return {
        isOpen: false,
        effectiveStatus: 'BUSY',
        reason:
          input.busyReason ||
          (remainingMin
            ? `Quán đang bận, dự kiến mở lại sau ${remainingMin} phút.`
            : 'Quán hiện đang tạm ngưng nhận đơn do quá tải.'),
        reopenAt: input.busyUntil ? input.busyUntil.toISOString() : null,
        busyRemainingMinutes: remainingMin,
        shouldAutoResetBusy: false,
      };
    }
    // busyUntil expired -> fall through to schedule checks and signal caller to reset
    shouldAutoResetBusy = true;
  }

  const { dateStr, dayOfWeek, minutesOfDay } = toVietnamLocalParts(now);

  // Tier 2: Special date override
  const special = input.specialSchedules.find((s) => s.date === dateStr);
  if (special) {
    if (special.isClosed) {
      return {
        isOpen: false,
        effectiveStatus: 'CLOSED',
        reason: special.reason || `Quán nghỉ theo lịch đặc biệt (${dateStr}).`,
        reopenAt: null,
        busyRemainingMinutes: null,
        shouldAutoResetBusy,
      };
    }
    if (isWithinRange(minutesOfDay, special.openTime, special.closeTime)) {
      return {
        isOpen: true,
        effectiveStatus: 'OPEN',
        reason: `Đang mở cửa theo lịch đặc biệt (${special.openTime} - ${special.closeTime}).`,
        reopenAt: null,
        busyRemainingMinutes: null,
        shouldAutoResetBusy,
      };
    }
    return {
      isOpen: false,
      effectiveStatus: 'CLOSED',
      reason: `Ngoài giờ mở cửa lịch đặc biệt (${special.openTime} - ${special.closeTime}).`,
      reopenAt: null,
      busyRemainingMinutes: null,
      shouldAutoResetBusy,
    };
  }

  // Tier 3: Weekly operating hours
  const todaySlots = input.operatingHours.filter((slot) => slot.dayOfWeek === dayOfWeek && !slot.isClosed);
  if (todaySlots.length === 0) {
    return {
      isOpen: false,
      effectiveStatus: 'CLOSED',
      reason: 'Quán không mở cửa hôm nay theo lịch thường ngày.',
      reopenAt: null,
      busyRemainingMinutes: null,
      shouldAutoResetBusy,
    };
  }

  const activeSlot = todaySlots.find((slot) =>
    isWithinRange(minutesOfDay, slot.openTime, slot.closeTime),
  );
  if (activeSlot) {
    return {
      isOpen: true,
      effectiveStatus: 'OPEN',
      reason: `Đang mở cửa (${activeSlot.openTime} - ${activeSlot.closeTime}).`,
      reopenAt: null,
      busyRemainingMinutes: null,
      shouldAutoResetBusy,
    };
  }

  const hoursText = todaySlots.map((s) => `${s.openTime}-${s.closeTime}`).join(', ');
  return {
    isOpen: false,
    effectiveStatus: 'CLOSED',
    reason: `Ngoài giờ hoạt động hôm nay (${hoursText}).`,
    reopenAt: null,
    busyRemainingMinutes: null,
    shouldAutoResetBusy,
  };
}
