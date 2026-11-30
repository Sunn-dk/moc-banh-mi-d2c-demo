import {
  Body,
  Controller,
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
import { JwtAuthGuard } from '../../shared/auth/jwt-auth.guard';
import { Roles } from '../../shared/auth/roles.decorator';
import { RolesGuard } from '../../shared/auth/roles.guard';
import { INTERNAL_SERVICE_KEY } from '../../shared/http/internal-client';
import { MenuService } from './menu.service';

@ApiTags('Catalog - Menu & Inventory')
@Controller('api/menu')
export class MenuController {
  constructor(private readonly menuService: MenuService) {}

  @Get('stores/:storeId')
  getMenu(@Param('storeId') storeId: string) {
    return this.menuService.getFullMenu(storeId);
  }

  @Get('stores/:storeId/modifier-groups')
  getModifierGroups(@Param('storeId') storeId: string) {
    return this.menuService.getModifierGroups(storeId);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles(UserRole.MERCHANT, UserRole.ADMIN)
  @Post('stores/:storeId/categories')
  createCategory(@Param('storeId') storeId: string, @Body() body: any) {
    return this.menuService.createCategory(storeId, body);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles(UserRole.MERCHANT, UserRole.ADMIN)
  @Post('stores/:storeId/items')
  createItem(@Param('storeId') storeId: string, @Body() body: any) {
    return this.menuService.createMenuItem(storeId, body);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles(UserRole.MERCHANT, UserRole.ADMIN)
  @Patch('items/:itemId')
  updateItem(@Param('itemId') itemId: string, @Body() body: any) {
    return this.menuService.updateMenuItem(itemId, body);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles(UserRole.MERCHANT, UserRole.ADMIN)
  @Patch('items/:itemId/availability')
  toggleItem(@Param('itemId') itemId: string, @Body() body: { isAvailable: boolean }) {
    return this.menuService.toggleItemAvailability(itemId, Boolean(body.isAvailable));
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles(UserRole.MERCHANT, UserRole.ADMIN)
  @Post('stores/:storeId/modifier-groups')
  createModifierGroup(@Param('storeId') storeId: string, @Body() body: any) {
    return this.menuService.createModifierGroup(storeId, body);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles(UserRole.MERCHANT, UserRole.ADMIN)
  @Patch('modifier-options/:optionId/availability')
  toggleOption(@Param('optionId') optionId: string, @Body() body: { isAvailable: boolean }) {
    return this.menuService.toggleOptionAvailability(optionId, Boolean(body.isAvailable));
  }

  /** Internal endpoint: Order/Cart Service kiểm tra cấu hình món & lấy giá thực tế. */
  @Post('internal/validate-selection')
  internalValidate(
    @Headers('x-internal-key') key: string,
    @Body() body: { menuItemId: string; selectedOptionIds: string[] },
  ) {
    if (key !== INTERNAL_SERVICE_KEY) throw new UnauthorizedException('Invalid internal key');
    return this.menuService.validateSelection(body.menuItemId, body.selectedOptionIds ?? []);
  }
}
