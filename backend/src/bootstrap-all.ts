import 'dotenv/config';
import { Logger } from '@nestjs/common';
import { bootstrapApiGateway } from './services/api-gateway/main';
import { bootstrapCatalogService } from './services/catalog-service/main';
import { bootstrapDeliveryService } from './services/delivery-service/main';
import { bootstrapOrderService } from './services/order-service/main';

/**
 * Khởi chạy đồng thời cả 4 Microservices (1 API Gateway + 3 Bounded-Context Services)
 * bằng 1 lệnh duy nhất cho môi trường laptop; mỗi service vẫn có thể chạy độc lập bằng npm run start:<name>.
 */
async function startAllMicroservices() {
  const logger = new Logger('MicroservicesMesh');
  logger.log('Bootstrapping D2C F&B Microservices Architecture...');
  await bootstrapCatalogService();
  await bootstrapOrderService();
  await bootstrapDeliveryService();
  await bootstrapApiGateway();
  logger.log('All 4 services are online: Gateway(3000), Catalog(3001), Order(3002), Delivery(3003)');
}

startAllMicroservices().catch((err) => {
  console.error('Failed to bootstrap microservices:', err);
  process.exit(1);
});
