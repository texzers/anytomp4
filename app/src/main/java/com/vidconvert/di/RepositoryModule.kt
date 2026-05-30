package com.vidconvert.di

import com.vidconvert.data.repository.ConversionRepositoryImpl
import com.vidconvert.domain.repository.ConversionRepository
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
    abstract fun bindConversionRepository(
        impl: ConversionRepositoryImpl
    ): ConversionRepository
}
