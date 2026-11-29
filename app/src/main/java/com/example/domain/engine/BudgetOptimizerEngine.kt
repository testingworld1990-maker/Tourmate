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

    fun calculatePairwiseSettlements(
        expenses: List<Expense>,
        memberNames: List<String>
    ): List<com.example.domain.model.PairwiseSettlement> {
        val balances = calculateGroupBalances(expenses, memberNames)
        if (balances.isEmpty()) return emptyList()

        val debtors = balances.filter { it.netBalanceInr < 0 }
            .map { it.memberName to (-it.netBalanceInr) }
            .toMutableList()
        val creditors = balances.filter { it.netBalanceInr > 0 }
            .map { it.memberName to it.netBalanceInr }
            .toMutableList()

        val settlements = mutableListOf<com.example.domain.model.PairwiseSettlement>()
        var dIdx = 0
        var cIdx = 0
        while (dIdx < debtors.size && cIdx < creditors.size) {
            val (dName, dAmt) = debtors[dIdx]
            val (cName, cAmt) = creditors[cIdx]
            val transfer = minOf(dAmt, cAmt)
            if (transfer > 0) {
                settlements += com.example.domain.model.PairwiseSettlement(
                    fromName = dName,
                    toName = cName,
                    amountInr = transfer
                )
            }
            val dRem = dAmt - transfer
            val cRem = cAmt - transfer
            if (dRem <= 0) dIdx++ else debtors[dIdx] = dName to dRem
            if (cRem <= 0) cIdx++ else creditors[cIdx] = cName to cRem
        }
        return settlements
    }

    fun buildClearFareTable(
        distanceKm: Int = 180,
        groupSize: Int = 2,
        destination: String = "Destination"
    ): List<com.example.domain.model.FareComparisonItem> =
        buildTieredFareTable(
            tier = com.example.domain.model.WhatIfBudgetTier.BACKPACKER,
            distanceKm = distanceKm,
            groupSize = groupSize,
            destination = destination
        )

    fun buildTieredFareTable(
        tier: com.example.domain.model.WhatIfBudgetTier = com.example.domain.model.WhatIfBudgetTier.BACKPACKER,
        distanceKm: Int = 180,
        groupSize: Int = 2,
        destination: String = "Destination"
    ): List<com.example.domain.model.FareComparisonItem> {
        val safeKm = distanceKm.coerceIn(10, 1200)
        val safeGroup = groupSize.coerceAtLeast(1)
        val roundTripKm = safeKm * 2

        val busPerPerson = when (tier) {
            com.example.domain.model.WhatIfBudgetTier.BACKPACKER -> (safeKm * 1.15).roundToInt().coerceAtLeast(35) * 2
            com.example.domain.model.WhatIfBudgetTier.STANDARD -> (safeKm * 1.55).roundToInt().coerceAtLeast(50) * 2
            com.example.domain.model.WhatIfBudgetTier.COMFORT -> (safeKm * 2.10).roundToInt().coerceAtLeast(80) * 2
        }
        val trainPerPerson = when (tier) {
            com.example.domain.model.WhatIfBudgetTier.BACKPACKER -> (safeKm * 0.75).roundToInt().coerceAtLeast(30) * 2
            com.example.domain.model.WhatIfBudgetTier.STANDARD -> (safeKm * 1.10).roundToInt().coerceAtLeast(45) * 2
            com.example.domain.model.WhatIfBudgetTier.COMFORT -> (safeKm * 1.85).roundToInt().coerceAtLeast(75) * 2
        }
        val autoLocalTotal = (minOf(safeKm, 40) * 24).coerceIn(140, 950)
        val cabGroupTotal = (roundTripKm * if (tier == com.example.domain.model.WhatIfBudgetTier.COMFORT) 16 else 14) + 350
        val tempoGroupTotal = (roundTripKm * 21) + 500
        val cabHead = (if (safeGroup <= 4) cabGroupTotal else tempoGroupTotal) / safeGroup
        val cabSavedVsBus = (cabHead - busPerPerson).coerceAtLeast(120)

        return buildList {
            add(
                com.example.domain.model.FareComparisonItem(
                    modeName = when (tier) {
                        com.example.domain.model.WhatIfBudgetTier.BACKPACKER -> "TNSTC / Express Bus"
                        com.example.domain.model.WhatIfBudgetTier.STANDARD -> "SETC Semi-Sleeper / AC Bus"
                        com.example.domain.model.WhatIfBudgetTier.COMFORT -> "Volvo / AC Sleeper Coach"
                    },
                    farePerPersonInr = busPerPerson,
                    totalGroupFareInr = busPerPerson * safeGroup,
                    estDurationLabel = "${(safeKm / 42.0).roundToInt().coerceAtLeast(1)}h each way",
                    bestForNote = "Reliable road fare to $destination bus stand; frequent departures",
                    isBestBudget = true,
                    isRecommendedForTier = tier == com.example.domain.model.WhatIfBudgetTier.BACKPACKER,
                    whyPicked = com.example.domain.model.WhyPickedDetail(
                        summary = "Highest frequency public route directly into $destination main bus hub.",
                        costVsTimeTradeOff = "Saves ~₹$cabSavedVsBus/person vs cab for ~40m extra boarding & stop time",
                        comfortLevel = if (tier == com.example.domain.model.WhatIfBudgetTier.COMFORT) "8/10 • AC reclining coach" else "6/10 • Push-back / Express seat",
                        nightSafetyScore = 84
                    )
                )
            )
            add(
                com.example.domain.model.FareComparisonItem(
                    modeName = when (tier) {
                        com.example.domain.model.WhatIfBudgetTier.BACKPACKER -> "Express Train (2S / Passenger)"
                        com.example.domain.model.WhatIfBudgetTier.STANDARD -> "Express Train (CC / Sleeper)"
                        com.example.domain.model.WhatIfBudgetTier.COMFORT -> "Vande Bharat / AC Chair Car"
                    },
                    farePerPersonInr = trainPerPerson,
                    totalGroupFareInr = trainPerPerson * safeGroup,
                    estDurationLabel = "${(safeKm / 50.0).roundToInt().coerceAtLeast(1)}h each way",
                    bestForNote = "Cheapest intercity rail option; skip highway traffic",
                    isBestBudget = false,
                    isRecommendedForTier = tier == com.example.domain.model.WhatIfBudgetTier.STANDARD,
                    whyPicked = com.example.domain.model.WhyPickedDetail(
                        summary = "Fixed rail timetable protects your return cutoff without highway jams.",
                        costVsTimeTradeOff = "Saves ~₹${(cabHead - trainPerPerson).coerceAtLeast(150)}/person vs cab & beats bus speed by ~20m",
                        comfortLevel = if (tier == com.example.domain.model.WhatIfBudgetTier.COMFORT) "9/10 • Reserved AC Chair Car" else "7/10 • Steady rail ride + restrooms",
                        nightSafetyScore = 89
                    )
                )
            )
            add(
                com.example.domain.model.FareComparisonItem(
                    modeName = "Share-Auto / City Bus Hop",
                    farePerPersonInr = (autoLocalTotal / safeGroup.coerceAtMost(3)).coerceAtLeast(45),
                    totalGroupFareInr = autoLocalTotal,
                    estDurationLabel = "Local hub loops",
                    bestForNote = "Best for short <25 km city sightseeing hops",
                    isBestBudget = false,
                    isRecommendedForTier = false,
                    whyPicked = com.example.domain.model.WhyPickedDetail(
                        summary = "Eliminates idle parking wait fees between nearby temple/market stops.",
                        costVsTimeTradeOff = "Saves ~₹450 vs full-day cab idle charges for ~15m extra wait at stops",
                        comfortLevel = "6/10 • Breezy open-air local hop",
                        nightSafetyScore = 76
                    )
                )
            )
            add(
                com.example.domain.model.FareComparisonItem(
                    modeName = if (safeGroup <= 4) "Private Sedan Cab (4-Seater)" else "Tempo Traveller (7+ Seater)",
                    farePerPersonInr = cabHead,
                    totalGroupFareInr = if (safeGroup <= 4) cabGroupTotal else tempoGroupTotal,
                    estDurationLabel = "${(safeKm / 55.0).roundToInt().coerceAtLeast(1)}h door-to-door",
                    bestForNote = "Fastest door-to-door comfort (~Rs.${if (safeGroup <= 4) 14 else 21}/km + driver bata)",
                    isBestBudget = false,
                    isRecommendedForTier = tier == com.example.domain.model.WhatIfBudgetTier.COMFORT,
                    whyPicked = com.example.domain.model.WhyPickedDetail(
                        summary = "Door-to-door pickup eliminates bus-stand transfers & heavy luggage carrying.",
                        costVsTimeTradeOff = "Costs ₹$cabSavedVsBus/person more than bus, saving ~45–60m round-trip transfer time",
                        comfortLevel = "9/10 • Private AC cabin + luggage boot",
                        nightSafetyScore = 92
                    )
                )
            )
        }
    }

    fun buildRoomRentTiers(stays: List<StayOption>, cityName: String): List<com.example.domain.model.RoomRentTier> =
        buildTieredRoomRents(
            tier = com.example.domain.model.WhatIfBudgetTier.BACKPACKER,
            stays = stays,
            cityName = cityName
        )

    fun buildTieredRoomRents(
        tier: com.example.domain.model.WhatIfBudgetTier = com.example.domain.model.WhatIfBudgetTier.BACKPACKER,
        stays: List<StayOption>,
        cityName: String
    ): List<com.example.domain.model.RoomRentTier> {
        val outskirts = stays.firstOrNull { it.isOutskirts }
        val center = stays.firstOrNull { !it.isOutskirts }
        val centerRent = center?.pricePerNightInr ?: 2400
        val outskirtsRent = outskirts?.pricePerNightInr ?: 950

        return listOf(
            com.example.domain.model.RoomRentTier(
                tierName = "Budget Dormitory / Railway Retiring Room",
                areaLabel = "Near $cityName Junction / Main Bus Stand",
                rentPerNightInr = 450,
                savingsVsCenterInr = (centerRent - 450).coerceAtLeast(0),
                highlightNote = "Clean single-bed / locker option for solo travelers & overnight layovers",
                isBestValue = false,
                isRecommendedForTier = tier == com.example.domain.model.WhatIfBudgetTier.BACKPACKER,
                whyPicked = com.example.domain.model.WhyPickedDetail(
                    summary = "Lowest overnight cost right beside early-morning transit departures.",
                    costVsTimeTradeOff = "Saves ₹${(centerRent - 450).coerceAtLeast(0)}/night; shared dorm washroom, 0m bus-stand commute",
                    comfortLevel = "5/10 • Clean bunk + secure locker",
                    nightSafetyScore = 80
                )
            ),
            com.example.domain.model.RoomRentTier(
                tierName = outskirts?.name ?: "$cityName Outskirts Homestay",
                areaLabel = outskirts?.areaName ?: "Quiet Outskirts (~20m commute)",
                rentPerNightInr = outskirtsRent,
                savingsVsCenterInr = (centerRent - outskirtsRent).coerceAtLeast(0),
                highlightNote = outskirts?.comfortSummary ?: "Private room with 50%+ savings vs city center",
                isBestValue = true,
                isRecommendedForTier = tier == com.example.domain.model.WhatIfBudgetTier.BACKPACKER || tier == com.example.domain.model.WhatIfBudgetTier.STANDARD,
                whyPicked = com.example.domain.model.WhyPickedDetail(
                    summary = "Highest value-for-money private room vetted with local hosts.",
                    costVsTimeTradeOff = "Saves ₹${(centerRent - outskirtsRent).coerceAtLeast(0)}/night vs center for a ~${outskirts?.commuteMinutesToCenter ?: 25}m town bus ride",
                    comfortLevel = "8/10 • Quiet private room + local breakfast",
                    nightSafetyScore = 87
                )
            ),
            com.example.domain.model.RoomRentTier(
                tierName = "Standard Budget Lodge (Non-AC / AC)",
                areaLabel = "$cityName Transit Corridor",
                rentPerNightInr = 1350,
                savingsVsCenterInr = (centerRent - 1350).coerceAtLeast(0),
                highlightNote = "Walkable to bus stand, family-friendly private double room",
                isBestValue = false,
                isRecommendedForTier = tier == com.example.domain.model.WhatIfBudgetTier.STANDARD,
                whyPicked = com.example.domain.model.WhyPickedDetail(
                    summary = "Balanced private room within 5 minutes walk of main restaurants & autos.",
                    costVsTimeTradeOff = "Saves ₹${(centerRent - 1350).coerceAtLeast(0)}/night vs boutique center with zero outskirts commute",
                    comfortLevel = "7/10 • Private double room + 24h desk",
                    nightSafetyScore = 86
                )
            ),
            com.example.domain.model.RoomRentTier(
                tierName = center?.name ?: "$cityName Center Boutique Hotel",
                areaLabel = center?.areaName ?: "City Center",
                rentPerNightInr = centerRent,
                savingsVsCenterInr = 0,
                highlightNote = center?.comfortSummary ?: "Central location near main tourist landmarks",
                isBestValue = false,
                isRecommendedForTier = tier == com.example.domain.model.WhatIfBudgetTier.COMFORT,
                whyPicked = com.example.domain.model.WhyPickedDetail(
                    summary = "Prime well-lit central hub steps from major landmarks & late-night food.",
                    costVsTimeTradeOff = "Costs ₹${(centerRent - outskirtsRent).coerceAtLeast(0)}/night extra to save ~50m daily commute time",
                    comfortLevel = "9/10 • AC boutique room + elevator + room service",
                    nightSafetyScore = 93
                )
            )
        )
    }
}
