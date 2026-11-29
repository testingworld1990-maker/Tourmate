package com.example.data.firebase

import com.example.core.safeFirebaseAuth
import com.example.domain.model.CommunityTipDoc
import com.example.domain.model.Expense
import com.example.domain.model.ExpenseCategory
import com.example.domain.model.GroupExpenseDoc
import com.example.domain.model.GroupTrip
import com.example.domain.model.GroupTripDoc
import com.example.domain.model.Itinerary
import com.example.domain.model.PlaceCapacityDoc
import com.example.domain.model.SavedTripDoc
import com.example.domain.model.UserProfile
import com.example.domain.model.UserProfileDoc
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirestoreRepository @Inject constructor(
    private val db: FirebaseFirestore?
) {
    private fun authOrNull(): FirebaseAuth? = safeFirebaseAuth()

    private fun requireFirestore(): FirebaseFirestore {
        return db ?: throw IllegalStateException("Cloud Firestore is unavailable in offline build.")
    }

    private fun requireUserId(): String {
        return authOrNull()?.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun isFirestoreOrFatal(error: Throwable, uid: String, op: OperationType, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val ex = firestoreError ?: (error as? Exception)
        if (ex != null && authOrNull()?.currentUser?.uid == uid) {
            handleFirestoreError(ex, op, path)
        }
    }

    // --- USER PROFILE ---
    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val firestore = db
        if (uid.isBlank() || firestore == null) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            firestore.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDomain()
                    } else null
                }
                .catch { error ->
                    isFirestoreOrFatal(error, uid, OperationType.GET, path)
                    throw error
                }
        )
    }

    suspend fun upsertUserProfile(profile: UserProfile): Result<Unit> {
        var docPath = "users/${authOrNull()?.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val firestore = requireFirestore()
            val uid = requireUserId()
            val ref = firestore.collection("users").document(uid)
            docPath = ref.path
            val existingSnap = ref.get().await()

            val safeName = profile.displayName.trim().ifBlank { "Traveler" }.take(80)
            val safeHometown = profile.hometown.trim().take(80)
            val safeRole = profile.educationOrRole.trim().take(80)
            val safeInterests = profile.interests.take(10)
            val safeEmergName = profile.emergencyContactName.trim().take(80)
            val safeEmergPhone = profile.emergencyContactPhone.trim().take(20)

            if (!existingSnap.exists()) {
                val createMap = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "preferredLanguage" to profile.preferredLanguage.code,
                    "budgetTier" to profile.budgetTier.name,
                    "hometown" to safeHometown,
                    "educationOrRole" to safeRole,
                    "interests" to safeInterests,
                    "emergencyContactName" to safeEmergName,
                    "emergencyContactPhone" to safeEmergPhone,
                    "personalizationConsent" to profile.personalizationConsent,
                    "seniorFriendlyMode" to profile.seniorFriendlyMode,
                    "largeTextMode" to profile.largeTextMode,
                    "wheelchairOnlyFilter" to profile.wheelchairOnlyFilter,
                    "lowBandwidthMode" to profile.lowBandwidthMode,
                    "voiceEnabled" to profile.voiceEnabled,
                    "onboardingDone" to profile.onboardingDone,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(createMap).await()
            } else {
                val updateMap = mapOf(
                    "displayName" to safeName,
                    "preferredLanguage" to profile.preferredLanguage.code,
                    "budgetTier" to profile.budgetTier.name,
                    "hometown" to safeHometown,
                    "educationOrRole" to safeRole,
                    "interests" to safeInterests,
                    "emergencyContactName" to safeEmergName,
                    "emergencyContactPhone" to safeEmergPhone,
                    "personalizationConsent" to profile.personalizationConsent,
                    "seniorFriendlyMode" to profile.seniorFriendlyMode,
                    "largeTextMode" to profile.largeTextMode,
                    "wheelchairOnlyFilter" to profile.wheelchairOnlyFilter,
                    "lowBandwidthMode" to profile.lowBandwidthMode,
                    "voiceEnabled" to profile.voiceEnabled,
                    "onboardingDone" to profile.onboardingDone,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (db != null) handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserCloudData(): Result<Unit> {
        var docPath = "users/${authOrNull()?.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val firestore = requireFirestore()
            val uid = requireUserId()
            val tripsRef = firestore.collection("users").document(uid).collection("trips")
            val tripsSnap = tripsRef.get().await()
            for (doc in tripsSnap.documents) {
                doc.reference.delete().await()
            }
            val userRef = firestore.collection("users").document(uid)
            docPath = userRef.path
            userRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (db != null) handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- SAVED TRIPS ---
    fun observeSavedTrips(uid: String): Flow<List<SavedTripDoc>> = flow {
        val firestore = db
        if (uid.isBlank() || firestore == null) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/trips"
        emitAll(
            firestore.collection("users").document(uid).collection("trips")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SavedTripDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    isFirestoreOrFatal(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun saveTrip(itinerary: Itinerary, groupSize: Int, mustReturnByLabel: String): Result<Unit> {
        var docPath = "users/${authOrNull()?.currentUser?.uid ?: "unauthenticated"}/trips"
        return try {
            val firestore = requireFirestore()
            val uid = requireUserId()
            val safeId = itinerary.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(80).ifBlank { "trip_${System.currentTimeMillis()}" }
            val docRef = firestore.collection("users").document(uid).collection("trips").document(safeId)
            docPath = docRef.path
            val existing = docRef.get().await()
            val stopsSummary = itinerary.days.flatMap { it.stops }.map { it.name.userScript }.take(25)

            if (!existing.exists()) {
                val createMap = mapOf(
                    "userId" to uid,
                    "title" to itinerary.title.take(120).ifBlank { "${itinerary.destination} Trip" },
                    "origin" to itinerary.origin.take(80).ifBlank { "Current Location" },
                    "destination" to itinerary.destination.take(80).ifBlank { "Coimbatore" },
                    "destinationLocalName" to itinerary.destinationLocalScript.take(120),
                    "mode" to itinerary.mode.name,
                    "durationLabel" to itinerary.durationLabel.take(40).ifBlank { "1 Day" },
                    "budgetInr" to itinerary.budgetBreakdown.totalInr.toLong().coerceIn(0L, 10_000_000L),
                    "estimatedSpendInr" to itinerary.budgetBreakdown.totalInr.toLong().coerceIn(0L, 10_000_000L),
                    "groupSize" to groupSize.toLong().coerceIn(1L, 50L),
                    "mustReturnByLabel" to mustReturnByLabel.take(60),
                    "safetyScore" to itinerary.safetyScore.toLong().coerceIn(0L, 100L),
                    "summaryText" to itinerary.moneySavedNote.take(2000),
                    "stopsSummary" to stopsSummary,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createMap).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to itinerary.title.take(120),
                        "estimatedSpendInr" to itinerary.budgetBreakdown.totalInr.toLong().coerceIn(0L, 10_000_000L),
                        "mustReturnByLabel" to mustReturnByLabel.take(60),
                        "safetyScore" to itinerary.safetyScore.toLong().coerceIn(0L, 100L),
                        "summaryText" to itinerary.moneySavedNote.take(2000),
                        "stopsSummary" to stopsSummary,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (db != null) handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSavedTrip(tripId: String): Result<Unit> {
        var docPath = "users/${authOrNull()?.currentUser?.uid ?: "unauthenticated"}/trips/$tripId"
        return try {
            val firestore = requireFirestore()
            val uid = requireUserId()
            val ref = firestore.collection("users").document(uid).collection("trips").document(tripId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (db != null) handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- GROUP TRIPS & EXPENSES ---
    fun observeGroupTrips(uid: String): Flow<List<GroupTrip>> = flow {
        val firestore = db
        if (uid.isBlank() || firestore == null) {
            emit(emptyList())
            return@flow
        }
        val path = "groupTrips"
        emitAll(
            firestore.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(GroupTripDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.toDomain() }
                }
                .catch { error ->
                    isFirestoreOrFatal(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createGroupTrip(
        title: String,
        destination: String,
        commonBudgetInr: Int,
        memberNames: List<String>,
        candidatePlaces: List<String>
    ): Result<String> {
        var docPath = "groupTrips"
        return try {
            val firestore = requireFirestore()
            val uid = requireUserId()
            val ref = firestore.collection("groupTrips").document()
            docPath = ref.path
            val safeMembers = (listOf(authOrNull()?.currentUser?.displayName ?: "You") + memberNames)
                .map { it.trim() }.filter { it.isNotBlank() }.distinct().take(20)
            val safePlaces = candidatePlaces.take(20)
            val votes = safePlaces.map { "$it|1" }
            val invite = "TM" + ref.id.take(6).uppercase()
            val payload = mapOf(
                "ownerId" to uid,
                "title" to title.trim().take(120).ifBlank { "$destination Group" },
                "destination" to destination.trim().take(80).ifBlank { "Kodaikanal" },
                "inviteCode" to invite,
                "commonBudgetInr" to commonBudgetInr.toLong().coerceIn(0L, 10_000_000L),
                "memberUids" to listOf(uid),
                "memberNames" to safeMembers,
                "candidatePlaces" to safePlaces,
                "candidateVotesSummary" to votes,
                "status" to "PLANNING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (db != null) handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun voteForGroupPlace(groupTrip: GroupTrip, placeName: String): Result<Unit> {
        val docPath = "groupTrips/${groupTrip.id}"
        return try {
            val firestore = requireFirestore()
            requireUserId()
            if (groupTrip.status == "COMPLETED") return Result.failure(IllegalStateException("Trip is finalized"))
            val updatedVotes = groupTrip.candidatePlaces.map { place ->
                val current = groupTrip.voteCounts[place] ?: 0
                val next = if (place == placeName) current + 1 else current
                "$place|$next"
            }
            firestore.collection("groupTrips").document(groupTrip.id).update(
                mapOf(
                    "candidateVotesSummary" to updatedVotes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (db != null) handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeGroupExpenses(groupTripId: String, uid: String): Flow<List<Expense>> = flow {
        val firestore = db
        if (uid.isBlank() || groupTripId.isBlank() || firestore == null) {
            emit(emptyList())
            return@flow
        }
        val path = "groupTrips/$groupTripId/expenses"
        emitAll(
            firestore.collection("groupTrips").document(groupTripId).collection("expenses")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(GroupExpenseDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.toDomain() }
                }
                .catch { error ->
                    isFirestoreOrFatal(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun addGroupExpense(
        groupTrip: GroupTrip,
        paidByName: String,
        title: String,
        category: ExpenseCategory,
        amountInr: Int
    ): Result<Unit> {
        var docPath = "groupTrips/${groupTrip.id}/expenses"
        return try {
            val firestore = requireFirestore()
            val uid = requireUserId()
            val ref = firestore.collection("groupTrips").document(groupTrip.id).collection("expenses").document()
            docPath = ref.path
            val memberUids = if (uid in groupTrip.memberUids) groupTrip.memberUids else groupTrip.memberUids + uid
            val payload = mapOf(
                "groupTripId" to groupTrip.id,
                "paidByUid" to uid,
                "paidByName" to paidByName.trim().take(60).ifBlank { "Traveler" },
                "title" to title.trim().take(100).ifBlank { "Expense" },
                "category" to category.name,
                "amountInr" to amountInr.toLong().coerceIn(1L, 1_000_000L),
                "splitCount" to groupTrip.memberNames.size.toLong().coerceIn(1L, 20L),
                "memberUids" to memberUids.take(20),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (db != null) handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- CROWD BALANCING DEMAND COUNTERS ---
    fun observePlaceCapacities(uid: String): Flow<List<PlaceCapacityDoc>> = flow {
        val firestore = db
        if (uid.isBlank() || firestore == null) {
            emit(emptyList())
            return@flow
        }
        val path = "placeCapacity"
        emitAll(
            firestore.collection(path)
                .whereGreaterThanOrEqualTo("maxCapacity", 1L)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PlaceCapacityDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    isFirestoreOrFatal(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun registerStayInterest(
        placeId: String,
        city: String,
        placeName: String,
        maxCapacity: Int
    ): Result<Unit> {
        val safeId = placeId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(80)
        val docPath = "placeCapacity/$safeId"
        return try {
            val firestore = requireFirestore()
            val uid = requireUserId()
            val ref = firestore.collection("placeCapacity").document(safeId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "placeId" to safeId,
                        "city" to city.take(60),
                        "placeName" to placeName.take(100),
                        "activeVisitorsCount" to 1L,
                        "maxCapacity" to maxCapacity.toLong().coerceAtLeast(1L),
                        "lastReporterUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "activeVisitorsCount" to FieldValue.increment(1L),
                        "lastReporterUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (db != null) handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- COMMUNITY TIPS ---
    fun observeCommunityTips(uid: String): Flow<List<CommunityTipDoc>> = flow {
        val firestore = db
        if (uid.isBlank() || firestore == null) {
            emit(emptyList())
            return@flow
        }
        val path = "communityTips"
        emitAll(
            firestore.collection(path)
                .whereEqualTo("moderationStatus", "VISIBLE")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CommunityTipDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    isFirestoreOrFatal(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun postCommunityTip(city: String, placeName: String, tipText: String): Result<Unit> {
        var docPath = "communityTips"
        return try {
            val firestore = requireFirestore()
            val uid = requireUserId()
            val cleanTip = tipText.trim().take(300)
            require(cleanTip.length >= 5) { "Tip must be at least 5 characters." }
            val ref = firestore.collection("communityTips").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "authorUid" to uid,
                    "authorName" to (authOrNull()?.currentUser?.displayName?.take(60) ?: "Traveler"),
                    "city" to city.trim().take(60),
                    "placeName" to placeName.trim().take(100),
                    "tipText" to cleanTip,
                    "helpfulCount" to 0L,
                    "reportCount" to 0L,
                    "moderationStatus" to "VISIBLE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (db != null) handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upvoteCommunityTip(tipId: String): Result<Unit> {
        val docPath = "communityTips/$tipId"
        return try {
            val firestore = requireFirestore()
            requireUserId()
            firestore.collection("communityTips").document(tipId).update(
                mapOf(
                    "helpfulCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (db != null) handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun reportCommunityTip(tip: CommunityTipDoc): Result<Unit> {
        val docPath = "communityTips/${tip.id}"
        return try {
            val firestore = requireFirestore()
            requireUserId()
            val nextReports = tip.reportCount + 1L
            val nextStatus = if (nextReports >= 3L) "FLAGGED" else "VISIBLE"
            firestore.collection("communityTips").document(tip.id).update(
                mapOf(
                    "reportCount" to FieldValue.increment(1L),
                    "moderationStatus" to nextStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
