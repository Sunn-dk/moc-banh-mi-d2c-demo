import 'dotenv/config';
import { Logger } from '@nestjs/common';
import { NestFactory } from '@nestjs/core';
import { ApiGatewayModule } from './gateway.module';

export async function bootstrapApiGateway() {
  const logger = new Logger('ApiGateway');
  const app = await NestFactory.create(ApiGatewayModule);
  app.enableCors();

  const port = Number(process.env.PORT || 3000);
  await app.listen(port);
  logger.log(`API Gateway running on http://localhost:${port}`);
  logger.log(`3PL Simulator UI: http://localhost:${port}/simulator`);
  logger.log(`Mesh Health:      http://localhost:${port}/health`);
  return app;
}

if (require.main === module) {
  bootstrapApiGateway();
}
