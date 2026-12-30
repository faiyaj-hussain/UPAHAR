package com.example.di

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.example.R
import com.example.core.EnvironmentConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.functions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.messaging
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.storage
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private val Context.upaharDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "upahar_preferences",
)

@Module
@InstallIn(SingletonComponent::class)
object FirebaseModule {

    private const val TAG = "FirebaseModule"

    @Provides
    @Singleton
    fun provideFirebaseAuth(): FirebaseAuth = Firebase.auth

    /**
     * Always binds to the provisioned named Firestore database via R.string.firestore_database_id.
     */
    @Provides
    @Singleton
    fun provideFirebaseFirestore(@ApplicationContext context: Context): FirebaseFirestore {
        val databaseId = context.getString(R.string.firestore_database_id)
        return FirebaseFirestore.getInstance(databaseId)
    }

    @Provides
    @Singleton
    fun provideFirebaseStorage(): FirebaseStorage = Firebase.storage

    /**
     * Binds FirebaseFunctions explicitly to the canonical UPAHAR_FUNCTIONS_REGION configured in .env.
     * Falls back to the default FirebaseFunctions instance with a warning if the region is
     * unconfigured or malformed so an invalid secret cannot crash app startup.
     */
    @Provides
    @Singleton
    fun provideFirebaseFunctions(): FirebaseFunctions {
        val region = runCatching { EnvironmentConfig.resolveFunctionsRegion() }
            .onFailure { error ->
                Log.w(
                    TAG,
                    "Invalid or unconfigured UPAHAR_FUNCTIONS_REGION; falling back to default Firebase Functions instance: ${error.message}",
                )
            }
            .getOrNull()
        return if (region != null) {
            Firebase.functions(region)
        } else {
            Log.w(
                TAG,
                "UPAHAR_FUNCTIONS_REGION is not configured with a valid GCP region. Using default Firebase Functions instance."
            )
            Firebase.functions
        }
    }

    @Provides
    @Singleton
    fun provideFirebaseMessaging(): FirebaseMessaging = Firebase.messaging

    @Provides
    @Singleton
    fun providePreferencesDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.upaharDataStore
}
