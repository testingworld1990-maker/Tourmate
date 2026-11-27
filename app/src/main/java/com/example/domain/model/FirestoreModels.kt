package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Traveler",
    val preferredLanguage: String = "en",
    val budgetTier: String = "BUDGET",
    val hometown: String = "",
    val educationOrRole: String = "",
    val interests: List<String> = emptyList(),
    val emergencyContactName: String = "",
    val emergencyContactPhone: String = "",
    val personalizationConsent: Boolean = false,
    val seniorFriendlyMode: Boolean = false,
    val largeTextMode: Boolean = false,
    val wheelchairOnlyFilter: Boolean = false,
    val lowBandwidthMode: Boolean = false,
    val voiceEnabled: Boolean = true,
    val onboardingDone: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): UserProfile = UserProfile(
        userId = userId,
        displayName = displayName,
        preferredLanguage = AppLanguage.fromCode(preferredLanguage),
        budgetTier = BudgetTier.fromRaw(budgetTier),
        hometown = hometown,
        educationOrRole = educationOrRole,
        interests = interests,
        emergencyContactName = emergencyContactName,
        emergencyContactPhone = emergencyContactPhone,
        personalizationConsent = personalizationConsent,
        seniorFriendlyMode = seniorFriendlyMode,
        largeTextMode = largeTextMode,
        wheelchairOnlyFilter = wheelchairOnlyFilter,
        lowBandwidthMode = lowBandwidthMode,
        voiceEnabled = voiceEnabled,
        onboardingDone = onboardingDone
    )
}

@Keep
@IgnoreExtraProperties
data class SavedTripDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val origin: String = "",
    val destination: String = "",
    val destinationLocalName: String = "",
    val mode: String = "SINGLE_DAY",
    val durationLabel: String = "",
    val budgetInr: Long = 0L,
    val estimatedSpendInr: Long = 0L,
    val groupSize: Long = 1L,
    val mustReturnByLabel: String = "",
    val safetyScore: Long = 85L,
    val summaryText: String = "",
    val stopsSummary: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GroupTripDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val title: String = "",
    val destination: String = "",
    val inviteCode: String = "",
    val commonBudgetInr: Long = 0L,
    val memberUids: List<String> = emptyList(),
    val memberNames: List<String> = emptyList(),
    val candidatePlaces: List<String> = emptyList(),
    val candidateVotesSummary: List<String> = emptyList(),
    val status: String = "PLANNING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): GroupTrip {
        val parsedVotes = candidateVotesSummary.associate { entry ->
            val parts = entry.split("|")
            val name = parts.firstOrNull().orEmpty()
            val count = parts.getOrNull(1)?.toIntOrNull() ?: 0
            name to count
        }
        return GroupTrip(
            id = id,
            ownerId = ownerId,
            title = title,
            destination = destination,
            inviteCode = inviteCode,
            commonBudgetInr = commonBudgetInr.toInt(),
            memberUids = memberUids,
            memberNames = memberNames,
            candidatePlaces = candidatePlaces,
            voteCounts = parsedVotes,
            status = status
        )
    }
}

@Keep
@IgnoreExtraProperties
data class GroupExpenseDoc(
    @DocumentId val id: String = "",
    val groupTripId: String = "",
    val paidByUid: String = "",
    val paidByName: String = "",
    val title: String = "",
    val category: String = "OTHER",
    val amountInr: Long = 0L,
    val splitCount: Long = 1L,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): Expense = Expense(
        id = id,
        groupTripId = groupTripId,
        paidByUid = paidByUid,
        paidByName = paidByName,
        title = title,
        category = ExpenseCategory.fromRaw(category),
        amountInr = amountInr.toInt(),
        splitCount = splitCount.toInt().coerceAtLeast(1),
        memberUids = memberUids
    )
}

@Keep
@IgnoreExtraProperties
data class PlaceCapacityDoc(
    @DocumentId val id: String = "",
    val placeId: String = "",
    val city: String = "",
    val placeName: String = "",
    val activeVisitorsCount: Long = 0L,
    val maxCapacity: Long = 20L,
    val lastReporterUid: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityTipDoc(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val city: String = "",
    val placeName: String = "",
    val tipText: String = "",
    val helpfulCount: Long = 0L,
    val reportCount: Long = 0L,
    val moderationStatus: String = "VISIBLE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
