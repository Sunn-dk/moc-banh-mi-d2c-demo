package com.tdtu.bunrieud2c.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tdtu.bunrieud2c.data.remote.*
import com.tdtu.bunrieud2c.domain.formatVnd
import com.tdtu.bunrieud2c.ui.theme.*

/**
 * Trung tâm Vận hành Quán & Ưu đãi (Dark Slate KDS):
 * - Bento Grid 4 chỉ số hôm nay (Doanh thu, Đơn hoàn tất, Đang xử lý, Đánh giá ★)
 * - Quản lý Voucher + Tạo mã ưu đãi mới
 * - Lịch hoạt động thường ngày & Lịch nghỉ/mở đặc biệt ngày lễ
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MerchantScheduleScreen(
    store: StoreDto?,
    vouchers: List<VoucherDto>,
    analytics: MerchantAnalyticsDto?,
    reviews: StoreReviewsResponseDto?,
    onOpenStatusSheet: () -> Unit,
    onSaveWeeklyHours: (openTime: String, closeTime: String) -> Unit,
    onAddSpecialSchedule: (date: String, isClosed: Boolean, reason: String) -> Unit,
    onCreateVoucher: (code: String, title: String, type: String, value: Int, minOrder: Int, maxUsage: Int) -> Unit
) {
    var openTime by remember { mutableStateOf("06:00") }
    var closeTime by remember { mutableStateOf("22:00") }
    var specialDate by remember { mutableStateOf("2026-12-25") }
    var specialReason by remember { mutableStateOf("Nghỉ lễ Giáng Sinh") }
    var specialClosed by remember { mutableStateOf(true) }
    var showAddVoucherSheet by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(KdsBackground),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Bento Grid Thống kê
        item {
            Text("Tổng quan Mộc Bánh Mì hôm nay", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = KdsInk)
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiBentoCard("Doanh thu", (analytics?.todayRevenue ?: 0).formatVnd(), KdsEmerald, Modifier.weight(1f))
                    KpiBentoCard("Hoàn thành", "${analytics?.deliveredOrders ?: 0} đơn", KdsInk, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiBentoCard("Đang làm / giao", "${analytics?.activeOrders ?: 0} đơn", KdsAmber, Modifier.weight(1f))
                    KpiBentoCard("Đánh giá", "${analytics?.averageRating ?: 5.0}★ (${analytics?.totalReviews ?: 0})", Color(0xFFFBBF24), Modifier.weight(1f))
                }
            }
        }

        // 2. Điều khiển trạng thái mở/bận nhanh
        item {
            Surface(
                color = KdsCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, KdsBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Trạng thái nhận đơn hiện tại", fontWeight = FontWeight.Bold, color = KdsInk, fontSize = 14.sp)
                        Text(
                            text = store?.availability?.reason ?: "Đang mở cửa bình thường",
                            fontSize = 12.sp,
                            color = when (store?.availability?.effectiveStatus) {
                                "OPEN" -> KdsEmerald
                                "BUSY" -> KdsAmber
                                else -> KdsCrimson
                            }
                        )
                    }
                    Button(onClick = onOpenStatusSheet, shape = RoundedCornerShape(10.dp)) {
                        Text("Đổi nhanh", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 3. Khuyến mãi Voucher
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Mã ưu đãi (Voucher)", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = KdsInk)
                FilledTonalButton(onClick = { showAddVoucherSheet = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tạo mã", fontWeight = FontWeight.Bold)
                }
            }
        }

        items(vouchers, key = { it.id }) { v ->
            Surface(
                color = KdsCard,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, KdsBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${v.code} — ${v.title}", fontWeight = FontWeight.Bold, color = BrandPrimaryDark)
                        Text("${v.usedCount}/${v.maxTotalUsage} lượt", fontSize = 12.sp, color = KdsMuted)
                    }
                    Text(
                        text = if (v.discountType == "PERCENT") "Giảm ${v.discountValue}% • Đơn tối thiểu ${v.minOrderValue.formatVnd()}"
                        else "Giảm ${v.discountValue.formatVnd()} • Đơn tối thiểu ${v.minOrderValue.formatVnd()}",
                        fontSize = 12.sp,
                        color = KdsInk
                    )
                }
            }
        }

        // 4. Lịch hoạt động thường ngày & Ngày lễ
        item {
            Surface(
                color = KdsCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, KdsBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = KdsAmber, modifier = Modifier.size(18.dp))
                        Text("Lịch mở cửa thường ngày (T2 - CN)", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = KdsInk)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value = openTime, onValueChange = { openTime = it }, label = { Text("Giờ mở (HH:mm)") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = closeTime, onValueChange = { closeTime = it }, label = { Text("Giờ đóng (HH:mm)") }, modifier = Modifier.weight(1f))
                    }
                    Button(
                        onClick = { onSaveWeeklyHours(openTime, closeTime) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Lưu lịch thường ngày", fontWeight = FontWeight.Bold) }
                }
            }
        }

        item {
            Surface(
                color = KdsCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, KdsBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Lịch tùy chỉnh (Ngày lễ / Bảo trì lò)", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = KdsInk)
                    OutlinedTextField(value = specialDate, onValueChange = { specialDate = it }, label = { Text("Ngày (YYYY-MM-DD)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = specialReason, onValueChange = { specialReason = it }, label = { Text("Lý do hiển thị cho khách") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = specialClosed, onClick = { specialClosed = true }, label = { Text("Đóng cửa cả ngày") })
                        FilterChip(selected = !specialClosed, onClick = { specialClosed = false }, label = { Text("Mở đặc biệt 07:00-14:00") })
                    }
                    OutlinedButton(
                        onClick = { onAddSpecialSchedule(specialDate, specialClosed, specialReason) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Thêm lịch tùy chỉnh", fontWeight = FontWeight.Bold) }
                }
            }
        }

        val specials = store?.specialSchedules.orEmpty()
        if (specials.isNotEmpty()) {
            items(specials, key = { it.date }) { s ->
                Surface(color = KdsCardElevated, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, KdsBorder), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("${s.date} — ${if (s.isClosed) "ĐÓNG CỬA" else "${s.openTime}-${s.closeTime}"}", fontWeight = FontWeight.Bold, color = KdsInk)
                        if (s.reason.isNotBlank()) Text(s.reason, fontSize = 12.sp, color = KdsMuted)
                    }
                }
            }
        }

        if (!reviews?.reviews.isNullOrEmpty()) {
            item { Text("Phản hồi mới từ khách", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = KdsInk) }
            items(reviews!!.reviews.take(5), key = { it.id }) { rev ->
                Surface(color = KdsCard, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, KdsBorder), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("${rev.customerName} • ${rev.rating}★", fontWeight = FontWeight.Bold, color = KdsInk)
                        if (rev.comment.isNotBlank()) Text(rev.comment, fontSize = 13.sp, color = KdsMuted)
                    }
                }
            }
        }
    }

    if (showAddVoucherSheet) {
        var code by remember { mutableStateOf("SANGGIOT15") }
        var title by remember { mutableStateOf("Giảm 15% tiền bánh") }
        var type by remember { mutableStateOf("PERCENT") }
        var valueText by remember { mutableStateOf("15") }
        var minText by remember { mutableStateOf("70000") }
        var maxText by remember { mutableStateOf("50") }

        ModalBottomSheet(onDismissRequest = { showAddVoucherSheet = false }, containerColor = KdsCard) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Tạo Mã Khuyến Mãi Mới", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = KdsInk)
                OutlinedTextField(value = code, onValueChange = { code = it.uppercase() }, label = { Text("Mã code") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Tiêu đề") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = type == "PERCENT", onClick = { type = "PERCENT" }, label = { Text("Theo %") })
                    FilterChip(selected = type == "FIXED", onClick = { type = "FIXED" }, label = { Text("Số tiền cố định") })
                }
                OutlinedTextField(value = valueText, onValueChange = { valueText = it }, label = { Text(if (type == "PERCENT") "Phần trăm (%)" else "Số tiền giảm (VNĐ)") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = minText, onValueChange = { minText = it }, label = { Text("Đơn tối thiểu") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = maxText, onValueChange = { maxText = it }, label = { Text("Số lượt") }, modifier = Modifier.weight(1f))
                }
                Button(
                    onClick = {
                        onCreateVoucher(code, title, type, valueText.toIntOrNull() ?: 10, minText.toIntOrNull() ?: 70000, maxText.toIntOrNull() ?: 50)
                        showAddVoucherSheet = false
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) { Text("Phát hành Voucher", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun KpiBentoCard(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Surface(
        color = KdsCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, KdsBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, fontSize = 12.sp, color = KdsMuted, fontWeight = FontWeight.Medium)
            Text(value, fontSize = 17.sp, color = valueColor, fontWeight = FontWeight.ExtraBold)
        }
    }
}

/**
 * Sheet 1 chạm điều chỉnh trạng thái Mở / Quán bận hẹn giờ / Đóng cửa gắn cố định trên TopBar KDS.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickStoreStatusSheet(
    store: StoreDto?,
    onDismiss: () -> Unit,
    onUpdateStatus: (manualStatus: String, busyMinutes: Int?, endOfDay: Boolean, reason: String?) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = KdsCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Điều khiển trạng thái quán 1 chạm", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = KdsInk)
            Text(
                text = store?.availability?.reason ?: "Đang tải trạng thái...",
                fontSize = 13.sp,
                color = KdsAmber,
                fontWeight = FontWeight.SemiBold
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onUpdateStatus("OPEN", null, false, null) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KdsEmerald,
                        contentColor = if (LocalIsDarkTheme.current) Color(0xFF022C22) else Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(50.dp)
                ) { Text("Mở cửa nhận đơn", fontWeight = FontWeight.ExtraBold) }

                Button(
                    onClick = { onUpdateStatus("CLOSED", null, false, null) },
                    colors = ButtonDefaults.buttonColors(containerColor = KdsCrimson, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(50.dp)
                ) { Text("Đóng cửa ngay", fontWeight = FontWeight.ExtraBold) }
            }

            Text("Tạm chuyển QUÁN BẬN (tự động mở lại sau):", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = KdsMuted)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onUpdateStatus("BUSY", 15, false, "Lò bánh đang quá tải (tạm nghỉ 15 phút)") },
                    modifier = Modifier.weight(1f)
                ) { Text("15 phút", fontSize = 12.sp) }
                OutlinedButton(
                    onClick = { onUpdateStatus("BUSY", 30, false, "Lò bánh đang quá tải (tạm nghỉ 30 phút)") },
                    modifier = Modifier.weight(1f)
                ) { Text("30 phút", fontSize = 12.sp) }
                OutlinedButton(
                    onClick = { onUpdateStatus("BUSY", 60, false, "Bếp đang chuẩn bị mẻ lớn (tạm nghỉ 1 tiếng)") },
                    modifier = Modifier.weight(1f)
                ) { Text("1 tiếng", fontSize = 12.sp) }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onUpdateStatus("BUSY", null, true, "Đã bán hết bánh hôm nay") },
                    modifier = Modifier.weight(1f)
                ) { Text("Hết hôm nay", fontSize = 12.sp) }
                OutlinedButton(
                    onClick = { onUpdateStatus("BUSY", 1440, false, "Quán tạm nghỉ 1 ngày (24h)") },
                    modifier = Modifier.weight(1f)
                ) { Text("1 ngày (24h)", fontSize = 12.sp) }
            }
        }
    }
}
