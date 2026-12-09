
package com.arconn.resturant.localdb.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.arconn.resturant.localdb.entity.ProductEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {

    // INSERT

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(product: ProductEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(products: List<ProductEntity>)

    // UPDATE

    @Update
    suspend fun update(product: ProductEntity)

    // DELETE

    @Delete
    suspend fun delete(product: ProductEntity)

    // GET PRODUCTS

    @Query("SELECT * FROM products")
    suspend fun getAllProductsOnce(): List<ProductEntity>

    @Query("SELECT * FROM products ORDER BY name ASC")
    fun getAllProducts(): Flow<List<ProductEntity>>

    @Query("""
        SELECT * FROM products
        WHERE categoryId = :categoryId
        AND isAvailable = 1
        ORDER BY sortOrder ASC
    """)
    fun getProductsByCategory(
        categoryId: Long
    ): Flow<List<ProductEntity>>

    @Query("""
        SELECT * FROM products
        WHERE isAvailable = 1
        ORDER BY sortOrder ASC, name ASC
    """)
    fun getAvailableProducts(): Flow<List<ProductEntity>>

    @Query("""
        SELECT * FROM products
        WHERE id = :productId
    """)
    suspend fun getProductById(
        productId: Long
    ): ProductEntity?

    @Query("""
        SELECT * FROM products
        WHERE name LIKE '%' || :query || '%'
        AND isAvailable = 1
    """)
    fun searchProducts(
        query: String
    ): Flow<List<ProductEntity>>

    @Query("SELECT COUNT(*) FROM products")
    suspend fun getProductCount(): Int

    // API SYNCHRONIZATION

    @Query("""
        SELECT * FROM products
        WHERE serverId = :serverId
        LIMIT 1
    """)
    suspend fun getProductByServerId(
        serverId: Long
    ): ProductEntity?

    @Query("""
        UPDATE products
        SET isAvailable = 0
    """)
    suspend fun markServerProductsUnavailable()
}
