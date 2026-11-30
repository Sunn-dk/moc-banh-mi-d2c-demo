import { Module } from '@nestjs/common';
import { GatewayController } from './gateway.controller';
import { RealtimeGateway } from './realtime.gateway';

@Module({
  controllers: [GatewayController],
  providers: [RealtimeGateway],
})
export class ApiGatewayModule {}
