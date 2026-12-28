package com.example.di

import android.content.Context
import android.util.Log
import coil3.ImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.example.core.EnvironmentConfig
import com.example.data.auth.FirebaseAuthIdTokenProvider
import com.example.data.auth.FirebaseIdTokenProvider
import com.example.data.media.ImageCompressor
import com.example.data.media.ListingStorageDataSource
import com.example.data.media.SupabaseCredentialScopeNetworkInterceptor
import com.example.data.media.SupabaseListingStorageDataSource
import com.example.data.media.SupabaseStorageAuthInterceptor
import com.example.data.media.SupabaseStorageConfig
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class SupabaseStorageHttpClient

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class CoilImageHttpClient

@Module
@InstallIn(SingletonComponent::class)
object StorageProvideModule {

    private const val TAG = "StorageModule"

    @Provides
    @Singleton
    fun provideSupabaseStorageConfig(): SupabaseStorageConfig? {
        val resolved = EnvironmentConfig.resolveSupabaseConfig()
        if (resolved == null) {
            Log.w(
                TAG,
                "SUPABASE_URL or SUPABASE_PUBLISHABLE_KEY is not configured (debug build). Set both in AI Studio Secrets for private photo storage."
            )
        }
        return resolved
    }

    /**
     * Dedicated OkHttpClient for Supabase Storage REST uploads/deletes/lists.
     * Redirects are disabled so credentials cannot follow cross-host redirects, and no HTTP
     * logging interceptor is attached so tokens and keys can never be written to Logcat.
     */
    @Provides
    @Singleton
    @SupabaseStorageHttpClient
    fun provideSupabaseStorageHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    /**
     * Dedicated OkHttpClient for Coil 3 image loading.
     * Attaches Firebase JWT + Supabase publishable key strictly to the configured Supabase
     * authenticated storage path; Google avatars and other hosts pass through unauthenticated.
     */
    @Provides
    @Singleton
    @CoilImageHttpClient
    fun provideCoilImageHttpClient(
        config: SupabaseStorageConfig?,
        tokenProvider: FirebaseIdTokenProvider,
    ): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(SupabaseStorageAuthInterceptor(config = config, tokenProvider = tokenProvider))
        .addNetworkInterceptor(SupabaseCredentialScopeNetworkInterceptor(config = config))
        .build()

    @Provides
    @Singleton
    fun provideCoilImageLoader(
        @ApplicationContext context: Context,
        @CoilImageHttpClient coilOkHttpClient: OkHttpClient,
    ): ImageLoader = ImageLoader.Builder(context)
        .components {
            add(OkHttpNetworkFetcherFactory(callFactory = { coilOkHttpClient }))
        }
        .build()

    @Provides
    @Singleton
    fun provideSupabaseListingStorageDataSource(
        config: SupabaseStorageConfig?,
        @SupabaseStorageHttpClient httpClient: OkHttpClient,
        tokenProvider: FirebaseIdTokenProvider,
        imageCompressor: ImageCompressor,
    ): SupabaseListingStorageDataSource = SupabaseListingStorageDataSource(
        config = config,
        httpClient = httpClient,
        tokenProvider = tokenProvider,
        compressPhoto = { uri -> imageCompressor.compress(uri) },
    )
}

@Module
@InstallIn(SingletonComponent::class)
abstract class StorageBindModule {

    @Binds
    @Singleton
    abstract fun bindFirebaseIdTokenProvider(
        impl: FirebaseAuthIdTokenProvider,
    ): FirebaseIdTokenProvider

    /**
     * Binds private Supabase Storage as the default listing image provider.
     * [com.example.data.media.FirebaseListingStorageDataSource] remains preserved as a fallback
     * implementation until on-device verification is complete.
     */
    @Binds
    @Singleton
    abstract fun bindListingStorageDataSource(
        impl: SupabaseListingStorageDataSource,
    ): ListingStorageDataSource
}
