import { BadRequestException, Injectable, Logger, NotFoundException } from '@nestjs/common';
import { ModifierSelectionType } from '@prisma/client';
import { PrismaService } from '../../shared/prisma/prisma.service';

@Injectable()
export class MenuService {
  private readonly logger = new Logger(MenuService.name);

  constructor(private readonly prisma: PrismaService) {}

  /** Lấy toàn bộ thực đơn phân theo danh mục kèm nhóm tùy chỉnh (Chọn 1 bắt buộc / Chọn nhiều). */
  async getFullMenu(storeId: string) {
    const categories = await this.prisma.category.findMany({
      where: { storeId, isActive: true },
      orderBy: { sortOrder: 'asc' },
      include: {
        menuItems: {
          orderBy: { sortOrder: 'asc' },
          include: {
            modifierGroups: {
              orderBy: { sortOrder: 'asc' },
              include: {
                modifierGroup: {
                  include: { options: { orderBy: { sortOrder: 'asc' } } },
                },
              },
            },
          },
        },
      },
    });

    return categories.map((cat) => ({
      id: cat.id,
      name: cat.name,
      sortOrder: cat.sortOrder,
      items: cat.menuItems.map((item) => ({
        id: item.id,
        categoryId: item.categoryId,
        name: item.name,
        description: item.description,
        basePrice: item.basePrice,
        imageUrl: item.imageUrl,
        isAvailable: item.isAvailable,
        modifierGroups: item.modifierGroups.map((mg) => mg.modifierGroup),
      })),
    }));
  }

  async getModifierGroups(storeId: string) {
    return this.prisma.modifierGroup.findMany({
      where: { storeId },
      orderBy: { sortOrder: 'asc' },
      include: { options: { orderBy: { sortOrder: 'asc' } } },
    });
  }

  createCategory(storeId: string, dto: { name: string; sortOrder?: number }) {
    return this.prisma.category.create({
      data: { storeId, name: dto.name.trim(), sortOrder: dto.sortOrder ?? 0 },
    });
  }

  async createMenuItem(
    storeId: string,
    dto: {
      categoryId: string;
      name: string;
      description?: string;
      basePrice: number;
      imageUrl?: string;
      modifierGroupIds?: string[];
    },
  ) {
    const item = await this.prisma.menuItem.create({
      data: {
        storeId,
        categoryId: dto.categoryId,
        name: dto.name.trim(),
        description: dto.description ?? '',
        basePrice: Math.max(0, Math.round(dto.basePrice)),
        imageUrl: dto.imageUrl ?? '',
      },
    });

    if (dto.modifierGroupIds?.length) {
      await this.prisma.itemModifierGroup.createMany({
        data: dto.modifierGroupIds.map((groupId, idx) => ({
          menuItemId: item.id,
          modifierGroupId: groupId,
          sortOrder: idx + 1,
        })),
      });
    }
    this.logger.log(`Created menu item: ${item.name} (${item.basePrice}đ)`);
    return item;
  }

  updateMenuItem(
    itemId: string,
    dto: { name?: string; description?: string; basePrice?: number; isAvailable?: boolean },
  ) {
    return this.prisma.menuItem.update({
      where: { id: itemId },
      data: {
        ...(dto.name !== undefined ? { name: dto.name.trim() } : {}),
        ...(dto.description !== undefined ? { description: dto.description } : {}),
        ...(dto.basePrice !== undefined ? { basePrice: Math.max(0, Math.round(dto.basePrice)) } : {}),
        ...(dto.isAvailable !== undefined ? { isAvailable: dto.isAvailable } : {}),
      },
    });
  }

  /** Bật/tắt nhanh trạng thái còn hàng của món ăn trên thực đơn. */
  async toggleItemAvailability(itemId: string, isAvailable: boolean) {
    const updated = await this.prisma.menuItem.update({
      where: { id: itemId },
      data: { isAvailable },
    });
    this.logger.log(`Stock toggle MenuItem ${updated.name} -> isAvailable=${isAvailable}`);
    return updated;
  }

  /** Bật/tắt nhanh trạng thái còn hàng của tùy chọn hoặc nhân thêm. */
  async toggleOptionAvailability(optionId: string, isAvailable: boolean) {
    const updated = await this.prisma.modifierOption.update({
      where: { id: optionId },
      data: { isAvailable },
    });
    this.logger.log(`Stock toggle ModifierOption ${updated.name} -> isAvailable=${isAvailable}`);
    return updated;
  }

  async createModifierGroup(
    storeId: string,
    dto: {
      name: string;
      selectionType: ModifierSelectionType;
      isRequired: boolean;
      minSelect?: number;
      maxSelect?: number;
      options: Array<{ name: string; priceDelta: number }>;
    },
  ) {
    return this.prisma.modifierGroup.create({
      data: {
        storeId,
        name: dto.name.trim(),
        selectionType: dto.selectionType,
        isRequired: dto.isRequired,
        minSelect: dto.minSelect ?? (dto.isRequired ? 1 : 0),
        maxSelect: dto.maxSelect ?? (dto.selectionType === ModifierSelectionType.SINGLE ? 1 : 10),
        options: {
          create: (dto.options ?? []).map((opt, idx) => ({
            name: opt.name.trim(),
            priceDelta: Math.round(opt.priceDelta),
            sortOrder: idx + 1,
          })),
        },
      },
      include: { options: true },
    });
  }

  /**
   * Internal validation endpoint dùng bởi Order/Cart Service:
   * kiểm tra món còn bán, đúng ràng buộc chọn 1 bắt buộc & chọn nhiều, trả về snapshot giá hiện tại.
   */
  async validateSelection(menuItemId: string, selectedOptionIds: string[]) {
    const item = await this.prisma.menuItem.findUnique({
      where: { id: menuItemId },
      include: {
        modifierGroups: {
          include: { modifierGroup: { include: { options: true } } },
        },
      },
    });
    if (!item) throw new NotFoundException('Món ăn không tồn tại.');
    if (!item.isAvailable) {
      throw new BadRequestException(`Món "${item.name}" hiện đang tạm hết hàng.`);
    }

    const selectedSet = new Set(selectedOptionIds);
    const resolvedOptions: Array<{
      modifierGroupId: string;
      modifierOptionId: string;
      groupName: string;
      optionName: string;
      priceDelta: number;
    }> = [];

    for (const link of item.modifierGroups) {
      const group = link.modifierGroup;
      const chosenInGroup = group.options.filter((opt) => selectedSet.has(opt.id));

      for (const opt of chosenInGroup) {
        if (!opt.isAvailable) {
          throw new BadRequestException(`Tùy chọn "${opt.name}" hiện đang tạm hết.`);
        }
      }

      if (group.isRequired && chosenInGroup.length < Math.max(1, group.minSelect)) {
        throw new BadRequestException(`Vui lòng chọn ít nhất ${Math.max(1, group.minSelect)} mục cho "${group.name}".`);
      }
      if (group.selectionType === ModifierSelectionType.SINGLE && chosenInGroup.length > 1) {
        throw new BadRequestException(`Nhóm "${group.name}" chỉ được chọn tối đa 1 tùy chọn.`);
      }
      if (chosenInGroup.length > group.maxSelect) {
        throw new BadRequestException(`Nhóm "${group.name}" chỉ được chọn tối đa ${group.maxSelect} tùy chọn.`);
      }

      for (const opt of chosenInGroup) {
        resolvedOptions.push({
          modifierGroupId: group.id,
          modifierOptionId: opt.id,
          groupName: group.name,
          optionName: opt.name,
          priceDelta: opt.priceDelta,
        });
      }
    }

    return {
      menuItemId: item.id,
      storeId: item.storeId,
      name: item.name,
      basePrice: item.basePrice,
      imageUrl: item.imageUrl,
      isAvailable: item.isAvailable,
      selectedModifiers: resolvedOptions,
    };
  }
}
