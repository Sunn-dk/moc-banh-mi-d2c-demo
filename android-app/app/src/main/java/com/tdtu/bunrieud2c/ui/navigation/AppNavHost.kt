package com.tdtu.bunrieud2c.ui.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.SoupKitchen
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.tdtu.bunrieud2c.R
import com.tdtu.bunrieud2c.domain.AppThemeMode
import com.tdtu.bunrieud2c.ui.screens.*
import com.tdtu.bunrieud2c.ui.state.MainViewModel
import com.tdtu.bunrieud2c.ui.theme.*

/**
 * Điều hướng Single-Activity (NavHost): tách biệt luồng Khách hàng (Thực đơn, Đơn của tôi, Vị trí & SĐT)
 * và luồng Chủ quán KDS (Bếp & Giao, Thực đơn, Vận hành) kèm Guest Browse mặc định.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BunRieuAppRoot(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showQuickAccessSheet by remember { mutableStateOf(false) }
    var showStoreStatusSheet by remember { mutableStateOf(false) }

    LaunchedEffect(state.snackbarMessage, state.errorMessage) {
        val msg = state.errorMessage ?: state.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
            viewModel.clearMessages()
        }
    }

    val isMerchant = state.isLoggedIn && state.user?.role == "MERCHANT"
    val systemDark = isSystemInDarkTheme()
    val effectiveDark = when (state.themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
        AppThemeMode.AUTO -> if (isMerchant) true else systemDark
    }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    BunRieuD2CTheme(darkTheme = effectiveDark) {
        Scaffold(
            containerColor = if (isMerchant) KdsBackground else BrandCanvas,
            topBar = {
                if (isMerchant) {
                    MerchantKdsTopBar(
                        storeStatus = state.store?.availability?.effectiveStatus ?: "OPEN",
                        onOpenStatusSheet = { showStoreStatusSheet = true },
                        onOpenSettings = { showQuickAccessSheet = true }
                    )
                } else if (currentRoute == "customer_checkout") {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = BrandCard,
                            titleContentColor = BrandInk
                        ),
                        navigationIcon = {
                            IconButton(onClick = { navController.popBackStack() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại thực đơn", tint = BrandInk)
                            }
                        },
                        title = {
                            Text("Xác nhận đơn bánh", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                        },
                        actions = {
                            IconButton(onClick = { showQuickAccessSheet = true }) {
                                Icon(Icons.Default.Tune, contentDescription = "Tài khoản & Thiết lập", tint = BrandInk)
                            }
                        }
                    )
                } else {
                    val isOpen = state.store?.availability?.isOpen != false
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = BrandCanvas,
                            titleContentColor = BrandInk
                        ),
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = Color.White,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, BrandBorder),
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Image(
                                        painter = painterResource(R.drawable.img_moc_logo),
                                        contentDescription = stringResource(R.string.app_name),
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize().padding(2.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 19.sp,
                                        color = BrandInk
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .background(if (isOpen) BrandHerb else BrandPrimary, CircleShape)
                                        )
                                        Text(
                                            text = if (isOpen) "Lò đang nướng • Giao 15-25 phút" else state.store?.availability?.reason ?: "Quán đang tạm nghỉ",
                                            fontSize = 11.sp,
                                            color = if (isOpen) BrandHerb else BrandPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        },
                        actions = {
                            IconButton(onClick = { showQuickAccessSheet = true }) {
                                Icon(Icons.Default.Tune, contentDescription = "Tài khoản & Thiết lập", tint = BrandInk)
                            }
                        }
                    )
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (isMerchant) {
                    val newCount = state.merchantOrders.count { it.status == "PENDING_CONFIRMATION" }
                    NavigationBar(containerColor = KdsCard, contentColor = KdsInk) {
                        NavigationBarItem(
                            selected = currentRoute == "merchant_kds",
                            onClick = {
                                navController.navigate("merchant_kds") {
                                    popUpTo("merchant_kds") { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                            icon = {
                                BadgedBox(badge = { if (newCount > 0) Badge(containerColor = KdsCrimson) { Text("$newCount", color = Color.White) } }) {
                                    Icon(Icons.Default.SoupKitchen, contentDescription = stringResource(R.string.nav_kds))
                                }
                            },
                            label = { Text(stringResource(R.string.nav_kds), fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.White,
                                selectedTextColor = KdsInk,
                                indicatorColor = BrandPrimary,
                                unselectedIconColor = KdsMuted,
                                unselectedTextColor = KdsMuted
                            )
                        )
                        NavigationBarItem(
                            selected = currentRoute == "merchant_manage",
                            onClick = {
                                navController.navigate("merchant_manage") {
                                    launchSingleTop = true
                                }
                            },
                            icon = { Icon(Icons.Default.Inventory2, contentDescription = stringResource(R.string.nav_manage)) },
                            label = { Text(stringResource(R.string.nav_manage), fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.White,
                                selectedTextColor = KdsInk,
                                indicatorColor = BrandPrimary,
                                unselectedIconColor = KdsMuted,
                                unselectedTextColor = KdsMuted
                            )
                        )
                        NavigationBarItem(
                            selected = currentRoute == "merchant_schedule",
                            onClick = {
                                navController.navigate("merchant_schedule") {
                                    launchSingleTop = true
                                }
                            },
                            icon = { Icon(Icons.Default.Storefront, contentDescription = stringResource(R.string.nav_schedule)) },
                            label = { Text(stringResource(R.string.nav_schedule), fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.White,
                                selectedTextColor = KdsInk,
                                indicatorColor = BrandPrimary,
                                unselectedIconColor = KdsMuted,
                                unselectedTextColor = KdsMuted
                            )
                        )
                    }
                } else if (currentRoute != "customer_checkout") {
                    val activeCount = state.customerOrders.count {
                        it.status !in listOf("DELIVERED", "REJECTED", "CANCELLED", "DELIVERY_FAILED")
                    }
                    NavigationBar(containerColor = BrandCard, tonalElevation = 4.dp) {
                        NavigationBarItem(
                            selected = currentRoute == "customer_menu" || currentRoute == null,
                            onClick = {
                                navController.navigate("customer_menu") {
                                    popUpTo("customer_menu") { inclusive = true }
                                    launchSingleTop = true
                                }
                            },
                            icon = { Icon(Icons.Default.RestaurantMenu, contentDescription = stringResource(R.string.nav_menu)) },
                            label = { Text(stringResource(R.string.nav_menu), fontWeight = FontWeight.Bold) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = BrandPrimary,
                                selectedTextColor = BrandPrimary,
                                indicatorColor = BrandPrimarySoft,
                                unselectedIconColor = BrandMuted,
                                unselectedTextColor = BrandMuted
                            )
                        )
                        NavigationBarItem(
                            selected = currentRoute == "customer_orders",
                            onClick = {
                                if (!state.isLoggedIn) {
                                    viewModel.openAuthSheet("Đăng nhập 1 chạm để theo dõi đơn & đặt lại nhanh") {
                                        navController.navigate("customer_orders") { launchSingleTop = true }
                                    }
                                } else {
                                    navController.navigate("customer_orders") { launchSingleTop = true }
                                }
                            },
                            icon = {
                                BadgedBox(badge = {
                                    if (activeCount > 0) Badge(containerColor = BrandPrimary) { Text("$activeCount", color = Color.White) }
                                }) {
                                    Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = stringResource(R.string.nav_orders))
                                }
                            },
                            label = { Text(stringResource(R.string.nav_orders), fontWeight = FontWeight.Bold) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = BrandPrimary,
                                selectedTextColor = BrandPrimary,
                                indicatorColor = BrandPrimarySoft,
                                unselectedIconColor = BrandMuted,
                                unselectedTextColor = BrandMuted
                            )
                        )
                        NavigationBarItem(
                            selected = currentRoute == "customer_hub",
                            onClick = {
                                navController.navigate("customer_hub") {
                                    launchSingleTop = true
                                }
                            },
                            icon = {
                                Icon(Icons.Default.LocationOn, contentDescription = stringResource(R.string.nav_customer_hub))
                            },
                            label = { Text(stringResource(R.string.nav_customer_hub), fontWeight = FontWeight.Bold) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = BrandPrimary,
                                selectedTextColor = BrandPrimary,
                                indicatorColor = BrandPrimarySoft,
                                unselectedIconColor = BrandMuted,
                                unselectedTextColor = BrandMuted
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            if (isMerchant) {
                NavHost(
                    navController = navController,
                    startDestination = "merchant_kds",
                    modifier = Modifier.padding(innerPadding)
                ) {
                    composable("merchant_kds") {
                        MerchantKdsScreen(
                            orders = state.merchantOrders,
                            providerQuotes = state.providerQuotes,
                            isLoadingQuotes = state.isLoadingQuotes,
                            onRefresh = { viewModel.refreshSilent() },
                            onAccept = viewModel::acceptOrder,
                            onReject = viewModel::rejectOrder,
                            onLoadDispatchQuotes = viewModel::loadDispatchQuotes,
                            onCallShipper = viewModel::callShipper,
                            onCompletePickup = viewModel::completePickup
                        )
                    }
                    composable("merchant_manage") {
                        MerchantMenuVoucherScreen(
                            categories = state.menuCategories,
                            modifierGroups = state.modifierGroups,
                            onToggleItemStock = viewModel::toggleMenuItemStock,
                            onToggleOptionStock = viewModel::toggleOptionStock,
                            onCreateMenuItem = viewModel::createMenuItem
                        )
                    }
                    composable("merchant_schedule") {
                        MerchantScheduleScreen(
                            store = state.store,
                            vouchers = state.vouchers,
                            analytics = state.analytics,
                            reviews = state.storeReviews,
                            onOpenStatusSheet = { showStoreStatusSheet = true },
                            onSaveWeeklyHours = viewModel::saveWeeklyHours,
                            onAddSpecialSchedule = viewModel::addSpecialSchedule,
                            onCreateVoucher = viewModel::createVoucher
                        )
                    }
                }
            } else {
                NavHost(
                    navController = navController,
                    startDestination = "customer_menu",
                    modifier = Modifier.padding(innerPadding)
                ) {
                    composable("customer_menu") {
                        CustomerMenuScreen(
                            store = state.store,
                            user = state.user,
                            categories = state.menuCategories,
                            vouchers = state.vouchers,
                            fulfillmentMode = state.fulfillmentMode,
                            scheduledTimeSlot = state.scheduledTimeSlot,
                            addresses = state.effectiveAddresses,
                            activeAddress = state.activeAddress,
                            savedContacts = state.savedContacts,
                            recipientOverride = state.recipientOverride,
                            effectiveRecipientName = state.effectiveRecipientName,
                            effectiveRecipientPhone = state.effectiveRecipientPhone,
                            cartLines = state.effectiveCartLines,
                            cartQty = state.effectiveCartQty,
                            cartSubtotal = state.effectiveCartSubtotal,
                            activeOrder = state.activeCustomerOrder,
                            averageRating = state.storeReviews?.averageRating ?: 5.0,
                            totalReviews = state.storeReviews?.totalReviews ?: 0,
                            onSelectFulfillment = viewModel::setFulfillmentMode,
                            onSelectScheduledSlot = viewModel::setScheduledTimeSlot,
                            onSelectAddress = viewModel::selectAddress,
                            onSetDefaultAddress = viewModel::setDefaultAddress,
                            onSaveAddress = viewModel::saveAddress,
                            onUpdateRecipientOverride = viewModel::setRecipientOverride,
                            onSaveContact = viewModel::saveContact,
                            onAddToCart = viewModel::addToCart,
                            onAddBudgetCombo = viewModel::addBudgetComboToCart,
                            onOpenCheckout = { navController.navigate("customer_checkout") { launchSingleTop = true } },
                            onOpenActiveOrder = { navController.navigate("customer_orders") { launchSingleTop = true } },
                            onRefresh = { viewModel.refreshSilent("Đã cập nhật thực đơn mới nhất") }
                        )
                    }
                    composable("customer_checkout") {
                        CustomerCartScreen(
                            isLoggedIn = state.isLoggedIn,
                            walletBalance = state.user?.walletBalance ?: 0,
                            storeAddress = state.store?.address ?: "128 Nguyễn Thị Thập, Quận 7",
                            storeLat = state.store?.lat ?: 10.7392,
                            storeLng = state.store?.lng ?: 106.7148,
                            fulfillmentMode = state.fulfillmentMode,
                            scheduledTimeSlot = state.scheduledTimeSlot,
                            cartLines = state.effectiveCartLines,
                            cartSubtotal = state.effectiveCartSubtotal,
                            addresses = state.effectiveAddresses,
                            activeAddress = state.activeAddress,
                            savedContacts = state.savedContacts,
                            recipientOverride = state.recipientOverride,
                            effectiveRecipientName = state.effectiveRecipientName,
                            effectiveRecipientPhone = state.effectiveRecipientPhone,
                            vouchers = state.vouchers,
                            preview = state.checkoutPreview,
                            isLoading = state.isLoading,
                            onSelectFulfillment = viewModel::setFulfillmentMode,
                            onSelectScheduledSlot = viewModel::setScheduledTimeSlot,
                            onSelectAddress = viewModel::selectAddress,
                            onSetDefaultAddress = viewModel::setDefaultAddress,
                            onSaveAddress = viewModel::saveAddress,
                            onUpdateRecipientOverride = viewModel::setRecipientOverride,
                            onSaveContact = viewModel::saveContact,
                            onUpdateQty = viewModel::updateCartQty,
                            onRemoveLine = viewModel::removeCartLine,
                            onRequestPreview = viewModel::previewCheckout,
                            onRequireLogin = {
                                viewModel.openAuthSheet("Đăng nhập 1 chạm để hoàn tất đơn bánh (giỏ của bạn được giữ nguyên)")
                            },
                            onPlaceOrder = { addr, code, method, mode, note ->
                                viewModel.placeOrder(addr, code, method, mode, note) {
                                    navController.navigate("customer_orders") {
                                        popUpTo("customer_menu") { inclusive = false }
                                        launchSingleTop = true
                                    }
                                }
                            },
                            onBackToMenu = { navController.popBackStack() }
                        )
                    }
                    composable("customer_orders") {
                        CustomerOrdersScreen(
                            orders = state.customerOrders,
                            onRefresh = { viewModel.refreshSilent() },
                            onReorder = { orderId ->
                                viewModel.reorderOldOrder(orderId) {
                                    navController.navigate("customer_checkout") { launchSingleTop = true }
                                }
                            },
                            onSubmitReview = viewModel::submitReview
                        )
                    }
                    composable("customer_hub") {
                        CustomerHubScreen(
                            isLoggedIn = state.isLoggedIn,
                            user = state.user,
                            store = state.store,
                            addresses = state.effectiveAddresses,
                            activeAddress = state.activeAddress,
                            savedContacts = state.savedContacts,
                            recipientOverride = state.recipientOverride,
                            effectiveRecipientName = state.effectiveRecipientName,
                            effectiveRecipientPhone = state.effectiveRecipientPhone,
                            onOpenLogin = { viewModel.openAuthSheet("Đăng nhập để đồng bộ ví và sổ địa chỉ lên tài khoản") },
                            onSelectAddress = viewModel::selectAddress,
                            onSaveAddress = viewModel::saveAddress,
                            onSetDefaultAddress = viewModel::setDefaultAddress,
                            onDeleteAddress = viewModel::deleteAddress,
                            onUpdateRecipientOverride = viewModel::setRecipientOverride,
                            onSaveContact = viewModel::saveContact,
                            onSetDefaultContact = viewModel::setDefaultContact,
                            onDeleteContact = viewModel::deleteContact
                        )
                    }
                }
            }
        }

        if (state.showAuthSheet) {
            AuthBottomSheet(
                isLoading = state.isLoading,
                promptReason = state.authPromptReason,
                errorMessage = state.errorMessage,
                onDismiss = viewModel::dismissAuthSheet,
                onLogin = viewModel::login
            )
        }

        if (showQuickAccessSheet) {
            QuickAccessSettingsSheet(
                isLoggedIn = state.isLoggedIn,
                user = state.user,
                apiBaseUrl = state.apiBaseUrl,
                themeMode = state.themeMode,
                onSelectThemeMode = viewModel::setThemeMode,
                onDismiss = { showQuickAccessSheet = false },
                onLoginDemoCustomer = { viewModel.login("0909000002", "123456") },
                onLoginDemoMerchant = { viewModel.login("0909000001", "123456") },
                onOpenLoginForm = { viewModel.openAuthSheet(null) },
                onLogout = viewModel::logout,
                onSaveServerUrl = viewModel::updateApiBaseUrl
            )
        }

        if (isMerchant && showStoreStatusSheet) {
            QuickStoreStatusSheet(
                store = state.store,
                onDismiss = { showStoreStatusSheet = false },
                onUpdateStatus = { manual, minutes, endOfDay, reason ->
                    viewModel.updateStoreStatus(manual, minutes, endOfDay, reason)
                    showStoreStatusSheet = false
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MerchantKdsTopBar(
    storeStatus: String,
    onOpenStatusSheet: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val (bg, fg, label) = when (storeStatus) {
        "OPEN" -> Triple(KdsEmeraldSoft, KdsEmerald, "ĐANG NHẬN ĐƠN")
        "BUSY" -> Triple(KdsAmberSoft, KdsAmber, "TẠM BẬN")
        else -> Triple(KdsCrimsonSoft, KdsCrimson, "ĐÃ ĐÓNG")
    }
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = KdsCard,
            titleContentColor = KdsInk
        ),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, KdsBorder),
                    modifier = Modifier.size(32.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_moc_logo),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(2.dp)
                    )
                }
                Text("BẾP MỘC • KDS", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = KdsInk)
                Surface(
                    color = bg,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, fg.copy(alpha = 0.5f)),
                    modifier = Modifier.clickable(onClick = onOpenStatusSheet)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(modifier = Modifier.size(7.dp).background(fg, CircleShape))
                        Text(label, color = fg, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Đổi trạng thái quán", tint = fg, modifier = Modifier.size(14.dp))
                    }
                }
            }
        },
        actions = {
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Default.Tune, contentDescription = "Thiết lập", tint = KdsInk)
            }
        }
    )
}
