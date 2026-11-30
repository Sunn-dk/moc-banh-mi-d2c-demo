package com.tdtu.bunrieud2c.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.tdtu.bunrieud2c.R

/**
 * Quản lý 2 Notification Channel chuẩn Android (0.1 Course Outline - Notifications):
 * 1) Kênh Bếp / Chủ quán (IMPORTANCE_HIGH + chuông báo thức + rung mạnh khi có đơn mới)
 * 2) Kênh Khách hàng (IMPORTANCE_HIGH + báo rung theo từng chặng giao hàng)
 */
object AppNotificationHelper {
    private const val TAG = "AppNotificationHelper"
    const val CHANNEL_MERCHANT_ORDER = "merchant_new_order_bell"
    const val CHANNEL_CUSTOMER_TRACKING = "customer_delivery_vibrate"

    fun createChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val merchantChannel = NotificationChannel(
            CHANNEL_MERCHANT_ORDER,
            context.getString(R.string.channel_merchant_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Chuông báo đơn hàng mới cho thiết bị bếp/chủ quán"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 500, 200, 500, 200, 500)
            setSound(
                alarmSound,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }

        val customerChannel = NotificationChannel(
            CHANNEL_CUSTOMER_TRACKING,
            context.getString(R.string.channel_customer_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Thông báo rung mỗi khi quán xác nhận hoặc tài xế đổi trạng thái"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 300, 150, 300)
        }

        manager.createNotificationChannel(merchantChannel)
        manager.createNotificationChannel(customerChannel)
    }

    /** Phát chuông báo & thông báo ưu tiên cao tại thiết bị Quán khi có đơn mới. */
    fun notifyMerchantNewOrder(context: Context, orderCode: String, summary: String) {
        playBellAndVibrate(context, isAlarm = true)
        showNotification(
            context = context,
            channelId = CHANNEL_MERCHANT_ORDER,
            notificationId = orderCode.hashCode(),
            title = "🔔 Đơn mới $orderCode!",
            body = summary
        )
    }

    /** Báo rung + Push Notification trên điện thoại Khách khi tài xế/quán cập nhật trạng thái. */
    fun notifyCustomerUpdate(context: Context, orderCode: String, title: String, message: String) {
        playBellAndVibrate(context, isAlarm = false)
        showNotification(
            context = context,
            channelId = CHANNEL_CUSTOMER_TRACKING,
            notificationId = (orderCode + title).hashCode(),
            title = title,
            body = message
        )
    }

    private fun playBellAndVibrate(context: Context, isAlarm: Boolean) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            val pattern = if (isAlarm) longArrayOf(0, 450, 150, 450, 150, 450) else longArrayOf(0, 250, 120, 250)
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))

            if (isAlarm) {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                RingtoneManager.getRingtone(context, uri)?.play()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Vibration/ringtone fallback: ${e.message}")
        }
    }

    private fun showNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            Log.i(TAG, "POST_NOTIFICATIONS not granted yet; skipped system tray banner: $title")
            return
        }
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_moc)
            .setLargeIcon(BitmapFactory.decodeResource(context.resources, R.drawable.img_moc_logo))
            .setColor(0xFFC2410C.toInt())
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)

        NotificationManagerCompat.from(context).notify(notificationId, builder.build())
    }
}
