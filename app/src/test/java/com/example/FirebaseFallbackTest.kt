package com.example

import com.example.core.isFirebaseAvailable
import com.example.core.safeCurrentUser
import com.example.core.safeFirebaseAuth
import com.example.data.firebase.FirestoreRepository
import com.example.domain.model.UserProfile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirebaseFallbackTest {

    @Test
    fun firebaseSafety_withoutGoogleServices_neverCrashesAndReturnsOfflineDefaults() {
        assertFalse(isFirebaseAvailable())
        assertNull(safeFirebaseAuth())
        assertNull(safeCurrentUser())
    }

    @Test
    fun firestoreRepository_withNullFirestore_gracefullyFallsBackOffline() = runTest {
        val repo = FirestoreRepository(db = null)
        assertNull(repo.observeUserProfile("u1").first())
        assertEquals(emptyList<Any>(), repo.observeSavedTrips("u1").first())
        assertEquals(emptyList<Any>(), repo.observeGroupTrips("u1").first())
        assertEquals(emptyList<Any>(), repo.observePlaceCapacities("u1").first())
        assertEquals(emptyList<Any>(), repo.observeCommunityTips("u1").first())

        val writeResult = repo.upsertUserProfile(UserProfile(userId = "u1", displayName = "Traveler"))
        assertTrue(writeResult.isFailure)
    }
}
