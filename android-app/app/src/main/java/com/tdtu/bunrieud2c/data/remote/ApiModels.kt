package com.tdtu.bunrieud2c.data.remote

import com.squareup.moshi.JsonClass

/** Tập hợp các lớp DTO ánh xạ dữ liệu JSON giữa Android Client và API Gateway thông qua Moshi KSP. */

@JsonClass(generateAdapter = true)
data class LoginRequest(val phone: String, val password: String)

@JsonClass(generateAdapter = true)
data class AuthResponse(
    val accessToken: String,
    val user: UserDto
)

@JsonClass(generateAdapter = true)
data class UserDto(
    val id: String,
    val phone: String,
    val email: String? = null,
    val fullName: String,
    val role: String,
    val walletBalance: Int = 0,
    val storeId: String? = null,
    val addresses: List<UserAddressDto>? = null
)

@JsonClass(generateAdapter = true)
data class UserAddressDto(
    val id: String,
    val label: String,
    val recipientName: String,
    val recipientPhone: String,
    val addressText: String,
    val lat: Double,
    val lng: Double,
    val deliveryNote: String = "",
    val isDefault: Boolean = false
)

@JsonClass(generateAdapter = true)
data class CreateAddressRequest(
    val label: String,
    val recipientName: String,
    val recipientPhone: String,
    val addressText: String,
    val lat: Double,
    val lng: Double,
    val deliveryNote: String = "",
    val isDefault: Boolean = true
)

@JsonClass(generateAdapter = true)
data class UpdateAddressRequest(
    val label: String,
    val recipientName: String,
    val recipientPhone: String,
    val addressText: String,
    val lat: Double,
    val lng: Double,
    val deliveryNote: String = "",
    val isDefault: Boolean = false
)

@JsonClass(generateAdapter = true)
data class SavedContactDto(
    val id: String,
    val label: String,
    val recipientName: String,
    val phone: String,
    val isOrderForOther: Boolean = false,
    val isDefault: Boolean = false
)

data class RecipientOverride(
    val enabled: Boolean = false,
    val label: String = "Đặt hộ",
    val recipientName: String = "",
    val recipientPhone: String = "",
    val note: String = ""
)

@JsonClass(generateAdapter = true)
data class StoreAvailabilityDto(
    val isOpen: Boolean,
    val effectiveStatus: String,
    val reason: String,
    val reopenAt: String? = null,
    val busyRemainingMinutes: Int? = null
)

@JsonClass(generateAdapter = true)
data class OperatingHourDto(
    val id: String? = null,
    val dayOfWeek: Int,
    val openTime: String,
    val closeTime: String,
    val isClosed: Boolean = false
)

@JsonClass(generateAdapter = true)
data class SpecialScheduleDto(
    val id: String? = null,
    val date: String,
    val isClosed: Boolean,
    val openTime: String? = null,
    val closeTime: String? = null,
    val reason: String = ""
)

@JsonClass(generateAdapter = true)
data class StoreDto(
    val id: String,
    val name: String,
    val description: String = "",
    val phone: String,
    val address: String,
    val lat: Double,
    val lng: Double,
    val manualStatus: String = "OPEN",
    val busyUntil: String? = null,
    val busyReason: String? = null,
    val operatingHours: List<OperatingHourDto> = emptyList(),
    val specialSchedules: List<SpecialScheduleDto> = emptyList(),
    val availability: StoreAvailabilityDto? = null
)

@JsonClass(generateAdapter = true)
data class UpdateStoreStatusRequest(
    val manualStatus: String,
    val busyDurationMinutes: Int? = null,
    val busyUntilEndOfDay: Boolean? = null,
    val busyReason: String? = null
)

@JsonClass(generateAdapter = true)
data class ReplaceOperatingHoursRequest(val slots: List<OperatingHourDto>)

@JsonClass(generateAdapter = true)
data class ModifierOptionDto(
    val id: String,
    val name: String,
    val priceDelta: Int = 0,
    val isAvailable: Boolean = true
)

@JsonClass(generateAdapter = true)
data class ModifierGroupDto(
    val id: String,
    val name: String,
    val selectionType: String, // SINGLE | MULTIPLE
    val isRequired: Boolean = false,
    val minSelect: Int = 0,
    val maxSelect: Int = 1,
    val options: List<ModifierOptionDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class MenuItemDto(
    val id: String,
    val categoryId: String,
    val name: String,
    val description: String = "",
    val basePrice: Int,
    val imageUrl: String = "",
    val isAvailable: Boolean = true,
    val modifierGroups: List<ModifierGroupDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class MenuCategoryDto(
    val id: String,
    val name: String,
    val sortOrder: Int = 0,
    val items: List<MenuItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CreateMenuItemRequest(
    val categoryId: String,
    val name: String,
    val description: String = "",
    val basePrice: Int,
    val modifierGroupIds: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AvailabilityToggleRequest(val isAvailable: Boolean)

@JsonClass(generateAdapter = true)
data class VoucherDto(
    val id: String,
    val code: String,
    val title: String,
    val description: String = "",
    val discountType: String, // PERCENT | FIXED
    val discountValue: Int,
    val maxDiscountAmount: Int? = null,
    val minOrderValue: Int = 0,
    val maxTotalUsage: Int,
    val usedCount: Int = 0,
    val validFrom: String,
    val validTo: String,
    val isActive: Boolean = true
)

@JsonClass(generateAdapter = true)
data class CreateVoucherRequest(
    val code: String,
    val title: String,
    val description: String = "",
    val discountType: String,
    val discountValue: Int,
    val maxDiscountAmount: Int? = null,
    val minOrderValue: Int = 0,
    val maxTotalUsage: Int = 50,
    val maxUsagePerUser: Int = 2,
    val validFrom: String,
    val validTo: String
)

@JsonClass(generateAdapter = true)
data class SelectedModifierDto(
    val modifierGroupId: String,
    val modifierOptionId: String,
    val groupName: String = "",
    val optionName: String = "",
    val priceDelta: Int = 0
)

@JsonClass(generateAdapter = true)
data class CartLineDto(
    val id: String,
    val menuItemId: String,
    val configHash: String,
    val name: String,
    val imageUrl: String = "",
    val basePrice: Int = 0,
    val quantity: Int = 1,
    val note: String = "",
    val selectedOptionIds: List<String> = emptyList(),
    val selectedModifiers: List<SelectedModifierDto> = emptyList(),
    val lineTotal: Int = 0,
    val isAvailable: Boolean = true,
    val unavailableReason: String? = null
)

@JsonClass(generateAdapter = true)
data class CartResponseDto(
    val storeId: String,
    val items: List<CartLineDto> = emptyList(),
    val totalQuantity: Int = 0,
    val itemsSubtotal: Int = 0
)

@JsonClass(generateAdapter = true)
data class AddCartItemRequest(
    val storeId: String,
    val menuItemId: String,
    val selectedOptionIds: List<String> = emptyList(),
    val note: String = "",
    val quantity: Int = 1
)

@JsonClass(generateAdapter = true)
data class UpdateQtyRequest(val quantity: Int)

@JsonClass(generateAdapter = true)
data class DeliveryQuoteDto(
    val id: String? = null,
    val providerCode: String,
    val distanceKm: Double,
    val estimatedDurationMin: Int,
    val shippingFee: Int,
    val expiresAt: String? = null
)

@JsonClass(generateAdapter = true)
data class CheckoutPreviewRequest(
    val storeId: String,
    val fulfillmentType: String = "DELIVERY",
    val dropoffAddress: String,
    val dropoffLat: Double,
    val dropoffLng: Double,
    val voucherCode: String? = null,
    val providerCode: String = "SIMULATOR"
)

@JsonClass(generateAdapter = true)
data class CheckoutPreviewDto(
    val storeAvailability: StoreAvailabilityDto? = null,
    val itemsSubtotal: Int,
    val discountAmount: Int,
    val shippingFee: Int,
    val finalTotal: Int,
    val voucherApplied: Boolean = false,
    val voucherCode: String? = null,
    val voucherError: String? = null,
    val quote: DeliveryQuoteDto
)

@JsonClass(generateAdapter = true)
data class CreateOrderRequest(
    val storeId: String,
    val fulfillmentType: String = "DELIVERY",
    val recipientName: String,
    val recipientPhone: String,
    val dropoffAddress: String,
    val dropoffLat: Double,
    val dropoffLng: Double,
    val deliveryNote: String = "",
    val customerNote: String = "",
    val scheduledAt: String? = null,
    val voucherCode: String? = null,
    val paymentMethod: String = "COD",
    val providerCode: String = "SIMULATOR"
)

@JsonClass(generateAdapter = true)
data class CompareQuotesRequest(
    val pickupLat: Double,
    val pickupLng: Double,
    val dropoffLat: Double,
    val dropoffLng: Double,
    val dropoffAddress: String
)

@JsonClass(generateAdapter = true)
data class ProviderQuoteItemDto(
    val providerCode: String,
    val distanceKm: Double,
    val estimatedDurationMin: Int,
    val shippingFee: Int
)

@JsonClass(generateAdapter = true)
data class CompareQuotesResponseDto(
    val providers: List<ProviderQuoteItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class DriverSnapshotDto(
    val driverName: String? = null,
    val driverPhone: String? = null,
    val licensePlate: String? = null,
    val providerCode: String? = null,
    val trackingUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class AddressSnapshotDto(
    val fulfillmentType: String? = null,
    val recipientName: String? = null,
    val recipientPhone: String? = null,
    val addressText: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    val deliveryNote: String? = null,
    val scheduledAt: String? = null,
    val distanceKm: Double? = null
)

@JsonClass(generateAdapter = true)
data class OrderItemModifierDto(
    val id: String,
    val groupNameSnapshot: String,
    val optionNameSnapshot: String,
    val priceDeltaSnapshot: Int = 0
)

@JsonClass(generateAdapter = true)
data class OrderItemDto(
    val id: String,
    val menuItemId: String,
    val itemNameSnapshot: String,
    val basePriceSnapshot: Int,
    val quantity: Int,
    val note: String = "",
    val hasSpecialNote: Boolean = false,
    val isAllergyAlert: Boolean = false,
    val lineTotal: Int,
    val modifiers: List<OrderItemModifierDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SlaAlertDto(
    val isOverdue: Boolean = false,
    val elapsedMinutes: Int = 0,
    val warningMessage: String? = null
)

@JsonClass(generateAdapter = true)
data class RefundDto(
    val id: String,
    val amount: Int,
    val reason: String,
    val status: String
)

@JsonClass(generateAdapter = true)
data class ReviewDto(
    val id: String,
    val orderId: String,
    val customerName: String = "",
    val rating: Int,
    val comment: String = "",
    val merchantReply: String? = null,
    val createdAt: String? = null
)

@JsonClass(generateAdapter = true)
data class OrderDto(
    val id: String,
    val orderCode: String,
    val customerId: String,
    val customerNameSnapshot: String = "",
    val customerPhoneSnapshot: String = "",
    val storeId: String,
    val storeNameSnapshot: String = "",
    val status: String,
    val itemsSubtotal: Int,
    val discountAmount: Int = 0,
    val shippingFee: Int,
    val finalTotal: Int,
    val codAmount: Int = 0,
    val voucherCode: String? = null,
    val paymentMethod: String = "COD",
    val paymentStatus: String = "UNPAID",
    val deliveryAddressSnapshot: AddressSnapshotDto? = null,
    val customerNote: String = "",
    val rejectReason: String? = null,
    val driverSnapshot: DriverSnapshotDto? = null,
    val items: List<OrderItemDto> = emptyList(),
    val refunds: List<RefundDto> = emptyList(),
    val review: ReviewDto? = null,
    val slaAlert: SlaAlertDto? = null,
    val createdAt: String? = null
)

@JsonClass(generateAdapter = true)
data class RejectOrderRequest(
    val reason: String,
    val disableItemIds: List<String> = emptyList(),
    val disableOptionIds: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class DispatchShipperRequest(val providerCode: String = "SIMULATOR")

@JsonClass(generateAdapter = true)
data class DispatchResponseDto(val order: OrderDto)

@JsonClass(generateAdapter = true)
data class ReorderSkippedDto(val itemName: String, val reason: String)

@JsonClass(generateAdapter = true)
data class ReorderResponseDto(
    val addedCount: Int,
    val skippedItems: List<ReorderSkippedDto> = emptyList(),
    val cart: CartResponseDto
)

@JsonClass(generateAdapter = true)
data class CreateReviewRequest(
    val rating: Int,
    val comment: String = "",
    val quickTags: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class StoreReviewsResponseDto(
    val averageRating: Double = 5.0,
    val totalReviews: Int = 0,
    val reviews: List<ReviewDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class MerchantAnalyticsDto(
    val todayRevenue: Int = 0,
    val totalRevenue: Int = 0,
    val totalOrders: Int = 0,
    val deliveredOrders: Int = 0,
    val activeOrders: Int = 0,
    val rejectedOrders: Int = 0,
    val averageRating: Double = 5.0,
    val totalReviews: Int = 0
)
