package com.example.domain.engine

import com.example.domain.model.Itinerary
import com.example.domain.model.ReplanTrigger
import com.example.domain.model.Stop
import javax.inject.Inject
import javax.inject.Singleton

data class TimeFitResult(
    val scheduledStops: List<Stop>,
    val skippedStops: List<Stop>,
    val leaveByMinute: Int,
    val totalEstimatedCostInr: Int,
    val safetyMessage: String
)

@Singleton
class ReturnTimeSafetyEngine @Inject constructor(
    private val scriptEngine: BilingualScriptEngine
) {

    /**
     * Strictly guarantees the user never misses a bus/train/flight/meeting.
     * Rejects or trims any stop where endTime + returnTravelToHub + buffer > mustReturnByMinute.
     */
    fun fitStopsIntoWindow(
        candidates: List<Stop>,
        windowStartMinute: Int,
        mustReturnByMinute: Int,
        safetyBufferMinutes: Int,
        maxBudgetInr: Int,
        wheelchairOnly: Boolean = false
    ): TimeFitResult {
        val safeDeadline = mustReturnByMinute - safetyBufferMinutes.coerceAtLeast(15)
        if (safeDeadline <= windowStartMinute) {
            return TimeFitResult(
                scheduledStops = emptyList(),
                skippedStops = candidates,
                leaveByMinute = windowStartMinute,
                totalEstimatedCostInr = 0,
                safetyMessage = "Time window is too tight for sightseeing after preserving your ${safetyBufferMinutes}m return buffer."
            )
        }

        val filtered = if (wheelchairOnly) {
            candidates.filter { it.wheelchairAccessible }
        } else {
            candidates
        }

        val scheduled = mutableListOf<Stop>()
        val skipped = mutableListOf<Stop>()
        var cursor = windowStartMinute
        var runningCost = 0

        for (stop in filtered) {
            val arrival = cursor + stop.travelMinutesFromPrev
            val departure = arrival + stop.durationMinutes
            val backAtHub = departure + stop.returnMinutesToHub
            val stopCost = stop.estimatedCostInr + stop.entryFeeInr

            val fitsTime = backAtHub <= safeDeadline
            val fitsBudget = runningCost + stopCost <= maxBudgetInr || maxBudgetInr <= 0

            if (fitsTime && fitsBudget) {
                scheduled.add(
                    stop.copy(startMinuteOfDay = arrival)
                )
                cursor = departure
                runningCost += stopCost
            } else {
                skipped.add(stop)
            }
        }

        val lastStop = scheduled.lastOrNull()
        val leaveByMinute = if (lastStop != null) {
            (mustReturnByMinute - lastStop.returnMinutesToHub - safetyBufferMinutes).coerceAtLeast(lastStop.endMinuteOfDay)
        } else {
            mustReturnByMinute - safetyBufferMinutes
        }

        val deadlineLabel = scriptEngine.formatMinutesOfDay(mustReturnByMinute)
        val leaveLabel = scriptEngine.formatMinutesOfDay(leaveByMinute)

        val message = if (scheduled.isNotEmpty()) {
            "Safe schedule: Leave your final stop by $leaveLabel to reach your departure hub with a ${safetyBufferMinutes}m buffer before $deadlineLabel."
        } else {
            "No stops fit safely inside your budget and return buffer before $deadlineLabel."
        }

        return TimeFitResult(
            scheduledStops = scheduled,
            skippedStops = skipped,
            leaveByMinute = leaveByMinute,
            totalEstimatedCostInr = runningCost,
            safetyMessage = message
        )
    }

    fun replanForTrigger(
        itinerary: Itinerary,
        trigger: ReplanTrigger,
        candidatePool: List<Stop>
    ): Itinerary {
        val currentDay = itinerary.days.firstOrNull() ?: return itinerary
        val updatedStops = when (trigger) {
            ReplanTrigger.TIRED -> {
                // Keep top 2 relaxed/low-effort stops or shorten duration by 30%
                currentDay.stops.take(2).map { stop ->
                    stop.copy(
                        durationMinutes = (stop.durationMinutes * 0.7).toInt().coerceAtLeast(30),
                        description = "Relaxed pace: ${stop.description}"
                    )
                }
            }
            ReplanTrigger.RAINING -> {
                // Convert outdoor stops into indoor alternatives or filter indoor stops from pool
                currentDay.stops.map { stop ->
                    if (stop.isOutdoor) {
                        stop.copy(
                            name = stop.name.copy(userScript = "${stop.indoorAlternative} (Rain-Safe)"),
                            description = "Swapped indoors due to rain alert: ${stop.indoorAlternative}. Original note: ${stop.description}",
                            isOutdoor = false
                        )
                    } else {
                        stop
                    }
                }
            }
            ReplanTrigger.BUDGET_OVER -> {
                // Keep only free/low-cost stops or swap with free alternatives from candidatePool
                val cheap = currentDay.stops.filter { it.entryFeeInr == 0 && it.estimatedCostInr <= 150 }
                if (cheap.isNotEmpty()) cheap
                else candidatePool.filter { it.entryFeeInr == 0 }.take(2)
            }
            ReplanTrigger.BUS_DELAYED -> {
                // Extend mustReturnBy by 2 hours and add 1 extra nearby stop from candidatePool
                val extra = candidatePool.firstOrNull { cand -> currentDay.stops.none { it.id == cand.id } }
                if (extra != null) {
                    val lastEnd = currentDay.stops.lastOrNull()?.endMinuteOfDay ?: (15 * 60)
                    currentDay.stops + extra.copy(startMinuteOfDay = lastEnd + extra.travelMinutesFromPrev)
                } else {
                    currentDay.stops
                }
            }
        }

        val extraMinutes = if (trigger == ReplanTrigger.BUS_DELAYED) 120 else 0
        val newReturnBy = itinerary.mustReturnByMinute + extraMinutes
        val updatedDay = currentDay.copy(stops = updatedStops)
        val newTickets = updatedStops.sumOf { it.entryFeeInr }
        val newFood = updatedStops.sumOf { it.estimatedCostInr }

        return itinerary.copy(
            mustReturnByMinute = newReturnBy,
            days = listOf(updatedDay) + itinerary.days.drop(1),
            budgetBreakdown = itinerary.budgetBreakdown.copy(
                ticketsInr = newTickets,
                foodInr = if (trigger == ReplanTrigger.BUDGET_OVER) (newFood / 2) else newFood
            ),
            warnings = listOf("Re-planned for: ${trigger.promptLabel}") + itinerary.warnings.take(2)
        )
    }

    /**
     * Simulates an incoming transit delay (e.g., +30m to +120m) while keeping
     * [Itinerary.mustReturnByMinute] and [Itinerary.returnBufferMinutes] strictly fixed.
     * Automatically trims low-priority stops until every remaining stop finishes
     * safely before the return cutoff.
     */
    fun simulateTransitDelay(
        baseItinerary: Itinerary,
        delayMinutes: Int,
        candidatePool: List<Stop> = emptyList()
    ): com.example.domain.model.DelaySimulationResult {
        val safeDelay = delayMinutes.coerceAtLeast(0)
        val preservedLeaveBy = baseItinerary.mustReturnByMinute - baseItinerary.returnBufferMinutes
        if (safeDelay == 0) {
            return com.example.domain.model.DelaySimulationResult(
                itinerary = baseItinerary,
                delayMinutes = 0,
                trimmedStopNames = emptyList(),
                preservedLeaveByMinute = preservedLeaveBy
            )
        }

        val currentDay = baseItinerary.days.firstOrNull()
            ?: return com.example.domain.model.DelaySimulationResult(
                itinerary = baseItinerary,
                delayMinutes = safeDelay,
                trimmedStopNames = emptyList(),
                preservedLeaveByMinute = preservedLeaveBy
            )

        val workingStops = currentDay.stops.toMutableList()
        if (workingStops.isEmpty()) {
            return com.example.domain.model.DelaySimulationResult(
                itinerary = baseItinerary,
                delayMinutes = safeDelay,
                trimmedStopNames = emptyList(),
                preservedLeaveByMinute = preservedLeaveBy
            )
        }

        val baseStartMinute = (workingStops.first().startMinuteOfDay - workingStops.first().travelMinutesFromPrev)
            .coerceAtLeast(6 * 60)
        val delayedStartMinute = baseStartMinute + safeDelay
        val safeDeadline = baseItinerary.mustReturnByMinute - baseItinerary.returnBufferMinutes.coerceAtLeast(15)

        fun reschedule(stops: List<Stop>): List<Stop> {
            var cursor = delayedStartMinute
            return stops.map { stop ->
                val arrival = cursor + stop.travelMinutesFromPrev
                cursor = arrival + stop.durationMinutes
                stop.copy(startMinuteOfDay = arrival)
            }
        }

        fun fitsCutoff(stops: List<Stop>): Boolean {
            if (stops.isEmpty()) return true
            val scheduled = reschedule(stops)
            val last = scheduled.last()
            return (last.endMinuteOfDay + last.returnMinutesToHub) <= safeDeadline
        }

        val trimmedNames = mutableListOf<String>()
        while (workingStops.isNotEmpty() && !fitsCutoff(workingStops)) {
            // Drop the lowest-priority stop (prefer trimming stops with lower offbeat value / higher time footprint; keep first iconic anchor when possible)
            val victimIndex = if (workingStops.size == 1) {
                0
            } else {
                workingStops.indices.minByOrNull { idx ->
                    val s = workingStops[idx]
                    val anchorBonus = if (idx == 0) 45 else 0
                    val freeBonus = if (s.entryFeeInr == 0) 15 else 0
                    anchorBonus + freeBonus + s.safetyScore / 2 - (s.durationMinutes / 3)
                } ?: (workingStops.lastIndex)
            }
            val removed = workingStops.removeAt(victimIndex)
            trimmedNames += removed.name.userScript
        }

        val finalStops = reschedule(workingStops)
        val leaveByLabel = scriptEngine.formatMinutesOfDay(preservedLeaveBy)
        val delayWarning = when {
            finalStops.isEmpty() ->
                "Transit Delay (+${safeDelay}m): Window too tight — trimmed all sightseeing (${trimmedNames.joinToString(", ")}) to guarantee your $leaveByLabel return cutoff."
            trimmedNames.isNotEmpty() ->
                "Transit Delay (+${safeDelay}m): Auto-trimmed ${trimmedNames.joinToString(", ")} to protect your $leaveByLabel return cutoff."
            else ->
                "Transit Delay (+${safeDelay}m): Tighter schedule absorbed — all stops still clear $leaveByLabel return cutoff."
        }

        val newTickets = finalStops.sumOf { it.entryFeeInr }
        val newFood = finalStops.sumOf { it.estimatedCostInr }
        val updatedDay = currentDay.copy(stops = finalStops)

        val updatedItinerary = baseItinerary.copy(
            days = listOf(updatedDay) + baseItinerary.days.drop(1),
            budgetBreakdown = baseItinerary.budgetBreakdown.copy(
                ticketsInr = newTickets,
                foodInr = if (finalStops.isEmpty()) 0 else newFood.coerceAtLeast(150)
            ),
            warnings = listOf(delayWarning) + baseItinerary.warnings.filterNot { it.startsWith("Transit Delay") }.take(2)
        )

        return com.example.domain.model.DelaySimulationResult(
            itinerary = updatedItinerary,
            delayMinutes = safeDelay,
            trimmedStopNames = trimmedNames,
            preservedLeaveByMinute = preservedLeaveBy
        )
    }
}
