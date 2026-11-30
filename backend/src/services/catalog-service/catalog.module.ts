import { Module } from '@nestjs/common';
import { JwtModule } from '@nestjs/jwt';
import { InternalHttpClient } from '../../shared/http/internal-client';
import { PrismaModule } from '../../shared/prisma/prisma.module';
import { AuthController } from './auth.controller';
import { AuthService } from './auth.service';
import { MenuController } from './menu.controller';
import { MenuService } from './menu.service';
import { StoreController } from './store.controller';
import { StoreService } from './store.service';
import { VoucherController } from './voucher.controller';
import { VoucherService } from './voucher.service';

@Module({
  imports: [
    PrismaModule,
    JwtModule.register({
      global: true,
      secret: process.env.JWT_SECRET || 'd2c-fnb-tdtu-local-dev-jwt-secret-key',
      signOptions: { expiresIn: 60 * 60 * 24 * 7 },
    }),
  ],
  controllers: [AuthController, StoreController, MenuController, VoucherController],
  providers: [InternalHttpClient, AuthService, StoreService, MenuService, VoucherService],
})
export class CatalogServiceModule {}
