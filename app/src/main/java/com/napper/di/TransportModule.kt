package com.napper.di

import android.content.Context
import com.napper.transport.BleHidTransport
import com.napper.transport.TcpTransport
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object TransportModule {

    @Provides
    @Singleton
    fun provideTcpTransport(): TcpTransport = TcpTransport()

    @Provides
    @Singleton
    fun provideBleHidTransport(@ApplicationContext context: Context): BleHidTransport =
        BleHidTransport(context)
}
