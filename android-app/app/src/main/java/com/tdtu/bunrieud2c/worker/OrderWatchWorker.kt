package com.tdtu.bunrieud2c.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.tdtu.bunrieud2c.BunRieuApplication
import com.tdtu.bunrieud2c.domain.OrderStatusUi
import com.tdtu.bunrieud2c.notification.AppNotificationHelper

/**
 * Lesson 12: CoroutineWorker chạy nền dự phòng đồng bộ trạng thái đơn & cảnh báo giao quá lâu (SLA).
 */
class OrderWatchWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val UNIQUE_WORK_NAME = "bunrieu_order_watch"
        private const val TAG = "OrderWatchWorker"
    }

    override suspend fun doWork(): Result {
        val app = applicationContext as BunRieuApplication
        val repo = app.repository
        val dao = app.database.fnbDao()
        if (!repo.session.isLoggedIn()) return Result.success()

        return try {
            val role = repo.session.userRole
            val storeId = repo.session.storeId
            if (role == "MERCHANT" && !storeId.isNullOrBlank()) {
                val orders = repo.fetchMerchantOrders(storeId)
                orders.filter { it.slaAlert?.isOverdue == true }.forEach { overdue ->
                    AppNotificationHelper.notifyMerchantNewOrder(
                        applicationContext,
                        overdue.orderCode,
                        overdue.slaAlert?.warningMessage ?: "Đơn giao quá thời gian cho phép!"
                    )
                }
            } else {
                val remoteOrders = repo.fetchCustomerOrders()
                for (order in remoteOrders.take(3)) {
                    val cached = dao.getOrderById(order.id)
                    if (cached != null && cached.status != order.status) {
                        val uiStatus = OrderStatusUi.fromCode(order.status)
                        AppNotificationHelper.notifyCustomerUpdate(
                            applicationContext,
                            order.orderCode,
                            "Đơn ${order.orderCode}: ${uiStatus.label}",
                            "Trạng thái giao hàng vừa cập nhật."
                        )
                    }
                }
            }
            Result.success()
        } catch (e: Exception) {
            Log.w(TAG, "OrderWatchWorker skipped: ${e.message}")
            Result.retry()
        }
    }
}
