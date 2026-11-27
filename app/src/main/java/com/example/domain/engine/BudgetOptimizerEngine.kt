package com.example.domain.engine

import com.example.domain.model.BudgetBreakdown
import com.example.domain.model.Expense
import com.example.domain.model.StayOption
import com.example.domain.model.TransportOption
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

data class SettlementLine(
    val memberName: String,
    val paidInr: Int,
    val fairShareInr: Int,
    val netBalanceInr: Int // positive = owed back, negative = owes group
)

@Singleton
class BudgetOptimizerEngine @Inject constructor() {

    fun recommendLocalVehicleForGroup(groupSize: Int): String = when {
        groupSize <= 1 -> "Bike Taxi / City Bus / Rented Two-Wheeler (lowest cost for solo travel)"
        groupSize == 2 -> "Rented Two-Wheeler or State Bus (best cost-per-km for 2 travelers)"
        groupSize in 3..4 -> "Compact Cab / Auto Share (splits well across 3-4 people)"
        else -> "7-Seater SUV or Tempo Traveller (keeps 5+ travelers together and cheaper per head)"
    }

    fun compareTransportMixes(
        distanceKm: Int,
        groupSize: Int,
        days: Int,
        destination: String
    ): List<TransportOption> {
        val safeGroup = groupSize.coerceAtLeast(1)
        val safeDays = days.coerceAtLeast(1)
        val roundTripKm = distanceKm * 2

        // Option 1: Own Car (fuel + toll + parking + driver fatigue)
        val ownCarTotal = ((roundTripKm * 9.5) + (safeDays * 300) + 450).roundToInt()
        val ownCarMinutes = ((roundTripKm / 52.0) * 60).roundToInt()

        // Option 2: Express Bus / Train + Local Two-Wheeler or Cab based on group size
        val intercityPerPerson = (distanceKm * 1.45).roundToInt().coerceAtLeast(180)
        val localVehiclePerDay = when {
            safeGroup <= 2 -> 450
            safeGroup in 3..4 -> 1400
            else -> 2400
        }
        val transitMixTotal = (intercityPerPerson * 2 * safeGroup) + (localVehiclePerDay * safeDays)
        val transitMixMinutes = ((roundTripKm / 46.0) * 60).roundToInt()

        // Option 3: Full-trip private cab / Tempo
        val perKmRate = if (safeGroup <= 4) 15 else 22
        val privateCabTotal = (roundTripKm * perKmRate) + (safeDays * 500)
        val privateCabMinutes = ((roundTripKm / 54.0) * 60).roundToInt()

        val recommendedMix = transitMixTotal <= ownCarTotal

        return listOf(
            TransportOption(
                id = "mix_bus_local",
                title = if (safeGroup <= 2) "Bus / Train + Local Two-Wheeler" else "Bus / Train + Local Shared Cab",
                modeSummary = "Overnight TNSTC / Express Train to $destination + ${recommendLocalVehicleForGroup(safeGroup)}",
                totalCostInr = transitMixTotal,
                totalMinutes = transitMixMinutes,
                comfortScore = if (safeGroup <= 2) 8 else 9,
                recommendedForGroup = recommendLocalVehicleForGroup(safeGroup),
                isRecommended = recommendedMix,
                bookingPartner = "RedBus / IRCTC",
                bookingUrl = "https://www.redbus.in"
            ),
            TransportOption(
                id = "own_car",
                title = "Own Car (${roundTripKm} km round trip)",
                modeSummary = "Fuel + FASTag tolls + hill/city parking fees",
                totalCostInr = ownCarTotal,
                totalMinutes = ownCarMinutes,
                comfortScore = 8,
                recommendedForGroup = "Best if carrying heavy family luggage",
                isRecommended = !recommendedMix,
                bookingPartner = "NHAI FASTag",
                bookingUrl = "https://maps.google.com"
            ),
            TransportOption(
                id = "private_cab",
                title = if (safeGroup <= 4) "Outstation Cab" else "Tempo Traveller / 7-Seater",
                modeSummary = "Door-to-door chauffeur with driver bata",
                totalCostInr = privateCabTotal,
                totalMinutes = privateCabMinutes,
                comfortScore = 9,
                recommendedForGroup = if (safeGroup >= 5) "Ideal for 5+ travelers" else "Higher cost for small groups",
                isRecommended = false,
                bookingPartner = "ixigo Cabs",
                bookingUrl = "https://www.ixigo.com"
            )
        )
    }

    fun calculateStaySavings(stays: List<StayOption>, nights: Int): String {
        val outskirts = stays.filter { it.isOutskirts }.minByOrNull { it.pricePerNightInr } ?: return ""
        val totalSaved = outskirts.savingsPerNightInr * nights.coerceAtLeast(1)
        if (totalSaved <= 0) return ""
        return "Stay in ${outskirts.areaName} (${outskirts.commuteMinutesToCenter}m away) to save ₹$totalSaved — spend it on local food trails, heritage workshops, or boating!"
    }

    fun buildBreakdown(
        transportInr: Int,
        stayInr: Int,
        foodInr: Int,
        ticketsInr: Int
    ): BudgetBreakdown {
        val subtotal = transportInr + stayInr + foodInr + ticketsInr
        val buffer = (subtotal * 0.10).roundToInt().coerceAtLeast(100)
        return BudgetBreakdown(
            transportInr = transportInr,
            stayInr = stayInr,
            foodInr = foodInr,
            ticketsInr = ticketsInr,
            bufferInr = buffer
        )
    }

    fun calculateGroupBalances(
        expenses: List<Expense>,
        memberNames: List<String>
    ): List<SettlementLine> {
        if (memberNames.isEmpty()) return emptyList()
        val totalSpend = expenses.sumOf { it.amountInr }
        val fairShare = (totalSpend.toDouble() / memberNames.size).roundToInt()

        return memberNames.map { name ->
            val paid = expenses.filter { it.paidByName.equals(name, ignoreCase = true) }.sumOf { it.amountInr }
            SettlementLine(
                memberName = name,
                paidInr = paid,
                fairShareInr = fairShare,
                netBalanceInr = paid - fairShare
            )
        }
    }
}
