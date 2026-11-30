import { BadRequestException, Injectable, Logger, NotFoundException } from '@nestjs/common';
import { StoreManualStatus } from '@prisma/client';
import { evaluateStoreAvailability } from '../../shared/domain/store-availability';
import { InternalHttpClient } from '../../shared/http/internal-client';
import { PrismaService } from '../../shared/prisma/prisma.service';

@Injectable()
export class StoreService {
  private readonly logger = new Logger(StoreService.name);

  constructor(
    private readonly prisma: PrismaService,
    private readonly http: InternalHttpClient,
  ) {}

  async getDefaultStore() {
    const store = await this.prisma.store.findFirst({
      include: { operatingHours: true, specialSchedules: true },
    });
    if (!store) throw new NotFoundException('Chưa khởi tạo dữ liệu quán ăn (hãy chạy prisma:seed).');
    return this.formatStoreWithAvailability(store);
  }

  async getStoreById(storeId: string) {
    const store = await this.prisma.store.findUnique({
      where: { id: storeId },
      include: {
        operatingHours: { orderBy: [{ dayOfWeek: 'asc' }, { openTime: 'asc' }] },
        specialSchedules: { orderBy: { date: 'asc' } },
      },
    });
    if (!store) throw new NotFoundException('Không tìm thấy quán ăn.');
    return this.formatStoreWithAvailability(store);
  }

  private async formatStoreWithAvailability(store: any) {
    const availability = evaluateStoreAvailability({
      manualStatus: store.manualStatus,
      busyUntil: store.busyUntil,
      busyReason: store.busyReason,
      operatingHours: store.operatingHours,
      specialSchedules: store.specialSchedules,
    });

    // Tự động reset trạng thái BUSY -> OPEN khi hết thời gian bận
    if (availability.shouldAutoResetBusy) {
      await this.prisma.store.update({
        where: { id: store.id },
        data: { manualStatus: StoreManualStatus.OPEN, busyUntil: null, busyReason: null },
      });
      store.manualStatus = StoreManualStatus.OPEN;
      store.busyUntil = null;
      this.logger.log(`Store ${store.name}: BUSY timer expired -> auto-reset to OPEN`);
    }

    return { ...store, availability };
  }

  /** Chuyển nhanh trạng thái quán: OPEN, BUSY (15p/30p/60p/1 ngày/hết ngày), CLOSED. */
  async updateManualStatus(
    storeId: string,
    dto: {
      manualStatus: StoreManualStatus;
      busyDurationMinutes?: number;
      busyUntilEndOfDay?: boolean;
      busyReason?: string;
    },
  ) {
    let busyUntil: Date | null = null;
    if (dto.manualStatus === StoreManualStatus.BUSY) {
      const now = new Date();
      if (dto.busyUntilEndOfDay) {
        // Cuối ngày theo giờ Việt Nam (23:59:59 UTC+7)
        const vnOffsetMs = 7 * 3600 * 1000;
        const vnNow = new Date(now.getTime() + vnOffsetMs);
        vnNow.setUTCHours(23, 59, 59, 0);
        busyUntil = new Date(vnNow.getTime() - vnOffsetMs);
      } else {
        const minutes = dto.busyDurationMinutes ?? 30;
        busyUntil = new Date(now.getTime() + minutes * 60000);
      }
    }

    await this.prisma.store.update({
      where: { id: storeId },
      data: {
        manualStatus: dto.manualStatus,
        busyUntil,
        busyReason: dto.manualStatus === StoreManualStatus.BUSY ? (dto.busyReason ?? null) : null,
      },
    });

    const updated = await this.getStoreById(storeId);
    this.logger.log(`Store ${storeId} manualStatus -> ${dto.manualStatus} (until: ${busyUntil?.toISOString() ?? 'N/A'})`);
    await this.http.emitRealtimeEvent({
      rooms: [`store:${storeId}`, 'public:store'],
      eventName: 'store.status_updated',
      payload: { storeId, availability: updated.availability },
    });
    return updated;
  }

  /** Cập nhật lịch hoạt động thường ngày (hỗ trợ nhiều khung giờ/ngày, VD ca sáng + ca chiều). */
  async replaceOperatingHours(
    storeId: string,
    slots: Array<{ dayOfWeek: number; openTime: string; closeTime: string; isClosed?: boolean }>,
  ) {
    if (!Array.isArray(slots) || slots.length === 0) {
      throw new BadRequestException('Cần ít nhất 1 khung giờ hoạt động.');
    }
    await this.prisma.$transaction([
      this.prisma.storeOperatingHour.deleteMany({ where: { storeId } }),
      this.prisma.storeOperatingHour.createMany({
        data: slots.map((s) => ({
          storeId,
          dayOfWeek: s.dayOfWeek,
          openTime: s.openTime,
          closeTime: s.closeTime,
          isClosed: s.isClosed ?? false,
        })),
      }),
    ]);
    return this.getStoreById(storeId);
  }

  /** Thêm/sửa lịch mở hoặc đóng cửa tùy chỉnh theo ngày lễ / ngày đặc biệt. */
  async upsertSpecialSchedule(
    storeId: string,
    dto: { date: string; isClosed: boolean; openTime?: string; closeTime?: string; reason?: string },
  ) {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(dto.date)) {
      throw new BadRequestException('Định dạng ngày phải là YYYY-MM-DD.');
    }
    await this.prisma.storeSpecialSchedule.upsert({
      where: { storeId_date: { storeId, date: dto.date } },
      update: {
        isClosed: dto.isClosed,
        openTime: dto.openTime ?? null,
        closeTime: dto.closeTime ?? null,
        reason: dto.reason ?? '',
      },
      create: {
        storeId,
        date: dto.date,
        isClosed: dto.isClosed,
        openTime: dto.openTime ?? null,
        closeTime: dto.closeTime ?? null,
        reason: dto.reason ?? '',
      },
    });
    return this.getStoreById(storeId);
  }

  async deleteSpecialSchedule(storeId: string, scheduleId: string) {
    await this.prisma.storeSpecialSchedule.deleteMany({
      where: { id: scheduleId, storeId },
    });
    return this.getStoreById(storeId);
  }
}
