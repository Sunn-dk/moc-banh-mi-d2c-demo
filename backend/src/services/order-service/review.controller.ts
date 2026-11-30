import { Body, Controller, Get, Param, Post, UseGuards } from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import { UserRole } from '@prisma/client';
import { CurrentUser } from '../../shared/auth/current-user.decorator';
import { AuthUserPayload, JwtAuthGuard } from '../../shared/auth/jwt-auth.guard';
import { Roles } from '../../shared/auth/roles.decorator';
import { RolesGuard } from '../../shared/auth/roles.guard';
import { ReviewService } from './review.service';

@ApiTags('Order - Reviews & Analytics')
@Controller('api/reviews')
export class ReviewController {
  constructor(private readonly reviewService: ReviewService) {}

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard)
  @Post('orders/:orderId')
  create(
    @CurrentUser() user: AuthUserPayload,
    @Param('orderId') orderId: string,
    @Body() body: any,
  ) {
    return this.reviewService.createReview(user.sub, user.fullName, orderId, body);
  }

  @Get('stores/:storeId')
  list(@Param('storeId') storeId: string) {
    return this.reviewService.listStoreReviews(storeId);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles(UserRole.MERCHANT, UserRole.ADMIN)
  @Post(':reviewId/reply')
  reply(@Param('reviewId') reviewId: string, @Body() body: { reply: string }) {
    return this.reviewService.replyReview(reviewId, body.reply);
  }

  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles(UserRole.MERCHANT, UserRole.ADMIN)
  @Get('stores/:storeId/analytics')
  analytics(@Param('storeId') storeId: string) {
    return this.reviewService.getMerchantAnalytics(storeId);
  }
}
