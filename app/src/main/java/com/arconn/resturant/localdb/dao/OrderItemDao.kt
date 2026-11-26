package com.arconn.resturant.localdb.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.arconn.resturant.localdb.entity.FloorEntity
import com.arconn.resturant.localdb.entity.OrderItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface OrderItemDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: OrderItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<OrderItemEntity>)

    @Update
    suspend fun update(item: OrderItemEntity)

    @Delete
    suspend fun delete(item: OrderItemEntity)

//    @Query("SELECT * FROM order_items WHERE orderId = :orderId")
//    fun getItemsByOrder(orderId: Long): Flow<List<OrderItemEntity>>

    @Query("""
    SELECT * FROM order_items
    WHERE orderId = :orderId
    ORDER BY createdAt ASC
""")
    fun getItemsByOrder(orderId: Long): Flow<List<OrderItemEntity>>

    @Query("SELECT * FROM order_items WHERE id = :itemId")
    suspend fun getItemById(itemId: Long): OrderItemEntity?

    @Query("DELETE FROM order_items WHERE orderId = :orderId")
    suspend fun deleteItemsByOrder(orderId: Long)

    @Query("DELETE FROM order_items WHERE id = :itemId")
    suspend fun deleteItemById(itemId: Long)

    @Query("SELECT * FROM order_items WHERE orderId = :orderId ORDER BY id ASC")
    suspend fun getItemsByOrderOnce(
        orderId: Long
    ): List<OrderItemEntity>


}