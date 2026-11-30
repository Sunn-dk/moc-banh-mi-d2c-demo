package com.tdtu.bunrieud2c.data.repository

import android.util.Log
import com.squareup.moshi.Types
import com.tdtu.bunrieud2c.data.local.CachedMenuItemEntity
import com.tdtu.bunrieud2c.data.local.CachedOrderEntity
import com.tdtu.bunrieud2c.data.local.FnbDao
import com.tdtu.bunrieud2c.data.local.LocalCartLineEntity
import com.tdtu.bunrieud2c.data.local.SessionManager
import com.tdtu.bunrieud2c.data.remote.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Lesson 12: Repository Pattern (Single Source of Truth)
 * Trung gian giữa Room DAO (cache cục bộ nhanh) và Retrofit API (đồng bộ Microservices Backend).
 */
class FnbRepository(
    private val dao: FnbDao,
    val session: SessionManager
) {
    companion object {
        private const val TAG = "FnbRepository"
    }

    private var api: FnbApiService = ApiClient.create(session)
    private val modifierListAdapter = ApiClient.moshi.adapter<List<ModifierGroupDto>>(
        Types.newParameterizedType(List::class.java, ModifierGroupDto::class.java)
    )

    fun rebuildApiClient(newBaseUrl: String) {
        session.baseUrl = newBaseUrl
        api = ApiClient.create(session)
    }

    // --- Reactive Room streams (Lesson 9 & 12) ---
    val cachedMenuFlow: Flow<List<CachedMenuItemEntity>> = dao.observeMenuItems()
    val cachedCartFlow: Flow<List<LocalCartLineEntity>> = dao.observeCartLines()
    val cachedOrdersFlow: Flow<List<CachedOrderEntity>> = dao.observeOrders()

    suspend fun login(phone: String, password: String): AuthResponse = withContext(Dispatchers.IO) {
        val resp = api.login(LoginRequest(phone, password))
        session.saveSession(
            token = resp.accessToken,
            id = resp.user.id,
            role = resp.user.role,
            name = resp.user.fullName,
            storeId = resp.user.storeId
        )
        resp
    }

    suspend fun getProfile(): UserDto = withContext(Dispatchers.IO) { api.getProfile() }
    suspend fun listAddresses(): List<UserAddressDto> = withContext(Dispatchers.IO) { api.listAddresses() }
    suspend fun createAddress(req: CreateAddressRequest): UserAddressDto =
        withContext(Dispatchers.IO) { api.createAddress(req) }
    suspend fun updateAddress(id: String, req: UpdateAddressRequest): UserAddressDto =
        withContext(Dispatchers.IO) { api.updateAddress(id, req) }
    suspend fun deleteAddress(id: String): Map<String, Boolean> =
        withContext(Dispatchers.IO) { api.deleteAddress(id) }

    suspend fun getDefaultStore(): StoreDto = withContext(Dispatchers.IO) {
        val store = api.getDefaultStore()
        if (session.storeId.isNullOrBlank()) {
            session.storeId = store.id
        }
        store
    }

    suspend fun updateStoreStatus(storeId: String, req: UpdateStoreStatusRequest): StoreDto =
        withContext(Dispatchers.IO) { api.updateStoreStatus(storeId, req) }

    suspend fun replaceOperatingHours(storeId: String, slots: List<OperatingHourDto>): StoreDto =
        withContext(Dispatchers.IO) { api.replaceOperatingHours(storeId, ReplaceOperatingHoursRequest(slots)) }

    suspend fun upsertSpecialSchedule(storeId: String, dto: SpecialScheduleDto): StoreDto =
        withContext(Dispatchers.IO) { api.upsertSpecialSchedule(storeId, dto) }

    suspend fun deleteSpecialSchedule(storeId: String, scheduleId: String): StoreDto =
        withContext(Dispatchers.IO) { api.deleteSpecialSchedule(storeId, scheduleId) }

    /** Đồng bộ Thực đơn từ Catalog Service và ghi vào Room cache. */
    suspend fun fetchAndCacheMenu(storeId: String): List<MenuCategoryDto> = withContext(Dispatchers.IO) {
        val categories = api.getFullMenu(storeId)
        val entities = categories.flatMap { cat ->
            cat.items.map { item ->
                CachedMenuItemEntity(
                    id = item.id,
                    categoryId = cat.id,
                    categoryName = cat.name,
                    name = item.name,
                    description = item.description,
                    basePrice = item.basePrice,
                    imageUrl = item.imageUrl,
                    isAvailable = item.isAvailable,
                    modifiersJson = modifierListAdapter.toJson(item.modifierGroups)
                )
            }
        }
        dao.clearMenuItems()
        dao.upsertMenuItems(entities)
        Log.i(TAG, "Cached ${entities.size} menu items in Room")
        categories
    }

    suspend fun getModifierGroups(storeId: String): List<ModifierGroupDto> =
        withContext(Dispatchers.IO) { api.getModifierGroups(storeId) }

    suspend fun createMenuItem(storeId: String, req: CreateMenuItemRequest): MenuItemDto =
        withContext(Dispatchers.IO) { api.createMenuItem(storeId, req) }

    suspend fun toggleItemAvailability(itemId: String, isAvailable: Boolean): MenuItemDto =
        withContext(Dispatchers.IO) { api.toggleItemAvailability(itemId, AvailabilityToggleRequest(isAvailable)) }

    suspend fun toggleOptionAvailability(optionId: String, isAvailable: Boolean): ModifierOptionDto =
        withContext(Dispatchers.IO) { api.toggleOptionAvailability(optionId, AvailabilityToggleRequest(isAvailable)) }

    suspend fun listVouchers(storeId: String, activeOnly: Boolean = false): List<VoucherDto> =
        withContext(Dispatchers.IO) { api.listVouchers(storeId, activeOnly) }

    suspend fun createVoucher(storeId: String, req: CreateVoucherRequest): VoucherDto =
        withContext(Dispatchers.IO) { api.createVoucher(storeId, req) }

    suspend fun toggleVoucher(voucherId: String, isActive: Boolean): VoucherDto =
        withContext(Dispatchers.IO) { api.toggleVoucher(voucherId, mapOf("isActive" to isActive)) }

    suspend fun fetchAndCacheCart(storeId: String): CartResponseDto = withContext(Dispatchers.IO) {
        val cart = api.getCart(storeId)
        syncCartToRoom(cart)
        cart
    }

    suspend fun addCartItem(req: AddCartItemRequest): CartResponseDto = withContext(Dispatchers.IO) {
        val cart = api.addCartItem(req)
        syncCartToRoom(cart)
        cart
    }

    suspend fun updateCartQty(cartItemId: String, qty: Int): CartResponseDto = withContext(Dispatchers.IO) {
        val cart = api.updateCartQty(cartItemId, UpdateQtyRequest(qty))
        syncCartToRoom(cart)
        cart
    }

    suspend fun removeCartItem(cartItemId: String): CartResponseDto = withContext(Dispatchers.IO) {
        val cart = api.removeCartItem(cartItemId)
        syncCartToRoom(cart)
        cart
    }

    suspend fun reorder(orderId: String): ReorderResponseDto = withContext(Dispatchers.IO) {
        val resp = api.reorder(orderId)
        syncCartToRoom(resp.cart)
        resp
    }

    private suspend fun syncCartToRoom(cart: CartResponseDto) {
        dao.clearCartLines()
        dao.upsertCartLines(
            cart.items.map { line ->
                LocalCartLineEntity(
                    id = line.id,
                    menuItemId = line.menuItemId,
                    configHash = line.configHash,
                    name = line.name,
                    modifiersSummary = line.selectedModifiers.joinToString(", ") { it.optionName },
                    note = line.note,
                    quantity = line.quantity,
                    lineTotal = line.lineTotal,
                    isAvailable = line.isAvailable
                )
            }
        )
    }

    suspend fun previewCheckout(req: CheckoutPreviewRequest): CheckoutPreviewDto =
        withContext(Dispatchers.IO) { api.previewCheckout(req) }

    suspend fun createOrder(req: CreateOrderRequest): OrderDto = withContext(Dispatchers.IO) {
        val order = api.createOrder(req)
        dao.clearCartLines()
        cacheOrders(listOf(order))
        order
    }

    suspend fun fetchCustomerOrders(): List<OrderDto> = withContext(Dispatchers.IO) {
        val orders = api.listCustomerOrders()
        cacheOrders(orders)
        orders
    }

    suspend fun fetchMerchantOrders(storeId: String): List<OrderDto> = withContext(Dispatchers.IO) {
        val orders = api.listMerchantOrders(storeId)
        cacheOrders(orders)
        orders
    }

    suspend fun acceptOrder(orderId: String): OrderDto = withContext(Dispatchers.IO) { api.acceptOrder(orderId) }

    suspend fun rejectOrder(orderId: String, req: RejectOrderRequest): OrderDto =
        withContext(Dispatchers.IO) { api.rejectOrder(orderId, req) }

    suspend fun dispatchShipper(orderId: String, providerCode: String): OrderDto =
        withContext(Dispatchers.IO) { api.dispatchShipper(orderId, DispatchShipperRequest(providerCode)).order }

    suspend fun completePickupOrder(orderId: String): OrderDto =
        withContext(Dispatchers.IO) { api.completePickupOrder(orderId) }

    suspend fun compareDeliveryQuotes(req: CompareQuotesRequest): CompareQuotesResponseDto =
        withContext(Dispatchers.IO) { api.compareDeliveryQuotes(req) }

    suspend fun loadCachedMenuCategories(): List<MenuCategoryDto> = withContext(Dispatchers.IO) {
        val cached = dao.getAllMenuItemsOnce()
        cached.groupBy { it.categoryId to it.categoryName }
            .entries
            .mapIndexed { idx, (catKey, items) ->
                MenuCategoryDto(
                    id = catKey.first,
                    name = catKey.second,
                    sortOrder = idx,
                    items = items.map { e ->
                        val groups = runCatching { modifierListAdapter.fromJson(e.modifiersJson) }.getOrNull().orEmpty()
                        MenuItemDto(
                            id = e.id,
                            categoryId = e.categoryId,
                            name = e.name,
                            description = e.description,
                            basePrice = e.basePrice,
                            imageUrl = e.imageUrl,
                            isAvailable = e.isAvailable,
                            modifierGroups = groups
                        )
                    }
                )
            }
    }

    suspend fun saveGuestCartToRoom(lines: List<CartLineDto>) = withContext(Dispatchers.IO) {
        dao.clearCartLines()
        dao.upsertCartLines(
            lines.map { line ->
                LocalCartLineEntity(
                    id = line.id,
                    menuItemId = line.menuItemId,
                    configHash = line.configHash,
                    name = line.name,
                    modifiersSummary = line.selectedModifiers.joinToString(", ") { it.optionName },
                    note = line.note,
                    quantity = line.quantity,
                    lineTotal = line.lineTotal,
                    isAvailable = line.isAvailable
                )
            }
        )
    }

    suspend fun createReview(orderId: String, req: CreateReviewRequest): ReviewDto =
        withContext(Dispatchers.IO) { api.createReview(orderId, req) }

    suspend fun listStoreReviews(storeId: String): StoreReviewsResponseDto =
        withContext(Dispatchers.IO) { api.listStoreReviews(storeId) }

    suspend fun getMerchantAnalytics(storeId: String): MerchantAnalyticsDto =
        withContext(Dispatchers.IO) { api.getMerchantAnalytics(storeId) }

    private suspend fun cacheOrders(orders: List<OrderDto>) {
        dao.upsertOrders(
            orders.map {
                CachedOrderEntity(
                    id = it.id,
                    orderCode = it.orderCode,
                    status = it.status,
                    finalTotal = it.finalTotal,
                    driverName = it.driverSnapshot?.driverName,
                    driverPhone = it.driverSnapshot?.driverPhone,
                    licensePlate = it.driverSnapshot?.licensePlate,
                    isSlaOverdue = it.slaAlert?.isOverdue == true
                )
            }
        )
    }
}
