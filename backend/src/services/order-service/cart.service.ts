import { BadRequestException, Injectable, Logger, NotFoundException } from '@nestjs/common';
import { OrderStatus } from '@prisma/client';
import {
  buildCartConfigHash,
  canonicalizeOptionIds,
} from '../../shared/domain/cart-signature';
import { calculateLineTotal } from '../../shared/domain/pricing-engine';
import { InternalHttpClient, SERVICE_URLS } from '../../shared/http/internal-client';
import { PrismaService } from '../../shared/prisma/prisma.service';

export interface ValidatedSelection {
  menuItemId: string;
  storeId: string;
  name: string;
  basePrice: number;
  imageUrl: string;
  isAvailable: boolean;
  selectedModifiers: Array<{
    modifierGroupId: string;
    modifierOptionId: string;
    groupName: string;
    optionName: string;
    priceDelta: number;
  }>;
}

@Injectable()
export class CartService {
  private readonly logger = new Logger(CartService.name);

  constructor(
    private readonly prisma: PrismaService,
    private readonly http: InternalHttpClient,
  ) {}

  private validateWithCatalog(menuItemId: string, selectedOptionIds: string[]) {
    return this.http.request<ValidatedSelection>(
      SERVICE_URLS.CATALOG,
      '/api/menu/internal/validate-selection',
      {
        method: 'POST',
        body: { menuItemId, selectedOptionIds },
      },
    );
  }

  /** Thêm món vào giỏ: tạo configHash để tách dòng nếu khác topping hoặc khác ghi chú. */
  async addItem(
    userId: string,
    dto: {
      storeId: string;
      menuItemId: string;
      selectedOptionIds?: string[];
      note?: string;
      quantity?: number;
    },
  ) {
    const optionIds = canonicalizeOptionIds(dto.selectedOptionIds);
    const qty = Math.max(1, Math.round(dto.quantity ?? 1));
    const note = (dto.note ?? '').trim();

    // Kiểm tra món còn bán & đúng ràng buộc chọn 1 (Size) / chọn nhiều (Topping) bên Catalog Service
    const validated = await this.validateWithCatalog(dto.menuItemId, optionIds);
    const configHash = buildCartConfigHash(dto.menuItemId, optionIds, note);

    const existing = await this.prisma.cartItem.findUnique({
      where: {
        userId_storeId_configHash: { userId, storeId: validated.storeId, configHash },
      },
    });

    if (existing) {
      await this.prisma.cartItem.update({
        where: { id: existing.id },
        data: { quantity: existing.quantity + qty },
      });
    } else {
      await this.prisma.cartItem.create({
        data: {
          userId,
          storeId: validated.storeId,
          menuItemId: validated.menuItemId,
          configHash,
          selectedOptionIds: optionIds,
          note,
          quantity: qty,
        },
      });
    }

    this.logger.log(`Cart item upserted for user=${userId}, item=${validated.name}, note="${note}", hash=${configHash.slice(0, 8)}`);
    return this.getCart(userId, validated.storeId);
  }

  async getCart(userId: string, storeId: string) {
    const rows = await this.prisma.cartItem.findMany({
      where: { userId, storeId },
      orderBy: { createdAt: 'asc' },
    });

    const items: Array<Record<string, any>> = [];
    let itemsSubtotal = 0;

    for (const row of rows) {
      const optionIds = Array.isArray(row.selectedOptionIds)
        ? (row.selectedOptionIds as string[])
        : [];
      try {
        const validated = await this.validateWithCatalog(row.menuItemId, optionIds);
        const deltas = validated.selectedModifiers.map((m) => m.priceDelta);
        const lineTotal = calculateLineTotal({
          basePrice: validated.basePrice,
          modifierPriceDeltas: deltas,
          quantity: row.quantity,
        });
        itemsSubtotal += lineTotal;
        items.push({
          id: row.id,
          menuItemId: row.menuItemId,
          configHash: row.configHash,
          name: validated.name,
          imageUrl: validated.imageUrl,
          basePrice: validated.basePrice,
          quantity: row.quantity,
          note: row.note,
          selectedOptionIds: optionIds,
          selectedModifiers: validated.selectedModifiers,
          lineTotal,
          isAvailable: true,
        });
      } catch (err) {
        items.push({
          id: row.id,
          menuItemId: row.menuItemId,
          configHash: row.configHash,
          name: 'Món đã thay đổi / tạm hết',
          imageUrl: '',
          basePrice: 0,
          quantity: row.quantity,
          note: row.note,
          selectedOptionIds: optionIds,
          selectedModifiers: [],
          lineTotal: 0,
          isAvailable: false,
          unavailableReason: (err as Error).message,
        });
      }
    }

    return {
      storeId,
      items,
      totalQuantity: items.reduce((sum, i) => sum + i.quantity, 0),
      itemsSubtotal,
    };
  }

  async updateQuantity(userId: string, cartItemId: string, quantity: number) {
    const existing = await this.prisma.cartItem.findFirst({
      where: { id: cartItemId, userId },
    });
    if (!existing) throw new NotFoundException('Không tìm thấy dòng trong giỏ hàng.');

    if (quantity <= 0) {
      await this.prisma.cartItem.delete({ where: { id: existing.id } });
    } else {
      await this.prisma.cartItem.update({
        where: { id: existing.id },
        data: { quantity: Math.round(quantity) },
      });
    }
    return this.getCart(userId, existing.storeId);
  }

  async removeItem(userId: string, cartItemId: string) {
    const existing = await this.prisma.cartItem.findFirst({
      where: { id: cartItemId, userId },
    });
    if (!existing) throw new NotFoundException('Không tìm thấy dòng trong giỏ hàng.');
    await this.prisma.cartItem.delete({ where: { id: existing.id } });
    return this.getCart(userId, existing.storeId);
  }

  async clearCart(userId: string, storeId: string) {
    await this.prisma.cartItem.deleteMany({ where: { userId, storeId } });
    return { cleared: true, storeId };
  }

  /**
   * Tái mua hàng ("Đặt lại đơn này"):
   * Chỉ áp dụng cho đơn đã giao thành công, tự đối chiếu tồn kho & giá hiện tại bên Catalog Service.
   */
  async reorderFromOrder(userId: string, orderId: string, replaceCart = false) {
    const order = await this.prisma.order.findFirst({
      where: { id: orderId, customerId: userId },
      include: { items: { include: { modifiers: true } } },
    });
    if (!order) throw new NotFoundException('Không tìm thấy đơn hàng cũ.');
    if (order.status !== OrderStatus.DELIVERED) {
      throw new BadRequestException('Chỉ có thể đặt lại đơn hàng đã giao thành công.');
    }

    if (replaceCart) {
      await this.prisma.cartItem.deleteMany({ where: { userId, storeId: order.storeId } });
    }

    let addedCount = 0;
    const skippedItems: Array<{ itemName: string; reason: string }> = [];
    const priceChanges: Array<{ itemName: string; oldPrice: number; newPrice: number }> = [];

    for (const item of order.items) {
      const optionIds = canonicalizeOptionIds(item.modifiers.map((m) => m.modifierOptionId));
      try {
        const validated = await this.validateWithCatalog(item.menuItemId, optionIds);
        const configHash = buildCartConfigHash(item.menuItemId, optionIds, item.note);

        if (validated.basePrice !== item.basePriceSnapshot) {
          priceChanges.push({
            itemName: validated.name,
            oldPrice: item.basePriceSnapshot,
            newPrice: validated.basePrice,
          });
        }

        const existing = await this.prisma.cartItem.findUnique({
          where: {
            userId_storeId_configHash: { userId, storeId: order.storeId, configHash },
          },
        });
        if (existing) {
          await this.prisma.cartItem.update({
            where: { id: existing.id },
            data: { quantity: existing.quantity + item.quantity },
          });
        } else {
          await this.prisma.cartItem.create({
            data: {
              userId,
              storeId: order.storeId,
              menuItemId: item.menuItemId,
              configHash,
              selectedOptionIds: optionIds,
              note: item.note,
              quantity: item.quantity,
            },
          });
        }
        addedCount++;
      } catch (err) {
        skippedItems.push({
          itemName: item.itemNameSnapshot,
          reason: (err as Error).message,
        });
      }
    }

    const cart = await this.getCart(userId, order.storeId);
    this.logger.log(`Reordered order ${order.orderCode}: added=${addedCount}, skipped=${skippedItems.length}`);
    return { addedCount, skippedItems, priceChanges, cart };
  }
}
