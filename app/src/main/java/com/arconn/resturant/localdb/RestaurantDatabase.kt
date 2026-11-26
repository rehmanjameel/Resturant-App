package com.arconn.resturant.localdb

import androidx.room.Database
import androidx.room.RoomDatabase
import com.arconn.resturant.localdb.dao.AppSettingDao
import com.arconn.resturant.localdb.dao.CategoryDao
import com.arconn.resturant.localdb.dao.EmployeeDao
import com.arconn.resturant.localdb.dao.FloorDao
import com.arconn.resturant.localdb.dao.OrderDao
import com.arconn.resturant.localdb.dao.OrderItemDao
import com.arconn.resturant.localdb.dao.PaymentDao
import com.arconn.resturant.localdb.dao.ProductDao
import com.arconn.resturant.localdb.dao.RestaurantTableDao
import com.arconn.resturant.localdb.dao.SyncQueueDao
import com.arconn.resturant.localdb.entity.AppSettingEntity
import com.arconn.resturant.localdb.entity.CategoryEntity
import com.arconn.resturant.localdb.entity.EmployeeEntity
import com.arconn.resturant.localdb.entity.FloorEntity
import com.arconn.resturant.localdb.entity.OrderItemEntity
import com.arconn.resturant.localdb.entity.PaymentEntity
import com.arconn.resturant.localdb.entity.ProductEntity
import com.arconn.resturant.localdb.entity.RestaurantOrderEntity
import com.arconn.resturant.localdb.entity.RestaurantTableEntity
import com.arconn.resturant.localdb.entity.SyncQueueEntity

@Database(
    entities = [
        FloorEntity::class,
        RestaurantTableEntity::class,
        CategoryEntity::class,
        ProductEntity::class,
        EmployeeEntity::class,
        RestaurantOrderEntity::class,
        OrderItemEntity::class,
        PaymentEntity::class,
        AppSettingEntity::class,
        SyncQueueEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class RestaurantDatabase : RoomDatabase() {

    abstract fun floorDao(): FloorDao

    abstract fun restaurantTableDao(): RestaurantTableDao

    abstract fun categoryDao(): CategoryDao

    abstract fun productDao(): ProductDao

    abstract fun employeeDao(): EmployeeDao

    abstract fun orderDao(): OrderDao

    abstract fun orderItemDao(): OrderItemDao

    abstract fun paymentDao(): PaymentDao

    abstract fun appSettingDao(): AppSettingDao

    abstract fun syncQueueDao(): SyncQueueDao
}