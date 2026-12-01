import { BadRequestException, Injectable, NotFoundException } from '@nestjs/common';
import { OrderStatus } from '@prisma/client';
import { PrismaService } from '../../shared/prisma/prisma.service';

/** Quản lý đánh giá đơn hàng (ràng buộc đã giao thành công) và thống kê doanh thu cho Chủ quán. */
@Injectable()
export class ReviewService {
  constructor(private readonly prisma: PrismaService) {}

  /** Tạo đánh giá 1-5 sao cho đơn hàng đã giao thành công (mỗi đơn tối đa 1 lượt đánh giá). */
  async createReview(
    userId: string,
    userFullName: string,
    orderId: string,
    dto: { rating: number; comment?: string; quickTags?: string[] },
  ) {
    const rating = Math.round(dto.rating);
    if (rating < 1 || rating > 5) {
      throw new BadRequestException('Điểm đánh giá phải từ 1 đến 5 sao.');
    }
    const order = await this.prisma.order.findFirst({
      where: { id: orderId, customerId: userId },
      include: { review: true },
    });
    if (!order) throw new NotFoundException('Không tìm thấy đơn hàng.');
    if (order.status !== OrderStatus.DELIVERED) {
      throw new BadRequestException('Chỉ được đánh giá sau khi đơn hàng giao thành công.');
    }
    if (order.review) {
      throw new BadRequestException('Đơn hàng này đã được đánh giá.');
    }

    return this.prisma.review.create({
      data: {
        orderId: order.id,
        customerId: userId,
        customerName: userFullName || order.customerNameSnapshot,
        storeId: order.storeId,
        rating,
        comment: (dto.comment ?? '').trim(),
        quickTags: dto.quickTags ?? [],
      },
    });
  }

  async listStoreReviews(storeId: string) {
    const reviews = await this.prisma.review.findMany({
      where: { storeId },
      orderBy: { createdAt: 'desc' },
      include: { order: { select: { orderCode: true, createdAt: true } } },
    });
    const avg =
      reviews.length > 0
        ? Math.round((reviews.reduce((s, r) => s + r.rating, 0) / reviews.length) * 10) / 10
        : 5.0;
    return { averageRating: avg, totalReviews: reviews.length, reviews };
  }

  async replyReview(reviewId: string, reply: string) {
    return this.prisma.review.update({
      where: { id: reviewId },
      data: { merchantReply: reply.trim(), repliedAt: new Date() },
    });
  }

  /** Thống kê doanh thu thực nhận của quán (itemsSubtotal - discountAmount, không cộng phí ship 3PL). */
  async getMerchantAnalytics(storeId: string) {
    const startOfToday = new Date();
    startOfToday.setHours(0, 0, 0, 0);

    const [orders, reviewSummary] = await Promise.all([
      this.prisma.order.findMany({ where: { storeId } }),
      this.listStoreReviews(storeId),
    ]);

    const deliveredOrders = orders.filter((o) => o.status === OrderStatus.DELIVERED);
    const todayDelivered = deliveredOrders.filter((o) => o.createdAt >= startOfToday);
    const rejectedCount = orders.filter((o) => o.status === OrderStatus.REJECTED).length;
    const terminalStatuses: OrderStatus[] = [
      OrderStatus.DELIVERED,
      OrderStatus.REJECTED,
      OrderStatus.CANCELLED,
      OrderStatus.DELIVERY_FAILED,
    ];
    const activeCount = orders.filter((o) => !terminalStatuses.includes(o.status)).length;

    return {
      todayRevenue: todayDelivered.reduce((s, o) => s + o.itemsSubtotal - o.discountAmount, 0),
      totalRevenue: deliveredOrders.reduce((s, o) => s + o.itemsSubtotal - o.discountAmount, 0),
      totalOrders: orders.length,
      deliveredOrders: deliveredOrders.length,
      activeOrders: activeCount,
      rejectedOrders: rejectedCount,
      averageRating: reviewSummary.averageRating,
      totalReviews: reviewSummary.totalReviews,
    };
  }
}
