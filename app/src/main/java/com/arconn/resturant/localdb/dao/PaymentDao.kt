package com.arconn.resturant.localdb.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.arconn.resturant.localdb.entity.FloorEntity
import com.arconn.resturant.localdb.entity.PaymentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PaymentDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(payment: PaymentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(payments: List<PaymentEntity>)

    @Update
    suspend fun update(payment: PaymentEntity)

    @Delete
    suspend fun delete(payment: PaymentEntity)

    @Query("SELECT * FROM payments WHERE orderId = :orderId ORDER BY paymentDate DESC")
    fun getPaymentsByOrder(orderId: Long): Flow<List<PaymentEntity>>

    @Query("""
        SELECT COALESCE(SUM(amount), 0)
        FROM payments
        WHERE orderId = :orderId
    """)
    suspend fun getTotalPaidAmount(orderId: Long): Double

    @Query("""
        SELECT * FROM payments
        WHERE syncStatus = 'PENDING'
        ORDER BY paymentDate ASC
    """)
    suspend fun getPendingPayments(): List<PaymentEntity>

    @Query("""
        UPDATE payments
        SET syncStatus = 'SYNCED',
            serverId = :serverId
        WHERE id = :paymentId
    """)
    suspend fun markPaymentSynced(
        paymentId: Long,
        serverId: Long
    )
}