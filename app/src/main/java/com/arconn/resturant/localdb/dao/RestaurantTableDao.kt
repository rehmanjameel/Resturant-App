package com.arconn.resturant.localdb.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.arconn.resturant.localdb.entity.RestaurantTableEntity
import kotlinx.coroutines.flow.Flow


@Dao
interface RestaurantTableDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(table: RestaurantTableEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tables: List<RestaurantTableEntity>)

    @Update
    suspend fun update(table: RestaurantTableEntity)

    @Delete
    suspend fun delete(table: RestaurantTableEntity)

    @Query("SELECT * FROM restaurant_tables ORDER BY sortOrder ASC")
    fun getAllTables(): Flow<List<RestaurantTableEntity>>

    @Query("""
        SELECT * FROM restaurant_tables
        WHERE floorId = :floorId AND isActive = 1
        ORDER BY sortOrder ASC
    """)
    fun getTablesByFloor(floorId: Long): Flow<List<RestaurantTableEntity>>

    @Query("SELECT * FROM restaurant_tables WHERE id = :tableId")
    suspend fun getTableById(tableId: Long): RestaurantTableEntity?

    @Query("""
        SELECT * FROM restaurant_tables
        WHERE isActive = 1
        ORDER BY sortOrder ASC
    """)
    fun getActiveTables(): Flow<List<RestaurantTableEntity>>

    @Query("""
    SELECT COALESCE(MAX(sortOrder), 0) + 1
    FROM restaurant_tables
    WHERE floorId = :floorId
""")
    suspend fun getNextSortOrder(floorId: Long): Int

    @Query("""
    SELECT COUNT(*)
    FROM restaurant_tables
    WHERE floorId = :floorId AND isActive = 1
""")
    suspend fun getTableCountByFloor(floorId: Long): Int

}