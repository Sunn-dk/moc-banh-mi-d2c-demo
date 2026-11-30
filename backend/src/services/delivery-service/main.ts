import 'dotenv/config';
import { Logger } from '@nestjs/common';
import { NestFactory } from '@nestjs/core';
import { DocumentBuilder, SwaggerModule } from '@nestjs/swagger';
import { DeliveryServiceModule } from './delivery.module';

export async function bootstrapDeliveryService() {
  const logger = new Logger('DeliveryService');
  const app = await NestFactory.create(DeliveryServiceModule);
  app.enableCors();

  const config = new DocumentBuilder()
    .setTitle('Delivery 3PL Orchestration Microservice (Port 3003)')
    .setDescription('Owns 3PL Adapter Pattern (AhaMove, Lalamove, Simulator), Auto Quote & Idempotent Webhooks')
    .setVersion('1.0')
    .build();
  SwaggerModule.setup('docs', app, SwaggerModule.createDocument(app, config));

  const port = Number(process.env.DELIVERY_PORT || 3003);
  await app.listen(port);
  logger.log(`Delivery 3PL Service running on http://localhost:${port} (Swagger: /docs)`);
  return app;
}

if (require.main === module) {
  bootstrapDeliveryService();
}
