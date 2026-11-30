package com.tdtu.bunrieud2c.domain

import com.tdtu.bunrieud2c.data.remote.VoucherDto
import java.security.MessageDigest
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Extension function (Lesson 3) định dạng tiền tệ VNĐ nhất quán toàn app. */
fun Int.formatVnd(): String {
    val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"))
    return "${formatter.format(this)}đ"
}

/** Rút gọn mã đơn dài BM-20261130-4821 -> #4821 giúp Bếp đọc lướt 1 giây. */
fun String.shortTicketCode(): String {
    val suffix = substringAfterLast('-', this).trim()
    return "#$suffix"
}

/** Hình thức nhận bánh D2C: Giao tận nơi hoặc Ghé quán lấy (0đ phí ship). */
enum class FulfillmentMode(val code: String, val label: String) {
    DELIVERY("DELIVERY", "Giao tận nơi"),
    PICKUP("PICKUP", "Ghé quán lấy")
}

/** Chế độ giao diện hiển thị trong Tài khoản & Thiết lập (Sáng / Tối / Tự động). */
enum class AppThemeMode(val code: String, val label: String) {
    LIGHT("LIGHT", "Sáng"),
    DARK("DARK", "Tối"),
    AUTO("AUTO", "Tự động");

    companion object {
        fun fromCode(code: String?): AppThemeMode =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: AUTO
    }
}

/**
 * Bộ chọn tag khẩu vị / dị ứng dạng Toggle (không bao giờ nối chuỗi trùng lặp).
 */
object TasteNoteFormatter {
    fun toggleTag(selected: Set<String>, tag: String): Set<String> =
        if (tag in selected) selected - tag else selected + tag

    fun composeNote(tags: Set<String>, customNote: String): String {
        val parts = tags.map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
        val extra = customNote.trim()
        if (extra.isNotEmpty()) {
            parts.add(extra)
        }
        return parts.distinct().joinToString(", ")
    }
}

/** Tính tạm mức giảm Voucher cục bộ cho chế độ Guest Browse trước khi đăng nhập. */
fun calculateLocalVoucherDiscount(itemsSubtotal: Int, voucher: VoucherDto?): Pair<Int, String?> {
    if (voucher == null) return 0 to null
    if (!voucher.isActive) return 0 to "Mã khuyến mãi hiện đang tạm ngưng."
    if (itemsSubtotal < voucher.minOrderValue) {
        val missing = voucher.minOrderValue - itemsSubtotal
        return 0 to "Mua thêm ${missing.formatVnd()} để dùng mã ${voucher.code}."
    }
    val rawDiscount = if (voucher.discountType == "PERCENT") {
        (itemsSubtotal * voucher.discountValue) / 100
    } else {
        voucher.discountValue
    }
    val capped = voucher.maxDiscountAmount?.let { minOf(rawDiscount, it) } ?: rawDiscount
    return minOf(capped, itemsSubtotal).coerceAtLeast(0) to null
}

/** Chuẩn hóa cấu hình món & ghi chú thành khóa SHA-256 giúp tách dòng giỏ hàng chính xác. */
object CartConfigSignature {
    fun normalizeNote(note: String?): String =
        note?.trim()?.replace(Regex("\\s+"), " ")?.lowercase(Locale.ROOT) ?: ""

    fun build(menuItemId: String, optionIds: List<String>, note: String?): String {
        val sortedOpts = optionIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
        val raw = "${menuItemId.trim()}|${sortedOpts.joinToString(",")}|${normalizeNote(note)}"
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

/** Validate thông tin đăng nhập theo đúng chuẩn Lab 03. */
object AuthValidator {
    fun validateLogin(phone: String, password: String): String? = when {
        phone.trim().isEmpty() || password.isEmpty() -> "Vui lòng nhập đầy đủ số điện thoại và mật khẩu."
        password.length < 6 -> "Mật khẩu phải có ít nhất 6 ký tự."
        else -> null
    }
}

/** Ánh xạ trạng thái đơn hàng sang tiếng Việt trực quan kèm bước tiến độ (0..4). */
enum class OrderStatusUi(val code: String, val label: String, val stepIndex: Int) {
    PENDING_PAYMENT("PENDING_PAYMENT", "Chờ thanh toán", 0),
    PENDING_CONFIRMATION("PENDING_CONFIRMATION", "Chờ quán nhận đơn", 0),
    PREPARING("PREPARING", "Lò đang nướng & làm bánh", 1),
    FINDING_DRIVER("FINDING_DRIVER", "Đang gọi tài xế", 2),
    DRIVER_ASSIGNED("DRIVER_ASSIGNED", "Tài xế đang đến quán", 2),
    DRIVER_ARRIVED("DRIVER_ARRIVED", "Tài xế đã tới quầy", 2),
    PICKED_UP("PICKED_UP", "Tài xế đã nhận bánh", 3),
    IN_TRANSIT("IN_TRANSIT", "Đang giao nóng đến bạn", 3),
    DELIVERED("DELIVERED", "Hoàn thành", 4),
    REJECTED("REJECTED", "Quán đã từ chối", -1),
    CANCELLED("CANCELLED", "Đã hủy", -1),
    DELIVERY_FAILED("DELIVERY_FAILED", "Giao chưa thành công", -1);

    companion object {
        fun fromCode(code: String?): OrderStatusUi =
            entries.firstOrNull { it.code == code } ?: PENDING_CONFIRMATION
    }
}

/** Khu vực gợi ý tại TP.HCM kèm tọa độ chuẩn để tính khoảng cách & phí ship tức thì. */
data class HcmcAreaPreset(
    val label: String,
    val sampleAddress: String,
    val lat: Double,
    val lng: Double
)

val HcmcAreaPresets: List<HcmcAreaPreset> = listOf(
    HcmcAreaPreset("Q.7 • ĐH Tôn Đức Thắng", "19 Nguyễn Hữu Thọ, Phường Tân Phong, Quận 7, TP.HCM", 10.732668, 106.699769),
    HcmcAreaPreset("Q.7 • Phú Mỹ Hưng", "105 Tôn Dật Tiên, Phường Tân Phú, Quận 7, TP.HCM", 10.7295, 106.7218),
    HcmcAreaPreset("Q.7 • Sunrise City", "23 Nguyễn Hữu Thọ, Phường Tân Hưng, Quận 7, TP.HCM", 10.74115, 106.70112),
    HcmcAreaPreset("Q.4 • Khánh Hội", "209 Hoàng Diệu, Phường 8, Quận 4, TP.HCM", 10.7608, 106.7015),
    HcmcAreaPreset("Q.1 • Bến Thành", "Lê Lợi, Phường Bến Thành, Quận 1, TP.HCM", 10.7725, 106.6980),
    HcmcAreaPreset("Nhà Bè • Lê Văn Lương", "915 Lê Văn Lương, Phước Kiển, Nhà Bè, TP.HCM", 10.7082, 106.7014)
)

/** Đồng bộ công thức Haversine (hệ số đường phố 1.28x) với backend geo-distance.ts. */
object GeoDeliveryEstimator {
    fun distanceKm(
        storeLat: Double = 10.7392,
        storeLng: Double = 106.7148,
        dropLat: Double,
        dropLng: Double
    ): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(dropLat - storeLat)
        val dLng = Math.toRadians(dropLng - storeLng)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(storeLat)) * cos(Math.toRadians(dropLat)) *
            sin(dLng / 2) * sin(dLng / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        val straightKm = earthRadiusKm * c
        val roadKm = max(0.5, straightKm * 1.28)
        return (roadKm * 10.0).roundToInt() / 10.0
    }

    fun estimateFeeAndEta(distanceKm: Double): Pair<Int, Int> {
        val baseFee = 15000.0
        val perExtraKm = 5000.0
        val extraKm = max(0.0, distanceKm - 2.0)
        val rawFee = baseFee + extraKm * perExtraKm
        val shippingFee = ((rawFee / 1000.0).roundToInt()) * 1000
        val etaMin = max(12, (10.0 + distanceKm * 3.5).roundToInt())
        return shippingFee to etaMin
    }
}
