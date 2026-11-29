package com.example.core

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

private const val TAG = "FirebaseSafety"

fun ensureFirebaseInitialized(context: Context): Boolean {
    return try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        FirebaseApp.getApps(context).isNotEmpty()
    } catch (t: Throwable) {
        Log.w(TAG, "Firebase unavailable; running in offline/local fallback mode: ${t.message}")
        false
    }
}

fun isFirebaseAvailable(): Boolean {
    return try {
        FirebaseApp.getInstance()
        true
    } catch (_: Throwable) {
        false
    }
}

fun safeFirebaseAuth(): FirebaseAuth? {
    if (!isFirebaseAvailable()) return null
    return try {
        Firebase.auth
    } catch (t: Throwable) {
        Log.w(TAG, "FirebaseAuth unavailable: ${t.message}")
        null
    }
}

fun safeCurrentUser(): FirebaseUser? = safeFirebaseAuth()?.currentUser
