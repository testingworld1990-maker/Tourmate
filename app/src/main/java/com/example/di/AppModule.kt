package com.example.di

import android.content.Context
import android.util.Log
import androidx.room.Room
import com.example.R
import com.example.core.ensureFirebaseInitialized
import com.example.data.local.TourMateDao
import com.example.data.local.TourMateDatabase
import com.example.data.remote.OpenMeteoApi
import com.google.firebase.firestore.FirebaseFirestore
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideFirestore(@ApplicationContext context: Context): FirebaseFirestore? {
        return try {
            if (!ensureFirebaseInitialized(context)) {
                Log.w("AppModule", "FirebaseApp not initialized; Firestore disabled (offline fallback active).")
                null
            } else {
                val databaseId = context.getString(R.string.firestore_database_id)
                FirebaseFirestore.getInstance(databaseId)
            }
        } catch (t: Throwable) {
            Log.w("AppModule", "Firestore unavailable; running in offline fallback mode: ${t.message}")
            null
        }
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): TourMateDatabase {
        return Room.databaseBuilder(
            context,
            TourMateDatabase::class.java,
            "tourmate_offline.db"
        ).fallbackToDestructiveMigration(dropAllTables = true).build()
    }

    @Provides
    fun provideTourMateDao(db: TourMateDatabase): TourMateDao = db.tourMateDao()

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        return OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideMoshi(): Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    @Provides
    @Singleton
    fun provideOpenMeteoApi(client: OkHttpClient, moshi: Moshi): OpenMeteoApi =
        Retrofit.Builder()
            .baseUrl("https://api.open-meteo.com/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenMeteoApi::class.java)
}
