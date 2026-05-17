package com.example.velox_livreur.core.di

import android.content.Context
import androidx.room.Room
import com.example.velox_livreur.data.local.VeloxDatabase
import com.example.velox_livreur.data.local.dao.OrderDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): VeloxDatabase =
        Room.databaseBuilder(context, VeloxDatabase::class.java, "velox_db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideOrderDao(db: VeloxDatabase): OrderDao = db.orderDao()
}
