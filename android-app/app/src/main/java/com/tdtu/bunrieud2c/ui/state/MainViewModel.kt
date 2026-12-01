package com.tdtu.bunrieud2c.ui.state

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import com.tdtu.bunrieud2c.BunRieuApplication
import com.tdtu.bunrieud2c.data.remote.*
import com.tdtu.bunrieud2c.domain.AppThemeMode
import com.tdtu.bunrieud2c.domain.CartConfigSignature
import com.tdtu.bunrieud2c.domain.FulfillmentMode
import com.tdtu.bunrieud2c.domain.shortTicketCode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel trung tâm theo kiến trúc MVVM & Unidirectional Data Flow (StateFlow):
 * hỗ trợ Guest Browse, hợp nhất giỏ hàng cục bộ khi đăng nhập và đồng bộ Socket.IO thời gian thực.
 */
data class AppUiState(
    val isLoading: Boolean = false,
    val isLoggedIn: Boolean = false,
    val user: UserDto? = null,
    val store: StoreDto? = null,
    val menuCategories: List<MenuCategoryDto> = emptyList(),
    val modifierGroups: List<ModifierGroupDto> = emptyList(),
    val vouchers: List<VoucherDto> = emptyList(),
    val addresses: List<UserAddressDto> = emptyList(),
    val guestAddresses: List<UserAddressDto> = emptyList(),
    val selectedAddressId: String? = null,
    val savedContacts: List<SavedContactDto> = emptyList(),
    val recipientOverride: RecipientOverride = RecipientOverride(),
    val fulfillmentMode: FulfillmentMode = FulfillmentMode.DELIVERY,
    val scheduledTimeSlot: String? = null,
    val cart: CartResponseDto? = null,
    val guestCartLines: List<CartLineDto> = emptyList(),
    val checkoutPreview: CheckoutPreviewDto? = null,
    val customerOrders: List<OrderDto> = emptyList(),
    val merchantOrders: List<OrderDto> = emptyList(),
    val providerQuotes: List<ProviderQuoteItemDto> = emptyList(),
    val isLoadingQuotes: Boolean = false,
    val storeReviews: StoreReviewsResponseDto? = null,
    val analytics: MerchantAnalyticsDto? = null,
    val showAuthSheet: Boolean = false,
    val authPromptReason: String? = null,
    val snackbarMessage: String? = null,
    val errorMessage: String? = null,
    val apiBaseUrl: String = "",
    val themeMode: AppThemeMode = AppThemeMode.AUTO
) {
    val effectiveCartLines: List<CartLineDto>
        get() = if (isLoggedIn) cart?.items.orEmpty() else guestCartLines

    val effectiveCartQty: Int
        get() = effectiveCartLines.sumOf { it.quantity }

    val effectiveCartSubtotal: Int
        get() = effectiveCartLines.sumOf { it.lineTotal }

    val effectiveAddresses: List<UserAddressDto>
        get() = if (isLoggedIn) addresses else guestAddresses

    val activeAddress: UserAddressDto
        get() = effectiveAddresses.firstOrNull { it.id == selectedAddressId }
            ?: effectiveAddresses.firstOrNull { it.isDefault }
            ?: effectiveAddresses.firstOrNull()
            ?: UserAddressDto(
                id = "guest-default",
                label = "Đại học Tôn Đức Thắng",
                recipientName = user?.fullName ?: "Khách ghé Mộc",
                recipientPhone = user?.phone ?: "0909000002",
                addressText = "19 Nguyễn Hữu Thọ, Phường Tân Phong, Quận 7, TP.HCM",
                lat = 10.732668,
                lng = 106.699769,
                deliveryNote = "Giao cổng chính"
            )

    val effectiveRecipientName: String
        get() = if (recipientOverride.enabled && recipientOverride.recipientName.isNotBlank()) {
            recipientOverride.recipientName.trim()
        } else {
            activeAddress.recipientName
        }

    val effectiveRecipientPhone: String
        get() = if (recipientOverride.enabled && recipientOverride.recipientPhone.isNotBlank()) {
            recipientOverride.recipientPhone.trim()
        } else {
            activeAddress.recipientPhone
        }

    val activeCustomerOrder: OrderDto?
        get() = customerOrders.firstOrNull {
            it.status !in listOf("DELIVERED", "REJECTED", "CANCELLED", "DELIVERY_FAILED")
        }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    companion object {
        private const val TAG = "MainViewModel"
    }

    private val app = application as BunRieuApplication
    private val repo = app.repository
    private val socketManager = app.socketManager

    private val _uiState = MutableStateFlow(
        AppUiState(
            isLoggedIn = repo.session.isLoggedIn(),
            apiBaseUrl = repo.session.baseUrl,
            themeMode = repo.session.themeMode,
            guestAddresses = repo.session.guestAddresses,
            savedContacts = repo.session.savedContacts
        )
    )
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    private var pendingActionAfterLogin: (() -> Unit)? = null

    // Chuyển đổi StateFlow sang LiveData để quan sát tổng số lượng giỏ hàng
    val cartBadgeLiveData: LiveData<Int> = _uiState
        .map { it.effectiveCartQty }
        .asLiveData()

    init {
        loadPublicStorefront()
        if (repo.session.isLoggedIn()) {
            bootstrapSessionData()
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(snackbarMessage = null, errorMessage = null) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        repo.session.themeMode = mode
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun updateApiBaseUrl(url: String) {
        if (url.isBlank()) return
        repo.rebuildApiClient(url.trim())
        _uiState.update {
            it.copy(
                apiBaseUrl = repo.session.baseUrl,
                snackbarMessage = "Đã cập nhật địa chỉ server"
            )
        }
        loadPublicStorefront()
        if (_uiState.value.isLoggedIn) {
            bootstrapSessionData()
        }
    }

    fun setFulfillmentMode(mode: FulfillmentMode) {
        _uiState.update { it.copy(fulfillmentMode = mode, checkoutPreview = null) }
    }

    fun setScheduledTimeSlot(slot: String?) {
        val clean = slot?.trim()?.takeIf { it.isNotEmpty() }
        _uiState.update {
            it.copy(
                scheduledTimeSlot = clean,
                snackbarMessage = if (clean != null) "Đã hẹn giờ: $clean" else "Đã chuyển về nhận bánh ngay"
            )
        }
    }

    fun selectAddress(addressId: String) {
        _uiState.update { it.copy(selectedAddressId = addressId, checkoutPreview = null) }
    }

    fun openAuthSheet(reason: String? = null, onSuccess: (() -> Unit)? = null) {
        pendingActionAfterLogin = onSuccess
        _uiState.update { it.copy(showAuthSheet = true, authPromptReason = reason, errorMessage = null) }
    }

    fun dismissAuthSheet() {
        pendingActionAfterLogin = null
        _uiState.update { it.copy(showAuthSheet = false, authPromptReason = null) }
    }

    /** Tải Storefront công khai ngay khi mở app (Guest Browse) + fallback Room cache nếu mất mạng. */
    fun loadPublicStorefront(bannerMessage: String? = null) {
        viewModelScope.launch {
            // Đọc cache Room tức thì trước khi network về
            val cachedMenu = runCatching { repo.loadCachedMenuCategories() }.getOrDefault(emptyList())
            if (_uiState.value.menuCategories.isEmpty() && cachedMenu.isNotEmpty()) {
                _uiState.update { it.copy(menuCategories = cachedMenu) }
            }

            try {
                val store = repo.getDefaultStore()
                val menu = repo.fetchAndCacheMenu(store.id)
                val vouchers = repo.listVouchers(store.id, activeOnly = true)
                val reviews = repo.listStoreReviews(store.id)
                _uiState.update {
                    it.copy(
                        store = store,
                        menuCategories = menu,
                        vouchers = vouchers,
                        storeReviews = reviews,
                        snackbarMessage = bannerMessage ?: it.snackbarMessage
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Public storefront load error: ${e.message}")
                if (_uiState.value.menuCategories.isEmpty()) {
                    _uiState.update { it.copy(errorMessage = "Chưa kết nối được máy chủ cửa hàng") }
                }
            }
        }
    }

    fun login(phone: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val resp = repo.login(phone, password)
                val guestLinesSnapshot = _uiState.value.guestCartLines
                val storeId = _uiState.value.store?.id ?: repo.getDefaultStore().id

                // Đồng bộ giỏ hàng Guest lên giỏ hàng server khi khách vừa đăng nhập
                if (resp.user.role == "CUSTOMER" && guestLinesSnapshot.isNotEmpty()) {
                    guestLinesSnapshot.forEach { line ->
                        runCatching {
                            repo.addCartItem(
                                AddCartItemRequest(
                                    storeId = storeId,
                                    menuItemId = line.menuItemId,
                                    selectedOptionIds = line.selectedOptionIds,
                                    note = line.note,
                                    quantity = line.quantity
                                )
                            )
                        }
                    }
                }

                val callback = pendingActionAfterLogin
                pendingActionAfterLogin = null

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoggedIn = true,
                        user = resp.user,
                        guestCartLines = emptyList(),
                        showAuthSheet = false,
                        authPromptReason = null,
                        snackbarMessage = "Chào ${resp.user.fullName}!"
                    )
                }
                bootstrapSessionData()
                if (resp.user.role == "CUSTOMER") {
                    callback?.invoke()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Login failed: ${e.message}")
                _uiState.update { it.copy(isLoading = false, errorMessage = "Đăng nhập thất bại: kiểm tra SĐT/mật khẩu") }
            }
        }
    }

    fun logout() {
        socketManager.disconnect()
        repo.session.clear()
        pendingActionAfterLogin = null
        _uiState.value = AppUiState(
            isLoggedIn = false,
            isLoading = false,
            apiBaseUrl = repo.session.baseUrl,
            themeMode = repo.session.themeMode,
            guestAddresses = repo.session.guestAddresses,
            savedContacts = repo.session.savedContacts,
            store = _uiState.value.store,
            menuCategories = _uiState.value.menuCategories,
            vouchers = _uiState.value.vouchers,
            storeReviews = _uiState.value.storeReviews,
            snackbarMessage = "Đã chuyển về chế độ Khách xem thực đơn"
        )
        loadPublicStorefront()
    }

    fun bootstrapSessionData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val profile = repo.getProfile()
                val store = repo.getDefaultStore()
                val menu = repo.fetchAndCacheMenu(store.id)
                val vouchers = repo.listVouchers(store.id, activeOnly = profile.role == "CUSTOMER")
                val reviews = repo.listStoreReviews(store.id)

                if (profile.role == "MERCHANT") {
                    val mOrders = repo.fetchMerchantOrders(store.id)
                    val mGroups = repo.getModifierGroups(store.id)
                    val analytics = repo.getMerchantAnalytics(store.id)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isLoggedIn = true,
                            user = profile,
                            store = store,
                            menuCategories = menu,
                            modifierGroups = mGroups,
                            vouchers = vouchers,
                            merchantOrders = mOrders,
                            storeReviews = reviews,
                            analytics = analytics
                        )
                    }
                } else {
                    val addresses = repo.listAddresses()
                    val cart = repo.fetchAndCacheCart(store.id)
                    val cOrders = repo.fetchCustomerOrders()
                    _uiState.update { state ->
                        val nextSelectedId = state.selectedAddressId
                            ?.takeIf { id -> addresses.any { it.id == id } }
                            ?: addresses.firstOrNull { it.isDefault }?.id
                            ?: addresses.firstOrNull()?.id
                        state.copy(
                            isLoading = false,
                            isLoggedIn = true,
                            user = profile,
                            store = store,
                            menuCategories = menu,
                            vouchers = vouchers,
                            addresses = addresses,
                            selectedAddressId = nextSelectedId,
                            cart = cart,
                            customerOrders = cOrders,
                            storeReviews = reviews
                        )
                    }
                }

                socketManager.connect(
                    baseUrl = repo.session.baseUrl,
                    role = profile.role,
                    userId = profile.id,
                    storeId = store.id
                ) { eventName, msg ->
                    Log.i(TAG, "Realtime event received: $eventName")
                    refreshSilent(msg)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Bootstrap failed: ${e.message}")
                if (!repo.session.isLoggedIn()) {
                    _uiState.update { it.copy(isLoading = false, isLoggedIn = false) }
                } else {
                    _uiState.update { it.copy(isLoading = false, errorMessage = "Không tải được dữ liệu: ${e.message}") }
                }
            }
        }
    }

    fun refreshSilent(bannerMessage: String? = null) {
        if (!_uiState.value.isLoggedIn) {
            loadPublicStorefront(bannerMessage)
            return
        }
        viewModelScope.launch {
            try {
                val user = _uiState.value.user ?: repo.getProfile()
                val store = repo.getDefaultStore()
                val menu = repo.fetchAndCacheMenu(store.id)
                val vouchers = repo.listVouchers(store.id, activeOnly = user.role == "CUSTOMER")
                val reviews = repo.listStoreReviews(store.id)

                if (user.role == "MERCHANT") {
                    val orders = repo.fetchMerchantOrders(store.id)
                    val groups = repo.getModifierGroups(store.id)
                    val analytics = repo.getMerchantAnalytics(store.id)
                    _uiState.update {
                        it.copy(
                            user = user,
                            store = store,
                            menuCategories = menu,
                            modifierGroups = groups,
                            vouchers = vouchers,
                            merchantOrders = orders,
                            storeReviews = reviews,
                            analytics = analytics,
                            snackbarMessage = bannerMessage ?: it.snackbarMessage
                        )
                    }
                } else {
                    val profile = repo.getProfile()
                    val cart = repo.fetchAndCacheCart(store.id)
                    val orders = repo.fetchCustomerOrders()
                    val addresses = repo.listAddresses()
                    _uiState.update {
                        it.copy(
                            user = profile,
                            store = store,
                            menuCategories = menu,
                            vouchers = vouchers,
                            cart = cart,
                            customerOrders = orders,
                            addresses = addresses,
                            storeReviews = reviews,
                            snackbarMessage = bannerMessage ?: it.snackbarMessage
                        )
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Refresh failed: ${e.message}")
            }
        }
    }

    // --- Xử lý Giỏ hàng & Luồng Khách hàng ---

    fun addToCart(menuItemId: String, optionIds: List<String>, note: String, quantity: Int = 1) {
        if (!_uiState.value.isLoggedIn) {
            addToGuestCart(menuItemId, optionIds, note, quantity)
            return
        }
        val storeId = _uiState.value.store?.id ?: return
        viewModelScope.launch {
            try {
                val cart = repo.addCartItem(
                    AddCartItemRequest(
                        storeId = storeId,
                        menuItemId = menuItemId,
                        selectedOptionIds = optionIds,
                        note = note.trim(),
                        quantity = quantity
                    )
                )
                _uiState.update {
                    it.copy(
                        cart = cart,
                        checkoutPreview = null,
                        snackbarMessage = "Đã thêm vào giỏ bánh!"
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Không thêm được món: ${e.message}") }
            }
        }
    }

    fun addBudgetComboToCart(items: List<MenuItemDto>) {
        if (items.isEmpty()) return
        fun defaultOptionsFor(item: MenuItemDto): List<String> =
            item.modifierGroups
                .filter { it.selectionType == "SINGLE" && it.isRequired }
                .mapNotNull { g -> g.options.firstOrNull { it.isAvailable }?.id }

        if (!_uiState.value.isLoggedIn) {
            items.forEach { item ->
                addToGuestCart(item.id, defaultOptionsFor(item), "", 1)
            }
            _uiState.update { it.copy(snackbarMessage = "Đã thêm ${items.size} món gợi ý theo ngân sách vào giỏ!") }
            return
        }

        val storeId = _uiState.value.store?.id ?: return
        viewModelScope.launch {
            try {
                var latestCart = _uiState.value.cart
                items.forEach { item ->
                    latestCart = repo.addCartItem(
                        AddCartItemRequest(
                            storeId = storeId,
                            menuItemId = item.id,
                            selectedOptionIds = defaultOptionsFor(item),
                            note = "",
                            quantity = 1
                        )
                    )
                }
                _uiState.update {
                    it.copy(
                        cart = latestCart,
                        checkoutPreview = null,
                        snackbarMessage = "Đã thêm ${items.size} món gợi ý theo ngân sách vào giỏ!"
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Không thêm được combo gợi ý: ${e.message}") }
            }
        }
    }

    private fun addToGuestCart(menuItemId: String, optionIds: List<String>, note: String, quantity: Int) {
        val item = _uiState.value.menuCategories.flatMap { it.items }.firstOrNull { it.id == menuItemId } ?: return
        val normalizedNote = note.trim()
        val configHash = CartConfigSignature.build(menuItemId, optionIds, normalizedNote)
        val selectedMods = item.modifierGroups.flatMap { g ->
            g.options.filter { it.id in optionIds }.map { opt ->
                SelectedModifierDto(
                    modifierGroupId = g.id,
                    modifierOptionId = opt.id,
                    groupName = g.name,
                    optionName = opt.name,
                    priceDelta = opt.priceDelta
                )
            }
        }
        val unitPrice = (item.basePrice + selectedMods.sumOf { it.priceDelta }).coerceAtLeast(0)

        val current = _uiState.value.guestCartLines.toMutableList()
        val idx = current.indexOfFirst { it.configHash == configHash }
        if (idx >= 0) {
            val existing = current[idx]
            val nextQty = existing.quantity + quantity
            current[idx] = existing.copy(quantity = nextQty, lineTotal = unitPrice * nextQty)
        } else {
            current.add(
                CartLineDto(
                    id = "guest-$configHash",
                    menuItemId = item.id,
                    configHash = configHash,
                    name = item.name,
                    imageUrl = item.imageUrl,
                    basePrice = item.basePrice,
                    quantity = quantity,
                    note = normalizedNote,
                    selectedOptionIds = optionIds,
                    selectedModifiers = selectedMods,
                    lineTotal = unitPrice * quantity,
                    isAvailable = item.isAvailable
                )
            )
        }
        viewModelScope.launch { repo.saveGuestCartToRoom(current) }
        _uiState.update {
            it.copy(
                guestCartLines = current,
                checkoutPreview = null,
                snackbarMessage = "Đã thêm ${item.name} vào giỏ!"
            )
        }
    }

    fun updateCartQty(cartItemId: String, quantity: Int) {
        if (!_uiState.value.isLoggedIn) {
            val updated = if (quantity <= 0) {
                _uiState.value.guestCartLines.filterNot { it.id == cartItemId }
            } else {
                _uiState.value.guestCartLines.map { line ->
                    if (line.id == cartItemId) {
                        val unit = if (line.quantity > 0) line.lineTotal / line.quantity else line.basePrice
                        line.copy(quantity = quantity, lineTotal = unit * quantity)
                    } else line
                }
            }
            viewModelScope.launch { repo.saveGuestCartToRoom(updated) }
            _uiState.update { it.copy(guestCartLines = updated, checkoutPreview = null) }
            return
        }
        viewModelScope.launch {
            try {
                val cart = repo.updateCartQty(cartItemId, quantity)
                _uiState.update { it.copy(cart = cart, checkoutPreview = null) }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun removeCartLine(cartItemId: String) {
        if (!_uiState.value.isLoggedIn) {
            val updated = _uiState.value.guestCartLines.filterNot { it.id == cartItemId }
            viewModelScope.launch { repo.saveGuestCartToRoom(updated) }
            _uiState.update { it.copy(guestCartLines = updated, checkoutPreview = null) }
            return
        }
        viewModelScope.launch {
            try {
                val cart = repo.removeCartItem(cartItemId)
                _uiState.update { it.copy(cart = cart, checkoutPreview = null) }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun saveAddress(
        editingId: String?,
        label: String,
        recipientName: String,
        recipientPhone: String,
        addressText: String,
        lat: Double,
        lng: Double,
        deliveryNote: String,
        isDefault: Boolean
    ) {
        if (addressText.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Vui lòng nhập địa chỉ giao bánh.") }
            return
        }
        val cleanLabel = label.ifBlank { "Vị trí giao bánh" }.trim()
        val cleanName = recipientName.ifBlank { _uiState.value.user?.fullName ?: "Khách ghé Mộc" }.trim()
        val cleanPhone = recipientPhone.ifBlank { _uiState.value.user?.phone ?: "0909000002" }.trim()

        if (!_uiState.value.isLoggedIn) {
            val current = _uiState.value.guestAddresses.toMutableList()
            val newId = editingId ?: "guest-${System.currentTimeMillis()}"
            val item = UserAddressDto(
                id = newId,
                label = cleanLabel,
                recipientName = cleanName,
                recipientPhone = cleanPhone,
                addressText = addressText.trim(),
                lat = lat,
                lng = lng,
                deliveryNote = deliveryNote.trim(),
                isDefault = isDefault || current.isEmpty()
            )
            val baseList = if (item.isDefault) current.map { it.copy(isDefault = false) } else current
            val updated = if (editingId != null && baseList.any { it.id == editingId }) {
                baseList.map { if (it.id == editingId) item else it }
            } else {
                listOf(item) + baseList
            }.sortedByDescending { it.isDefault }
            repo.session.guestAddresses = updated
            _uiState.update {
                it.copy(
                    guestAddresses = updated,
                    selectedAddressId = newId,
                    checkoutPreview = null,
                    snackbarMessage = if (editingId != null) "Đã cập nhật vị trí \"$cleanLabel\"" else "Đã thêm vị trí \"$cleanLabel\""
                )
            }
            return
        }

        viewModelScope.launch {
            try {
                val saved = if (editingId != null && !editingId.startsWith("guest-")) {
                    repo.updateAddress(
                        editingId,
                        UpdateAddressRequest(
                            label = cleanLabel,
                            recipientName = cleanName,
                            recipientPhone = cleanPhone,
                            addressText = addressText.trim(),
                            lat = lat,
                            lng = lng,
                            deliveryNote = deliveryNote.trim(),
                            isDefault = isDefault
                        )
                    )
                } else {
                    repo.createAddress(
                        CreateAddressRequest(
                            label = cleanLabel,
                            recipientName = cleanName,
                            recipientPhone = cleanPhone,
                            addressText = addressText.trim(),
                            lat = lat,
                            lng = lng,
                            deliveryNote = deliveryNote.trim(),
                            isDefault = isDefault
                        )
                    )
                }
                val all = repo.listAddresses()
                _uiState.update {
                    it.copy(
                        addresses = all,
                        selectedAddressId = saved.id,
                        checkoutPreview = null,
                        snackbarMessage = if (editingId != null) "Đã cập nhật vị trí \"${saved.label}\"" else "Đã lưu vị trí \"${saved.label}\""
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Lỗi lưu vị trí: ${e.message}") }
            }
        }
    }

    fun setDefaultAddress(addressId: String) {
        if (!_uiState.value.isLoggedIn) {
            val updated = _uiState.value.guestAddresses
                .map { it.copy(isDefault = it.id == addressId) }
                .sortedByDescending { it.isDefault }
            repo.session.guestAddresses = updated
            _uiState.update {
                it.copy(
                    guestAddresses = updated,
                    selectedAddressId = addressId,
                    checkoutPreview = null,
                    snackbarMessage = "Đã đặt làm vị trí giao mặc định"
                )
            }
            return
        }
        val target = _uiState.value.addresses.firstOrNull { it.id == addressId } ?: return
        viewModelScope.launch {
            try {
                repo.updateAddress(
                    addressId,
                    UpdateAddressRequest(
                        label = target.label,
                        recipientName = target.recipientName,
                        recipientPhone = target.recipientPhone,
                        addressText = target.addressText,
                        lat = target.lat,
                        lng = target.lng,
                        deliveryNote = target.deliveryNote,
                        isDefault = true
                    )
                )
                val all = repo.listAddresses()
                _uiState.update {
                    it.copy(
                        addresses = all,
                        selectedAddressId = addressId,
                        checkoutPreview = null,
                        snackbarMessage = "Đã đặt \"${target.label}\" làm mặc định"
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Lỗi đặt mặc định: ${e.message}") }
            }
        }
    }

    fun deleteAddress(addressId: String) {
        if (!_uiState.value.isLoggedIn) {
            val remaining = _uiState.value.guestAddresses.filterNot { it.id == addressId }
            val normalized = if (remaining.isNotEmpty() && remaining.none { it.isDefault }) {
                remaining.mapIndexed { idx, a -> a.copy(isDefault = idx == 0) }
            } else remaining
            repo.session.guestAddresses = normalized
            _uiState.update {
                it.copy(
                    guestAddresses = normalized,
                    selectedAddressId = if (it.selectedAddressId == addressId) normalized.firstOrNull()?.id else it.selectedAddressId,
                    checkoutPreview = null,
                    snackbarMessage = "Đã xóa vị trí khỏi danh sách"
                )
            }
            return
        }
        viewModelScope.launch {
            try {
                repo.deleteAddress(addressId)
                val all = repo.listAddresses()
                _uiState.update {
                    it.copy(
                        addresses = all,
                        selectedAddressId = if (it.selectedAddressId == addressId) all.firstOrNull()?.id else it.selectedAddressId,
                        checkoutPreview = null,
                        snackbarMessage = "Đã xóa địa chỉ đã lưu"
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Lỗi xóa địa chỉ: ${e.message}") }
            }
        }
    }

    fun createNewAddress(
        label: String,
        recipientName: String,
        recipientPhone: String,
        addressText: String,
        deliveryNote: String
    ) {
        saveAddress(
            editingId = null,
            label = label,
            recipientName = recipientName,
            recipientPhone = recipientPhone,
            addressText = addressText,
            lat = 10.7365,
            lng = 106.7042,
            deliveryNote = deliveryNote,
            isDefault = true
        )
    }

    fun setRecipientOverride(override: RecipientOverride) {
        if (override.enabled && (override.recipientName.isBlank() || override.recipientPhone.trim().length < 9)) {
            _uiState.update { it.copy(errorMessage = "Nhập tên và SĐT hợp lệ (tối thiểu 9 số) cho người nhận hộ.") }
            return
        }
        _uiState.update {
            it.copy(
                recipientOverride = override,
                snackbarMessage = if (override.enabled) "Đang đặt hộ cho ${override.recipientName} (${override.recipientPhone})"
                else "Đã quay về thông tin người nhận theo vị trí"
            )
        }
    }

    fun saveContact(
        editingId: String?,
        label: String,
        recipientName: String,
        phone: String,
        isOrderForOther: Boolean,
        isDefault: Boolean,
        applyToCurrentOrder: Boolean
    ) {
        val cleanPhone = phone.trim()
        if (cleanPhone.length < 9 || recipientName.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Vui lòng nhập đầy đủ họ tên và số điện thoại (>= 9 số).") }
            return
        }
        val newId = editingId ?: "contact-${System.currentTimeMillis()}"
        val entry = SavedContactDto(
            id = newId,
            label = label.ifBlank { if (isOrderForOther) "Đặt hộ người thân" else "SĐT liên hệ" }.trim(),
            recipientName = recipientName.trim(),
            phone = cleanPhone,
            isOrderForOther = isOrderForOther,
            isDefault = isDefault || _uiState.value.savedContacts.isEmpty()
        )
        val current = _uiState.value.savedContacts
        val baseList = if (entry.isDefault) current.map { it.copy(isDefault = false) } else current
        val updated = if (editingId != null && baseList.any { it.id == editingId }) {
            baseList.map { if (it.id == editingId) entry else it }
        } else {
            listOf(entry) + baseList
        }.sortedByDescending { it.isDefault }
        repo.session.savedContacts = updated
        _uiState.update {
            it.copy(
                savedContacts = updated,
                recipientOverride = if (applyToCurrentOrder) {
                    RecipientOverride(
                        enabled = true,
                        label = entry.label,
                        recipientName = entry.recipientName,
                        recipientPhone = entry.phone,
                        note = if (entry.isOrderForOther) "Đặt hộ cho ${entry.recipientName}" else ""
                    )
                } else it.recipientOverride,
                snackbarMessage = "Đã lưu SĐT ${entry.phone} (${entry.recipientName})"
            )
        }
    }

    fun setDefaultContact(contactId: String) {
        val updated = _uiState.value.savedContacts
            .map { it.copy(isDefault = it.id == contactId) }
            .sortedByDescending { it.isDefault }
        repo.session.savedContacts = updated
        _uiState.update { it.copy(savedContacts = updated, snackbarMessage = "Đã đặt làm SĐT mặc định") }
    }

    fun deleteContact(contactId: String) {
        val remaining = _uiState.value.savedContacts.filterNot { it.id == contactId }
        val normalized = if (remaining.isNotEmpty() && remaining.none { it.isDefault }) {
            remaining.mapIndexed { idx, c -> c.copy(isDefault = idx == 0) }
        } else remaining
        repo.session.savedContacts = normalized
        _uiState.update { it.copy(savedContacts = normalized, snackbarMessage = "Đã xóa SĐT khỏi danh bạ") }
    }

    fun previewCheckout(address: UserAddressDto, voucherCode: String?, fulfillmentMode: FulfillmentMode) {
        if (!_uiState.value.isLoggedIn) return
        val storeId = _uiState.value.store?.id ?: return
        viewModelScope.launch {
            try {
                val preview = repo.previewCheckout(
                    CheckoutPreviewRequest(
                        storeId = storeId,
                        fulfillmentType = fulfillmentMode.code,
                        dropoffAddress = address.addressText,
                        dropoffLat = address.lat,
                        dropoffLng = address.lng,
                        voucherCode = voucherCode?.takeIf { it.isNotBlank() },
                        providerCode = "SIMULATOR"
                    )
                )
                _uiState.update { it.copy(checkoutPreview = preview) }
            } catch (e: Exception) {
                Log.w(TAG, "Preview checkout skipped: ${e.message}")
            }
        }
    }

    fun placeOrder(
        address: UserAddressDto,
        voucherCode: String?,
        paymentMethod: String,
        fulfillmentMode: FulfillmentMode,
        customerNote: String,
        onSuccess: () -> Unit
    ) {
        if (!_uiState.value.isLoggedIn) {
            openAuthSheet("Đăng nhập 1 chạm để xác nhận đơn bánh của bạn")
            return
        }
        val state = _uiState.value
        val storeId = state.store?.id ?: return
        val combinedDeliveryNote = listOfNotNull(
            address.deliveryNote.takeIf { it.isNotBlank() },
            if (state.recipientOverride.enabled && state.recipientOverride.note.isNotBlank()) {
                "Đặt hộ: ${state.recipientOverride.note}"
            } else if (state.recipientOverride.enabled) {
                "Đơn đặt hộ cho ${state.effectiveRecipientName}"
            } else null
        ).joinToString(" • ")

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val order = repo.createOrder(
                    CreateOrderRequest(
                        storeId = storeId,
                        fulfillmentType = fulfillmentMode.code,
                        recipientName = state.effectiveRecipientName,
                        recipientPhone = state.effectiveRecipientPhone,
                        dropoffAddress = address.addressText,
                        dropoffLat = address.lat,
                        dropoffLng = address.lng,
                        deliveryNote = combinedDeliveryNote,
                        customerNote = customerNote,
                        scheduledAt = state.scheduledTimeSlot,
                        voucherCode = voucherCode?.takeIf { it.isNotBlank() },
                        paymentMethod = paymentMethod,
                        providerCode = "SIMULATOR"
                    )
                )
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        checkoutPreview = null,
                        scheduledTimeSlot = null,
                        snackbarMessage = if (order.deliveryAddressSnapshot?.scheduledAt != null) {
                            "Đã đặt lịch ${order.orderCode.shortTicketCode()} (${order.deliveryAddressSnapshot.scheduledAt})!"
                        } else {
                            "Đã gửi đơn ${order.orderCode.shortTicketCode()} vào bếp!"
                        }
                    )
                }
                refreshSilent()
                onSuccess()
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Đặt đơn thất bại: ${e.message}") }
            }
        }
    }

    fun reorderOldOrder(orderId: String, onNavigateToCheckout: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val res = repo.reorder(orderId)
                val skipNote = if (res.skippedItems.isNotEmpty()) {
                    " (Bỏ qua ${res.skippedItems.size} món tạm hết)"
                } else ""
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        cart = res.cart,
                        checkoutPreview = null,
                        snackbarMessage = "Đã thêm lại ${res.addedCount} món vào giỏ$skipNote"
                    )
                }
                onNavigateToCheckout()
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Không thể đặt lại đơn: ${e.message}") }
            }
        }
    }

    fun submitReview(orderId: String, rating: Int, comment: String) {
        viewModelScope.launch {
            try {
                repo.createReview(orderId, CreateReviewRequest(rating = rating, comment = comment))
                refreshSilent("Cảm ơn bạn đã đánh giá $rating sao!")
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Gửi đánh giá lỗi: ${e.message}") }
            }
        }
    }

    // --- Xử lý Bếp KDS & Luồng Chủ quán ---

    fun acceptOrder(orderId: String) {
        viewModelScope.launch {
            try {
                val updated = repo.acceptOrder(orderId)
                refreshSilent("Đã nhận đơn ${updated.orderCode.shortTicketCode()} vào bếp!")
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun rejectOrder(orderId: String, reason: String, disableItemIds: List<String>) {
        viewModelScope.launch {
            try {
                val updated = repo.rejectOrder(
                    orderId,
                    RejectOrderRequest(reason = reason, disableItemIds = disableItemIds)
                )
                val refundMsg = if (updated.paymentStatus == "REFUNDED") " • Đã hoàn tiền tự động!" else ""
                refreshSilent("Đã từ chối đơn ${updated.orderCode.shortTicketCode()}$refundMsg")
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun loadDispatchQuotes(order: OrderDto) {
        val store = _uiState.value.store ?: return
        val addr = order.deliveryAddressSnapshot
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingQuotes = true, providerQuotes = emptyList()) }
            try {
                val res = repo.compareDeliveryQuotes(
                    CompareQuotesRequest(
                        pickupLat = store.lat,
                        pickupLng = store.lng,
                        dropoffLat = addr?.lat ?: 10.732668,
                        dropoffLng = addr?.lng ?: 106.699769,
                        dropoffAddress = addr?.addressText ?: store.address
                    )
                )
                _uiState.update { it.copy(isLoadingQuotes = false, providerQuotes = res.providers) }
            } catch (e: Exception) {
                Log.w(TAG, "Compare quotes fallback: ${e.message}")
                _uiState.update {
                    it.copy(
                        isLoadingQuotes = false,
                        providerQuotes = listOf(
                            ProviderQuoteItemDto("SIMULATOR", addr?.distanceKm ?: 2.0, 14, order.shippingFee.coerceAtLeast(15000)),
                            ProviderQuoteItemDto("AHAMOVE", addr?.distanceKm ?: 2.0, 15, (order.shippingFee + 2000).coerceAtLeast(17000)),
                            ProviderQuoteItemDto("LALAMOVE", addr?.distanceKm ?: 2.0, 16, (order.shippingFee + 3000).coerceAtLeast(18000))
                        )
                    )
                }
            }
        }
    }

    fun callShipper(orderId: String, providerCode: String = "SIMULATOR") {
        viewModelScope.launch {
            try {
                val updated = repo.dispatchShipper(orderId, providerCode)
                refreshSilent("Đã gọi tài xế ($providerCode) cho đơn ${updated.orderCode.shortTicketCode()}!")
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Lỗi gọi tài xế: ${e.message}") }
            }
        }
    }

    fun completePickup(orderId: String) {
        viewModelScope.launch {
            try {
                val updated = repo.completePickupOrder(orderId)
                refreshSilent("Đã giao đơn ${updated.orderCode.shortTicketCode()} tại quầy!")
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Lỗi hoàn tất tại quầy: ${e.message}") }
            }
        }
    }

    fun updateStoreStatus(
        manualStatus: String,
        busyDurationMinutes: Int? = null,
        busyUntilEndOfDay: Boolean = false,
        busyReason: String? = null
    ) {
        val storeId = _uiState.value.store?.id ?: return
        viewModelScope.launch {
            try {
                val updated = repo.updateStoreStatus(
                    storeId,
                    UpdateStoreStatusRequest(
                        manualStatus = manualStatus,
                        busyDurationMinutes = busyDurationMinutes,
                        busyUntilEndOfDay = busyUntilEndOfDay,
                        busyReason = busyReason
                    )
                )
                _uiState.update {
                    it.copy(
                        store = updated,
                        snackbarMessage = "Trạng thái quán: ${updated.availability?.reason ?: manualStatus}"
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun saveWeeklyHours(openTime: String, closeTime: String) {
        val storeId = _uiState.value.store?.id ?: return
        viewModelScope.launch {
            try {
                val slots = (0..6).map { day ->
                    OperatingHourDto(dayOfWeek = day, openTime = openTime, closeTime = closeTime, isClosed = false)
                }
                val updated = repo.replaceOperatingHours(storeId, slots)
                _uiState.update { it.copy(store = updated, snackbarMessage = "Đã cập nhật giờ mở cửa ($openTime - $closeTime)") }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun addSpecialSchedule(date: String, isClosed: Boolean, reason: String) {
        val storeId = _uiState.value.store?.id ?: return
        viewModelScope.launch {
            try {
                val updated = repo.upsertSpecialSchedule(
                    storeId,
                    SpecialScheduleDto(
                        date = date,
                        isClosed = isClosed,
                        openTime = if (isClosed) null else "07:00",
                        closeTime = if (isClosed) null else "14:00",
                        reason = reason
                    )
                )
                _uiState.update { it.copy(store = updated, snackbarMessage = "Đã lưu lịch đặc biệt ngày $date") }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun toggleMenuItemStock(itemId: String, isAvailable: Boolean) {
        viewModelScope.launch {
            try {
                repo.toggleItemAvailability(itemId, isAvailable)
                refreshSilent(if (isAvailable) "Đã mở bán lại món" else "Đã báo tạm hết món")
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun toggleOptionStock(optionId: String, isAvailable: Boolean) {
        viewModelScope.launch {
            try {
                repo.toggleOptionAvailability(optionId, isAvailable)
                refreshSilent(if (isAvailable) "Đã mở lại nhân thêm" else "Đã báo tạm hết nhân")
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun createMenuItem(categoryId: String, name: String, price: Int, groupIds: List<String>) {
        val storeId = _uiState.value.store?.id ?: return
        viewModelScope.launch {
            try {
                repo.createMenuItem(
                    storeId,
                    CreateMenuItemRequest(
                        categoryId = categoryId,
                        name = name,
                        basePrice = price,
                        modifierGroupIds = groupIds
                    )
                )
                refreshSilent("Đã thêm \"$name\" vào thực đơn!")
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun createVoucher(code: String, title: String, type: String, value: Int, minOrder: Int, maxUsage: Int) {
        val storeId = _uiState.value.store?.id ?: return
        viewModelScope.launch {
            try {
                repo.createVoucher(
                    storeId,
                    CreateVoucherRequest(
                        code = code.uppercase(),
                        title = title,
                        discountType = type,
                        discountValue = value,
                        maxDiscountAmount = if (type == "PERCENT") 50000 else null,
                        minOrderValue = minOrder,
                        maxTotalUsage = maxUsage,
                        validFrom = "2026-01-01T00:00:00Z",
                        validTo = "2027-12-31T23:59:59Z"
                    )
                )
                refreshSilent("Đã tạo mã ưu đãi ${code.uppercase()}!")
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Lỗi tạo voucher: ${e.message}") }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        socketManager.disconnect()
    }
}
