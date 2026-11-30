import {
  Body,
  Controller,
  Delete,
  Get,
  Param,
  Patch,
  Post,
  Query,
  UseGuards,
} from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import { CurrentUser } from '../../shared/auth/current-user.decorator';
import { AuthUserPayload, JwtAuthGuard } from '../../shared/auth/jwt-auth.guard';
import { CartService } from './cart.service';

@ApiTags('Order - Smart Cart & Reorder')
@ApiBearerAuth()
@UseGuards(JwtAuthGuard)
@Controller('api/cart')
export class CartController {
  constructor(private readonly cartService: CartService) {}

  @Get()
  getCart(@CurrentUser() user: AuthUserPayload, @Query('storeId') storeId: string) {
    return this.cartService.getCart(user.sub, storeId);
  }

  @Post('items')
  addItem(@CurrentUser() user: AuthUserPayload, @Body() body: any) {
    return this.cartService.addItem(user.sub, body);
  }

  @Patch('items/:cartItemId')
  updateQuantity(
    @CurrentUser() user: AuthUserPayload,
    @Param('cartItemId') cartItemId: string,
    @Body() body: { quantity: number },
  ) {
    return this.cartService.updateQuantity(user.sub, cartItemId, Number(body.quantity));
  }

  @Delete('items/:cartItemId')
  removeItem(
    @CurrentUser() user: AuthUserPayload,
    @Param('cartItemId') cartItemId: string,
  ) {
    return this.cartService.removeItem(user.sub, cartItemId);
  }

  @Delete()
  clearCart(@CurrentUser() user: AuthUserPayload, @Query('storeId') storeId: string) {
    return this.cartService.clearCart(user.sub, storeId);
  }

  @Post('reorder/:orderId')
  reorder(
    @CurrentUser() user: AuthUserPayload,
    @Param('orderId') orderId: string,
    @Body() body?: { replaceCart?: boolean },
  ) {
    return this.cartService.reorderFromOrder(user.sub, orderId, Boolean(body?.replaceCart));
  }
}
