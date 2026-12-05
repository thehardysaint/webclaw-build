package com.hardysaint.webclaw.di

import com.hardysaint.webclaw.data.provider.wikimedia.WikimediaProvider
import com.hardysaint.webclaw.data.repository.DefaultMediaRepository
import com.hardysaint.webclaw.domain.provider.MediaProvider
import com.hardysaint.webclaw.domain.repository.MediaRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.multibindings.IntoSet
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @IntoSet
    abstract fun bindWikimediaProvider(provider: WikimediaProvider): MediaProvider

    @Binds
    @Singleton
    abstract fun bindMediaRepository(repository: DefaultMediaRepository): MediaRepository
}
