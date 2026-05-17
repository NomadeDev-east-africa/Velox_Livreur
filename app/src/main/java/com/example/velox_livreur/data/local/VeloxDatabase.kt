package com.example.velox_livreur.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.velox_livreur.data.local.dao.OrderDao
import com.example.velox_livreur.data.local.entity.OrderEntity

@Database(
    entities = [OrderEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class VeloxDatabase : RoomDatabase() {
    abstract fun orderDao(): OrderDao
}
