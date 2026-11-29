package com.example.domain.model

import androidx.annotation.DrawableRes
import kotlinx.serialization.Serializable

enum class AppLanguage(
    val code: String,
    val nativeName: String,
    val englishName: String,
    val bcp47Locale: String,
    val isPriority: Boolean = false
) {
    TAMIL("ta", "தமிழ்", "Tamil", "ta-IN", isPriority = true),
    ENGLISH("en", "English", "English", "en-IN", isPriority = true),
    HINDI("hi", "हिन्दी", "Hindi", "hi-IN", isPriority = true),
    TELUGU("te", "తెలుగు", "Telugu", "te-IN"),
    MALAYALAM("ml", "മലയാളം", "Malayalam", "ml-IN"),
    KANNADA("kn", "ಕನ್ನಡ", "Kannada", "kn-IN");

    companion object {
        fun fromCode(code: String): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}

enum class BudgetTier(val label: String, val dailyBaselineInr: Int) {
    BUDGET("Budget", 1200),
    MID_RANGE("Balanced", 2800),
    COMFORT("Comfort", 5500);

    companion object {
        fun fromRaw(raw: String): BudgetTier =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BUDGET
    }
}

enum class TripMode(val label: String) {
    FREE_TIME("Free Time Gap"),
    SINGLE_DAY("Day Trip"),
    MULTI_DAY("Multi-Day Trip");

    companion object {
        fun fromRaw(raw: String): TripMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SINGLE_DAY
    }
}

enum class TripPace { RELAXED, BALANCED, PACKED }

enum class ReplanTrigger(val promptLabel: String) {
    TIRED("I'm tired"),
    RAINING("It started raining"),
    BUDGET_OVER("Budget is over"),
    BUS_DELAYED("Bus delayed 2 hours")
}

enum class AlertSeverity { RED, ORANGE, ADVISORY }

enum class ExpenseCategory(val label: String) {
    TRANSPORT("Transport"),
    STAY("Stay"),
    FOOD("Food"),
    TICKETS("Tickets"),
    SHOPPING("Shopping"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String): ExpenseCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

@Serializable
data class BilingualText(
    val userScript: String,
    val localScript: String,
    val transliteration: String
)

data class TripRequest(
    val origin: String = "Current Location",
    val destination: String = "Coimbatore",
    val mode: TripMode = TripMode.FREE_TIME,
    val durationHours: Int = 6,
    val windowStartMinute: Int = 14 * 60,
    val mustReturnByMinute: Int = 20 * 60,
    val returnBufferMinutes: Int = 45,
    val returnHubName: String = "Gandhipuram Bus Stand",
    val budgetInr: Int = 1500,
    val groupSize: Int = 1,
    val interests: List<String> = listOf("Nature", "Food", "Heritage"),
    val pace: TripPace = TripPace.BALANCED,
    val wheelchairOnly: Boolean = false
)

data class Stop(
    val id: String,
    val cityId: String,
    val name: BilingualText,
    val busBoardRoute: BilingualText,
    val category: String,
    val description: String,
    val startMinuteOfDay: Int,
    val durationMinutes: Int,
    val travelMinutesFromPrev: Int,
    val returnMinutesToHub: Int,
    val estimatedCostInr: Int,
    val entryFeeInr: Int,
    val openingHours: String,
    val closedDays: String,
    val bestTimeOfDay: String,
    val dressCode: String,
    val photographyRules: String,
    val restrictedAreas: String,
    val famousLocalProducts: List<String>,
    val offbeatGemTip: String,
    val offbeatScore: Int, // 0 = classic tourist, 100 = hidden local gem
    val safetyScore: Int, // 0..100
    val safetyTip: String,
    val womenSafetyNote: String,
    val wheelchairAccessible: Boolean,
    val ecoLocalBadge: String?,
    val indoorAlternative: String,
    val isOutdoor: Boolean,
    val latitude: Double,
    val longitude: Double
) {
    val endMinuteOfDay: Int get() = startMinuteOfDay + durationMinutes
}

data class DayPlan(
    val dayNumber: Int,
    val label: String,
    val stops: List<Stop>
)

data class BudgetBreakdown(
    val transportInr: Int,
    val stayInr: Int,
    val foodInr: Int,
    val ticketsInr: Int,
    val bufferInr: Int
) {
    val totalInr: Int get() = transportInr + stayInr + foodInr + ticketsInr + bufferInr
}

data class TransportOption(
    val id: String,
    val title: String,
    val modeSummary: String,
    val totalCostInr: Int,
    val totalMinutes: Int,
    val comfortScore: Int, // 1..10
    val recommendedForGroup: String,
    val isRecommended: Boolean,
    val bookingPartner: String,
    val bookingUrl: String
)

data class StayOption(
    val id: String,
    val name: String,
    val areaName: String,
    val isOutskirts: Boolean,
    val pricePerNightInr: Int,
    val cityCenterBaselineInr: Int,
    val commuteMinutesToCenter: Int,
    val comfortSummary: String,
    val ecoLocalBadge: String?,
    val activeVisitorsCount: Int,
    val maxCapacity: Int,
    val alternateRecommendation: String? = null
) {
    val savingsPerNightInr: Int get() = (cityCenterBaselineInr - pricePerNightInr).coerceAtLeast(0)
    val isHighDemand: Boolean get() = activeVisitorsCount >= (maxCapacity * 0.8f).toInt()
}

data class Itinerary(
    val id: String,
    val title: String,
    val origin: String,
    val destination: String,
    val destinationLocalScript: String,
    val mode: TripMode,
    val durationLabel: String,
    val mustReturnByMinute: Int,
    val returnBufferMinutes: Int,
    val returnHub: BilingualText,
    val safetyScore: Int,
    val days: List<DayPlan>,
    val budgetBreakdown: BudgetBreakdown,
    val stays: List<StayOption>,
    val transportOptions: List<TransportOption>,
    val moneySavedNote: String,
    val warnings: List<String>,
    val clarifyingFollowUp: String
)

data class FoodSpot(
    val id: String,
    val cityId: String,
    val name: BilingualText,
    val specialtyDish: String,
    val priceRangeInr: String,
    val rating: Double,
    val reviewCount: Int,
    val hygieneNote: String,
    val localBadge: String,
    val youtubeVideoId: String,
    val youtubeTitleOriginal: String,
    val youtubeChannel: String,
    val translatedSummaryFallback: String
)

data class WeatherHour(
    val hourLabel: String,
    val tempCelsius: Int,
    val condition: String,
    val rainProbabilityPercent: Int
)

data class SeasonIntelligence(
    val peakMonths: String,
    val offSeasonMonths: String,
    val bestTimeToVisit: String,
    val weekdayVsWeekendNote: String,
    val holidayPriceNote: String,
    val crowdCalendarSummary: String,
    val upcomingFestivals: List<String>
)

data class EmergencyStation(
    val name: String,
    val type: String, // Hospital or Police
    val phone: String,
    val distanceKm: Double,
    val area: String
)

data class LiveAlert(
    val id: String,
    val city: String,
    val title: String,
    val description: String,
    val severity: AlertSeverity,
    val source: String,
    val lastUpdatedEpochMillis: Long,
    val alternatePlanTip: String
)

data class CityIntelligence(
    val cityId: String,
    val cityName: String,
    val bilingualName: BilingualText,
    val tagline: String,
    @DrawableRes val heroResId: Int,
    val latitude: Double,
    val longitude: Double,
    val safetyScoreDay: Int,
    val safetyScoreNight: Int,
    val womenSafetyTips: List<String>,
    val nightTravelTips: List<String>,
    val safeTransportModes: List<String>,
    val seasonIntelligence: SeasonIntelligence,
    val weatherHourly: List<WeatherHour>,
    val emergencyStations: List<EmergencyStation>,
    val stops: List<Stop>,
    val stays: List<StayOption>,
    val foodSpots: List<FoodSpot>
)

data class PhraseItem(
    val id: String,
    val category: String,
    val english: String,
    val tamil: String,
    val tamilTranslit: String,
    val hindi: String,
    val hindiTranslit: String
)

data class PackingItem(
    val id: String,
    val label: String,
    val reason: String,
    val checked: Boolean = false
)

data class JournalEntry(
    val id: String,
    val tripTitle: String,
    val city: String,
    val note: String,
    val voiceTranscript: String?,
    val photoUriString: String?,
    val timestampMillis: Long
)

data class UserProfile(
    val userId: String = "",
    val displayName: String = "Traveler",
    val preferredLanguage: AppLanguage = AppLanguage.ENGLISH,
    val budgetTier: BudgetTier = BudgetTier.BUDGET,
    val hometown: String = "",
    val educationOrRole: String = "",
    val interests: List<String> = listOf("Nature", "Food", "Heritage"),
    val emergencyContactName: String = "",
    val emergencyContactPhone: String = "",
    val personalizationConsent: Boolean = false,
    val seniorFriendlyMode: Boolean = false,
    val largeTextMode: Boolean = false,
    val wheelchairOnlyFilter: Boolean = false,
    val lowBandwidthMode: Boolean = false,
    val voiceEnabled: Boolean = true,
    val onboardingDone: Boolean = false
)

data class GroupTrip(
    val id: String = "",
    val ownerId: String = "",
    val title: String = "",
    val destination: String = "",
    val inviteCode: String = "",
    val commonBudgetInr: Int = 0,
    val memberUids: List<String> = emptyList(),
    val memberNames: List<String> = emptyList(),
    val candidatePlaces: List<String> = emptyList(),
    val voteCounts: Map<String, Int> = emptyMap(),
    val status: String = "PLANNING"
)

data class Expense(
    val id: String = "",
    val groupTripId: String = "",
    val paidByUid: String = "",
    val paidByName: String = "",
    val title: String = "",
    val category: ExpenseCategory = ExpenseCategory.OTHER,
    val amountInr: Int = 0,
    val splitCount: Int = 1,
    val memberUids: List<String> = emptyList()
)

data class TravelIntakeSpec(
    val origin: String = "",
    val destinations: String = "",
    val travelDate: String = "flexible",
    val duration: String = "",
    val startTime: String = "",
    val endTime: String = "",
    val budgetAmount: Int = 0,
    val currency: String = "INR",
    val budgetScope: String = "per_person",
    val stayPlan: String = "No stay",
    val groupType: String = "solo adult",
    val groupSize: Int = 1,
    val transportMode: String = "public transport",
    val interests: String = "none specified",
    val language: String = "English"
)

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val bilingualHighlight: BilingualText? = null,
    val attachedItinerary: Itinerary? = null,
    val intakeSpec: TravelIntakeSpec? = null,
    val intakeJsonRaw: String? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)

enum class WhatIfBudgetTier(val label: String, val tagline: String) {
    BACKPACKER("Backpacker", "Lowest fares & dorms/outskirts"),
    STANDARD("Standard", "Balanced train/bus & lodges"),
    COMFORT("Comfort", "Private cab & central AC stays")
}

data class WhyPickedDetail(
    val summary: String = "",
    val costVsTimeTradeOff: String = "",
    val comfortLevel: String = "",
    val nightSafetyScore: Int = 82
)

data class FareComparisonItem(
    val modeName: String,
    val farePerPersonInr: Int,
    val totalGroupFareInr: Int,
    val estDurationLabel: String,
    val bestForNote: String,
    val isBestBudget: Boolean = false,
    val isRecommendedForTier: Boolean = isBestBudget,
    val whyPicked: WhyPickedDetail = WhyPickedDetail()
)

data class RoomRentTier(
    val tierName: String,
    val areaLabel: String,
    val rentPerNightInr: Int,
    val savingsVsCenterInr: Int,
    val highlightNote: String,
    val isBestValue: Boolean = false,
    val isRecommendedForTier: Boolean = isBestValue,
    val whyPicked: WhyPickedDetail = WhyPickedDetail()
)

data class PairwiseSettlement(
    val fromName: String,
    val toName: String,
    val amountInr: Int
)

data class GeoLinkTarget(
    val label: String,
    val areaHint: String,
    val latitude: Double,
    val longitude: Double
)

data class DelaySimulationResult(
    val itinerary: Itinerary,
    val delayMinutes: Int,
    val trimmedStopNames: List<String>,
    val preservedLeaveByMinute: Int
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
