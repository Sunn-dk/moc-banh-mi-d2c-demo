package com.tdtu.bunrieud2c.data.remote

import android.content.Context
import android.util.Log
import com.tdtu.bunrieud2c.notification.AppNotificationHelper
import io.socket.client.IO
import io.socket.client.Socket
import org.json.JSONObject

/**
 * Kết nối Socket.IO tới API Gateway (Port 3000) để nhận sự kiện Real-time:
 * - Thiết bị Quán (store:{storeId}): nhận `order.created` -> đổ chuông bếp ngay
 * - Thiết bị Khách (user:{userId}): nhận `order.status_updated`, `order.rejected`, `order.delivery_updated` -> báo rung
 */
class RealtimeSocketManager(private val appContext: Context) {
    companion object {
        private const val TAG = "RealtimeSocketManager"
    }

    private var socket: Socket? = null

    fun connect(
        baseUrl: String,
        role: String,
        userId: String,
        storeId: String?,
        onEventReceived: (eventName: String, message: String?) -> Unit
    ) {
        disconnect()
        try {
            val cleanUrl = baseUrl.trimEnd('/')
            val opts = IO.Options().apply {
                reconnection = true
                transports = arrayOf("websocket", "polling")
            }
            val s = IO.socket(cleanUrl, opts)

            s.on(Socket.EVENT_CONNECT) {
                Log.i(TAG, "Socket connected to $cleanUrl (role=$role)")
                s.emit("join", JSONObject().put("room", "public:store"))
                if (role == "MERCHANT" && !storeId.isNullOrBlank()) {
                    s.emit("join", JSONObject().put("room", "store:$storeId"))
                } else {
                    s.emit("join", JSONObject().put("room", "user:$userId"))
                }
            }

            s.on("order.created") { args ->
                val data = args.firstOrNull() as? JSONObject
                val code = data?.optString("orderCode") ?: "Mới"
                val total = data?.optInt("finalTotal") ?: 0
                val allergy = data?.optBoolean("hasAllergyAlert") == true
                val msg = "Đơn $code • ${total}đ" + if (allergy) " • ⚠️ CÓ DỊ ỨNG" else ""
                if (role == "MERCHANT") {
                    AppNotificationHelper.notifyMerchantNewOrder(appContext, code, msg)
                }
                onEventReceived("order.created", msg)
            }

            s.on("order.status_updated") { args ->
                handleCustomerOrSharedUpdate("order.status_updated", role, args, onEventReceived)
            }
            s.on("order.delivery_updated") { args ->
                handleCustomerOrSharedUpdate("order.delivery_updated", role, args, onEventReceived)
            }
            s.on("order.rejected") { args ->
                handleCustomerOrSharedUpdate("order.rejected", role, args, onEventReceived)
            }
            s.on("store.status_updated") {
                onEventReceived("store.status_updated", "Trạng thái quán vừa thay đổi")
            }

            s.connect()
            socket = s
        } catch (e: Exception) {
            Log.e(TAG, "Socket connection error: ${e.message}")
        }
    }

    private fun handleCustomerOrSharedUpdate(
        eventName: String,
        role: String,
        args: Array<Any>,
        onEventReceived: (String, String?) -> Unit
    ) {
        val data = args.firstOrNull() as? JSONObject
        val code = data?.optString("orderCode") ?: ""
        val title = data?.optString("title") ?: "Cập nhật đơn hàng"
        val message = data?.optString("message") ?: ""
        if (role == "CUSTOMER" && message.isNotBlank()) {
            AppNotificationHelper.notifyCustomerUpdate(appContext, code, title, message)
        }
        onEventReceived(eventName, message.ifBlank { title })
    }

    fun disconnect() {
        socket?.disconnect()
        socket?.off()
        socket = null
    }
}
