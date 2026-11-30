import { BadRequestException, Injectable, Logger } from '@nestjs/common';
import { VoucherDiscountType } from '@prisma/client';
import { evaluateVoucher } from '../../shared/domain/pricing-engine';
import { PrismaService } from '../../shared/prisma/prisma.service';

@Injectable()
export class VoucherService {
  private readonly logger = new Logger(VoucherService.name);

  constructor(private readonly prisma: PrismaService) {}

  listByStore(storeId: string, activeOnly = false) {
    return this.prisma.voucher.findMany({
      where: {
        storeId,
        ...(activeOnly ? { isActive: true, validTo: { gte: new Date() } } : {}),
      },
      orderBy: { createdAt: 'desc' },
    });
  }

  createVoucher(
    storeId: string,
    dto: {
      code: string;
      title: string;
      description?: string;
      discountType: VoucherDiscountType;
      discountValue: number;
      maxDiscountAmount?: number | null;
      minOrderValue?: number;
      maxTotalUsage: number;
      maxUsagePerUser?: number;
      validFrom: string;
      validTo: string;
    },
  ) {
    const code = dto.code.trim().toUpperCase();
    if (!code) throw new BadRequestException('Mã voucher không được trống.');
    return this.prisma.voucher.create({
      data: {
        storeId,
        code,
        title: dto.title.trim(),
        description: dto.description ?? '',
        discountType: dto.discountType,
        discountValue: Math.max(1, Math.round(dto.discountValue)),
        maxDiscountAmount: dto.maxDiscountAmount ?? null,
        minOrderValue: Math.max(0, Math.round(dto.minOrderValue ?? 0)),
        maxTotalUsage: Math.max(1, Math.round(dto.maxTotalUsage)),
        maxUsagePerUser: Math.max(1, Math.round(dto.maxUsagePerUser ?? 1)),
        validFrom: new Date(dto.validFrom),
        validTo: new Date(dto.validTo),
      },
    });
  }

  toggleVoucher(voucherId: string, isActive: boolean) {
    return this.prisma.voucher.update({
      where: { id: voucherId },
      data: { isActive },
    });
  }

  /** Internal: kiểm tra điều kiện voucher (không tiêu thụ lượt dùng). */
  async previewVoucher(params: {
    storeId: string;
    code: string;
    userId: string;
    itemsSubtotal: number;
  }) {
    const voucher = await this.prisma.voucher.findFirst({
      where: { storeId: params.storeId, code: params.code.trim().toUpperCase() },
    });
    if (!voucher) {
      return { valid: false, discountAmount: 0, reason: 'Mã giảm giá không tồn tại.' };
    }
    const userUsedCount = await this.prisma.voucherUsage.count({
      where: { voucherId: voucher.id, userId: params.userId },
    });
    const evalResult = evaluateVoucher(
      {
        code: voucher.code,
        discountType: voucher.discountType,
        discountValue: voucher.discountValue,
        maxDiscountAmount: voucher.maxDiscountAmount,
        minOrderValue: voucher.minOrderValue,
        maxTotalUsage: voucher.maxTotalUsage,
        usedCount: voucher.usedCount,
        maxUsagePerUser: voucher.maxUsagePerUser,
        userUsedCount,
        validFrom: voucher.validFrom,
        validTo: voucher.validTo,
        isActive: voucher.isActive,
      },
      params.itemsSubtotal,
    );
    return { ...evalResult, voucherId: voucher.id, code: voucher.code };
  }

  /** Internal atomic consume: khóa lượt dùng chống race-condition khi chốt đơn. */
  async consumeVoucher(params: {
    storeId: string;
    code: string;
    userId: string;
    orderId: string;
    itemsSubtotal: number;
  }) {
    return this.prisma.$transaction(async (tx) => {
      const voucher = await tx.voucher.findFirst({
        where: { storeId: params.storeId, code: params.code.trim().toUpperCase() },
      });
      if (!voucher) throw new BadRequestException('Mã giảm giá không tồn tại.');

      const userUsedCount = await tx.voucherUsage.count({
        where: { voucherId: voucher.id, userId: params.userId },
      });
      const evaluation = evaluateVoucher(
        {
          code: voucher.code,
          discountType: voucher.discountType,
          discountValue: voucher.discountValue,
          maxDiscountAmount: voucher.maxDiscountAmount,
          minOrderValue: voucher.minOrderValue,
          maxTotalUsage: voucher.maxTotalUsage,
          usedCount: voucher.usedCount,
          maxUsagePerUser: voucher.maxUsagePerUser,
          userUsedCount,
          validFrom: voucher.validFrom,
          validTo: voucher.validTo,
          isActive: voucher.isActive,
        },
        params.itemsSubtotal,
      );
      if (!evaluation.valid) throw new BadRequestException(evaluation.reason);

      // Atomic conditional increment: chỉ tăng nếu usedCount < maxTotalUsage
      const updated = await tx.voucher.updateMany({
        where: { id: voucher.id, usedCount: { lt: voucher.maxTotalUsage } },
        data: { usedCount: { increment: 1 } },
      });
      if (updated.count === 0) {
        throw new BadRequestException('Mã giảm giá vừa hết lượt sử dụng.');
      }

      await tx.voucherUsage.create({
        data: {
          voucherId: voucher.id,
          userId: params.userId,
          orderId: params.orderId,
          discountApplied: evaluation.discountAmount,
        },
      });
      this.logger.log(`Voucher ${voucher.code} consumed for order ${params.orderId} (-${evaluation.discountAmount}đ)`);
      return { code: voucher.code, discountAmount: evaluation.discountAmount };
    });
  }

  /** Internal: hoàn trả lượt voucher nếu quán từ chối đơn. */
  async releaseVoucherForOrder(orderId: string) {
    return this.prisma.$transaction(async (tx) => {
      const usage = await tx.voucherUsage.findUnique({ where: { orderId } });
      if (!usage) return { released: false };
      await tx.voucherUsage.delete({ where: { id: usage.id } });
      await tx.voucher.update({
        where: { id: usage.voucherId },
        data: { usedCount: { decrement: 1 } },
      });
      this.logger.log(`Voucher usage released for rejected order ${orderId}`);
      return { released: true };
    });
  }
}
