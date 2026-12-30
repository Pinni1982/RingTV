package com.example.di

import android.content.Context
import coil.ImageLoader
import com.example.data.network.RingRepository
import com.example.data.security.SecureSessionStore
import com.example.data.storage.PreferencesRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    val sessionStore: SecureSessionStore = SecureSessionStore(appContext)
    val preferencesRepository: PreferencesRepository = PreferencesRepository(appContext, moshi)
    val ringRepository: RingRepository = RingRepository(okHttpClient, sessionStore)

    val imageLoader: ImageLoader = ImageLoader.Builder(appContext)
        .okHttpClient { ringRepository.createAuthenticatedImageOkHttpClient() }
        .crossfade(true)
        .build()
}
