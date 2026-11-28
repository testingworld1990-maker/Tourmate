package com.example

import com.example.data.seed.SeedCityCatalog
import com.example.domain.engine.BilingualScriptEngine
import com.example.domain.engine.BudgetOptimizerEngine
import com.example.domain.engine.PackingListGenerator
import com.example.domain.engine.ReturnTimeSafetyEngine
import com.example.domain.model.AppLanguage
import com.example.domain.model.BilingualText
import com.example.domain.model.DayPlan
import com.example.domain.model.Expense
import com.example.domain.model.ExpenseCategory
import com.example.domain.model.Itinerary
import com.example.domain.model.ReplanTrigger
import com.example.domain.model.TripMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TourMateDomainTest {

    private val scriptEngine = BilingualScriptEngine()
    private val safetyEngine = ReturnTimeSafetyEngine(scriptEngine)
    private val budgetEngine = BudgetOptimizerEngine()
    private val seedCatalog = SeedCityCatalog()

    @Test
    fun fitStopsIntoWindow_neverSchedulesPastReturnBuffer() {
        val city = seedCatalog.getCity("coimbatore", AppLanguage.TAMIL)
        val mustReturnBy = 20 * 60 // 8:00 PM
        val buffer = 45

        val result = safetyEngine.fitStopsIntoWindow(
            candidates = city.stops,
            windowStartMinute = 14 * 60, // 2:00 PM
            mustReturnByMinute = mustReturnBy,
            safetyBufferMinutes = buffer,
            maxBudgetInr = 2000
        )

        assertTrue("Should fit at least one stop in 6 hours", result.scheduledStops.isNotEmpty())
        result.scheduledStops.forEach { stop ->
            assertTrue(
                "Stop ${stop.id} must finish with travel + buffer before deadline",
                stop.endMinuteOfDay + stop.returnMinutesToHub <= mustReturnBy - buffer
            )
        }
    }

    @Test
    fun fitStopsIntoWindow_tightWindow_skipsEverythingSafely() {
        val city = seedCatalog.getCity("coimbatore", AppLanguage.ENGLISH)
        val result = safetyEngine.fitStopsIntoWindow(
            candidates = city.stops,
            windowStartMinute = 19 * 60 + 20, // 7:20 PM
            mustReturnByMinute = 20 * 60,     // 8:00 PM
            safetyBufferMinutes = 45,
            maxBudgetInr = 2000
        )
        assertTrue(result.scheduledStops.isEmpty())
    }

    @Test
    fun replanForTrigger_rainSwapsOutdoorStopsIndoors_andDelayExtendsDeadline() {
        val city = seedCatalog.getCity("kodaikanal", AppLanguage.ENGLISH)
        val fit = safetyEngine.fitStopsIntoWindow(
            candidates = city.stops,
            windowStartMinute = 10 * 60,
            mustReturnByMinute = 18 * 60,
            safetyBufferMinutes = 45,
            maxBudgetInr = 3000
        )
        val base = Itinerary(
            id = "test_kodai",
            title = "Kodaikanal • 1-Day Plan",
            origin = "Madurai",
            destination = "Kodaikanal",
            destinationLocalScript = "கொடைக்கானல்",
            mode = TripMode.SINGLE_DAY,
            durationLabel = "1 day",
            mustReturnByMinute = 18 * 60,
            returnBufferMinutes = 45,
            returnHub = BilingualText("Bus Stand", "பேருந்து நிலையம்", "Bus Stand"),
            safetyScore = 90,
            days = listOf(DayPlan(1, "Day 1", fit.scheduledStops)),
            budgetBreakdown = budgetEngine.buildBreakdown(400, 0, 400, 100),
            stays = city.stays,
            transportOptions = emptyList(),
            moneySavedNote = "",
            warnings = emptyList(),
            clarifyingFollowUp = ""
        )

        val rainPlan = safetyEngine.replanForTrigger(base, ReplanTrigger.RAINING, city.stops)
        assertFalse(rainPlan.days.first().stops.any { it.isOutdoor })

        val delayedPlan = safetyEngine.replanForTrigger(base, ReplanTrigger.BUS_DELAYED, city.stops)
        assertEquals(base.mustReturnByMinute + 120, delayedPlan.mustReturnByMinute)
    }

    @Test
    fun budgetOptimizer_outskirtsSavesMoney_andGroupVehiclesMatchSize() {
        val city = seedCatalog.getCity("kodaikanal")
        val note = budgetEngine.calculateStaySavings(city.stays, nights = 2)
        assertTrue(note.contains("save ₹"))

        assertTrue(budgetEngine.recommendLocalVehicleForGroup(2).contains("Two-Wheeler"))
        assertTrue(budgetEngine.recommendLocalVehicleForGroup(4).contains("Cab"))
        assertTrue(budgetEngine.recommendLocalVehicleForGroup(7).contains("Tempo Traveller"))
    }

    @Test
    fun groupExpenseSplitter_calculatesAccurateNetBalances() {
        val expenses = listOf(
            Expense(id = "e1", paidByName = "Arun", title = "Bus", category = ExpenseCategory.TRANSPORT, amountInr = 900),
            Expense(id = "e2", paidByName = "Priya", title = "Lunch", category = ExpenseCategory.FOOD, amountInr = 300)
        )
        val settlements = budgetEngine.calculateGroupBalances(expenses, listOf("Arun", "Priya", "Karthik"))
        val arun = settlements.first { it.memberName == "Arun" }
        val priya = settlements.first { it.memberName == "Priya" }
        val karthik = settlements.first { it.memberName == "Karthik" }

        assertEquals(500, arun.netBalanceInr)
        assertEquals(-100, priya.netBalanceInr)
        assertEquals(-400, karthik.netBalanceInr)
    }

    @Test
    fun packingListGenerator_addsRainGearWhenRainLikely() {
        val list = PackingListGenerator().generate(
            cityId = "kodaikanal",
            mode = TripMode.MULTI_DAY,
            interests = listOf("Nature"),
            rainLikely = true
        )
        assertTrue(list.any { it.label.contains("Rain", ignoreCase = true) })
        assertTrue(list.any { it.label.contains("Fleece", ignoreCase = true) })
    }

    @Test
    fun parseTravelIntakeJson_extractsConfirmedFields_andIgnoresSpokenPrompts() {
        val spokenConfirmation = "Madurai to Vadalur, one day, 8:30 to 6, one thousand rupees per person, no stay, in English. Shall I plan this?"
        assertEquals(null, com.example.data.firebase.parseTravelIntakeJson(spokenConfirmation))

        val rawJson = """
            ```json
            {
              "origin": "Madurai",
              "destinations": "Vadalur",
              "travel_date": "flexible",
              "duration": "1 day",
              "start_time": "08:30",
              "end_time": "18:00",
              "budget_amount": 1000,
              "currency": "INR",
              "budget_scope": "per_person",
              "stay_plan": "No stay",
              "group_type": "solo adult",
              "group_size": 1,
              "transport_mode": "public transport",
              "interests": "none specified",
              "language": "English"
            }
            ```
        """.trimIndent()
        val parsed = com.example.data.firebase.parseTravelIntakeJson(rawJson)
        assertTrue(parsed != null)
        val (spec, pretty) = parsed!!
        assertEquals("Madurai", spec.origin)
        assertEquals("Vadalur", spec.destinations)
        assertEquals(1000, spec.budgetAmount)
        assertEquals("08:30", spec.startTime)
        assertEquals("18:00", spec.endTime)
        assertTrue(pretty.contains("\"origin\": \"Madurai\""))
    }
}
