package com.tdtu.bunrieud2c.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.constraintlayout.compose.ConstraintLayout
import androidx.constraintlayout.compose.Dimension
import com.tdtu.bunrieud2c.R
import com.tdtu.bunrieud2c.data.remote.DriverSnapshotDto
import com.tdtu.bunrieud2c.data.remote.OrderDto
import com.tdtu.bunrieud2c.domain.OrderStatusUi
import com.tdtu.bunrieud2c.domain.formatVnd
import com.tdtu.bunrieud2c.domain.shortTicketCode
import com.tdtu.bunrieud2c.ui.theme.*

/**
 * Màn hình Theo dõi Đơn hàng & Lịch sử Đặt lại: tách 2 tab Đang xử lý / Lịch sử,
 * hiển thị tiến trình 4 chặng, thông tin tài xế (gọi điện trực tiếp) và hoàn tiền tự động.
 */
@Composable
fun CustomerOrdersScreen(
    orders: List<OrderDto>,
    onRefresh: () -> Unit,
    onReorder: (orderId: String) -> Unit,
    onSubmitReview: (orderId: String, rating: Int, comment: String) -> Unit
) {
    var selectedSegment by remember { mutableIntStateOf(0) }
    var reviewingOrder by remember { mutableStateOf<OrderDto?>(null) }

    val activeOrders = remember(orders) {
        orders.filter { it.status !in listOf("DELIVERED", "REJECTED", "CANCELLED", "DELIVERY_FAILED") }
    }
    val historyOrders = remember(orders) {
        orders.filter { it.status in listOf("DELIVERED", "REJECTED", "CANCELLED", "DELIVERY_FAILED") }
    }
    val shownList = if (selectedSegment == 0 && activeOrders.isNotEmpty()) activeOrders
    else if (selectedSegment == 0 && historyOrders.isEmpty()) emptyList()
    else if (selectedSegment == 0) activeOrders
    else historyOrders

    // Tự động chuyển sang tab Lịch sử khi không còn đơn đang hoạt động
    LaunchedEffect(activeOrders.size, historyOrders.size) {
        if (activeOrders.isEmpty() && historyOrders.isNotEmpty() && selectedSegment == 0) {
            selectedSegment = 1
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BrandCanvas)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Đơn hàng của bạn", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = BrandInk)
            TextButton(onClick = onRefresh) {
                Icon(Icons.Default.Refresh, contentDescription = "Làm mới", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Cập nhật", fontWeight = FontWeight.Bold)
            }
        }

        Surface(
            color = if (LocalIsDarkTheme.current) KdsCardElevated else Color(0xFFEDEAE4),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("Đang xử lý (${activeOrders.size})", "Lịch sử (${historyOrders.size})").forEachIndexed { idx, label ->
                    val selected = selectedSegment == idx
                    Surface(
                        color = if (selected) BrandCard else Color.Transparent,
                        shape = RoundedCornerShape(10.dp),
                        shadowElevation = if (selected) 2.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedSegment = idx }
                    ) {
                        Box(modifier = Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = if (selected) BrandInk else BrandMuted
                            )
                        }
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (shownList.isEmpty()) {
                item {
                    Surface(
                        color = BrandCard,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, BrandBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (selectedSegment == 0) "Hiện không có đơn nào đang chuẩn bị." else "Chưa có lịch sử đơn hàng.",
                            color = BrandMuted,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                }
            } else {
                items(shownList, key = { it.id }) { order ->
                    CustomerOrderCard(
                        order = order,
                        onReorder = { onReorder(order.id) },
                        onOpenReview = { reviewingOrder = order }
                    )
                }
            }
        }
    }

    reviewingOrder?.let { order ->
        ReviewOrderBottomSheet(
            orderCode = order.orderCode.shortTicketCode(),
            onDismiss = { reviewingOrder = null },
            onSubmit = { rating, comment ->
                onSubmitReview(order.id, rating, comment)
                reviewingOrder = null
            }
        )
    }
}

@Composable
private fun CustomerOrderCard(
    order: OrderDto,
    onReorder: () -> Unit,
    onOpenReview: () -> Unit
) {
    val statusUi = OrderStatusUi.fromCode(order.status)
    val isRejected = order.status == "REJECTED" || order.status == "DELIVERY_FAILED"
    val isDelivered = order.status == "DELIVERED"
    val isPickup = order.deliveryAddressSnapshot?.fulfillmentType == "PICKUP"

    Surface(
        color = BrandCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (isRejected) StatusAlertRed.copy(alpha = 0.6f) else BrandBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(order.orderCode.shortTicketCode(), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = BrandInk)
                    Surface(
                        color = if (isPickup) BrandHerbSoft else BrandPrimarySoft,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                if (isPickup) Icons.Default.Storefront else Icons.Default.DeliveryDining,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = if (isPickup) BrandHerb else BrandPrimary
                            )
                            Text(
                                text = if (isPickup) "Ghé lấy" else "Giao tận nơi",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isPickup) BrandHerb else BrandPrimaryDark
                            )
                        }
                    }
                }

                Surface(
                    color = when {
                        isDelivered -> StatusOpenBg
                        isRejected -> StatusAlertBg
                        else -> BrandPrimarySoft
                    },
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = statusUi.label,
                        color = when {
                            isDelivered -> StatusOpenGreen
                            isRejected -> StatusAlertRed
                            else -> BrandPrimaryDark
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (statusUi.stepIndex >= 0 && !isDelivered) {
                val steps = if (isPickup) listOf("Nhận đơn", "Lò nướng", "Sẵn sàng", "Nhận tại quầy")
                else listOf("Nhận đơn", "Bếp làm", "Gọi tài xế", "Đang giao", "Hoàn tất")
                LinearProgressIndicator(
                    progress = { (statusUi.stepIndex.toFloat() / (steps.size - 1)).coerceIn(0.1f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = BrandPrimary,
                    trackColor = BrandCanvas
                )
                Text(
                    text = steps.joinToString("  •  "),
                    fontSize = 11.sp,
                    color = BrandMuted
                )
            }

            order.deliveryAddressSnapshot?.scheduledAt?.takeIf { it.isNotBlank() }?.let { sched ->
                Surface(color = BrandPrimarySoft, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = "🕒 Hẹn nhận: $sched",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = BrandPrimaryDark,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (!order.rejectReason.isNullOrBlank()) {
                Surface(color = StatusAlertBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Lý do từ chối: ${order.rejectReason}", color = StatusAlertRed, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        if (order.paymentStatus == "REFUNDED") {
                            Text(
                                text = "Đã hoàn tự động ${order.finalTotal.formatVnd()} về Ví Mộc.",
                                color = StatusOpenGreen,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            order.driverSnapshot?.takeIf { !it.driverName.isNullOrBlank() }?.let { driver ->
                DriverInfoConstraintCard(driver = driver, darkTheme = LocalIsDarkTheme.current)
            }

            HorizontalDivider(color = BrandBorder)

            order.items.forEach { item ->
                val mods = item.modifiers.joinToString(" • ") { it.optionNameSnapshot }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${item.quantity}x ${item.itemNameSnapshot}" + if (mods.isNotBlank()) " ($mods)" else "",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BrandInk
                    )
                    if (item.note.isNotBlank()) {
                        Text("Ghi chú: ${item.note}", fontSize = 12.sp, color = BrandPrimaryDark, fontWeight = FontWeight.Medium)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (order.codAmount > 0) "Thu tiền mặt: ${order.codAmount.formatVnd()}" else "Đã thanh toán Ví",
                    fontSize = 12.sp,
                    color = BrandMuted
                )
                Text("Tổng: ${order.finalTotal.formatVnd()}", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = BrandInk)
            }

            if (isDelivered || isRejected) {
                if (order.review != null) {
                    Surface(color = BrandHerbSoft, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Bạn đánh giá ${order.review.rating}★: \"${order.review.comment}\"",
                            color = BrandHerb,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onReorder,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.btn_reorder), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    if (isDelivered && order.review == null) {
                        Button(
                            onClick = onOpenReview,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.btn_review), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Thẻ thông tin tài xế sử dụng ConstraintLayout Compose và Implicit Intent (ACTION_DIAL) để gọi điện trực tiếp.
 */
@Composable
fun DriverInfoConstraintCard(
    driver: DriverSnapshotDto,
    darkTheme: Boolean = false
) {
    val context = LocalContext.current
    Surface(
        color = if (darkTheme) Color(0xFF172554) else Color(0xFFEFF6FF),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (darkTheme) Color(0xFF3B82F6) else Color(0xFFBFDBFE)),
        modifier = Modifier.fillMaxWidth()
    ) {
        ConstraintLayout(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            val (titleRef, nameRef, plateRef, callBtnRef) = createRefs()

            Text(
                text = "Tài xế giao hàng (${driver.providerCode ?: "3PL"})",
                fontSize = 11.sp,
                color = if (darkTheme) Color(0xFF93C5FD) else Color(0xFF1D4ED8),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.constrainAs(titleRef) {
                    top.linkTo(parent.top)
                    start.linkTo(parent.start)
                }
            )
            Text(
                text = "${driver.driverName.orEmpty()} • ${driver.driverPhone.orEmpty()}",
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (darkTheme) KdsInk else BrandInk,
                modifier = Modifier.constrainAs(nameRef) {
                    top.linkTo(titleRef.bottom, margin = 2.dp)
                    start.linkTo(parent.start)
                    end.linkTo(callBtnRef.start, margin = 8.dp)
                    width = Dimension.fillToConstraints
                }
            )
            Surface(
                color = if (darkTheme) Color(0xFF1E3A8A) else Color.White,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, if (darkTheme) Color(0xFF60A5FA) else Color(0xFF93C5FD)),
                modifier = Modifier.constrainAs(plateRef) {
                    top.linkTo(nameRef.bottom, margin = 4.dp)
                    start.linkTo(parent.start)
                }
            ) {
                Text(
                    text = "Biển số: ${driver.licensePlate.orEmpty()}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (darkTheme) Color.White else Color(0xFF1E3A8A),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            FilledTonalButton(
                onClick = {
                    val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${driver.driverPhone.orEmpty()}"))
                    context.startActivity(dial)
                },
                modifier = Modifier.constrainAs(callBtnRef) {
                    top.linkTo(parent.top)
                    bottom.linkTo(parent.bottom)
                    end.linkTo(parent.end)
                }
            ) {
                Icon(Icons.Default.Call, contentDescription = stringResource(R.string.btn_call_driver), modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Gọi", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ReviewOrderBottomSheet(
    orderCode: String,
    onDismiss: () -> Unit,
    onSubmit: (rating: Int, comment: String) -> Unit
) {
    var rating by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }
    var selectedQuickTags by remember { mutableStateOf(setOf<String>()) }
    val tags = listOf("Vỏ giòn nóng", "Nhiều nhân", "Pate béo thơm", "Giao đúng giờ", "Đóng gói kỹ")

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = BrandCard) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Đánh giá đơn $orderCode", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = BrandInk)
            Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                (1..5).forEach { star ->
                    IconButton(onClick = { rating = star }) {
                        Icon(
                            imageVector = if (star <= rating) Icons.Default.Star else Icons.Outlined.StarOutline,
                            contentDescription = "$star sao",
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tags.forEach { t ->
                    val sel = t in selectedQuickTags
                    FilterChip(
                        selected = sel,
                        onClick = {
                            selectedQuickTags = if (sel) selectedQuickTags - t else selectedQuickTags + t
                        },
                        label = { Text(t, fontSize = 12.sp) }
                    )
                }
            }
            OutlinedTextField(
                value = comment,
                onValueChange = { comment = it },
                label = { Text("Nhận xét thêm về bánh & giao hàng") },
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    val merged = (selectedQuickTags.toList() + listOf(comment.trim())).filter { it.isNotEmpty() }.joinToString(" • ")
                    onSubmit(rating, merged.ifBlank { "Hài lòng" })
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text("Gửi đánh giá", fontWeight = FontWeight.Bold)
            }
        }
    }
}
