package com.example.di

import com.example.data.repository.AuthRepositoryImpl
import com.example.data.repository.CategoryRepositoryImpl
import com.example.data.repository.ContactExchangeRepositoryImpl
import com.example.data.repository.ItemRepositoryImpl
import com.example.data.repository.NotificationRepositoryImpl
import com.example.data.repository.ProfileRepositoryImpl
import com.example.data.repository.RequestRepositoryImpl
import com.example.data.repository.SafetyRepositoryImpl
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.CategoryRepository
import com.example.domain.repository.ContactExchangeRepository
import com.example.domain.repository.ItemRepository
import com.example.domain.repository.NotificationRepository
import com.example.domain.repository.ProfileRepository
import com.example.domain.repository.RequestRepository
import com.example.domain.repository.SafetyRepository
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
    abstract fun bindProfileRepository(impl: ProfileRepositoryImpl): ProfileRepository

    @Binds
    @Singleton
    abstract fun bindCategoryRepository(impl: CategoryRepositoryImpl): CategoryRepository

    @Binds
    @Singleton
    abstract fun bindItemRepository(impl: ItemRepositoryImpl): ItemRepository

    @Binds
    @Singleton
    abstract fun bindRequestRepository(impl: RequestRepositoryImpl): RequestRepository

    @Binds
    @Singleton
    abstract fun bindContactExchangeRepository(impl: ContactExchangeRepositoryImpl): ContactExchangeRepository

    @Binds
    @Singleton
    abstract fun bindNotificationRepository(impl: NotificationRepositoryImpl): NotificationRepository

    @Binds
    @Singleton
    abstract fun bindSafetyRepository(impl: SafetyRepositoryImpl): SafetyRepository
}
