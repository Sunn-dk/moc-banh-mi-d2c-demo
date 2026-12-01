import {
  BadRequestException,
  ConflictException,
  Injectable,
  Logger,
  UnauthorizedException,
} from '@nestjs/common';
import { JwtService } from '@nestjs/jwt';
import { UserRole } from '@prisma/client';
import * as bcrypt from 'bcryptjs';
import { PrismaService } from '../../shared/prisma/prisma.service';

/** Dịch vụ xác thực tài khoản, cấp JWT, quản lý số dư ví nội bộ và sổ địa chỉ giao hàng. */
@Injectable()
export class AuthService {
  private readonly logger = new Logger(AuthService.name);

  constructor(
    private readonly prisma: PrismaService,
    private readonly jwtService: JwtService,
  ) {}

  private signToken(user: { id: string; phone: string; role: UserRole; fullName: string }) {
    return this.jwtService.sign(
      { sub: user.id, phone: user.phone, role: user.role, fullName: user.fullName },
      {
        secret: process.env.JWT_SECRET || 'd2c-fnb-tdtu-local-dev-jwt-secret-key',
        expiresIn: 60 * 60 * 24 * 7,
      },
    );
  }

  async register(dto: {
    phone: string;
    email?: string;
    password: string;
    fullName: string;
    role?: UserRole;
  }) {
    if (!dto.phone?.trim() || !dto.password || dto.password.length < 6) {
      throw new BadRequestException('SĐT hợp lệ và mật khẩu tối thiểu 6 ký tự.');
    }
    const existing = await this.prisma.user.findUnique({ where: { phone: dto.phone.trim() } });
    if (existing) throw new ConflictException('Số điện thoại này đã được đăng ký.');

    const passwordHash = await bcrypt.hash(dto.password, 10);
    const user = await this.prisma.user.create({
      data: {
        phone: dto.phone.trim(),
        email: dto.email?.trim() || null,
        passwordHash,
        fullName: dto.fullName.trim(),
        role: dto.role ?? UserRole.CUSTOMER,
        walletBalance: 500000,
      },
    });
    this.logger.log(`User registered: ${user.phone} (${user.role})`);
    return {
      accessToken: this.signToken(user),
      user: {
        id: user.id,
        phone: user.phone,
        email: user.email,
        fullName: user.fullName,
        role: user.role,
        walletBalance: user.walletBalance,
        storeId: null,
      },
    };
  }

  async login(dto: { phone: string; password: string }) {
    const user = await this.prisma.user.findUnique({
      where: { phone: dto.phone.trim() },
      include: { ownedStores: { select: { id: true, name: true } } },
    });
    if (!user || !(await bcrypt.compare(dto.password, user.passwordHash))) {
      throw new UnauthorizedException('Sai số điện thoại hoặc mật khẩu.');
    }
    this.logger.log(`User logged in: ${user.phone} (${user.role})`);
    return {
      accessToken: this.signToken(user),
      user: {
        id: user.id,
        phone: user.phone,
        email: user.email,
        fullName: user.fullName,
        role: user.role,
        walletBalance: user.walletBalance,
        storeId: user.ownedStores[0]?.id ?? null,
      },
    };
  }

  async getProfile(userId: string) {
    const user = await this.prisma.user.findUnique({
      where: { id: userId },
      include: {
        addresses: { orderBy: [{ isDefault: 'desc' }, { createdAt: 'desc' }] },
        ownedStores: { select: { id: true, name: true } },
      },
    });
    if (!user) throw new UnauthorizedException('Không tìm thấy tài khoản.');
    return {
      id: user.id,
      phone: user.phone,
      email: user.email,
      fullName: user.fullName,
      role: user.role,
      walletBalance: user.walletBalance,
      storeId: user.ownedStores[0]?.id ?? null,
      addresses: user.addresses,
    };
  }

  /** Điều chỉnh số dư ví nội bộ khi thanh toán trước hoặc hoàn tiền tự động khi đơn bị từ chối. */
  async adjustWallet(userId: string, delta: number) {
    return this.prisma.$transaction(async (tx) => {
      const user = await tx.user.findUnique({ where: { id: userId } });
      if (!user) throw new BadRequestException('Không tìm thấy tài khoản.');
      const nextBalance = user.walletBalance + delta;
      if (nextBalance < 0) {
        throw new BadRequestException('Số dư ví không đủ để thanh toán trước.');
      }
      const updated = await tx.user.update({
        where: { id: userId },
        data: { walletBalance: nextBalance },
      });
      this.logger.log(`Wallet adjusted for ${user.phone}: ${delta >= 0 ? '+' : ''}${delta}đ -> ${updated.walletBalance}đ`);
      return { userId: updated.id, walletBalance: updated.walletBalance };
    });
  }

  listAddresses(userId: string) {
    return this.prisma.userAddress.findMany({
      where: { userId },
      orderBy: [{ isDefault: 'desc' }, { createdAt: 'desc' }],
    });
  }

  async createAddress(
    userId: string,
    dto: {
      label: string;
      recipientName: string;
      recipientPhone: string;
      addressText: string;
      lat: number;
      lng: number;
      deliveryNote?: string;
      isDefault?: boolean;
    },
  ) {
    if (dto.isDefault) {
      await this.prisma.userAddress.updateMany({
        where: { userId },
        data: { isDefault: false },
      });
    }
    const count = await this.prisma.userAddress.count({ where: { userId } });
    return this.prisma.userAddress.create({
      data: {
        userId,
        label: dto.label,
        recipientName: dto.recipientName,
        recipientPhone: dto.recipientPhone,
        addressText: dto.addressText,
        lat: dto.lat,
        lng: dto.lng,
        deliveryNote: dto.deliveryNote ?? '',
        isDefault: dto.isDefault ?? count === 0,
      },
    });
  }

  async updateAddress(
    userId: string,
    addressId: string,
    dto: {
      label?: string;
      recipientName?: string;
      recipientPhone?: string;
      addressText?: string;
      lat?: number;
      lng?: number;
      deliveryNote?: string;
      isDefault?: boolean;
    },
  ) {
    const existing = await this.prisma.userAddress.findFirst({ where: { id: addressId, userId } });
    if (!existing) throw new BadRequestException('Không tìm thấy địa chỉ.');
    if (dto.isDefault === true) {
      await this.prisma.userAddress.updateMany({
        where: { userId },
        data: { isDefault: false },
      });
    }
    return this.prisma.userAddress.update({
      where: { id: addressId },
      data: {
        label: dto.label ?? existing.label,
        recipientName: dto.recipientName ?? existing.recipientName,
        recipientPhone: dto.recipientPhone ?? existing.recipientPhone,
        addressText: dto.addressText ?? existing.addressText,
        lat: dto.lat ?? existing.lat,
        lng: dto.lng ?? existing.lng,
        deliveryNote: dto.deliveryNote ?? existing.deliveryNote,
        isDefault: dto.isDefault ?? existing.isDefault,
      },
    });
  }

  async deleteAddress(userId: string, addressId: string) {
    const addr = await this.prisma.userAddress.findFirst({ where: { id: addressId, userId } });
    if (!addr) throw new BadRequestException('Không tìm thấy địa chỉ.');
    await this.prisma.userAddress.delete({ where: { id: addressId } });
    if (addr.isDefault) {
      const next = await this.prisma.userAddress.findFirst({
        where: { userId },
        orderBy: { createdAt: 'desc' },
      });
      if (next) {
        await this.prisma.userAddress.update({
          where: { id: next.id },
          data: { isDefault: true },
        });
      }
    }
    return { deleted: true };
  }

  registerDeviceToken(
    userId: string,
    role: UserRole,
    dto: { token: string; platform?: string; roleContext?: UserRole },
  ) {
    return this.prisma.deviceToken.upsert({
      where: { token: dto.token },
      update: { userId, platform: dto.platform ?? 'ANDROID', roleContext: dto.roleContext ?? role },
      create: { userId, token: dto.token, platform: dto.platform ?? 'ANDROID', roleContext: dto.roleContext ?? role },
    });
  }
}
