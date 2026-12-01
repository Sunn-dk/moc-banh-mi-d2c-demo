package com.tdtu.bunrieud2c.domain

import com.tdtu.bunrieud2c.data.remote.MenuCategoryDto
import com.tdtu.bunrieud2c.data.remote.MenuItemDto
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

/** Extension function định dạng tiền tệ VNĐ nhất quán toàn ứng dụng. */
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
 * Bộ chọn tag ghi chú dạng Toggle (chống trùng lặp chuỗi khi nối ghi chú).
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

/** Kiểm tra tính hợp lệ của thông tin đăng nhập (SĐT và độ dài mật khẩu tối thiểu). */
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

/** Món Signature nổi bật đặc trưng của quán. */
data class SignatureHighlight(
    val item: MenuItemDto,
    val badge: String
)

object SignatureCurator {
    fun pickSignatures(categories: List<MenuCategoryDto>): List<SignatureHighlight> {
        val available = categories.flatMap { it.items }.filter { it.isAvailable }
        if (available.isEmpty()) return emptyList()

        val curatedRules = listOf(
            "thịt nguội" to "★ Signature Số 1",
            "thịt nướng" to "🔥 Nướng Than Hoa",
            "gà xé" to "✨ Sốt Bơ Nhà Làm",
            "combo sáng" to "⚡ Combo Bán Chạy"
        )
        val picked = mutableListOf<SignatureHighlight>()
        val usedIds = mutableSetOf<String>()

        curatedRules.forEach { (keyword, badge) ->
            val match = available.firstOrNull { it.id !in usedIds && it.name.contains(keyword, ignoreCase = true) }
            if (match != null) {
                picked.add(SignatureHighlight(match, badge))
                usedIds.add(match.id)
            }
        }
        available.forEach { item ->
            if (picked.size < 4 && item.id !in usedIds) {
                picked.add(SignatureHighlight(item, "★ Nên Thử"))
                usedIds.add(item.id)
            }
        }
        return picked
    }
}

/** Gợi ý combo/món ăn vừa khít với ngân sách người dùng nhập vào. */
data class BudgetMealSuggestion(
    val id: String,
    val tag: String,
    val items: List<MenuItemDto>,
    val totalPrice: Int,
    val remainingVnd: Int
)

object BudgetMealPlanner {
    fun minAvailablePrice(categories: List<MenuCategoryDto>): Int =
        categories.flatMap { it.items }.filter { it.isAvailable }.minOfOrNull { it.basePrice } ?: 0

    fun suggest(budgetVnd: Int, categories: List<MenuCategoryDto>): List<BudgetMealSuggestion> {
        val available = categories.flatMap { it.items }.filter { it.isAvailable }
        if (available.isEmpty() || budgetVnd <= 0) return emptyList()

        val mains = mutableListOf<MenuItemDto>()
        val combos = mutableListOf<MenuItemDto>()
        val drinks = mutableListOf<MenuItemDto>()
        val sides = mutableListOf<MenuItemDto>()

        categories.forEach { cat ->
            val catName = cat.name.lowercase(Locale.ROOT)
            cat.items.filter { it.isAvailable }.forEach { item ->
                val itemName = item.name.lowercase(Locale.ROOT)
                when {
                    catName.contains("combo") || itemName.contains("combo") -> combos.add(item)
                    catName.contains("uống") || catName.contains("nước") ||
                        itemName.contains("cà phê") || itemName.contains("trà") -> drinks.add(item)
                    catName.contains("kèm") || itemName.contains("xíu mại") || itemName.contains("pate") -> sides.add(item)
                    else -> mains.add(item)
                }
            }
        }

        val candidates = mutableListOf<Pair<String, List<MenuItemDto>>>()

        // 1. Bánh mì chính + Nước uống (best sum <= budget)
        var bestMainDrink: Pair<List<MenuItemDto>, Int>? = null
        for (m in mains) {
            for (d in drinks) {
                val sum = m.basePrice + d.basePrice
                if (sum <= budgetVnd && (bestMainDrink == null || sum > bestMainDrink.second)) {
                    bestMainDrink = listOf(m, d) to sum
                }
            }
        }
        bestMainDrink?.let { candidates.add("Bữa chuẩn Bánh + Nước" to it.first) }

        // 2. Combo sẵn hoặc Combo + Món kèm
        var bestCombo: Pair<List<MenuItemDto>, Int>? = combos
            .filter { it.basePrice <= budgetVnd }
            .maxByOrNull { it.basePrice }
            ?.let { listOf(it) to it.basePrice }
        for (c in combos) {
            for (s in sides) {
                val sum = c.basePrice + s.basePrice
                if (sum <= budgetVnd && (bestCombo == null || sum > bestCombo.second)) {
                    bestCombo = listOf(c, s) to sum
                }
            }
        }
        bestCombo?.let { candidates.add("Combo Tiết Kiệm" to it.first) }

        // 3. Bánh mì chính + Món kèm
        var bestMainSide: Pair<List<MenuItemDto>, Int>? = null
        for (m in mains) {
            for (s in sides) {
                val sum = m.basePrice + s.basePrice
                if (sum <= budgetVnd && (bestMainSide == null || sum > bestMainSide.second)) {
                    bestMainSide = listOf(m, s) to sum
                }
            }
        }
        bestMainSide?.let { candidates.add("Bánh Mì + Món Kèm" to it.first) }

        // 4. Combo Đôi 2 ổ cho nhóm khi ngân sách >= 60k
        if (budgetVnd >= 60000 && mains.size >= 2) {
            var bestPair: Pair<List<MenuItemDto>, Int>? = null
            for (i in mains.indices) {
                for (j in i + 1 until mains.size) {
                    val sum = mains[i].basePrice + mains[j].basePrice
                    if (sum <= budgetVnd && (bestPair == null || sum > bestPair.second)) {
                        bestPair = listOf(mains[i], mains[j]) to sum
                    }
                }
            }
            bestPair?.let { candidates.add("Combo Đôi 2 Ổ" to it.first) }
        }

        // 5. Món lẻ ngon nhất vừa túi tiền
        val bestSingle = (mains.filter { it.basePrice <= budgetVnd }.maxByOrNull { it.basePrice })
            ?: available.filter { it.basePrice <= budgetVnd }.maxByOrNull { it.basePrice }
        bestSingle?.let { candidates.add("Món ngon vừa túi tiền" to listOf(it)) }

        val seenKeys = mutableSetOf<String>()
        return candidates.mapNotNull { (tag, items) ->
            val key = items.map { it.id }.sorted().joinToString("|")
            val total = items.sumOf { it.basePrice }
            if (key.isBlank() || total > budgetVnd || !seenKeys.add(key)) null
            else BudgetMealSuggestion(
                id = key,
                tag = tag,
                items = items,
                totalPrice = total,
                remainingVnd = (budgetVnd - total).coerceAtLeast(0)
            )
        }
            .sortedByDescending { it.totalPrice }
            .take(4)
    }
}

/** Khung giờ hẹn đặt hàng / giao hàng hợp lệ trong giờ mở cửa quán (06:30 – 21:30). */
data class ScheduleDaySlots(
    val dayLabel: String,
    val slots: List<String>
)

object DeliverySchedulePlanner {
    fun buildDaySlots(nowHour: Int, nowMinute: Int): List<ScheduleDaySlots> {
        val nowTotalMin = (nowHour.coerceIn(0, 23) * 60) + nowMinute.coerceIn(0, 59)
        val minTodayStart = max(6 * 60 + 30, ((nowTotalMin + 30 + 29) / 30) * 30)

        fun generateWindowSlots(startMin: Int, dayPrefix: String): List<String> {
            val out = mutableListOf<String>()
            var cur = startMin
            val maxStart = 21 * 60
            while (cur <= maxStart) {
                val end = cur + 30
                val s = "%02d:%02d".format(cur / 60, cur % 60)
                val e = "%02d:%02d".format(end / 60, end % 60)
                out.add("$dayPrefix • $s - $e")
                cur += 30
            }
            return out
        }

        val todaySlots = if (minTodayStart <= 21 * 60) {
            generateWindowSlots(minTodayStart, "Hôm nay")
        } else emptyList()

        val tomorrowSlots = generateWindowSlots(6 * 60 + 30, "Ngày mai")

        return listOf(
            ScheduleDaySlots("Hôm nay", todaySlots),
            ScheduleDaySlots("Ngày mai", tomorrowSlots)
        )
    }

    fun formatCustomTime(dayPrefix: String, rawTime: String): String? {
        val match = Regex("^(\\d{1,2})[:hH](\\d{2})$").matchEntire(rawTime.trim()) ?: return null
        val hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: return null
        val total = hour * 60 + minute
        if (hour !in 6..21 || minute !in 0..59 || total > 21 * 60 + 45) return null
        return "$dayPrefix • %02d:%02d".format(hour, minute)
    }
}
