import 'dotenv/config';
import { Logger } from '@nestjs/common';
import { NestFactory } from '@nestjs/core';
import { DocumentBuilder, SwaggerModule } from '@nestjs/swagger';
import { CatalogServiceModule } from './catalog.module';

export async function bootstrapCatalogService() {
  const logger = new Logger('CatalogService');
  const app = await NestFactory.create(CatalogServiceModule);
  app.enableCors();

  const config = new DocumentBuilder()
    .setTitle('Catalog & Store Microservice (Port 3001)')
    .setDescription('Owns Auth/Users, Store 3-Tier Schedule, Menu/Modifiers/Stock & Vouchers')
    .setVersion('1.0')
    .addBearerAuth()
    .build();
  SwaggerModule.setup('docs', app, SwaggerModule.createDocument(app, config));

  const port = Number(process.env.CATALOG_PORT || 3001);
  await app.listen(port);
  logger.log(`Catalog Service running on http://localhost:${port} (Swagger: /docs)`);
  return app;
}

if (require.main === module) {
  bootstrapCatalogService();
}
