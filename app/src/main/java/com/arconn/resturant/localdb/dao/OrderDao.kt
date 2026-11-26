package com.arconn.resturant.localdb.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.arconn.resturant.localdb.entity.FloorEntity
import com.arconn.resturant.localdb.entity.RestaurantOrderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface OrderDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(order: RestaurantOrderEntity): Long

    @Update
    suspend fun update(order: RestaurantOrderEntity)

    @Delete
    suspend fun delete(order: RestaurantOrderEntity)

    @Query("SELECT * FROM orders ORDER BY createdAt DESC")
    fun getAllOrders(): Flow<List<RestaurantOrderEntity>>

    @Query("SELECT * FROM orders WHERE id = :orderId")
    suspend fun getOrderById(orderId: Long): RestaurantOrderEntity?

    @Query("""
        SELECT * FROM orders
        WHERE tableId = :tableId
        AND orderStatus NOT IN ('COMPLETED', 'CANCELLED')
        ORDER BY createdAt DESC
    """)
    fun getActiveOrdersByTable(
        tableId: Long
    ): Flow<List<RestaurantOrderEntity>>

    @Query("""
        SELECT * FROM orders
        WHERE orderStatus = :status
        ORDER BY createdAt DESC
    """)
    fun getOrdersByStatus(
        status: String
    ): Flow<List<RestaurantOrderEntity>>

    @Query("""
        SELECT * FROM orders
        WHERE syncStatus = 'PENDING'
        ORDER BY createdAt ASC
    """)
    suspend fun getPendingSyncOrders(): List<RestaurantOrderEntity>

    @Query("""
        UPDATE orders
        SET syncStatus = 'SYNCED',
            serverId = :serverId
        WHERE id = :orderId
    """)
    suspend fun markOrderSynced(
        orderId: Long,
        serverId: Long
    )

    @Query("""
        UPDATE orders
        SET orderStatus = :status,
            updatedAt = :updatedAt
        WHERE id = :orderId
    """)
    suspend fun updateOrderStatus(
        orderId: Long,
        status: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("SELECT COUNT(*) FROM orders WHERE tableId = :tableId AND orderStatus NOT IN ('COMPLETED', 'CANCELLED')")
    fun getActiveOrderCount(tableId: Long): Flow<Int>

    @Query("""
    SELECT * FROM orders
    WHERE tableId = :tableId
    AND orderStatus NOT IN ('COMPLETED', 'CANCELLED')
    ORDER BY createdAt DESC
    LIMIT 1
""")
    suspend fun findActiveOrderByTable(
        tableId: Long
    ): RestaurantOrderEntity?


}