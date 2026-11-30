import { Module } from '@nestjs/common';
import { InternalHttpClient } from '../../shared/http/internal-client';
import { PrismaModule } from '../../shared/prisma/prisma.module';
import { DeliveryController } from './delivery.controller';
import { DeliveryService } from './delivery.service';

@Module({
  imports: [PrismaModule],
  controllers: [DeliveryController],
  providers: [InternalHttpClient, DeliveryService],
})
export class DeliveryServiceModule {}
