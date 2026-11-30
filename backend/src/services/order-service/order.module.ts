import { Module } from '@nestjs/common';
import { JwtModule } from '@nestjs/jwt';
import { InternalHttpClient } from '../../shared/http/internal-client';
import { PrismaModule } from '../../shared/prisma/prisma.module';
import { CartController } from './cart.controller';
import { CartService } from './cart.service';
import { OrderController } from './order.controller';
import { OrderService } from './order.service';
import { ReviewController } from './review.controller';
import { ReviewService } from './review.service';

@Module({
  imports: [
    PrismaModule,
    JwtModule.register({
      global: true,
      secret: process.env.JWT_SECRET || 'd2c-fnb-tdtu-local-dev-jwt-secret-key',
      signOptions: { expiresIn: 60 * 60 * 24 * 7 },
    }),
  ],
  controllers: [CartController, OrderController, ReviewController],
  providers: [InternalHttpClient, CartService, OrderService, ReviewService],
})
export class OrderServiceModule {}
