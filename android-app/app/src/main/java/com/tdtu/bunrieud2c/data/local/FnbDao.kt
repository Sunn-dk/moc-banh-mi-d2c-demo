package com.tdtu.bunrieud2c.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Giao diện truy vấn Room (@Dao) sử dụng suspend function cho thao tác ghi và Flow để quan sát dữ liệu phản ứng. */
@Dao
interface FnbDao {
    @Query("SELECT * FROM cached_menu_items ORDER BY category_name, name")
    fun observeMenuItems(): Flow<List<CachedMenuItemEntity>>

    @Query("SELECT * FROM cached_menu_items")
    suspend fun getAllMenuItemsOnce(): List<CachedMenuItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMenuItems(items: List<CachedMenuItemEntity>)

    @Query("DELETE FROM cached_menu_items")
    suspend fun clearMenuItems()

    @Query("SELECT * FROM local_cart_lines")
    fun observeCartLines(): Flow<List<LocalCartLineEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCartLines(lines: List<LocalCartLineEntity>)

    @Query("DELETE FROM local_cart_lines")
    suspend fun clearCartLines()

    @Query("SELECT * FROM cached_orders ORDER BY updated_at DESC")
    fun observeOrders(): Flow<List<CachedOrderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOrders(orders: List<CachedOrderEntity>)

    @Query("SELECT * FROM cached_orders WHERE id = :orderId")
    suspend fun getOrderById(orderId: String): CachedOrderEntity?
}
