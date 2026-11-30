package com.tdtu.bunrieud2c.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Lesson 9: Room @Entity lưu cache thực đơn offline để mở app hiển thị tức thì. */
@Entity(tableName = "cached_menu_items")
data class CachedMenuItemEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "category_id") val categoryId: String,
    @ColumnInfo(name = "category_name") val categoryName: String,
    val name: String,
    val description: String,
    @ColumnInfo(name = "base_price") val basePrice: Int,
    @ColumnInfo(name = "image_url") val imageUrl: String,
    @ColumnInfo(name = "is_available") val isAvailable: Boolean,
    @ColumnInfo(name = "modifiers_json") val modifiersJson: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)

/** Lesson 9: Lưu cache dòng giỏ hàng cục bộ tách biệt theo configHash. */
@Entity(tableName = "local_cart_lines")
data class LocalCartLineEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "menu_item_id") val menuItemId: String,
    @ColumnInfo(name = "config_hash") val configHash: String,
    val name: String,
    @ColumnInfo(name = "modifiers_summary") val modifiersSummary: String,
    val note: String,
    val quantity: Int,
    @ColumnInfo(name = "line_total") val lineTotal: Int,
    @ColumnInfo(name = "is_available") val isAvailable: Boolean
)

/** Lesson 9: Cache lịch sử đơn hàng phục vụ xem nhanh & WorkManager theo dõi nền. */
@Entity(tableName = "cached_orders")
data class CachedOrderEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "order_code") val orderCode: String,
    val status: String,
    @ColumnInfo(name = "final_total") val finalTotal: Int,
    @ColumnInfo(name = "driver_name") val driverName: String?,
    @ColumnInfo(name = "driver_phone") val driverPhone: String?,
    @ColumnInfo(name = "license_plate") val licensePlate: String?,
    @ColumnInfo(name = "is_sla_overdue") val isSlaOverdue: Boolean,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)
