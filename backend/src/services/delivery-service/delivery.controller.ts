import { Body, Controller, Get, Param, Post } from '@nestjs/common';
import { ApiTags } from '@nestjs/swagger';
import { DeliveryProviderCode } from '@prisma/client';
import { DeliveryService } from './delivery.service';

@ApiTags('Delivery 3PL - Quote, Dispatch & Webhooks')
@Controller()
export class DeliveryController {
  constructor(private readonly deliveryService: DeliveryService) {}

  @Post('api/delivery/quote')
  quote(@Body() body: any) {
    return this.deliveryService.createQuote(body);
  }

  @Post('api/delivery/compare-quotes')
  compareQuotes(@Body() body: any) {
    return this.deliveryService.compareProviderQuotes(body);
  }

  @Post('api/delivery/dispatch')
  dispatch(@Body() body: any) {
    return this.deliveryService.dispatchDelivery(body);
  }

  @Get('api/delivery/orders/:orderId')
  getByOrder(@Param('orderId') orderId: string) {
    return this.deliveryService.getByOrderId(orderId);
  }

  @Get('api/delivery/list')
  listAll() {
    return this.deliveryService.listDeliveries();
  }

  /** Webhook chuẩn cho AhaMove, Lalamove và Built-in Driver Simulator. */
  @Post('webhooks/delivery/:provider')
  receiveWebhook(@Param('provider') provider: string, @Body() body: any) {
    const code = (provider.toUpperCase() as DeliveryProviderCode) || DeliveryProviderCode.SIMULATOR;
    return this.deliveryService.processWebhook(code, body);
  }
}
