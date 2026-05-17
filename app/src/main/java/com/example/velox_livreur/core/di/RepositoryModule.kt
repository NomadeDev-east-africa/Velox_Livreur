package com.example.velox_livreur.core.di

import com.example.velox_livreur.data.remote.AuthRepositoryImpl
import com.example.velox_livreur.data.remote.LivreurRepositoryImpl
import com.example.velox_livreur.data.remote.NotificationRepositoryImpl
import com.example.velox_livreur.data.remote.OrderRepositoryImpl
import com.example.velox_livreur.data.remote.StorageRepositoryImpl
import com.example.velox_livreur.domain.repository.AuthRepository
import com.example.velox_livreur.domain.repository.LivreurRepository
import com.example.velox_livreur.domain.repository.NotificationRepository
import com.example.velox_livreur.domain.repository.OrderRepository
import com.example.velox_livreur.domain.repository.StorageRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun bindLivreurRepository(impl: LivreurRepositoryImpl): LivreurRepository

    @Binds
    @Singleton
    abstract fun bindOrderRepository(impl: OrderRepositoryImpl): OrderRepository

    @Binds
    @Singleton
    abstract fun bindNotificationRepository(impl: NotificationRepositoryImpl): NotificationRepository

    @Binds
    @Singleton
    abstract fun bindStorageRepository(impl: StorageRepositoryImpl): StorageRepository
}
