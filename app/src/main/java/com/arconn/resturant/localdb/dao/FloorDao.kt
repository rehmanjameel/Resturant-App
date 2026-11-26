package com.arconn.resturant.localdb.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.arconn.resturant.localdb.entity.FloorEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FloorDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(floor: FloorEntity): Long

    @Update
    suspend fun update(floor: FloorEntity)

    @Delete
    suspend fun delete(floor: FloorEntity)

    @Query("SELECT * FROM floors ORDER BY sortOrder ASC")
    fun getAllFloors(): Flow<List<FloorEntity>>

    @Query("SELECT * FROM floors WHERE id = :floorId")
    suspend fun getFloorById(floorId: Long): FloorEntity?

    @Query("SELECT * FROM floors WHERE isActive = 1 ORDER BY sortOrder ASC")
    fun getActiveFloors(): Flow<List<FloorEntity>>

    @Query("SELECT COALESCE(MAX(sortOrder), 0) + 1 FROM floors")
    suspend fun getNextSortOrder(): Int

    @Query("SELECT COUNT(*) FROM floors")
    suspend fun getFloorCount(): Int

    @Query("SELECT * FROM floors ORDER BY sortOrder ASC")
    suspend fun getAllFloorsOnce(): List<FloorEntity>


}