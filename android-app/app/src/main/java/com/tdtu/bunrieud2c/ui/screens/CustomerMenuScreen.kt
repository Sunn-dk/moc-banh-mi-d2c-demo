package com.tdtu.bunrieud2c.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tdtu.bunrieud2c.data.remote.*
import com.tdtu.bunrieud2c.domain.BudgetMealPlanner
import com.tdtu.bunrieud2c.domain.BudgetMealSuggestion
import com.tdtu.bunrieud2c.domain.DeliverySchedulePlanner
import com.tdtu.bunrieud2c.domain.FulfillmentMode
import com.tdtu.bunrieud2c.domain.GeoDeliveryEstimator
import com.tdtu.bunrieud2c.domain.OrderStatusUi
import com.tdtu.bunrieud2c.domain.SignatureCurator
import com.tdtu.bunrieud2c.domain.SignatureHighlight
import com.tdtu.bunrieud2c.domain.formatVnd
import com.tdtu.bunrieud2c.domain.shortTicketCode
import com.tdtu.bunrieud2c.ui.theme.*
import java.time.LocalTime

/**
 * Màn hình Thực đơn Khách hàng: hỗ trợ Guest Browse, chọn hình thức Giao tận nơi / Ghé quán lấy,
 * hẹn giờ, gợi ý món Signature, gợi ý theo ngân sách và tùy chỉnh cấu hình món.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CustomerMenuScreen(
    store: StoreDto?,
    user: UserDto?,
    categories: List<MenuCategoryDto>,
    vouchers: List<VoucherDto>,
    fulfillmentMode: FulfillmentMode,
    scheduledTimeSlot: String?,
    addresses: List<UserAddressDto>,
    activeAddress: UserAddressDto,
    savedContacts: List<SavedContactDto>,
    recipientOverride: RecipientOverride,
    effectiveRecipientName: String,
    effectiveRecipientPhone: String,
    cartLines: List<CartLineDto>,
    cartQty: Int,
    cartSubtotal: Int,
    activeOrder: OrderDto?,
    averageRating: Double,
    totalReviews: Int,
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
    onAddToCart: (menuItemId: String, optionIds: List<String>, note: String, qty: Int) -> Unit,
    onAddBudgetCombo: (List<MenuItemDto>) -> Unit,
    onOpenCheckout: () -> Unit,
    onOpenActiveOrder: () -> Unit,
    onRefresh: () -> Unit
) {
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var customizingItem by remember { mutableStateOf<MenuItemDto?>(null) }
    var showLocationSheet by remember { mutableStateOf(false) }
    var showScheduleSheet by remember { mutableStateOf(false) }
    var budgetText by remember { mutableStateOf("70000") }

    val signatureItems = remember(categories) { SignatureCurator.pickSignatures(categories) }
    val budgetValue = budgetText.filter { it.isDigit() }.toIntOrNull() ?: 0
    val budgetSuggestions = remember(budgetValue, categories) {
        BudgetMealPlanner.suggest(budgetValue, categories)
    }
    val minMenuPrice = remember(categories) { BudgetMealPlanner.minAvailablePrice(categories) }

    val qtyByItemId = remember(cartLines) {
        cartLines.groupBy { it.menuItemId }.mapValues { (_, list) -> list.sumOf { it.quantity } }
    }

    val filteredCategories = remember(categories, selectedCategoryId, searchQuery) {
        val base = if (selectedCategoryId == null) categories else categories.filter { it.id == selectedCategoryId }
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) base
        else base.mapNotNull { cat ->
            val matched = cat.items.filter {
                it.name.lowercase().contains(q) || it.description.lowercase().contains(q)
            }
            if (matched.isEmpty()) null else cat.copy(items = matched)
        }
    }

    val storeOpen = store?.availability?.isOpen != false
    val hasBottomOverlay = cartQty > 0 || activeOrder != null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BrandCanvas)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = if (hasBottomOverlay) 128.dp else 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "fulfillment_card") {
                FulfillmentHeaderCard(
                    store = store,
                    fulfillmentMode = fulfillmentMode,
                    scheduledTimeSlot = scheduledTimeSlot,
                    activeAddress = activeAddress,
                    recipientOverride = recipientOverride,
                    effectiveRecipientName = effectiveRecipientName,
                    effectiveRecipientPhone = effectiveRecipientPhone,
                    walletBalance = if (user != null) user.walletBalance else null,
                    averageRating = averageRating,
                    totalReviews = totalReviews,
                    onSelectMode = onSelectFulfillment,
                    onOpenLocationSheet = { showLocationSheet = true },
                    onOpenScheduleSheet = { showScheduleSheet = true },
                    onRefresh = onRefresh
                )
            }

            if (vouchers.isNotEmpty()) {
                item(key = "promo_strip") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(vouchers, key = { it.id }) { v ->
                            Surface(
                                color = BrandPrimarySoft,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, BrandPrimary.copy(alpha = 0.25f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.LocalOffer, contentDescription = null, tint = BrandPrimary, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = "${v.code} • ${v.title}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BrandPrimaryDark
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (searchQuery.isBlank() && signatureItems.isNotEmpty()) {
                item(key = "signature_showcase") {
                    SignatureShowcaseSection(
                        highlights = signatureItems,
                        storeOpen = storeOpen || scheduledTimeSlot != null,
                        onSelectItem = { customizingItem = it }
                    )
                }
            }

            if (searchQuery.isBlank() && categories.isNotEmpty()) {
                item(key = "budget_recommender") {
                    BudgetRecommenderCard(
                        budgetText = budgetText,
                        budgetValue = budgetValue,
                        minMenuPrice = minMenuPrice,
                        walletBalance = user?.walletBalance,
                        suggestions = budgetSuggestions,
                        enabled = storeOpen || scheduledTimeSlot != null,
                        onBudgetChange = { budgetText = it.filter { ch -> ch.isDigit() }.take(7) },
                        onPickBudgetPreset = { budgetText = it.toString() },
                        onAddSuggestion = { suggestion ->
                            if (suggestion.items.size == 1) {
                                customizingItem = suggestion.items.first()
                            } else {
                                onAddBudgetCombo(suggestion.items)
                            }
                        }
                    )
                }
            }

            item(key = "search_bar") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Tìm bánh mì chả, gà xé, thịt nướng, cà phê...", fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = BrandMuted) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Xóa tìm kiếm")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = BrandCard,
                        unfocusedContainerColor = BrandCard,
                        unfocusedBorderColor = BrandBorder,
                        focusedBorderColor = BrandPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            stickyHeader {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BrandCanvas)
                        .padding(vertical = 6.dp)
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            CategoryPill(
                                label = "Tất cả",
                                selected = selectedCategoryId == null,
                                onClick = { selectedCategoryId = null }
                            )
                        }
                        items(categories, key = { it.id }) { cat ->
                            CategoryPill(
                                label = cat.name,
                                selected = selectedCategoryId == cat.id,
                                onClick = { selectedCategoryId = cat.id }
                            )
                        }
                    }
                }
            }

            if (categories.isEmpty()) {
                item(key = "loading_menu") {
                    Surface(
                        color = BrandCard,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, BrandBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.5.dp,
                                color = BrandPrimary
                            )
                            Text("Đang tải thực đơn bánh nóng...", fontWeight = FontWeight.Bold, color = BrandInk)
                        }
                    }
                }
            } else if (filteredCategories.isEmpty()) {
                item(key = "empty_search") {
                    Surface(
                        color = BrandCard,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, BrandBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Không tìm thấy món phù hợp", fontWeight = FontWeight.Bold, color = BrandInk)
                            Text("Thử từ khóa khác hoặc bấm Làm mới thực đơn.", fontSize = 13.sp, color = BrandMuted)
                        }
                    }
                }
            } else {
                filteredCategories.forEach { category ->
                    item(key = "cat_title_${category.id}") {
                        Text(
                            text = category.name,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = BrandInk,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                        )
                    }
                    items(category.items, key = { it.id }) { item ->
                        FastCasualMenuCard(
                            item = item,
                            qtyInCart = qtyByItemId[item.id] ?: 0,
                            storeOpen = storeOpen,
                            onClick = { if (item.isAvailable && storeOpen) customizingItem = item }
                        )
                    }
                }
            }
        }

        // Bottom Floating Anchor: Live Active Order Pill + Sticky Cart Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            activeOrder?.let { ord ->
                val stUi = OrderStatusUi.fromCode(ord.status)
                Surface(
                    color = BrandInk,
                    shape = RoundedCornerShape(14.dp),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenActiveOrder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Đơn ${ord.orderCode.shortTicketCode()} • ${stUi.label}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            ord.driverSnapshot?.driverName?.takeIf { it.isNotBlank() }?.let { dName ->
                                Text(
                                    text = "Tài xế $dName (${ord.driverSnapshot.licensePlate.orEmpty()})",
                                    color = Color(0xFFD1D5DB),
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Text("Theo dõi", color = Color(0xFFFDBA74), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                    }
                }
            }

            if (cartQty > 0) {
                Surface(
                    color = BrandPrimary,
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clickable(onClick = onOpenCheckout)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(color = Color.White.copy(alpha = 0.22f), shape = RoundedCornerShape(10.dp)) {
                                Text(
                                    text = "$cartQty món",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = "Xem giỏ & Đặt bánh",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = cartSubtotal.formatVnd(),
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp
                            )
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    customizingItem?.let { item ->
        BanhMiCustomizationSheet(
            item = item,
            onDismiss = { customizingItem = null },
            onConfirm = { optionIds, note, qty ->
                onAddToCart(item.id, optionIds, note, qty)
                customizingItem = null
            }
        )
    }

    if (showLocationSheet) {
        QuickLocationAndRecipientSheet(
            storeLat = store?.lat ?: 10.7392,
            storeLng = store?.lng ?: 106.7148,
            addresses = addresses,
            activeAddressId = activeAddress.id,
            savedContacts = savedContacts,
            recipientOverride = recipientOverride,
            defaultRecipientName = user?.fullName ?: activeAddress.recipientName,
            defaultRecipientPhone = user?.phone ?: activeAddress.recipientPhone,
            onDismiss = { showLocationSheet = false },
            onSelectAddress = onSelectAddress,
            onSetDefaultAddress = onSetDefaultAddress,
            onSaveAddress = onSaveAddress,
            onUpdateRecipientOverride = onUpdateRecipientOverride,
            onSaveContact = onSaveContact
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
private fun FulfillmentHeaderCard(
    store: StoreDto?,
    fulfillmentMode: FulfillmentMode,
    scheduledTimeSlot: String?,
    activeAddress: UserAddressDto,
    recipientOverride: RecipientOverride,
    effectiveRecipientName: String,
    effectiveRecipientPhone: String,
    walletBalance: Int?,
    averageRating: Double,
    totalReviews: Int,
    onSelectMode: (FulfillmentMode) -> Unit,
    onOpenLocationSheet: () -> Unit,
    onOpenScheduleSheet: () -> Unit,
    onRefresh: () -> Unit
) {
    val km = GeoDeliveryEstimator.distanceKm(
        storeLat = store?.lat ?: 10.7392,
        storeLng = store?.lng ?: 106.7148,
        dropLat = activeAddress.lat,
        dropLng = activeAddress.lng
    )
    Surface(
        color = BrandCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, BrandBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Segmented Fulfillment Bar: Delivery vs Pickup
            Surface(
                color = BrandCanvas,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FulfillmentOptionTab(
                        selected = fulfillmentMode == FulfillmentMode.DELIVERY,
                        icon = Icons.Default.DeliveryDining,
                        title = "Giao tận nơi",
                        subtitle = "Phí ship theo km",
                        onClick = { onSelectMode(FulfillmentMode.DELIVERY) },
                        modifier = Modifier.weight(1f)
                    )
                    FulfillmentOptionTab(
                        selected = fulfillmentMode == FulfillmentMode.PICKUP,
                        icon = Icons.Default.Storefront,
                        title = "Ghé quán lấy",
                        subtitle = "0đ ship • ~10p",
                        onClick = { onSelectMode(FulfillmentMode.PICKUP) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenLocationSheet() },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = BrandPrimary, modifier = Modifier.size(16.dp))
                    Text(
                        text = if (fulfillmentMode == FulfillmentMode.PICKUP)
                            store?.address ?: "128 Nguyễn Thị Thập, Quận 7"
                        else
                            "${activeAddress.label} (~${km}km): ${activeAddress.addressText}",
                        fontSize = 12.sp,
                        color = BrandInkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (fulfillmentMode == FulfillmentMode.DELIVERY) {
                        Text("Sửa", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BrandPrimary)
                    }
                }
                IconButton(onClick = onRefresh, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Refresh, contentDescription = "Làm mới", tint = BrandMuted, modifier = Modifier.size(18.dp))
                }
            }

            // Hàng Đặt hộ / Chọn nhanh SĐT nhận khác ngay trên Trang chủ Khách
            Surface(
                color = if (recipientOverride.enabled) BrandPrimarySoft else BrandCanvas,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (recipientOverride.enabled) BrandPrimary.copy(alpha = 0.5f) else BrandBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenLocationSheet() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            tint = if (recipientOverride.enabled) BrandPrimary else BrandMuted,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (recipientOverride.enabled)
                                "Đặt hộ: $effectiveRecipientName • $effectiveRecipientPhone"
                            else
                                "Người nhận: $effectiveRecipientName • $effectiveRecipientPhone",
                            fontSize = 11.sp,
                            fontWeight = if (recipientOverride.enabled) FontWeight.Bold else FontWeight.Medium,
                            color = if (recipientOverride.enabled) BrandPrimaryDark else BrandInkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = BrandPrimary, modifier = Modifier.size(12.dp))
                        Text("Đặt hộ / SĐT", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BrandPrimary)
                    }
                }
            }

            // Hàng Hẹn giờ đặt hàng / giao hàng ngay trên Trang chủ
            Surface(
                color = if (scheduledTimeSlot != null) BrandHerbSoft else BrandCanvas,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (scheduledTimeSlot != null) BrandHerb.copy(alpha = 0.5f) else BrandBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenScheduleSheet() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.Schedule,
                            contentDescription = null,
                            tint = if (scheduledTimeSlot != null) BrandHerb else BrandMuted,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (scheduledTimeSlot != null) "Hẹn giờ: $scheduledTimeSlot"
                            else if (fulfillmentMode == FulfillmentMode.PICKUP) "Nhận ngay (~10 phút sau khi xác nhận)"
                            else "Giao ngay (15-25 phút)",
                            fontSize = 11.sp,
                            fontWeight = if (scheduledTimeSlot != null) FontWeight.Bold else FontWeight.Medium,
                            color = if (scheduledTimeSlot != null) BrandHerb else BrandInkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (scheduledTimeSlot != null) "Đổi giờ" else "Hẹn giờ",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = BrandPrimary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(16.dp))
                    Text("$averageRating ($totalReviews đánh giá)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BrandInk)
                }
                if (walletBalance != null) {
                    Text(
                        text = "Ví Mộc: ${walletBalance.formatVnd()}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = BrandHerb
                    )
                } else {
                    Text(
                        text = "Đặt trực tiếp • Không phí sàn",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BrandPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun FulfillmentOptionTab(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) BrandCard else Color.Transparent,
        shape = RoundedCornerShape(10.dp),
        shadowElevation = if (selected) 2.dp else 0.dp,
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = if (selected) BrandPrimary else BrandMuted, modifier = Modifier.size(18.dp))
            Column {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (selected) BrandInk else BrandMuted)
                Text(subtitle, fontSize = 11.sp, color = if (selected) BrandPrimary else BrandMuted)
            }
        }
    }
}

@Composable
private fun CategoryPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) BrandPrimary else BrandCard,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, if (selected) BrandPrimary else BrandBorder),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else BrandInkSecondary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun FastCasualMenuCard(
    item: MenuItemDto,
    qtyInCart: Int,
    storeOpen: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = BrandCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (qtyInCart > 0) BrandPrimary.copy(alpha = 0.4f) else BrandBorder),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (item.isAvailable) 1f else 0.55f)
            .clickable(enabled = item.isAvailable && storeOpen, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Ảnh món đặt bên TRÁI, Thông tin & Nút thêm đặt bên PHẢI
            AsyncImage(
                model = item.imageUrl.ifBlank { "https://images.unsplash.com/photo-1604908815662-f2755725e687?w=400" },
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(92.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(BrandCanvas)
            )

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(item.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = BrandInk)
                if (item.description.isNotBlank()) {
                    Text(
                        text = item.description,
                        fontSize = 12.sp,
                        color = BrandMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 17.sp
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = item.basePrice.formatVnd(),
                            fontWeight = FontWeight.ExtraBold,
                            color = BrandInk,
                            fontSize = 15.sp
                        )
                        if (!item.isAvailable) {
                            Surface(color = StatusAlertBg, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    "TẠM HẾT",
                                    color = StatusAlertRed,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        } else if (qtyInCart > 0) {
                            Surface(color = BrandPrimarySoft, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    "$qtyInCart trong giỏ",
                                    color = BrandPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    if (item.isAvailable && storeOpen) {
                        Surface(
                            color = BrandPrimarySoft,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, BrandPrimary.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .size(34.dp)
                                .clickable(onClick = onClick)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = "Tùy chọn ${item.name}",
                                    tint = BrandPrimary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SignatureShowcaseSection(
    highlights: List<SignatureHighlight>,
    storeOpen: Boolean,
    onSelectItem: (MenuItemDto) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(18.dp))
            Text("Gợi ý Signature Nhà Mộc", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = BrandInk)
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(highlights, key = { "sig_${it.item.id}" }) { sig ->
                Surface(
                    color = BrandCard,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, BrandPrimary.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .width(276.dp)
                        .clickable(enabled = storeOpen && sig.item.isAvailable) { onSelectItem(sig.item) }
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Ảnh TRÁI — Thông tin PHẢI
                        AsyncImage(
                            model = sig.item.imageUrl.ifBlank { "https://images.unsplash.com/photo-1604908815662-f2755725e687?w=400" },
                            contentDescription = sig.item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BrandCanvas)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(color = BrandPrimarySoft, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = sig.badge,
                                    color = BrandPrimaryDark,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = sig.item.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = BrandInk,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(sig.item.basePrice.formatVnd(), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = BrandPrimary)
                                if (storeOpen && sig.item.isAvailable) {
                                    Surface(
                                        color = BrandPrimary,
                                        shape = CircleShape,
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.Add, contentDescription = "Chọn ${sig.item.name}", tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BudgetRecommenderCard(
    budgetText: String,
    budgetValue: Int,
    minMenuPrice: Int,
    walletBalance: Int?,
    suggestions: List<BudgetMealSuggestion>,
    enabled: Boolean,
    onBudgetChange: (String) -> Unit,
    onPickBudgetPreset: (Int) -> Unit,
    onAddSuggestion: (BudgetMealSuggestion) -> Unit
) {
    Surface(
        color = BrandCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, BrandBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = BrandPrimary, modifier = Modifier.size(18.dp))
                Column {
                    Text("Gợi ý chọn món theo ngân sách", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = BrandInk)
                    Text("Nhập số tiền hiện có để đề xuất combo hoặc ổ bánh vừa ví", fontSize = 11.sp, color = BrandMuted)
                }
            }

            OutlinedTextField(
                value = budgetText,
                onValueChange = onBudgetChange,
                label = { Text("Ngân sách hiện có (VNĐ)") },
                placeholder = { Text("VD: 50000, 70000, 100000") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                trailingIcon = {
                    if (budgetText.isNotEmpty()) {
                        TextButton(onClick = { onBudgetChange("") }) { Text("Xóa", fontSize = 12.sp) }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(30000, 50000, 70000, 100000, 150000).forEach { preset ->
                    FilterChip(
                        selected = budgetValue == preset,
                        onClick = { onPickBudgetPreset(preset) },
                        label = { Text("${preset / 1000}k", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                    )
                }
                if (walletBalance != null && walletBalance >= minMenuPrice) {
                    FilterChip(
                        selected = budgetValue == walletBalance,
                        onClick = { onPickBudgetPreset(walletBalance) },
                        label = { Text("Số dư Ví (${walletBalance / 1000}k)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    )
                }
            }

            if (budgetValue <= 0) {
                Text("Nhập hoặc chọn nhanh mức tiền để xem gợi ý món.", fontSize = 12.sp, color = BrandMuted)
            } else if (suggestions.isEmpty()) {
                Text(
                    text = "Chưa có món dưới ${budgetValue.formatVnd()} (món thấp nhất từ ${minMenuPrice.formatVnd()}).",
                    fontSize = 12.sp,
                    color = BrandPrimaryDark,
                    fontWeight = FontWeight.Medium
                )
            } else {
                suggestions.forEach { sug ->
                    val leadImage = sug.items.firstOrNull()?.imageUrl.orEmpty()
                        .ifBlank { "https://images.unsplash.com/photo-1604908815662-f2755725e687?w=400" }
                    Surface(
                        color = BrandCanvas,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BrandBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = leadImage,
                                contentDescription = sug.tag,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(BrandCard)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Surface(color = BrandPrimarySoft, shape = RoundedCornerShape(5.dp)) {
                                        Text(sug.tag, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = BrandPrimaryDark, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                    }
                                    Text(
                                        text = "Dư ${sug.remainingVnd.formatVnd()}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BrandHerb
                                    )
                                }
                                Text(
                                    text = sug.items.joinToString(" + ") { it.name },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandInk,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(sug.totalPrice.formatVnd(), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = BrandPrimary)
                            }
                            FilledTonalButton(
                                onClick = { onAddSuggestion(sug) },
                                enabled = enabled,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Text(if (sug.items.size == 1) "Tùy chọn" else "+ Chọn", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScheduleOrderBottomSheet(
    currentSlot: String?,
    fulfillmentMode: FulfillmentMode,
    onDismiss: () -> Unit,
    onSelectSlot: (String?) -> Unit
) {
    val now = remember { LocalTime.now() }
    val daySlots = remember(now) { DeliverySchedulePlanner.buildDaySlots(now.hour, now.minute) }
    var selectedDayIndex by remember { mutableIntStateOf(if (daySlots[0].slots.isNotEmpty()) 0 else 1) }
    var customHourInput by remember { mutableStateOf("") }
    var customError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = BrandCard,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (fulfillmentMode == FulfillmentMode.PICKUP) "Hẹn giờ ghé quán lấy bánh" else "Hẹn giờ đặt hàng & giao hàng",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
                color = BrandInk
            )

            OutlinedButton(
                onClick = { onSelectSlot(null) },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, if (currentSlot == null) BrandPrimary else BrandBorder),
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) {
                Text(
                    text = if (fulfillmentMode == FulfillmentMode.PICKUP) "⚡ Lấy ngay (~10 phút)" else "⚡ Giao ngay (15-25 phút)",
                    fontWeight = FontWeight.Bold,
                    color = if (currentSlot == null) BrandPrimary else BrandInk
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                daySlots.forEachIndexed { idx, day ->
                    val sel = selectedDayIndex == idx
                    Surface(
                        color = if (sel) BrandPrimarySoft else BrandCanvas,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (sel) BrandPrimary else BrandBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedDayIndex = idx }
                    ) {
                        Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text(day.dayLabel, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (sel) BrandPrimaryDark else BrandInk)
                        }
                    }
                }
            }

            val currentDay = daySlots[selectedDayIndex]
            if (currentDay.slots.isEmpty()) {
                Text("Hôm nay đã hết khung giờ nhận đơn trong ngày — mời bạn chọn sang tab Ngày mai.", fontSize = 12.sp, color = BrandMuted)
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    currentDay.slots.take(10).forEach { slot ->
                        val shortLabel = slot.substringAfter("• ").trim()
                        FilterChip(
                            selected = currentSlot == slot,
                            onClick = { onSelectSlot(slot) },
                            label = { Text(shortLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = customHourInput,
                    onValueChange = { customHourInput = it; customError = null },
                    label = { Text("Hoặc nhập giờ cụ thể (06:30–21:45)") },
                    placeholder = { Text("VD: 12:15") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val formatted = DeliverySchedulePlanner.formatCustomTime(currentDay.dayLabel, customHourInput)
                        if (formatted == null) {
                            customError = "Nhập đúng định dạng HH:mm từ 06:00 đến 21:45"
                        } else {
                            onSelectSlot(formatted)
                        }
                    },
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("Đặt giờ", fontWeight = FontWeight.Bold)
                }
            }
            customError?.let {
                Text(it, color = StatusAlertRed, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

/**
 * BottomSheet tùy chỉnh cấu hình món: chọn nhóm tùy chọn bắt buộc/bổ sung và ghi chú riêng cho bếp.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BanhMiCustomizationSheet(
    item: MenuItemDto,
    onDismiss: () -> Unit,
    onConfirm: (optionIds: List<String>, note: String, qty: Int) -> Unit
) {
    val initialSingle = remember(item.id) {
        item.modifierGroups
            .filter { it.selectionType == "SINGLE" && it.isRequired }
            .mapNotNull { g -> g.options.firstOrNull { it.isAvailable }?.let { g.id to it.id } }
            .toMap()
    }
    var singleSelections by remember(item.id) { mutableStateOf(initialSingle) }
    var multiSelections by remember(item.id) { mutableStateOf(setOf<String>()) }
    var customNote by remember(item.id) { mutableStateOf("") }
    var qty by remember(item.id) { mutableIntStateOf(1) }

    val selectedIds = remember(singleSelections, multiSelections) {
        singleSelections.values.toList() + multiSelections.toList()
    }
    val extraPrice = remember(selectedIds, item) {
        item.modifierGroups.flatMap { it.options }
            .filter { it.id in selectedIds }
            .sumOf { it.priceDelta }
    }
    val unitPrice = (item.basePrice + extraPrice).coerceAtLeast(0)
    val total = unitPrice * qty
    val requiredSatisfied = item.modifierGroups
        .filter { it.isRequired }
        .all { g -> singleSelections.containsKey(g.id) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = BrandCard,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(
                        model = item.imageUrl.ifBlank { "https://images.unsplash.com/photo-1604908815662-f2755725e687?w=400" },
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(item.name, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = BrandInk)
                        if (item.description.isNotBlank()) {
                            Text(item.description, fontSize = 12.sp, color = BrandMuted, maxLines = 2)
                        }
                        Text("Giá gốc ${item.basePrice.formatVnd()}", fontWeight = FontWeight.Bold, color = BrandPrimary, fontSize = 13.sp)
                    }
                }

                HorizontalDivider(color = BrandBorder)

                item.modifierGroups.forEach { group ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(group.name, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = BrandInk)
                        Surface(
                            color = if (group.isRequired) StatusAlertBg else BrandCanvas,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = if (group.isRequired) "Bắt buộc chọn 1" else "Tùy chọn thêm",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (group.isRequired) StatusAlertRed else BrandMuted,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    group.options.forEach { opt ->
                        val isSingle = group.selectionType == "SINGLE"
                        val checked = if (isSingle) singleSelections[group.id] == opt.id else opt.id in multiSelections
                        Surface(
                            color = if (checked) BrandPrimarySoft else BrandCard,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (checked) BrandPrimary else BrandBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (opt.isAvailable) 1f else 0.45f)
                                .clickable(enabled = opt.isAvailable) {
                                    if (isSingle) {
                                        singleSelections = singleSelections + (group.id to opt.id)
                                    } else {
                                        multiSelections = if (checked) multiSelections - opt.id else multiSelections + opt.id
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isSingle) {
                                    RadioButton(selected = checked, onClick = null, enabled = opt.isAvailable)
                                } else {
                                    Checkbox(checked = checked, onCheckedChange = null, enabled = opt.isAvailable)
                                }
                                Text(
                                    text = opt.name + if (!opt.isAvailable) " (Tạm hết)" else "",
                                    modifier = Modifier.weight(1f),
                                    fontSize = 14.sp,
                                    fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                                    color = BrandInk
                                )
                                val deltaLabel = when {
                                    opt.priceDelta > 0 -> "+${opt.priceDelta.formatVnd()}"
                                    opt.priceDelta < 0 -> opt.priceDelta.formatVnd()
                                    else -> "Mặc định"
                                }
                                Text(
                                    text = deltaLabel,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (checked) BrandPrimary else BrandMuted
                                )
                            }
                        }
                    }
                }

                // Ghi chú tùy chọn cho Bếp
                OutlinedTextField(
                    value = customNote,
                    onValueChange = { customNote = it },
                    label = { Text("Ghi chú riêng (tùy chọn)") },
                    placeholder = { Text("Khách tự ghi chú thêm cho quán nếu cần...", fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(6.dp))
            }

            HorizontalDivider(color = BrandBorder)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BrandCard)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = BrandCanvas,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BrandBorder)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { if (qty > 1) qty-- }, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Default.Remove, contentDescription = "Giảm số lượng", tint = BrandInk)
                        }
                        Text("$qty", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.padding(horizontal = 6.dp))
                        IconButton(onClick = { qty++ }, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Default.Add, contentDescription = "Tăng số lượng", tint = BrandPrimary)
                        }
                    }
                }
                Button(
                    onClick = {
                        onConfirm(selectedIds, customNote.trim(), qty)
                    },
                    enabled = requiredSatisfied,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(52.dp)
                ) {
                    Icon(Icons.Default.ShoppingBag, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Thêm • ${total.formatVnd()}", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun FastCasualMenuCardPreview() {
    BunRieuD2CTheme {
        Box(modifier = Modifier.background(BrandCanvas).padding(16.dp)) {
            FastCasualMenuCard(
                item = MenuItemDto(
                    id = "preview-1",
                    categoryId = "cat-1",
                    name = "Bánh Mì Thịt Nguội Đặc Biệt",
                    description = "Thịt nguội jambon, xá xíu, chả lụa, pate gan béo ngậy và đồ chua giòn.",
                    basePrice = 35000,
                    isAvailable = true
                ),
                qtyInCart = 1,
                storeOpen = true,
                onClick = {}
            )
        }
    }
}
