import {
  ModifierSelectionType,
  PrismaClient,
  StoreManualStatus,
  UserRole,
  VoucherDiscountType,
} from '@prisma/client';
import * as bcrypt from 'bcryptjs';

const prisma = new PrismaClient();

async function main() {
  console.log('Seeding D2C F&B Platform demo data (Mộc Bánh Mì — Minimalist Fast-Casual)...');

  const passwordHash = await bcrypt.hash('123456', 10);

  const merchant = await prisma.user.upsert({
    where: { phone: '0909000001' },
    update: {
      fullName: 'Bếp Trưởng Mộc',
      email: 'merchant@mocbanhmi.vn',
      role: UserRole.MERCHANT,
    },
    create: {
      phone: '0909000001',
      email: 'merchant@mocbanhmi.vn',
      passwordHash,
      fullName: 'Bếp Trưởng Mộc',
      role: UserRole.MERCHANT,
      walletBalance: 0,
    },
  });

  const customer = await prisma.user.upsert({
    where: { phone: '0909000002' },
    update: {
      fullName: 'Nguyễn Minh Khang',
      email: 'khachhang@tdtu.edu.vn',
      role: UserRole.CUSTOMER,
      walletBalance: 500000,
    },
    create: {
      phone: '0909000002',
      email: 'khachhang@tdtu.edu.vn',
      passwordHash,
      fullName: 'Nguyễn Minh Khang',
      role: UserRole.CUSTOMER,
      walletBalance: 500000,
    },
  });

  // Saved addresses near TDTU District 7, HCMC
  const existingAddr = await prisma.userAddress.findFirst({ where: { userId: customer.id } });
  if (!existingAddr) {
    await prisma.userAddress.createMany({
      data: [
        {
          userId: customer.id,
          label: 'Đại học Tôn Đức Thắng',
          recipientName: 'Nguyễn Minh Khang',
          recipientPhone: '0909000002',
          addressText: '19 Nguyễn Hữu Thọ, Phường Tân Phong, Quận 7, TP.HCM',
          lat: 10.732668,
          lng: 106.699769,
          deliveryNote: 'Giao cổng chính TDTU, gọi trước 5 phút',
          isDefault: true,
        },
        {
          userId: customer.id,
          label: 'Chung cư Sunrise City',
          recipientName: 'Nguyễn Minh Khang',
          recipientPhone: '0909000002',
          addressText: '23 Nguyễn Hữu Thọ, Phường Tân Hưng, Quận 7, TP.HCM',
          lat: 10.74115,
          lng: 106.70112,
          deliveryNote: 'Gửi sảnh W1',
          isDefault: false,
        },
      ],
    });
  }

  // Clean slate for catalog, orders & delivery so demo reflects 100% Mộc Bánh Mì menu & clean history
  await prisma.deliveryEvent.deleteMany();
  await prisma.delivery.deleteMany();
  await prisma.deliveryQuote.deleteMany();

  await prisma.review.deleteMany();
  await prisma.refund.deleteMany();
  await prisma.payment.deleteMany();
  await prisma.orderItemModifier.deleteMany();
  await prisma.orderItem.deleteMany();
  await prisma.order.deleteMany();
  await prisma.cartItem.deleteMany();

  await prisma.voucherUsage.deleteMany();
  await prisma.voucher.deleteMany();
  await prisma.itemModifierGroup.deleteMany();
  await prisma.modifierOption.deleteMany();
  await prisma.modifierGroup.deleteMany();
  await prisma.menuItem.deleteMany();
  await prisma.category.deleteMany();
  await prisma.storeSpecialSchedule.deleteMany();
  await prisma.storeOperatingHour.deleteMany();
  await prisma.store.deleteMany();

  const store = await prisma.store.create({
    data: {
      ownerId: merchant.id,
      name: 'Mộc Bánh Mì • Nguyễn Thị Thập',
      description:
        'Bánh mì vỏ giòn nướng mới mỗi 30 phút, pate gan nhà làm & thịt nướng than hoa. Đặt trực tiếp — không phí sàn!',
      phone: '0909000001',
      address: '128 Nguyễn Thị Thập, Phường Bình Thuận, Quận 7, TP.HCM',
      lat: 10.7392,
      lng: 106.7155,
      logoUrl: 'https://images.unsplash.com/photo-1604908815662-f2755725e687?w=400',
      manualStatus: StoreManualStatus.OPEN,
      slaDeliveryWarningMinutes: 35,
    },
  });

  // Operating hours: Mon-Sun 06:00 - 22:00
  const hours: Array<{
    storeId: string;
    dayOfWeek: number;
    openTime: string;
    closeTime: string;
    isClosed: boolean;
  }> = [];
  for (let day = 0; day <= 6; day++) {
    hours.push({
      storeId: store.id,
      dayOfWeek: day,
      openTime: '06:00',
      closeTime: '22:00',
      isClosed: false,
    });
  }
  await prisma.storeOperatingHour.createMany({ data: hours });

  // Categories (Minimalist Fast-Casual)
  const catBanhMi = await prisma.category.create({
    data: { storeId: store.id, name: 'Bánh mì đặc trưng', sortOrder: 1 },
  });
  const catCombo = await prisma.category.create({
    data: { storeId: store.id, name: 'Combo nhanh gọn', sortOrder: 2 },
  });
  const catSides = await prisma.category.create({
    data: { storeId: store.id, name: 'Món ăn kèm', sortOrder: 3 },
  });
  const catDrinks = await prisma.category.create({
    data: { storeId: store.id, name: 'Thức uống', sortOrder: 4 },
  });

  // Modifier Groups
  const sizeGroup = await prisma.modifierGroup.create({
    data: {
      storeId: store.id,
      name: 'Cỡ ổ bánh',
      selectionType: ModifierSelectionType.SINGLE,
      isRequired: true,
      minSelect: 1,
      maxSelect: 1,
      sortOrder: 1,
      options: {
        create: [
          { name: 'Ổ tiêu chuẩn', priceDelta: 0, sortOrder: 1 },
          { name: 'Ổ lớn gấp đôi nhân', priceDelta: 14000, sortOrder: 2 },
          { name: 'Ổ nhỏ bữa nhẹ', priceDelta: -6000, sortOrder: 3 },
        ],
      },
    },
  });

  const toppingGroup = await prisma.modifierGroup.create({
    data: {
      storeId: store.id,
      name: 'Thêm nhân vào ổ',
      selectionType: ModifierSelectionType.MULTIPLE,
      isRequired: false,
      minSelect: 0,
      maxSelect: 6,
      sortOrder: 2,
      options: {
        create: [
          { name: 'Thêm chả lụa', priceDelta: 8000, sortOrder: 1 },
          { name: 'Thêm trứng ốp la', priceDelta: 7000, sortOrder: 2 },
          { name: 'Thêm thịt nguội xá xíu', priceDelta: 12000, sortOrder: 3 },
          { name: 'Thêm gà xé sốt bơ', priceDelta: 10000, sortOrder: 4 },
          { name: 'Thêm pate gan nướng', priceDelta: 6000, sortOrder: 5 },
          { name: 'Thêm phô mai lát', priceDelta: 6000, sortOrder: 6 },
        ],
      },
    },
  });

  const iceGroup = await prisma.modifierGroup.create({
    data: {
      storeId: store.id,
      name: 'Tùy chọn đá',
      selectionType: ModifierSelectionType.SINGLE,
      isRequired: true,
      minSelect: 1,
      maxSelect: 1,
      sortOrder: 1,
      options: {
        create: [
          { name: 'Đá thường', priceDelta: 0, sortOrder: 1 },
          { name: 'Ít đá', priceDelta: 0, sortOrder: 2 },
          { name: 'Đá riêng', priceDelta: 0, sortOrder: 3 },
        ],
      },
    },
  });

  // Bánh Mì Signature Menu Items
  const bmThitNguoi = await prisma.menuItem.create({
    data: {
      storeId: store.id,
      categoryId: catBanhMi.id,
      name: 'Bánh Mì Thịt Nguội Đặc Biệt',
      description: 'Thịt nguội jambon, xá xíu, chả lụa, pate gan béo ngậy, bơ trứng gà và đồ chua giòn.',
      basePrice: 35000,
      imageUrl: 'https://images.unsplash.com/photo-1604908815662-f2755725e687?w=600',
      sortOrder: 1,
    },
  });

  const bmCha = await prisma.menuItem.create({
    data: {
      storeId: store.id,
      categoryId: catBanhMi.id,
      name: 'Bánh Mì Chả Lụa Truyền Thống',
      description: 'Chả lụa quết tay dai ngọt, pate thơm, hành ngò, dưa leo và nước tương tỏi ớt.',
      basePrice: 28000,
      imageUrl: 'https://images.unsplash.com/photo-1509440159596-0249088772ff?w=600',
      sortOrder: 2,
    },
  });

  const bmGaXe = await prisma.menuItem.create({
    data: {
      storeId: store.id,
      categoryId: catBanhMi.id,
      name: 'Bánh Mì Gà Xé Sốt Bơ Tỏi',
      description: 'Ức gà xé phay ướp sả mật ong, sốt bơ tỏi béo nhẹ, rau răm và đồ chua.',
      basePrice: 34000,
      imageUrl: 'https://images.unsplash.com/photo-1550507992-eb63ffee0847?w=600',
      sortOrder: 3,
    },
  });

  const bmThitNuong = await prisma.menuItem.create({
    data: {
      storeId: store.id,
      categoryId: catBanhMi.id,
      name: 'Bánh Mì Thịt Nướng Mật Ong',
      description: 'Thịt nạc dăm nướng than hoa cháy cạnh thơm lừng, rưới sốt thịt đậm vị.',
      basePrice: 36000,
      imageUrl: 'https://images.unsplash.com/photo-1528735602780-2552fd46c7af?w=600',
      sortOrder: 4,
    },
  });

  const bmChaCa = await prisma.menuItem.create({
    data: {
      storeId: store.id,
      categoryId: catBanhMi.id,
      name: 'Bánh Mì Chả Cá Nóng',
      description: 'Chả cá thu chiên vàng giòn rụm, rau răm tươi và tương ớt rim Nha Trang.',
      basePrice: 32000,
      imageUrl: 'https://images.unsplash.com/photo-1554433607-66b5efe9d304?w=600',
      sortOrder: 5,
    },
  });

  const bmOpLa = await prisma.menuItem.create({
    data: {
      storeId: store.id,
      categoryId: catBanhMi.id,
      name: 'Bánh Mì 2 Trứng Ốp La Chảo',
      description: 'Hai trứng ốp la lòng đào kèm xíu pate nướng giòn, rắc tiêu Phú Quốc.',
      basePrice: 25000,
      imageUrl: 'https://images.unsplash.com/photo-1525351484163-7529414344d8?w=600',
      sortOrder: 6,
    },
  });

  // Attach Size + Extra Fillings modifier groups to all 6 sandwiches
  for (const item of [bmThitNguoi, bmCha, bmGaXe, bmThitNuong, bmChaCa, bmOpLa]) {
    await prisma.itemModifierGroup.createMany({
      data: [
        { menuItemId: item.id, modifierGroupId: sizeGroup.id, sortOrder: 1 },
        { menuItemId: item.id, modifierGroupId: toppingGroup.id, sortOrder: 2 },
      ],
    });
  }

  // Combos
  const comboSang = await prisma.menuItem.create({
    data: {
      storeId: store.id,
      categoryId: catCombo.id,
      name: 'Combo Sáng Năng Lượng (Thịt Nguội + Cà Phê Sữa)',
      description: '1 Bánh Mì Thịt Nguội Đặc Biệt + 1 Cà Phê Sữa Đá Phin. Tiết kiệm 8.000đ.',
      basePrice: 52000,
      imageUrl: 'https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?w=600',
      sortOrder: 1,
    },
  });

  const comboGa = await prisma.menuItem.create({
    data: {
      storeId: store.id,
      categoryId: catCombo.id,
      name: 'Combo Gà Xé & Trà Tắc Mật Ong',
      description: '1 Bánh Mì Gà Xé Sốt Bơ Tỏi + 1 Trà Tắc Mật Ong size lớn.',
      basePrice: 48000,
      imageUrl: 'https://images.unsplash.com/photo-1556679343-c7306c1976bc?w=600',
      sortOrder: 2,
    },
  });

  await prisma.itemModifierGroup.createMany({
    data: [
      { menuItemId: comboSang.id, modifierGroupId: sizeGroup.id, sortOrder: 1 },
      { menuItemId: comboSang.id, modifierGroupId: iceGroup.id, sortOrder: 2 },
      { menuItemId: comboGa.id, modifierGroupId: sizeGroup.id, sortOrder: 1 },
      { menuItemId: comboGa.id, modifierGroupId: iceGroup.id, sortOrder: 2 },
    ],
  });

  // Sides
  await prisma.menuItem.createMany({
    data: [
      {
        storeId: store.id,
        categoryId: catSides.id,
        name: 'Chén Xíu Mại Trứng Cút Nóng',
        description: '3 viên xíu mại thịt nạc nấm mèo + 2 trứng cút chấm bánh mì.',
        basePrice: 22000,
        imageUrl: 'https://images.unsplash.com/photo-1546069901-ba9599a7e63c?w=600',
        sortOrder: 1,
      },
      {
        storeId: store.id,
        categoryId: catSides.id,
        name: 'Hộp Pate Gan Nướng Thêm (100g)',
        description: 'Pate gan heo & bơ lạt hấp cách thủy nhà làm.',
        basePrice: 25000,
        imageUrl: 'https://images.unsplash.com/photo-1504674900247-0877df9cc836?w=600',
        sortOrder: 2,
      },
    ],
  });

  // Drinks
  const caPheSua = await prisma.menuItem.create({
    data: {
      storeId: store.id,
      categoryId: catDrinks.id,
      name: 'Cà Phê Sữa Đá Phin',
      description: 'Cà phê Robusta rang mộc Đắk Lắk pha phin truyền thống.',
      basePrice: 25000,
      imageUrl: 'https://images.unsplash.com/photo-1514432324607-a09d9b4aefdd?w=600',
      sortOrder: 1,
    },
  });

  const traTac = await prisma.menuItem.create({
    data: {
      storeId: store.id,
      categoryId: catDrinks.id,
      name: 'Trà Tắc Mật Ong',
      description: 'Trà xanh lài pha tắc tươi và mật ong hoa cà phê giải nhiệt.',
      basePrice: 18000,
      imageUrl: 'https://images.unsplash.com/photo-1556679343-c7306c1976bc?w=600',
      sortOrder: 2,
    },
  });

  const suaDauNanh = await prisma.menuItem.create({
    data: {
      storeId: store.id,
      categoryId: catDrinks.id,
      name: 'Sữa Đậu Nành Lá Dứa',
      description: 'Nấu mới mỗi sáng từ hạt đậu nành tuyển chọn, ít đường.',
      basePrice: 15000,
      imageUrl: 'https://images.unsplash.com/photo-1513558161293-cdaf765ed2fd?w=600',
      sortOrder: 3,
    },
  });

  await prisma.itemModifierGroup.createMany({
    data: [
      { menuItemId: caPheSua.id, modifierGroupId: iceGroup.id, sortOrder: 1 },
      { menuItemId: traTac.id, modifierGroupId: iceGroup.id, sortOrder: 1 },
      { menuItemId: suaDauNanh.id, modifierGroupId: iceGroup.id, sortOrder: 1 },
    ],
  });

  // Vouchers
  const now = new Date();
  const nextYear = new Date(now.getTime() + 365 * 24 * 60 * 60 * 1000);
  await prisma.voucher.createMany({
    data: [
      {
        storeId: store.id,
        code: 'GIAM10',
        title: 'Giảm 10% tiền bánh',
        description: 'Áp dụng cho đơn từ 70.000đ, giảm tối đa 30.000đ (không áp dụng phí ship).',
        discountType: VoucherDiscountType.PERCENT,
        discountValue: 10,
        maxDiscountAmount: 30000,
        minOrderValue: 70000,
        maxTotalUsage: 100,
        maxUsagePerUser: 5,
        validFrom: now,
        validTo: nextYear,
      },
      {
        storeId: store.id,
        code: 'GIAM20K',
        title: 'Giảm trực tiếp 20.000đ',
        description: 'Áp dụng cho đơn từ 90.000đ trở lên (không áp dụng phí ship).',
        discountType: VoucherDiscountType.FIXED,
        discountValue: 20000,
        minOrderValue: 90000,
        maxTotalUsage: 50,
        maxUsagePerUser: 3,
        validFrom: now,
        validTo: nextYear,
      },
      {
        storeId: store.id,
        code: 'BANHMI20K',
        title: 'Ưu đãi Khách Mới 20.000đ',
        description: 'Giảm 20.000đ cho đơn từ 90.000đ trở lên (không trừ phí ship).',
        discountType: VoucherDiscountType.FIXED,
        discountValue: 20000,
        minOrderValue: 90000,
        maxTotalUsage: 100,
        maxUsagePerUser: 2,
        validFrom: now,
        validTo: nextYear,
      },
    ],
  });

  console.log('Seed complete for Mộc Bánh Mì!');
  console.log('Merchant login: 0909000001 / 123456');
  console.log('Customer login: 0909000002 / 123456');
  console.log('Store ID:', store.id);
}

main()
  .catch((e) => {
    console.error(e);
    process.exit(1);
  })
  .finally(async () => {
    await prisma.$disconnect();
  });
