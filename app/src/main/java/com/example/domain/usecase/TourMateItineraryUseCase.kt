package com.example.domain.usecase

import com.example.data.remote.LiveTravelDataRepository
import com.example.data.seed.SeedCityCatalog
import com.example.domain.engine.BilingualScriptEngine
import com.example.domain.engine.BudgetOptimizerEngine
import com.example.domain.engine.ReturnTimeSafetyEngine
import com.example.domain.model.AppLanguage
import com.example.domain.model.DayPlan
import com.example.domain.model.Itinerary
import com.example.domain.model.ReplanTrigger
import com.example.domain.model.TripMode
import com.example.domain.model.TripRequest
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TourMateItineraryUseCase @Inject constructor(
    private val seedCatalog: SeedCityCatalog,
    private val returnTimeSafetyEngine: ReturnTimeSafetyEngine,
    private val budgetEngine: BudgetOptimizerEngine,
    private val scriptEngine: BilingualScriptEngine,
    private val liveTravelRepo: LiveTravelDataRepository
) {
    suspend fun buildSafeItinerary(
        request: TripRequest,
        userLanguage: AppLanguage
    ): Itinerary {
        val city = seedCatalog.getCity(request.destination, userLanguage)
        val (_, alerts) = liveTravelRepo.getWeatherAndAlerts(city.cityName)

        val fitResult = returnTimeSafetyEngine.fitStopsIntoWindow(
            candidates = city.stops,
            windowStartMinute = request.windowStartMinute,
            mustReturnByMinute = request.mustReturnByMinute,
            safetyBufferMinutes = request.returnBufferMinutes,
            maxBudgetInr = request.budgetInr,
            wheelchairOnly = request.wheelchairOnly
        )

        val daysCount = when (request.mode) {
            TripMode.FREE_TIME -> 1
            TripMode.SINGLE_DAY -> 1
            TripMode.MULTI_DAY -> (request.durationHours / 24).coerceIn(2, 5)
        }

        val dayPlans = if (daysCount == 1) {
            listOf(
                DayPlan(
                    dayNumber = 1,
                    label = if (request.mode == TripMode.FREE_TIME) "Free Time Window" else "Day 1 • ${city.cityName}",
                    stops = fitResult.scheduledStops
                )
            )
        } else {
            (1..daysCount).map { dayIdx ->
                val dayStops = if (dayIdx == 1) fitResult.scheduledStops else city.stops.reversed()
                DayPlan(dayNumber = dayIdx, label = "Day $dayIdx • ${city.cityName}", stops = dayStops)
            }
        }

        val distanceKm = when (city.cityId) {
            "kodaikanal" -> 175
            "madurai" -> 215
            else -> 120
        }
        val transportOptions = budgetEngine.compareTransportMixes(
            distanceKm = distanceKm,
            groupSize = request.groupSize,
            days = daysCount,
            destination = city.cityName
        )
        val recommendedTransport = transportOptions.firstOrNull { it.isRecommended } ?: transportOptions.first()
        val stayCost = if (request.mode == TripMode.MULTI_DAY) {
            (city.stays.filter { it.isOutskirts }.minOfOrNull { it.pricePerNightInr } ?: 950) * (daysCount - 1)
        } else 0

        val tickets = fitResult.scheduledStops.sumOf { it.entryFeeInr }
        val foodAndLocal = fitResult.scheduledStops.sumOf { it.estimatedCostInr }
        val breakdown = budgetEngine.buildBreakdown(
            transportInr = if (request.mode == TripMode.FREE_TIME) 180 else recommendedTransport.totalCostInr,
            stayInr = stayCost,
            foodInr = foodAndLocal.coerceAtLeast(220),
            ticketsInr = tickets
        )

        val savingsMsg = if (request.mode == TripMode.MULTI_DAY) {
            budgetEngine.calculateStaySavings(city.stays, (daysCount - 1).coerceAtLeast(1))
        } else {
            "Using TNSTC city bus & local auto saves ~₹450 vs private cab for your ${request.durationHours}h window."
        }

        val warnings = mutableListOf(fitResult.safetyMessage)
        alerts.firstOrNull()?.let { warnings += "${it.title} — ${it.alternatePlanTip}" }

        return Itinerary(
            id = "itin_${city.cityId}_${request.mode.name.lowercase()}",
            title = "${city.cityName} • ${if (request.mode == TripMode.FREE_TIME) "${request.durationHours}h Gap Plan" else "${daysCount}-Day Plan"}",
            origin = request.origin,
            destination = city.cityName,
            destinationLocalScript = city.bilingualName.localScript,
            mode = request.mode,
            durationLabel = if (request.mode == TripMode.FREE_TIME) "${request.durationHours} hours" else "$daysCount day(s)",
            mustReturnByMinute = request.mustReturnByMinute,
            returnBufferMinutes = request.returnBufferMinutes,
            returnHub = scriptEngine.formatForUser(request.returnHubName, "பேருந்து நிலையம்", userLanguage),
            safetyScore = (city.safetyScoreDay + city.safetyScoreNight) / 2,
            days = dayPlans,
            budgetBreakdown = breakdown,
            stays = city.stays,
            transportOptions = transportOptions,
            moneySavedNote = savingsMsg,
            warnings = warnings,
            clarifyingFollowUp = "Do you have any places in mind, or should I adjust pace or budget?"
        )
    }

    fun replan(itinerary: Itinerary, trigger: ReplanTrigger, userLanguage: AppLanguage): Itinerary {
        val city = seedCatalog.getCity(itinerary.destination, userLanguage)
        return returnTimeSafetyEngine.replanForTrigger(itinerary, trigger, city.stops)
    }

    fun simulateTransitDelay(
        baseItinerary: Itinerary,
        delayMinutes: Int,
        userLanguage: AppLanguage
    ): com.example.domain.model.DelaySimulationResult {
        val city = seedCatalog.getCity(baseItinerary.destination, userLanguage)
        return returnTimeSafetyEngine.simulateTransitDelay(baseItinerary, delayMinutes, city.stops)
    }
}
