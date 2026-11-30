import {
  Body,
  Controller,
  Delete,
  Get,
  Headers,
  Param,
  Patch,
  Post,
  UnauthorizedException,
  UseGuards,
} from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import { UserRole } from '@prisma/client';
import { CurrentUser } from '../../shared/auth/current-user.decorator';
import { AuthUserPayload, JwtAuthGuard } from '../../shared/auth/jwt-auth.guard';
import { INTERNAL_SERVICE_KEY } from '../../shared/http/internal-client';
import { AuthService } from './auth.service';

@ApiTags('Catalog - Auth & Users')
@Controller('api/auth')
export class AuthController {
  constructor(private readonly authService: AuthService) {}

  @Post('register')
  register(@Body() body: any) {
    return this.authService.register(body);
  }

  @Post('login')
  login(@Body() body: any) {
    return this.authService.login(body);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard)
  @Get('me')
  me(@CurrentUser() user: AuthUserPayload) {
    return this.authService.getProfile(user.sub);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard)
  @Get('addresses')
  listAddresses(@CurrentUser() user: AuthUserPayload) {
    return this.authService.listAddresses(user.sub);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard)
  @Post('addresses')
  createAddress(@CurrentUser() user: AuthUserPayload, @Body() body: any) {
    return this.authService.createAddress(user.sub, body);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard)
  @Patch('addresses/:id')
  updateAddress(
    @CurrentUser() user: AuthUserPayload,
    @Param('id') id: string,
    @Body() body: any,
  ) {
    return this.authService.updateAddress(user.sub, id, body);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard)
  @Delete('addresses/:id')
  deleteAddress(@CurrentUser() user: AuthUserPayload, @Param('id') id: string) {
    return this.authService.deleteAddress(user.sub, id);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard)
  @Post('device-tokens')
  registerDeviceToken(@CurrentUser() user: AuthUserPayload, @Body() body: any) {
    return this.authService.registerDeviceToken(user.sub, user.role as UserRole, body);
  }

  /** Internal endpoint: Order Service gọi trừ tiền ví hoặc hoàn tiền khi quán từ chối đơn. */
  @Post('internal/users/:userId/wallet-adjust')
  internalAdjustWallet(
    @Headers('x-internal-key') key: string,
    @Param('userId') userId: string,
    @Body() body: { delta: number },
  ) {
    if (key !== INTERNAL_SERVICE_KEY) throw new UnauthorizedException('Invalid internal key');
    return this.authService.adjustWallet(userId, Number(body.delta));
  }

  /** Internal endpoint: lấy nhanh thông tin user để lưu snapshot đơn hàng. */
  @Get('internal/users/:userId')
  internalGetUser(@Headers('x-internal-key') key: string, @Param('userId') userId: string) {
    if (key !== INTERNAL_SERVICE_KEY) throw new UnauthorizedException('Invalid internal key');
    return this.authService.getProfile(userId);
  }
}
