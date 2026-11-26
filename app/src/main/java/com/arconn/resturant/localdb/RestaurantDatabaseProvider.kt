package com.arconn.resturant.localdb


import android.content.Context
import androidx.room.Room

object RestaurantDatabaseProvider {

    @Volatile
    private var INSTANCE: RestaurantDatabase? = null

    fun getDatabase(context: Context): RestaurantDatabase {
        return INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                RestaurantDatabase::class.java,
                "restaurant_database"
            ).fallbackToDestructiveMigration(dropAllTables = true).build().also {
                INSTANCE = it
            }
        }
    }
}