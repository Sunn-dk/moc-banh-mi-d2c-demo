package com.tdtu.bunrieud2c.data.remote

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** Giao diện Retrofit định nghĩa các endpoint REST qua API Gateway (Port 3000) sử dụng Coroutines. */
interface FnbApiService {
    // --- Auth & Addresses ---
    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequest): AuthResponse

    @GET("api/auth/me")
    suspend fun getProfile(): UserDto

    @GET("api/auth/addresses")
    suspend fun listAddresses(): List<UserAddressDto>

    @POST("api/auth/addresses")
    suspend fun createAddress(@Body request: CreateAddressRequest): UserAddressDto

    @PATCH("api/auth/addresses/{id}")
    suspend fun updateAddress(
        @Path("id") id: String,
        @Body request: UpdateAddressRequest
    ): UserAddressDto

    @DELETE("api/auth/addresses/{id}")
    suspend fun deleteAddress(@Path("id") id: String): Map<String, Boolean>

    // --- Store & Schedule ---
    @GET("api/stores/default")
    suspend fun getDefaultStore(): StoreDto

    @GET("api/stores/{storeId}")
    suspend fun getStore(@Path("storeId") storeId: String): StoreDto

    @PATCH("api/stores/{storeId}/status")
    suspend fun updateStoreStatus(
        @Path("storeId") storeId: String,
        @Body request: UpdateStoreStatusRequest
    ): StoreDto

    @PUT("api/stores/{storeId}/operating-hours")
    suspend fun replaceOperatingHours(
        @Path("storeId") storeId: String,
        @Body request: ReplaceOperatingHoursRequest
    ): StoreDto

    @POST("api/stores/{storeId}/special-schedules")
    suspend fun upsertSpecialSchedule(
        @Path("storeId") storeId: String,
        @Body request: SpecialScheduleDto
    ): StoreDto

    @DELETE("api/stores/{storeId}/special-schedules/{scheduleId}")
    suspend fun deleteSpecialSchedule(
        @Path("storeId") storeId: String,
        @Path("scheduleId") scheduleId: String
    ): StoreDto

    // --- Menu & Inventory ---
    @GET("api/menu/stores/{storeId}")
    suspend fun getFullMenu(@Path("storeId") storeId: String): List<MenuCategoryDto>

    @GET("api/menu/stores/{storeId}/modifier-groups")
    suspend fun getModifierGroups(@Path("storeId") storeId: String): List<ModifierGroupDto>

    @POST("api/menu/stores/{storeId}/items")
    suspend fun createMenuItem(
        @Path("storeId") storeId: String,
        @Body request: CreateMenuItemRequest
    ): MenuItemDto

    @PATCH("api/menu/items/{itemId}/availability")
    suspend fun toggleItemAvailability(
        @Path("itemId") itemId: String,
        @Body request: AvailabilityToggleRequest
    ): MenuItemDto

    @PATCH("api/menu/modifier-options/{optionId}/availability")
    suspend fun toggleOptionAvailability(
        @Path("optionId") optionId: String,
        @Body request: AvailabilityToggleRequest
    ): ModifierOptionDto

    // --- Vouchers ---
    @GET("api/vouchers/stores/{storeId}")
    suspend fun listVouchers(
        @Path("storeId") storeId: String,
        @Query("activeOnly") activeOnly: Boolean = false
    ): List<VoucherDto>

    @POST("api/vouchers/stores/{storeId}")
    suspend fun createVoucher(
        @Path("storeId") storeId: String,
        @Body request: CreateVoucherRequest
    ): VoucherDto

    @PATCH("api/vouchers/{voucherId}/status")
    suspend fun toggleVoucher(
        @Path("voucherId") voucherId: String,
        @Body request: Map<String, Boolean>
    ): VoucherDto

    // --- Smart Cart & Reorder ---
    @GET("api/cart")
    suspend fun getCart(@Query("storeId") storeId: String): CartResponseDto

    @POST("api/cart/items")
    suspend fun addCartItem(@Body request: AddCartItemRequest): CartResponseDto

    @PATCH("api/cart/items/{cartItemId}")
    suspend fun updateCartQty(
        @Path("cartItemId") cartItemId: String,
        @Body request: UpdateQtyRequest
    ): CartResponseDto

    @DELETE("api/cart/items/{cartItemId}")
    suspend fun removeCartItem(@Path("cartItemId") cartItemId: String): CartResponseDto

    @POST("api/cart/reorder/{orderId}")
    suspend fun reorder(@Path("orderId") orderId: String): ReorderResponseDto

    // --- Orders, KDS & Delivery Dispatch ---
    @POST("api/orders/preview")
    suspend fun previewCheckout(@Body request: CheckoutPreviewRequest): CheckoutPreviewDto

    @POST("api/orders")
    suspend fun createOrder(@Body request: CreateOrderRequest): OrderDto

    @GET("api/orders/my-history")
    suspend fun listCustomerOrders(): List<OrderDto>

    @GET("api/orders/merchant/stores/{storeId}")
    suspend fun listMerchantOrders(@Path("storeId") storeId: String): List<OrderDto>

    @POST("api/orders/{orderId}/accept")
    suspend fun acceptOrder(@Path("orderId") orderId: String): OrderDto

    @POST("api/orders/{orderId}/reject")
    suspend fun rejectOrder(
        @Path("orderId") orderId: String,
        @Body request: RejectOrderRequest
    ): OrderDto

    @POST("api/orders/{orderId}/dispatch")
    suspend fun dispatchShipper(
        @Path("orderId") orderId: String,
        @Body request: DispatchShipperRequest
    ): DispatchResponseDto

    @POST("api/orders/{orderId}/complete-pickup")
    suspend fun completePickupOrder(@Path("orderId") orderId: String): OrderDto

    @POST("api/delivery/compare-quotes")
    suspend fun compareDeliveryQuotes(@Body request: CompareQuotesRequest): CompareQuotesResponseDto

    // --- Reviews & Analytics ---
    @POST("api/reviews/orders/{orderId}")
    suspend fun createReview(
        @Path("orderId") orderId: String,
        @Body request: CreateReviewRequest
    ): ReviewDto

    @GET("api/reviews/stores/{storeId}")
    suspend fun listStoreReviews(@Path("storeId") storeId: String): StoreReviewsResponseDto

    @GET("api/reviews/stores/{storeId}/analytics")
    suspend fun getMerchantAnalytics(@Path("storeId") storeId: String): MerchantAnalyticsDto
}
