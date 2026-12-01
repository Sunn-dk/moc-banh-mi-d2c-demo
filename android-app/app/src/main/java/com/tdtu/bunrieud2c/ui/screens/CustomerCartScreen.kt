package com.tdtu.bunrieud2c.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tdtu.bunrieud2c.R
import com.tdtu.bunrieud2c.data.remote.*
import com.tdtu.bunrieud2c.domain.FulfillmentMode
import com.tdtu.bunrieud2c.domain.GeoDeliveryEstimator
import com.tdtu.bunrieud2c.domain.calculateLocalVoucherDiscount
import com.tdtu.bunrieud2c.domain.formatVnd
import com.tdtu.bunrieud2c.ui.theme.*

/**
 * Màn hình Giỏ hàng & Xác nhận Đơn (Checkout): chọn Giao tận nơi / Ghé quán lấy, địa chỉ & người nhận hộ,
 * khung giờ hẹn giao, áp mã giảm giá và chốt đơn với công thức tính tiền minh bạch.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerCartScreen(
    isLoggedIn: Boolean,
    walletBalance: Int,
    storeAddress: String,
    storeLat: Double,
    storeLng: Double,
    fulfillmentMode: FulfillmentMode,
    scheduledTimeSlot: String?,
    cartLines: List<CartLineDto>,
    cartSubtotal: Int,
    addresses: List<UserAddressDto>,
    activeAddress: UserAddressDto,
    savedContacts: List<SavedContactDto>,
    recipientOverride: RecipientOverride,
    effectiveRecipientName: String,
    effectiveRecipientPhone: String,
    vouchers: List<VoucherDto>,
    preview: CheckoutPreviewDto?,
    isLoading: Boolean,
    onSelectFulfillment: (FulfillmentMode) -> Unit,
    onSelectScheduledSlot: (String?) -> Unit,
    onSelectAddress: (String) -> Unit,
    onSetDefaultAddress: (String) -> Unit,
    onSaveAddress: (
        editingId: String?,
        label: String,
        recipientName: String,
        recipientPhone: String,
        addressText: String,
        lat: Double,
        lng: Double,
        deliveryNote: String,
        isDefault: Boolean
    ) -> Unit,
    onUpdateRecipientOverride: (RecipientOverride) -> Unit,
    onSaveContact: (
        editingId: String?,
        label: String,
        recipientName: String,
        phone: String,
        isOrderForOther: Boolean,
        isDefault: Boolean,
        applyToCurrentOrder: Boolean
    ) -> Unit,
    onUpdateQty: (cartItemId: String, qty: Int) -> Unit,
    onRemoveLine: (cartItemId: String) -> Unit,
    onRequestPreview: (address: UserAddressDto, voucherCode: String?, mode: FulfillmentMode) -> Unit,
    onRequireLogin: () -> Unit,
    onPlaceOrder: (address: UserAddressDto, voucherCode: String?, paymentMethod: String, mode: FulfillmentMode, note: String) -> Unit,
    onBackToMenu: () -> Unit
) {
    if (cartLines.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BrandCanvas)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Giỏ bánh của bạn đang trống", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = BrandInk)
                Text("Hãy chọn vài ổ bánh mì giòn rụm và ly cà phê phin cho bữa nay nhé!", fontSize = 13.sp, color = BrandMuted)
                Button(onClick = onBackToMenu, shape = RoundedCornerShape(14.dp), modifier = Modifier.height(48.dp)) {
                    Text("Quay lại Thực đơn", fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    var voucherCode by rememberSaveable { mutableStateOf("") }
    var paymentMethod by rememberSaveable { mutableStateOf("COD") }
    var customerNote by rememberSaveable { mutableStateOf("") }
    var showAddressSheet by remember { mutableStateOf(false) }
    var showScheduleSheet by remember { mutableStateOf(false) }
    var showVoucherSheet by remember { mutableStateOf(false) }

    LaunchedEffect(isLoggedIn, activeAddress.id, fulfillmentMode, cartLines.size, cartSubtotal, voucherCode) {
        if (isLoggedIn) {
            onRequestPreview(activeAddress, voucherCode.takeIf { it.isNotBlank() }, fulfillmentMode)
        }
    }

    // Tính tạm theo tọa độ vị trí thực tế cho Guest hoặc dùng kết quả chuẩn từ Order Service khi đã đăng nhập
    val estKm = remember(storeLat, storeLng, activeAddress.lat, activeAddress.lng) {
        GeoDeliveryEstimator.distanceKm(storeLat, storeLng, activeAddress.lat, activeAddress.lng)
    }
    val (estFee, estEta) = remember(estKm) { GeoDeliveryEstimator.estimateFeeAndEta(estKm) }

    val matchedVoucher = vouchers.firstOrNull { it.code.equals(voucherCode, ignoreCase = true) }
    val (localDisc, localVoucherErr) = remember(cartSubtotal, matchedVoucher) {
        calculateLocalVoucherDiscount(cartSubtotal, matchedVoucher)
    }
    val effectiveSub = preview?.itemsSubtotal ?: cartSubtotal
    val effectiveDisc = if (isLoggedIn && preview != null) preview.discountAmount else localDisc
    val effectiveShip = when {
        fulfillmentMode == FulfillmentMode.PICKUP -> 0
        isLoggedIn && preview != null -> preview.shippingFee
        else -> estFee
    }
    val effectiveTotal = (effectiveSub - effectiveDisc + effectiveShip).coerceAtLeast(0)
    val storeOpen = preview?.storeAvailability?.isOpen != false

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BrandCanvas)
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Hình thức nhận bánh & Địa chỉ
            item(key = "fulfillment_address") {
                Surface(
                    color = BrandCard,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, BrandBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(color = BrandCanvas, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(FulfillmentMode.DELIVERY, FulfillmentMode.PICKUP).forEach { mode ->
                                    val selected = fulfillmentMode == mode
                                    Surface(
                                        color = if (selected) BrandCard else Color.Transparent,
                                        shape = RoundedCornerShape(10.dp),
                                        shadowElevation = if (selected) 2.dp else 0.dp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { onSelectFulfillment(mode) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(vertical = 9.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                if (mode == FulfillmentMode.DELIVERY) Icons.Default.DeliveryDining else Icons.Default.Storefront,
                                                contentDescription = null,
                                                tint = if (selected) BrandPrimary else BrandMuted,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = if (mode == FulfillmentMode.PICKUP) "Ghé lấy (0đ)" else "Giao tận nơi",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = if (selected) BrandInk else BrandMuted
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (fulfillmentMode == FulfillmentMode.PICKUP) {
                            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Storefront, contentDescription = null, tint = BrandHerb, modifier = Modifier.size(18.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Nhận trực tiếp tại quầy Mộc Bánh Mì", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = BrandInk)
                                    Text(storeAddress, fontSize = 12.sp, color = BrandMuted)
                                    Text("Dự kiến ra bánh sau ~10 phút • Miễn phí giao hàng", fontSize = 12.sp, color = BrandHerb, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showAddressSheet = true },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = BrandPrimary, modifier = Modifier.size(18.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("${activeAddress.label} • $effectiveRecipientName", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = BrandInk)
                                        Text(activeAddress.addressText, fontSize = 12.sp, color = BrandInkSecondary)
                                        val km = preview?.quote?.distanceKm ?: estKm
                                        val eta = preview?.quote?.estimatedDurationMin ?: estEta
                                        Text(
                                            text = "Khoảng cách ~${km} km • Giao dự kiến ${eta} phút",
                                            fontSize = 12.sp,
                                            color = BrandPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                Text("Sửa / Đổi", color = BrandPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }

                        HorizontalDivider(color = BrandBorder)

                        // Hàng chọn Người nhận / Đặt hộ người khác (áp dụng cho cả Giao tận nơi & Ghé lấy)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showAddressSheet = true },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Person,
                                    contentDescription = null,
                                    tint = if (recipientOverride.enabled) BrandPrimary else BrandMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = if (recipientOverride.enabled) "Đặt hộ: $effectiveRecipientName" else "Người nhận: $effectiveRecipientName",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = if (recipientOverride.enabled) BrandPrimaryDark else BrandInk
                                    )
                                    Text(
                                        text = "SĐT liên hệ: $effectiveRecipientPhone" +
                                            if (recipientOverride.enabled && recipientOverride.note.isNotBlank()) " • ${recipientOverride.note}" else "",
                                        fontSize = 12.sp,
                                        color = BrandMuted
                                    )
                                }
                            }
                            Text("Đặt hộ / Đổi SĐT", color = BrandPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }

                        HorizontalDivider(color = BrandBorder)

                        // Hàng Hẹn giờ đặt hàng / giao hàng
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showScheduleSheet = true },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = if (scheduledTimeSlot != null) BrandHerb else BrandMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = if (scheduledTimeSlot != null) "Hẹn giờ: $scheduledTimeSlot"
                                        else if (fulfillmentMode == FulfillmentMode.PICKUP) "Thời gian nhận: Ghé lấy ngay (~10 phút)"
                                        else "Thời gian nhận: Giao ngay (~${preview?.quote?.estimatedDurationMin ?: estEta} phút)",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = if (scheduledTimeSlot != null) BrandHerb else BrandInk
                                    )
                                    Text(
                                        text = if (scheduledTimeSlot != null) "Chạm để đổi sang khung giờ khác hoặc về Giao ngay"
                                        else "Hoặc chạm để đặt trước theo khung giờ bạn chọn",
                                        fontSize = 11.sp,
                                        color = BrandMuted
                                    )
                                }
                            }
                            Text(if (scheduledTimeSlot != null) "Đổi giờ" else "Hẹn giờ", color = BrandPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }

            // 2. Chi tiết các ổ bánh (tự đánh số Ổ riêng #1, #2 khi có từ 2 cấu hình trở lên)
            item(key = "items_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Chi tiết ổ bánh (${cartLines.size} dòng)", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = BrandInk)
                    TextButton(onClick = onBackToMenu) {
                        Text("+ Thêm món", fontWeight = FontWeight.Bold, color = BrandPrimary)
                    }
                }
            }

            itemsIndexed(cartLines, key = { _, line -> line.id }) { index, line ->
                Surface(
                    color = BrandCard,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, BrandBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (cartLines.size > 1) {
                                Surface(color = BrandPrimarySoft, shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = "Phần #${index + 1}",
                                        color = BrandPrimaryDark,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(line.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = BrandInk, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onRemoveLine(line.id) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Xóa ${line.name}", tint = BrandMuted, modifier = Modifier.size(18.dp))
                            }
                        }

                        if (line.selectedModifiers.isNotEmpty()) {
                            Text(
                                text = line.selectedModifiers.joinToString(" • ") { it.optionName },
                                fontSize = 12.sp,
                                color = BrandInkSecondary
                            )
                        }

                        if (line.note.isNotBlank()) {
                            Surface(
                                color = StatusBusyBg,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "Ghi chú riêng: ${line.note}",
                                    color = StatusBusyAmber,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(line.lineTotal.formatVnd(), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = BrandPrimary)
                            Surface(color = BrandCanvas, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, BrandBorder)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { onUpdateQty(line.id, line.quantity - 1) }, modifier = Modifier.size(36.dp)) {
                                        Icon(Icons.Default.Remove, contentDescription = "Giảm", tint = BrandInk, modifier = Modifier.size(16.dp))
                                    }
                                    Text("${line.quantity}", fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 8.dp))
                                    IconButton(onClick = { onUpdateQty(line.id, line.quantity + 1) }, modifier = Modifier.size(36.dp)) {
                                        Icon(Icons.Default.Add, contentDescription = "Tăng", tint = BrandPrimary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Mã ưu đãi (Voucher Picker Row)
            item(key = "voucher_row") {
                Surface(
                    color = BrandCard,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, if (effectiveDisc > 0) BrandHerb else BrandBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showVoucherSheet = true }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.LocalOffer, contentDescription = null, tint = BrandPrimary)
                            Column {
                                Text(
                                    text = if (voucherCode.isBlank()) "Áp dụng mã ưu đãi (${vouchers.size} mã sẵn có)"
                                    else "Mã $voucherCode",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = BrandInk
                                )
                                val subMsg = when {
                                    effectiveDisc > 0 -> "Đã giảm -${effectiveDisc.formatVnd()} tiền bánh"
                                    !preview?.voucherError.isNullOrBlank() -> preview!!.voucherError!!
                                    localVoucherErr != null -> localVoucherErr
                                    else -> "Chạm để chọn hoặc nhập mã giảm giá"
                                }
                                Text(
                                    text = subMsg,
                                    fontSize = 12.sp,
                                    color = if (effectiveDisc > 0) BrandHerb else BrandMuted,
                                    fontWeight = if (effectiveDisc > 0) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                        if (voucherCode.isNotBlank()) {
                            IconButton(onClick = { voucherCode = "" }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Bỏ mã", tint = BrandMuted, modifier = Modifier.size(18.dp))
                            }
                        } else {
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = BrandMuted)
                        }
                    }
                }
            }

            // 4. Phương thức thanh toán + Ghi chú chung
            item(key = "payment_summary") {
                Surface(
                    color = BrandCard,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, BrandBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Phương thức thanh toán", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = BrandInk)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PaymentChoiceCard(
                                selected = paymentMethod == "COD",
                                icon = Icons.Default.Payments,
                                title = "Tiền mặt (COD)",
                                subtitle = "Trả khi nhận bánh",
                                onClick = { paymentMethod = "COD" },
                                modifier = Modifier.weight(1f)
                            )
                            PaymentChoiceCard(
                                selected = paymentMethod == "PREPAID_WALLET",
                                icon = Icons.Default.AccountBalanceWallet,
                                title = "Ví Mộc Trả Trước",
                                subtitle = if (isLoggedIn) "Số dư ${walletBalance.formatVnd()}" else "Hoàn tiền 100%",
                                onClick = { paymentMethod = "PREPAID_WALLET" },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = customerNote,
                            onValueChange = { customerNote = it },
                            label = { Text("Lời nhắn giao hàng (tùy chọn)") },
                            placeholder = { Text("VD: Để sảnh, gọi khi tới cổng...") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        HorizontalDivider(color = BrandBorder)

                        PriceRow("Tiền bánh & nhân thêm", effectiveSub.formatVnd())
                        PriceRow(
                            "Giảm giá khuyến mãi",
                            if (effectiveDisc > 0) "-${effectiveDisc.formatVnd()}" else "0đ",
                            valueColor = if (effectiveDisc > 0) BrandHerb else BrandMuted
                        )
                        PriceRow(
                            label = if (fulfillmentMode == FulfillmentMode.PICKUP) "Phí giao hàng (Ghé quán lấy)"
                            else "Phí giao hàng tiêu chuẩn",
                            value = if (effectiveShip == 0) "Miễn phí" else effectiveShip.formatVnd(),
                            valueColor = if (effectiveShip == 0) BrandHerb else BrandInk
                        )
                        Text(stringResource(R.string.voucher_note), fontSize = 11.sp, color = BrandMuted)
                        HorizontalDivider(color = BrandBorder)
                        PriceRow("TỔNG THANH TOÁN", effectiveTotal.formatVnd(), bold = true, valueColor = BrandPrimary)
                    }
                }
            }
        }

        // Sticky Bottom Checkout CTA
        Surface(
            color = BrandCard,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, BrandBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!storeOpen && scheduledTimeSlot == null) {
                    Text(
                        text = (preview?.storeAvailability?.reason ?: "Quán đang tạm bận / đóng cửa") + " • Bạn vẫn có thể Hẹn giờ đặt trước!",
                        color = StatusAlertRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Button(
                    onClick = {
                        if (!isLoggedIn) {
                            onRequireLogin()
                        } else {
                            onPlaceOrder(
                                activeAddress,
                                voucherCode.takeIf { it.isNotBlank() },
                                paymentMethod,
                                fulfillmentMode,
                                customerNote
                            )
                        }
                    },
                    enabled = !isLoading && (!isLoggedIn || storeOpen || scheduledTimeSlot != null),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        val btnText = when {
                            !isLoggedIn -> "Đăng nhập & Đặt bánh • ${effectiveTotal.formatVnd()}"
                            scheduledTimeSlot != null -> "Đặt lịch hẹn • ${effectiveTotal.formatVnd()}"
                            !storeOpen -> "Chọn Hẹn giờ để đặt trước"
                            else -> "${stringResource(R.string.btn_checkout)} • ${effectiveTotal.formatVnd()}"
                        }
                        Text(btnText, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    }
                }
            }
        }
    }

    if (showAddressSheet) {
        QuickLocationAndRecipientSheet(
            storeLat = storeLat,
            storeLng = storeLng,
            addresses = addresses,
            activeAddressId = activeAddress.id,
            savedContacts = savedContacts,
            recipientOverride = recipientOverride,
            defaultRecipientName = activeAddress.recipientName,
            defaultRecipientPhone = activeAddress.recipientPhone,
            onDismiss = { showAddressSheet = false },
            onSelectAddress = onSelectAddress,
            onSetDefaultAddress = onSetDefaultAddress,
            onSaveAddress = onSaveAddress,
            onUpdateRecipientOverride = onUpdateRecipientOverride,
            onSaveContact = onSaveContact
        )
    }

    if (showVoucherSheet) {
        VoucherPickerSheet(
            vouchers = vouchers,
            subtotal = effectiveSub,
            currentCode = voucherCode,
            onDismiss = { showVoucherSheet = false },
            onApplyCode = { code ->
                voucherCode = code.uppercase()
                showVoucherSheet = false
            }
        )
    }

    if (showScheduleSheet) {
        ScheduleOrderBottomSheet(
            currentSlot = scheduledTimeSlot,
            fulfillmentMode = fulfillmentMode,
            onDismiss = { showScheduleSheet = false },
            onSelectSlot = { slot ->
                onSelectScheduledSlot(slot)
                showScheduleSheet = false
            }
        )
    }
}

@Composable
private fun PaymentChoiceCard(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) BrandPrimarySoft else BrandCanvas,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.5.dp, if (selected) BrandPrimary else BrandBorder),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, contentDescription = null, tint = if (selected) BrandPrimary else BrandMuted, modifier = Modifier.size(18.dp))
                Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = BrandInk)
            }
            Text(subtitle, fontSize = 11.sp, color = if (selected) BrandPrimaryDark else BrandMuted)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoucherPickerSheet(
    vouchers: List<VoucherDto>,
    subtotal: Int,
    currentCode: String,
    onDismiss: () -> Unit,
    onApplyCode: (String) -> Unit
) {
    var manualInput by remember { mutableStateOf(currentCode) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = BrandCard) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Mã ưu đãi Mộc Bánh Mì", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = BrandInk)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = manualInput,
                    onValueChange = { manualInput = it.uppercase() },
                    placeholder = { Text("Nhập mã ưu đãi...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { onApplyCode(manualInput.trim()) },
                    enabled = manualInput.isNotBlank(),
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("Áp dụng", fontWeight = FontWeight.Bold)
                }
            }

            vouchers.forEach { v ->
                val eligible = subtotal >= v.minOrderValue
                Surface(
                    color = if (currentCode.equals(v.code, true)) BrandPrimarySoft else BrandCanvas,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (eligible) BrandBorder else BrandBorder.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = eligible) { onApplyCode(v.code) }
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("${v.code} • ${v.title}", fontWeight = FontWeight.ExtraBold, color = BrandPrimaryDark, fontSize = 14.sp)
                            Text(v.description, fontSize = 12.sp, color = BrandInkSecondary)
                            if (!eligible) {
                                Text(
                                    "Mua thêm ${(v.minOrderValue - subtotal).formatVnd()} để áp dụng",
                                    fontSize = 11.sp,
                                    color = BrandPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (eligible) {
                            Text("Dùng", fontWeight = FontWeight.ExtraBold, color = BrandPrimary, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceRow(label: String, value: String, bold: Boolean = false, valueColor: Color = BrandInk) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = if (bold) 15.sp else 13.sp, fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Normal, color = if (bold) BrandInk else BrandInkSecondary)
        Text(value, fontSize = if (bold) 16.sp else 13.sp, fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.SemiBold, color = valueColor)
    }
}
