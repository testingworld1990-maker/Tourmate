package com.example

import android.app.Application
import com.example.core.ensureFirebaseInitialized
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class TourMateApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ensureFirebaseInitialized(this)
    }
}
