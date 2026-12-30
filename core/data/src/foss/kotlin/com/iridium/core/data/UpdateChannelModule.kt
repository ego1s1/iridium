package com.iridium.core.data

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Update-check wiring for the `foss` flavor: GitHub releases are the update
 * channel, so the checker is allowed to probe.
 */
@Module
@InstallIn(SingletonComponent::class)
object UpdateChannelModule {

    @Provides
    @Singleton
    fun provideUpdateChannel(): UpdateChannel = UpdateChannel.GITHUB
}
