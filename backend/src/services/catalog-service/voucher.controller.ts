import {
  Body,
  Controller,
  Get,
  Headers,
  Param,
  Patch,
  Post,
  Query,
  UnauthorizedException,
  UseGuards,
} from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import { UserRole } from '@prisma/client';
import { JwtAuthGuard } from '../../shared/auth/jwt-auth.guard';
import { Roles } from '../../shared/auth/roles.decorator';
import { RolesGuard } from '../../shared/auth/roles.guard';
import { INTERNAL_SERVICE_KEY } from '../../shared/http/internal-client';
import { VoucherService } from './voucher.service';

@ApiTags('Catalog - Vouchers')
@Controller('api/vouchers')
export class VoucherController {
  constructor(private readonly voucherService: VoucherService) {}

  @Get('stores/:storeId')
  list(@Param('storeId') storeId: string, @Query('activeOnly') activeOnly?: string) {
    return this.voucherService.listByStore(storeId, activeOnly === 'true');
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles(UserRole.MERCHANT, UserRole.ADMIN)
  @Post('stores/:storeId')
  create(@Param('storeId') storeId: string, @Body() body: any) {
    return this.voucherService.createVoucher(storeId, body);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles(UserRole.MERCHANT, UserRole.ADMIN)
  @Patch(':voucherId/status')
  toggle(@Param('voucherId') voucherId: string, @Body() body: { isActive: boolean }) {
    return this.voucherService.toggleVoucher(voucherId, Boolean(body.isActive));
  }

  @Post('internal/preview')
  internalPreview(@Headers('x-internal-key') key: string, @Body() body: any) {
    if (key !== INTERNAL_SERVICE_KEY) throw new UnauthorizedException('Invalid internal key');
    return this.voucherService.previewVoucher(body);
  }

  @Post('internal/consume')
  internalConsume(@Headers('x-internal-key') key: string, @Body() body: any) {
    if (key !== INTERNAL_SERVICE_KEY) throw new UnauthorizedException('Invalid internal key');
    return this.voucherService.consumeVoucher(body);
  }

  @Post('internal/release/:orderId')
  internalRelease(@Headers('x-internal-key') key: string, @Param('orderId') orderId: string) {
    if (key !== INTERNAL_SERVICE_KEY) throw new UnauthorizedException('Invalid internal key');
    return this.voucherService.releaseVoucherForOrder(orderId);
  }
}
