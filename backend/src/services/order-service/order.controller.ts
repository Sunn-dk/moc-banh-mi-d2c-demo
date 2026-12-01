import {
  Body,
  Controller,
  Get,
  Headers,
  Param,
  Post,
  Query,
  UnauthorizedException,
  UseGuards,
} from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import { OrderStatus, UserRole } from '@prisma/client';
import { CurrentUser } from '../../shared/auth/current-user.decorator';
import { AuthUserPayload, JwtAuthGuard } from '../../shared/auth/jwt-auth.guard';
import { Roles } from '../../shared/auth/roles.decorator';
import { RolesGuard } from '../../shared/auth/roles.guard';
import { INTERNAL_SERVICE_KEY } from '../../shared/http/internal-client';
import { OrderService } from './order.service';

@ApiTags('Order - Checkout, KDS & Tracking')
@Controller('api/orders')
export class OrderController {
  constructor(private readonly orderService: OrderService) {}

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard)
  @Post('preview')
  preview(@CurrentUser() user: AuthUserPayload, @Body() body: any) {
    return this.orderService.previewCheckout(user.sub, body);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard)
  @Post()
  create(@CurrentUser() user: AuthUserPayload, @Body() body: any) {
    return this.orderService.createOrder(user.sub, body);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard)
  @Get('my-history')
  myHistory(@CurrentUser() user: AuthUserPayload) {
    return this.orderService.listCustomerOrders(user.sub);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles(UserRole.MERCHANT, UserRole.ADMIN)
  @Get('merchant/stores/:storeId')
  merchantOrders(
    @Param('storeId') storeId: string,
    @Query('status') status?: OrderStatus,
  ) {
    return this.orderService.listMerchantOrders(storeId, status);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard)
  @Get(':orderId')
  getOne(@Param('orderId') orderId: string) {
    return this.orderService.getOrderById(orderId);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles(UserRole.MERCHANT, UserRole.ADMIN)
  @Post(':orderId/accept')
  accept(@Param('orderId') orderId: string) {
    return this.orderService.acceptOrder(orderId);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles(UserRole.MERCHANT, UserRole.ADMIN)
  @Post(':orderId/reject')
  reject(
    @Param('orderId') orderId: string,
    @Body() body: any,
    @Headers('authorization') authHeader?: string,
  ) {
    return this.orderService.rejectOrder(orderId, body, authHeader);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles(UserRole.MERCHANT, UserRole.ADMIN)
  @Post(':orderId/dispatch')
  dispatch(@Param('orderId') orderId: string, @Body() body?: any) {
    return this.orderService.dispatchShipper(orderId, body);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles(UserRole.MERCHANT, UserRole.ADMIN)
  @Post(':orderId/complete-pickup')
  completePickup(@Param('orderId') orderId: string) {
    return this.orderService.completePickupOrder(orderId);
  }

  /** Endpoint giả lập lùi thời điểm lấy hàng để kiểm thử cảnh báo đơn giao quá hạn (SLA). */
  @Post(':orderId/simulate-sla-overdue')
  simulateOverdue(
    @Param('orderId') orderId: string,
    @Body() body?: { minutesAgo?: number },
  ) {
    return this.orderService.simulateOverdueSla(orderId, body?.minutesAgo ?? 45);
  }

  /** Internal callback: Delivery Service đẩy cập nhật tài xế & trạng thái giao hàng sang. */
  @Post('internal/:orderId/delivery-sync')
  internalDeliverySync(
    @Headers('x-internal-key') key: string,
    @Param('orderId') orderId: string,
    @Body() body: any,
  ) {
    if (key !== INTERNAL_SERVICE_KEY) throw new UnauthorizedException('Invalid internal key');
    return this.orderService.syncFromDeliveryWebhook(orderId, body);
  }
}
