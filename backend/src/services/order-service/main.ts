import 'dotenv/config';
import { Logger } from '@nestjs/common';
import { NestFactory } from '@nestjs/core';
import { DocumentBuilder, SwaggerModule } from '@nestjs/swagger';
import { OrderServiceModule } from './order.module';

export async function bootstrapOrderService() {
  const logger = new Logger('OrderService');
  const app = await NestFactory.create(OrderServiceModule);
  app.enableCors();

  const config = new DocumentBuilder()
    .setTitle('Order, Pricing & KDS Microservice (Port 3002)')
    .setDescription('Owns Smart Cart, Pricing Engine, Order Lifecycle, KDS, Auto-Refund & Reviews')
    .setVersion('1.0')
    .addBearerAuth()
    .build();
  SwaggerModule.setup('docs', app, SwaggerModule.createDocument(app, config));

  const port = Number(process.env.ORDER_PORT || 3002);
  await app.listen(port);
  logger.log(`Order Service running on http://localhost:${port} (Swagger: /docs)`);
  return app;
}

if (require.main === module) {
  bootstrapOrderService();
}
