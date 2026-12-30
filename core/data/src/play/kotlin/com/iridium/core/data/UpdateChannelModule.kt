package com.iridium.core.data

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Update-check wiring for the `play` flavor: updates come from the store,
 * so the GitHub checker short-circuits to UpToDate without network access.
 */
@Module
@InstallIn(SingletonComponent::class)
object UpdateChannelModule {

    @Provides
    @Singleton
    fun provideUpdateChannel(): UpdateChannel = UpdateChannel.PLAY
}
