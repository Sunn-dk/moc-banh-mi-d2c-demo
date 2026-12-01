package com.tdtu.bunrieud2c.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tdtu.bunrieud2c.R
import com.tdtu.bunrieud2c.data.remote.OrderDto
import com.tdtu.bunrieud2c.data.remote.ProviderQuoteItemDto
import com.tdtu.bunrieud2c.domain.OrderStatusUi
import com.tdtu.bunrieud2c.domain.formatVnd
import com.tdtu.bunrieud2c.domain.shortTicketCode
import com.tdtu.bunrieud2c.ui.theme.*
import kotlinx.coroutines.delay
import java.time.Instant

/**
 * Màn hình điều phối Bếp (Kitchen Display System): theo dõi đồng hồ SLA thời gian thực,
 * đánh dấu hoàn thành từng món trên phiếu bếp và so sánh cước để điều phối đối tác 3PL.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MerchantKdsScreen(
    orders: List<OrderDto>,
    providerQuotes: List<ProviderQuoteItemDto>,
    isLoadingQuotes: Boolean,
    onRefresh: () -> Unit,
    onAccept: (orderId: String) -> Unit,
    onReject: (orderId: String, reason: String, disableItemIds: List<String>) -> Unit,
    onLoadDispatchQuotes: (OrderDto) -> Unit,
    onCallShipper: (orderId: String, providerCode: String) -> Unit,
    onCompletePickup: (orderId: String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var rejectingOrder by remember { mutableStateOf<OrderDto?>(null) }
    var dispatchingOrder by remember { mutableStateOf<OrderDto?>(null) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var bumpedItemIds by remember { mutableStateOf(setOf<String>()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            nowMillis = System.currentTimeMillis()
        }
    }

    val newOrders = orders.filter { it.status == "PENDING_CONFIRMATION" }
    val kitchenOrders = orders.filter { it.status == "PREPARING" }
    val shippingOrders = orders.filter {
        it.status in listOf("FINDING_DRIVER", "DRIVER_ASSIGNED", "DRIVER_ARRIVED", "PICKED_UP", "IN_TRANSIT")
    }
    val historyOrders = orders.filter {
        it.status in listOf("DELIVERED", "REJECTED", "CANCELLED", "DELIVERY_FAILED")
    }

    val tabLabels = listOf(
        "Mới (${newOrders.size})",
        "Đang làm (${kitchenOrders.size})",
        "Đang giao (${shippingOrders.size})",
        "Lịch sử"
    )
    val currentList = when (selectedTab) {
        0 -> newOrders
        1 -> kitchenOrders
        2 -> shippingOrders
        else -> historyOrders
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KdsBackground)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = KdsAmber)
                Text("Bảng Điều Phối Bếp (KDS)", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = KdsInk)
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Default.Refresh, contentDescription = "Làm mới đơn Bếp", tint = KdsInk)
            }
        }

        SecondaryScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = KdsCard,
            contentColor = KdsInk,
            edgePadding = 12.dp
        ) {
            tabLabels.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = {
                        Text(
                            text = title,
                            color = if (selectedTab == idx) KdsInk else KdsMuted,
                            fontWeight = if (selectedTab == idx) FontWeight.ExtraBold else FontWeight.Medium
                        )
                    }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (currentList.isEmpty()) {
                item {
                    Surface(
                        color = KdsCard,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, KdsBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Hiện chưa có đơn hàng nào trong mục này.",
                            color = KdsMuted,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                }
            } else {
                items(currentList, key = { it.id }) { order ->
                    KdsDarkTicketCard(
                        order = order,
                        nowMillis = nowMillis,
                        bumpedItemIds = bumpedItemIds,
                        onToggleBumpedItem = { id ->
                            bumpedItemIds = if (id in bumpedItemIds) bumpedItemIds - id else bumpedItemIds + id
                        },
                        onAccept = { onAccept(order.id) },
                        onOpenReject = { rejectingOrder = order },
                        onOpenDispatch = {
                            dispatchingOrder = order
                            onLoadDispatchQuotes(order)
                        },
                        onCompletePickup = { onCompletePickup(order.id) }
                    )
                }
            }
        }
    }

    rejectingOrder?.let { order ->
        RejectOrderSheet(
            order = order,
            onDismiss = { rejectingOrder = null },
            onConfirm = { reason, disableIds ->
                onReject(order.id, reason, disableIds)
                rejectingOrder = null
            }
        )
    }

    dispatchingOrder?.let { order ->
        DispatchProviderSheet(
            order = order,
            quotes = providerQuotes,
            isLoading = isLoadingQuotes,
            onDismiss = { dispatchingOrder = null },
            onSelectProvider = { providerCode ->
                onCallShipper(order.id, providerCode)
                dispatchingOrder = null
            }
        )
    }
}

@Composable
private fun KdsDarkTicketCard(
    order: OrderDto,
    nowMillis: Long,
    bumpedItemIds: Set<String>,
    onToggleBumpedItem: (String) -> Unit,
    onAccept: () -> Unit,
    onOpenReject: () -> Unit,
    onOpenDispatch: () -> Unit,
    onCompletePickup: () -> Unit
) {
    val statusUi = OrderStatusUi.fromCode(order.status)
    val isOverdue = order.slaAlert?.isOverdue == true
    val isPickup = order.deliveryAddressSnapshot?.fulfillmentType == "PICKUP"
    val elapsedSec = remember(order.createdAt, nowMillis) {
        val createdMs = runCatching { Instant.parse(order.createdAt).toEpochMilli() }.getOrDefault(nowMillis)
        ((nowMillis - createdMs) / 1000).coerceAtLeast(0)
    }
    val elapsedLabel = String.format("%02d:%02d", elapsedSec / 60, elapsedSec % 60)
    val timerColor = when {
        isOverdue || elapsedSec >= 900 -> KdsCrimson
        elapsedSec >= 480 -> KdsAmber
        else -> KdsEmerald
    }

    Surface(
        color = KdsCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(if (isOverdue) 2.dp else 1.dp, if (isOverdue) KdsCrimson else KdsBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (isOverdue) {
                Surface(color = KdsCrimsonSoft, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = "Cảnh báo giao lâu", tint = KdsCrimson)
                        Text(
                            text = order.slaAlert?.warningMessage ?: "CẢNH BÁO: Đơn giao vượt ngưỡng thời gian!",
                            color = if (LocalIsDarkTheme.current) Color(0xFFFECACA) else KdsCrimson,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            // Header: #XXXX + Fulfillment Badge + Live MM:SS Timer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(order.orderCode.shortTicketCode(), fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = KdsInk)
                        Surface(
                            color = if (isPickup) KdsEmeraldSoft else BrandPrimarySoft,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    if (isPickup) Icons.Default.Storefront else Icons.Default.DeliveryDining,
                                    contentDescription = null,
                                    tint = if (isPickup) KdsEmerald else BrandPrimaryDark,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (isPickup) "GHÉ QUẦY" else "GIAO HÀNG",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isPickup) KdsEmerald else BrandPrimaryDark
                                )
                            }
                        }
                    }
                    Text("${order.customerNameSnapshot} • ${order.customerPhoneSnapshot}", fontSize = 12.sp, color = KdsMuted)
                }

                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        color = timerColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, timerColor.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Timer, contentDescription = null, tint = timerColor, modifier = Modifier.size(14.dp))
                            Text(elapsedLabel, color = timerColor, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                        }
                    }
                    Text(statusUi.label, fontSize = 11.sp, color = KdsMuted, fontWeight = FontWeight.SemiBold)
                }
            }

            order.deliveryAddressSnapshot?.scheduledAt?.takeIf { it.isNotBlank() }?.let { sched ->
                Surface(
                    color = KdsAmberSoft,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, KdsAmber),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "🕒 ĐƠN HẸN GIỜ: $sched",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = KdsAmber,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            HorizontalDivider(color = KdsBorder)

            // Item chits: Tap-to-check hoàn thành từng ổ bánh + Highlight Dị ứng Đỏ / Khẩu vị Vàng
            order.items.forEach { item ->
                val isBumped = item.id in bumpedItemIds && order.status == "PREPARING"
                val cardBg = when {
                    item.isAllergyAlert -> KdsCrimsonSoft
                    item.hasSpecialNote -> KdsAmberSoft
                    else -> KdsCardElevated
                }
                val cardBorder = when {
                    item.isAllergyAlert -> KdsCrimson
                    item.hasSpecialNote -> KdsAmber
                    else -> KdsBorder
                }
                Surface(
                    color = cardBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = order.status == "PREPARING") { onToggleBumpedItem(item.id) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (order.status == "PREPARING") {
                            Icon(
                                imageVector = if (isBumped) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = "Đánh dấu làm xong",
                                tint = if (isBumped) KdsEmerald else KdsMuted,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "${item.quantity}x ${item.itemNameSnapshot}",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isBumped) KdsMuted else KdsInk,
                                textDecoration = if (isBumped) TextDecoration.LineThrough else TextDecoration.None
                            )
                            if (item.modifiers.isNotEmpty()) {
                                Text(
                                    text = item.modifiers.joinToString(" • ") { it.optionNameSnapshot },
                                    fontSize = 13.sp,
                                    color = if (isBumped) KdsMuted else BrandInkSecondary
                                )
                            }
                            if (item.note.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(
                                        Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = if (item.isAllergyAlert) KdsCrimson else KdsAmber,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "LƯU Ý KHÁCH: ${item.note}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (item.isAllergyAlert) StatusAlertRed else KdsAmber
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (order.customerNote.isNotBlank()) {
                Text("Lời nhắn khách: ${order.customerNote}", fontSize = 12.sp, color = KdsAmber, fontWeight = FontWeight.SemiBold)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = if (order.codAmount > 0) "Thu hộ COD: ${order.codAmount.formatVnd()}" else "ĐÃ TRẢ TRƯỚC (COD = 0đ)",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (order.codAmount > 0) BrandPrimaryDark else KdsEmerald
                )
                Text("Tổng: ${order.finalTotal.formatVnd()}", fontWeight = FontWeight.ExtraBold, color = KdsInk)
            }

            order.driverSnapshot?.takeIf { !it.driverName.isNullOrBlank() }?.let { driver ->
                DriverInfoConstraintCard(driver = driver, darkTheme = LocalIsDarkTheme.current)
            }

            // Nút thao tác Bếp >= 54dp chống bấm nhầm khi tay ướt / đeo găng
            when (order.status) {
                "PENDING_CONFIRMATION" -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onOpenReject,
                            border = BorderStroke(1.5.dp, KdsCrimson),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(0.9f).height(54.dp)
                        ) {
                            Text(stringResource(R.string.btn_reject_order), color = KdsCrimson, fontWeight = FontWeight.ExtraBold)
                        }
                        Button(
                            onClick = onAccept,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KdsEmerald,
                                contentColor = if (LocalIsDarkTheme.current) Color(0xFF022C22) else Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1.4f).height(54.dp)
                        ) {
                            Text(stringResource(R.string.btn_accept_order), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                        }
                    }
                }
                "PREPARING" -> {
                    if (isPickup) {
                        Button(
                            onClick = onCompletePickup,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KdsEmerald,
                                contentColor = if (LocalIsDarkTheme.current) Color(0xFF022C22) else Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(54.dp)
                        ) {
                            Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.btn_complete_pickup), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                        }
                    } else {
                        Button(
                            onClick = onOpenDispatch,
                            colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary, contentColor = Color.White),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(54.dp)
                        ) {
                            Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.btn_call_shipper), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Sheet Chọn Đối tác 3PL & So sánh cước trực tiếp phía Chủ quán (ẩn hoàn toàn khỏi app Khách).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DispatchProviderSheet(
    order: OrderDto,
    quotes: List<ProviderQuoteItemDto>,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onSelectProvider: (String) -> Unit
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
            Text(
                text = "Điều phối Tài xế đơn ${order.orderCode.shortTicketCode()}",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
                color = KdsInk
            )
            Text(
                text = "Giao đến: ${order.deliveryAddressSnapshot?.addressText.orEmpty()}",
                fontSize = 12.sp,
                color = KdsMuted
            )
            Text(
                text = if (order.codAmount > 0) "Thu hộ COD: ${order.codAmount.formatVnd()}" else "Đơn đã trả trước (COD = 0đ)",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (order.codAmount > 0) KdsAmber else KdsEmerald
            )

            if (isLoading) {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = BrandPrimary)
                }
            } else {
                val sorted = quotes.sortedBy { it.shippingFee }
                sorted.forEach { q ->
                    val label = when (q.providerCode) {
                        "SIMULATOR" -> "Built-in Driver Simulator (Demo Live)"
                        "AHAMOVE" -> "AhaMove Siêu Tốc"
                        "LALAMOVE" -> "Lalamove Xe Máy"
                        else -> q.providerCode
                    }
                    Surface(
                        color = KdsCardElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (q.providerCode == "SIMULATOR") BrandPrimary else KdsBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectProvider(q.providerCode) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(label, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = KdsInk)
                                Text("${q.distanceKm} km • Tài xế nhận sau ~${q.estimatedDurationMin} phút", fontSize = 12.sp, color = KdsMuted)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(q.shippingFee.formatVnd(), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = KdsEmerald)
                                Text("Gọi ngay", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BrandPrimaryDark)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RejectOrderSheet(
    order: OrderDto,
    onDismiss: () -> Unit,
    onConfirm: (reason: String, disableItemIds: List<String>) -> Unit
) {
    val quickReasons = listOf(
        "Hết thịt nguội / xá xíu đột xuất",
        "Hết gà xé sốt bơ",
        "Hết vỏ bánh mì giòn",
        "Lò nướng đang quá tải"
    )
    var reason by remember { mutableStateOf(quickReasons.first()) }
    var disableIds by remember { mutableStateOf(setOf<String>()) } // Mặc định KHÔNG tick tự tắt món để tránh vô tình khóa menu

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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Từ chối đơn ${order.orderCode.shortTicketCode()}", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = KdsInk)
            quickReasons.forEach { preset ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { reason = preset },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = reason == preset, onClick = { reason = preset })
                    Text(preset, fontSize = 13.sp, color = KdsInk)
                }
            }
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                label = { Text("Lý do gửi khách") },
                modifier = Modifier.fillMaxWidth()
            )

            Text("Tùy chọn báo tạm hết món trong đơn này:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = KdsMuted)
            order.items.distinctBy { it.menuItemId }.forEach { item ->
                val checked = item.menuItemId in disableIds
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            disableIds = if (checked) disableIds - item.menuItemId else disableIds + item.menuItemId
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = {
                            disableIds = if (it) disableIds + item.menuItemId else disableIds - item.menuItemId
                        }
                    )
                    Text("Tắt món: ${item.itemNameSnapshot}", fontSize = 13.sp, color = KdsInk)
                }
            }

            if (order.paymentStatus == "PAID") {
                Surface(color = KdsEmeraldSoft, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Khách đã thanh toán Ví — hệ thống tự động hoàn ${order.finalTotal.formatVnd()} ngay sau khi từ chối.",
                        color = KdsEmerald,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Button(
                colors = ButtonDefaults.buttonColors(containerColor = KdsCrimson, contentColor = Color.White),
                onClick = { onConfirm(reason, disableIds.toList()) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text("Xác nhận từ chối đơn", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}
