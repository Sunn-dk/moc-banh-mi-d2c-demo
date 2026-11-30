import {
  Body,
  Controller,
  Delete,
  Get,
  Param,
  Patch,
  Post,
  Put,
  UseGuards,
} from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import { UserRole } from '@prisma/client';
import { JwtAuthGuard } from '../../shared/auth/jwt-auth.guard';
import { Roles } from '../../shared/auth/roles.decorator';
import { RolesGuard } from '../../shared/auth/roles.guard';
import { StoreService } from './store.service';

@ApiTags('Catalog - Store & Schedule')
@Controller('api/stores')
export class StoreController {
  constructor(private readonly storeService: StoreService) {}

  @Get('default')
  getDefaultStore() {
    return this.storeService.getDefaultStore();
  }

  @Get(':storeId')
  getStore(@Param('storeId') storeId: string) {
    return this.storeService.getStoreById(storeId);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles(UserRole.MERCHANT, UserRole.ADMIN)
  @Patch(':storeId/status')
  updateManualStatus(@Param('storeId') storeId: string, @Body() body: any) {
    return this.storeService.updateManualStatus(storeId, body);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles(UserRole.MERCHANT, UserRole.ADMIN)
  @Put(':storeId/operating-hours')
  replaceOperatingHours(
    @Param('storeId') storeId: string,
    @Body() body: { slots: any[] },
  ) {
    return this.storeService.replaceOperatingHours(storeId, body.slots);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles(UserRole.MERCHANT, UserRole.ADMIN)
  @Post(':storeId/special-schedules')
  upsertSpecialSchedule(@Param('storeId') storeId: string, @Body() body: any) {
    return this.storeService.upsertSpecialSchedule(storeId, body);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles(UserRole.MERCHANT, UserRole.ADMIN)
  @Delete(':storeId/special-schedules/:scheduleId')
  deleteSpecialSchedule(
    @Param('storeId') storeId: string,
    @Param('scheduleId') scheduleId: string,
  ) {
    return this.storeService.deleteSpecialSchedule(storeId, scheduleId);
  }
}
