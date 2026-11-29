package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Accessible
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backpack
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.Itinerary
import com.example.domain.model.ReplanTrigger
import com.example.domain.model.Stop
import com.example.domain.model.TripMode
import com.example.domain.model.TripPace
import com.example.domain.model.TripRequest
import com.example.platform.ExternalIntentHelper
import com.example.ui.components.BilingualPlaceBox
import com.example.ui.components.EcoLocalBadge
import com.example.ui.components.SafetyScoreBadge
import com.example.ui.components.ShowToDriverDialog
import com.example.ui.components.TourMateTopBar
import com.example.ui.theme.AlertOrange
import com.example.ui.theme.SafeGreen
import com.example.ui.viewmodel.TourMateMainViewModel
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TripPlannerFormScreen(
    viewModel: TourMateMainViewModel,
    onBack: () -> Unit,
    onItineraryGenerated: () -> Unit
) {
    val prefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val cities = remember(prefs.language) { viewModel.getCities() }

    var origin by remember { mutableStateOf("Current Location") }
    var destination by remember { mutableStateOf(viewModel.getSelectedCity().cityName) }
    var selectedMode by remember { mutableStateOf(TripMode.SINGLE_DAY) }
    var durationHours by remember { mutableIntStateOf(6) }
    var budgetInr by remember { mutableIntStateOf(2500) }
    var groupSize by remember { mutableIntStateOf(2) }
    var returnHour by remember { mutableIntStateOf(20) }
    var bufferMin by remember { mutableIntStateOf(45) }
    var pace by remember { mutableStateOf(TripPace.BALANCED) }
    var wheelchairOnly by remember { mutableStateOf(prefs.wheelchairOnlyFilter) }
    val interests = remember { mutableStateListOf("Nature", "Food", "Heritage") }
    val allInterests = listOf("Nature", "Food", "Heritage", "Spiritual", "Adventure", "Offbeat")

    Scaffold(
        topBar = {
            TourMateTopBar(
                title = "Smart Trip Planner",
                subtitle = "1 hour to 3+ days • Strict return-time guard",
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = origin,
                onValueChange = { origin = it },
                label = { Text("Origin City / Hub") },
                modifier = Modifier.fillMaxWidth().testTag("planner_origin_input"),
                singleLine = true
            )

            Text("Destination", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                cities.forEach { city ->
                    FilterChip(
                        selected = destination.equals(city.cityName, ignoreCase = true),
                        onClick = { destination = city.cityName },
                        label = { Text("${city.bilingualName.userScript} (${city.bilingualName.localScript})") }
                    )
                }
            }

            Text("Trip Duration Preset", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val presets = listOf(
                    Triple("1 Hour", TripMode.FREE_TIME, 1),
                    Triple("2-3 Hours", TripMode.FREE_TIME, 3),
                    Triple("Half Day (6h)", TripMode.FREE_TIME, 6),
                    Triple("1 Day", TripMode.SINGLE_DAY, 12),
                    Triple("2 Days", TripMode.MULTI_DAY, 48),
                    Triple("3+ Days", TripMode.MULTI_DAY, 72)
                )
                presets.forEach { (label, mode, hrs) ->
                    FilterChip(
                        selected = durationHours == hrs && selectedMode == mode,
                        onClick = {
                            selectedMode = mode
                            durationHours = hrs
                        },
                        label = { Text(label) }
                    )
                }
            }

            Text("Total Budget: ₹$budgetInr", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = budgetInr.toFloat(),
                onValueChange = { budgetInr = (it / 100f).roundToInt() * 100 },
                valueRange = 400f..15000f
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Group Size", style = MaterialTheme.typography.titleMedium)
                    Text(
                        when {
                            groupSize <= 2 -> "Bike taxi / Bus optimized"
                            groupSize <= 4 -> "Compact cab optimized"
                            else -> "Tempo Traveller / 7-seater"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { if (groupSize > 1) groupSize-- },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) { Icon(Icons.Rounded.Remove, contentDescription = "Decrease group size") }
                    Text("$groupSize", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    IconButton(
                        onClick = { if (groupSize < 12) groupSize++ },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) { Icon(Icons.Rounded.Add, contentDescription = "Increase group size") }
                }
            }

            Text("Must Return By: ${viewModel.formatTime(returnHour * 60)} (Buffer: ${bufferMin}m)", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = returnHour.toFloat(),
                onValueChange = { returnHour = it.roundToInt() },
                valueRange = 14f..23f,
                steps = 8
            )

            Text("Pace", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TripPace.entries.forEach { p ->
                    FilterChip(
                        selected = pace == p,
                        onClick = { pace = p },
                        label = { Text(p.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }

            Text("Interests", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                allInterests.forEach { tag ->
                    val on = tag in interests
                    FilterChip(
                        selected = on,
                        onClick = {
                            if (on && interests.size > 1) interests.remove(tag)
                            else if (!on) interests.add(tag)
                        },
                        label = { Text(tag) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Wheelchair-Accessible Spots Only", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = wheelchairOnly, onCheckedChange = { wheelchairOnly = it })
            }

            Button(
                onClick = {
                    val startMin = if (selectedMode == TripMode.FREE_TIME) (returnHour - durationHours.coerceAtMost(6)).coerceAtLeast(9) * 60 else 9 * 60
                    viewModel.generateItinerary(
                        TripRequest(
                            origin = origin,
                            destination = destination,
                            mode = selectedMode,
                            durationHours = durationHours,
                            windowStartMinute = startMin,
                            mustReturnByMinute = returnHour * 60,
                            returnBufferMinutes = bufferMin,
                            budgetInr = budgetInr,
                            groupSize = groupSize,
                            interests = interests.toList(),
                            pace = pace,
                            wheelchairOnly = wheelchairOnly
                        )
                    )
                    onItineraryGenerated()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("generate_itinerary_button")
            ) {
                Text("Build Safe Itinerary")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItineraryScreen(
    viewModel: TourMateMainViewModel,
    onBack: () -> Unit,
    onOpenPlaceDetail: (cityId: String, stopId: String) -> Unit,
    onOpenBudgetCompare: () -> Unit
) {
    val context = LocalContext.current
    val itinerary by viewModel.currentItinerary.collectAsStateWithLifecycle()
    val prefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val selectedTier by viewModel.selectedWhatIfTier.collectAsStateWithLifecycle()
    val simulatedDelay by viewModel.simulatedDelayMinutes.collectAsStateWithLifecycle()
    val trimmedStopNames by viewModel.trimmedStopNames.collectAsStateWithLifecycle()
    val packingItems by viewModel.packingItems.collectAsStateWithLifecycle()
    val phrases by viewModel.phrases.collectAsStateWithLifecycle()

    // 0 = Timeline, 1 = Map Route, 2 = Trip Essentials
    var activeTabIndex by remember { mutableIntStateOf(0) }
    var selectedDayIndex by remember { mutableIntStateOf(0) }
    var driverCardStop by remember { mutableStateOf<Stop?>(null) }

    val activePlan: Itinerary? = itinerary
    val city = viewModel.getSelectedCity()

    if (driverCardStop != null && activePlan != null) {
        ShowToDriverDialog(
            place = driverCardStop!!.name,
            busBoard = driverCardStop!!.busBoardRoute,
            returnHub = activePlan.returnHub,
            onDismiss = { driverCardStop = null }
        )
    }

    Scaffold(
        topBar = {
            TourMateTopBar(
                title = activePlan?.title ?: "Itinerary",
                subtitle = activePlan?.let { "${it.destination} • ${it.destinationLocalScript}" },
                onBack = onBack
            )
        }
    ) { padding ->
        if (activePlan == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Generate a plan first to see your timeline.")
            }
            return@Scaffold
        }

        val currentDay = activePlan.days.getOrElse(selectedDayIndex) { activePlan.days.first() }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Return-Time Safety Guard Banner
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Must Return By ${viewModel.formatTime(activePlan.mustReturnByMinute)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            SafetyScoreBadge(activePlan.safetyScore)
                        }
                        Text(
                            "Leave final stop by ${viewModel.formatTime(activePlan.mustReturnByMinute - activePlan.returnBufferMinutes)} (${activePlan.returnBufferMinutes}m safety buffer) -> ${activePlan.returnHub.userScript} (${activePlan.returnHub.localScript})",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (activePlan.clarifyingFollowUp.isNotBlank()) {
                            Text(
                                "TourMate asks: ${activePlan.clarifyingFollowUp}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Warnings
            if (activePlan.warnings.isNotEmpty()) {
                item {
                    Surface(
                        color = AlertOrange.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            activePlan.warnings.forEach { warn ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = AlertOrange, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(warn, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }

            // 3-Tab Segmented Switch: Timeline | Map Route | Trip Essentials
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = activeTabIndex == 0,
                        onClick = { activeTabIndex = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 3),
                        icon = { Icon(Icons.Rounded.Timeline, contentDescription = null) },
                        modifier = Modifier.testTag("tab_timeline")
                    ) { Text("Timeline", maxLines = 1) }
                    SegmentedButton(
                        selected = activeTabIndex == 1,
                        onClick = { activeTabIndex = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 3),
                        icon = { Icon(Icons.Rounded.Map, contentDescription = null) },
                        modifier = Modifier.testTag("tab_map")
                    ) { Text("Map", maxLines = 1) }
                    SegmentedButton(
                        selected = activeTabIndex == 2,
                        onClick = { activeTabIndex = 2 },
                        shape = SegmentedButtonDefaults.itemShape(2, 3),
                        icon = { Icon(Icons.Rounded.Backpack, contentDescription = null) },
                        modifier = Modifier.testTag("tab_essentials")
                    ) { Text("Essentials", maxLines = 1) }
                }
            }

            if (activeTabIndex == 2) {
                // TRIP ESSENTIALS TAB: Tailored Packing Checklist + Offline Survival Card
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Backpack, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text("Smart Packing Checklist", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("${activePlan.destination} • ${activePlan.durationLabel} • ${selectedTier.label} Mode", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            packingItems.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { viewModel.togglePackingItem(item.id, !item.checked) }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = item.checked,
                                        onCheckedChange = { viewModel.togglePackingItem(item.id, it) }
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(item.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(item.reason, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                // Offline Local Survival Card
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Shield, contentDescription = null, tint = SafeGreen)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text("Offline Local Survival Card", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("Emergency numbers, local phrases & 1-tap geo: map links", style = MaterialTheme.typography.labelSmall)
                                }
                            }

                            Text("Emergency Helplines (Tap to Dial)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("112" to "SOS 112", "181" to "Women 181", "108" to "Ambulance 108", "139" to "Rail 139").forEach { (num, lbl) ->
                                    AssistChip(
                                        onClick = { ExternalIntentHelper.dialEmergencyNumber(context, num) },
                                        leadingIcon = { Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        label = { Text(lbl) }
                                    )
                                }
                            }
                            city.emergencyStations.take(2).forEach { st ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${st.name} (${st.area}, ${st.distanceKm} km)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    OutlinedButton(onClick = { ExternalIntentHelper.dialEmergencyNumber(context, st.phone) }) {
                                        Text(st.phone)
                                    }
                                }
                            }

                            Text("1-Tap Geo / Google Maps Deep Links", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            val geoTargets = remember(activePlan, city) { viewModel.getSurvivalGeoTargets() }
                            geoTargets.forEach { target ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { ExternalIntentHelper.openGeoLocation(context, target.latitude, target.longitude, target.label) }
                                        .testTag("geo_link_${target.label.hashCode()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Column {
                                                Text(target.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                                Text(target.areaHint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        Text("Open Map", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            Text("Essential Local Phrases", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            phrases.take(4).forEach { p ->
                                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                            Spacer(Modifier.width(6.dp))
                                            Text(p.english, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                        }
                                        Text("தமிழ்: ${p.tamil} (${p.tamilTranslit})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        Text("हिन्दी: ${p.hindi} (${p.hindiTranslit})", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Interactive What-If Tier Switcher + Transit Delay Guard + Replan Chips
                item {
                    // What-If Budget Tier Quick Switcher
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("What-If Tier: ${selectedTier.label}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text("Total ₹${activePlan.budgetBreakdown.totalInr}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                com.example.domain.model.WhatIfBudgetTier.entries.forEach { tier ->
                                    FilterChip(
                                        selected = selectedTier == tier,
                                        onClick = { viewModel.selectWhatIfTier(tier) },
                                        label = { Text(tier.label) }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // Transit Delay Simulator / Return-Time Guard Adjuster
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (simulatedDelay > 0) AlertOrange.copy(alpha = 0.14f)
                            else SafeGreen.copy(alpha = 0.10f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "Transit Delay Simulator (Protects ${viewModel.formatTime(activePlan.mustReturnByMinute)} Cutoff)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(0, 30, 60, 90, 120).forEach { mins ->
                                    FilterChip(
                                        selected = simulatedDelay == mins,
                                        onClick = { viewModel.simulateTransitDelay(mins) },
                                        label = { Text(if (mins == 0) "On Time" else "+${mins}m") },
                                        modifier = Modifier.testTag("delay_chip_$mins")
                                    )
                                }
                            }
                            if (simulatedDelay > 0) {
                                Text(
                                    if (trimmedStopNames.isNotEmpty())
                                        "Auto-trimmed ${trimmedStopNames.joinToString(", ")} so you still reach ${activePlan.returnHub.userScript} on time."
                                    else
                                        "+${simulatedDelay}m delay absorbed cleanly without missing your return cutoff.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (trimmedStopNames.isNotEmpty()) AlertOrange else SafeGreen,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    if (activePlan.days.size > 1) {
                        Spacer(Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(activePlan.days.indices.toList()) { idx ->
                                FilterChip(
                                    selected = selectedDayIndex == idx,
                                    onClick = { selectedDayIndex = idx },
                                    label = { Text(activePlan.days[idx].label) }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReplanTrigger.entries.forEach { trigger ->
                            AssistChip(
                                onClick = { viewModel.replanCurrent(trigger) },
                                label = { Text(trigger.promptLabel, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                if (activeTabIndex == 1) {
                    item {
                        val stops = currentDay.stops
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Route Coordinates & Key-Free Map Links", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Works 100% offline with zero API keys. Tap any stop below to launch turn-by-turn navigation in Maps:",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                stops.forEachIndexed { i, stop ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { ExternalIntentHelper.openGeoLocation(context, stop.latitude, stop.longitude, stop.name.userScript) }
                                            .minimumInteractiveComponentSize()
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${i + 1}. ${stop.name.userScript} (${stop.travelMinutesFromPrev}m travel)", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                                        Text("Open Maps", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }

                items(currentDay.stops, key = { "${currentDay.dayNumber}_${it.id}" }) { stop ->
                    StopTimelineCard(
                        stop = stop,
                        timeLabel = "${viewModel.formatTime(stop.startMinuteOfDay)} – ${viewModel.formatTime(stop.endMinuteOfDay)}",
                        onShowDriver = { driverCardStop = stop },
                        onOpenDetails = { onOpenPlaceDetail(stop.cityId, stop.id) }
                    )
                }
            }

            // Action Buttons Footer
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Estimated Total (${selectedTier.label}): ₹${activePlan.budgetBreakdown.totalInr}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (activePlan.moneySavedNote.isNotBlank()) {
                            Text(activePlan.moneySavedNote, style = MaterialTheme.typography.bodyMedium, color = SafeGreen)
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val summary = viewModel.buildWhatsAppTripCard()
                                    ExternalIntentHelper.shareTripCardToWhatsApp(context, summary)
                                },
                                modifier = Modifier.testTag("share_trip_card_btn")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Share Trip Card")
                            }
                            FilledTonalButton(
                                onClick = { viewModel.saveCurrentItinerary() },
                                modifier = Modifier.testTag("save_trip_button")
                            ) {
                                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save Offline & Cloud")
                            }
                            FilledTonalButton(onClick = { viewModel.scheduleLeaveByNudge() }) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Arm Leave-By Nudge")
                            }
                            OutlinedButton(onClick = { ExternalIntentHelper.exportItineraryToCalendar(context, activePlan) }) {
                                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add to Calendar")
                            }
                            OutlinedButton(onClick = onOpenBudgetCompare) {
                                Text("Fares, Rooms & Split")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StopTimelineCard(
    stop: Stop,
    timeLabel: String,
    onShowDriver: () -> Unit,
    onOpenDetails: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenDetails)
            .testTag("stop_card_${stop.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(timeLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                SafetyScoreBadge(stop.safetyScore)
            }

            BilingualPlaceBox(bilingualText = stop.name)
            Text(stop.description, style = MaterialTheme.typography.bodyMedium)

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AssistChip(onClick = onOpenDetails, label = { Text("Entry ₹${stop.entryFeeInr} • Est ₹${stop.estimatedCostInr}") })
                AssistChip(onClick = onOpenDetails, label = { Text("Travel ${stop.travelMinutesFromPrev}m") })
                AssistChip(onClick = onOpenDetails, label = { Text("Offbeat ${stop.offbeatScore}%") })
                if (stop.wheelchairAccessible) {
                    AssistChip(
                        onClick = onOpenDetails,
                        leadingIcon = { Icon(Icons.Rounded.Accessible, contentDescription = "Wheelchair accessible", modifier = Modifier.size(16.dp)) },
                        label = { Text("Accessible") }
                    )
                }
                stop.ecoLocalBadge?.let { EcoLocalBadge(it) }
            }

            Text("Dress code: ${stop.dressCode} • Best: ${stop.bestTimeOfDay}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = onShowDriver,
                    modifier = Modifier.testTag("show_driver_button_${stop.id}")
                ) {
                    Icon(Icons.Rounded.DirectionsBus, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Show to Driver")
                }
                OutlinedButton(onClick = onOpenDetails) {
                    Text("Local Intel")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FreeTimeScreen(
    viewModel: TourMateMainViewModel,
    onBack: () -> Unit,
    onOpenItinerary: () -> Unit
) {
    val itinerary by viewModel.currentItinerary.collectAsStateWithLifecycle()
    val prefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val cities = remember(prefs.language) { viewModel.getCities() }

    var city by remember { mutableStateOf(viewModel.getSelectedCity().cityName) }
    var startHour by remember { mutableIntStateOf(14) }
    var departHour by remember { mutableIntStateOf(20) }
    var busDelayed2h by remember { mutableStateOf(false) }
    var countdownText by remember { mutableStateOf("--:--:--") }

    val effectiveReturnMin = (departHour * 60) + if (busDelayed2h) 120 else 0
    val leaveByMin = effectiveReturnMin - 45

    // Live countdown ticker until leave-by time (relative to current time of day, wrapping safely)
    LaunchedEffect(leaveByMin) {
        while (true) {
            val now = Calendar.getInstance()
            val nowSec = now.get(Calendar.HOUR_OF_DAY) * 3600 + now.get(Calendar.MINUTE) * 60 + now.get(Calendar.SECOND)
            var diffSec = (leaveByMin * 60) - nowSec
            if (diffSec < 0) diffSec += 24 * 3600
            val h = diffSec / 3600
            val m = (diffSec % 3600) / 60
            val s = diffSec % 60
            countdownText = String.format("%02dh %02dm %02ds", h, m, s)
            delay(1000L)
        }
    }

    Scaffold(
        topBar = {
            TourMateTopBar(
                title = "Free Time Mode",
                subtitle = "Gap filler with strict return-time buffer",
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Live Leave-By Countdown Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AccessTime, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("LEAVE FOR BUS / TRAIN IN", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = countdownText,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("freetime_countdown_text")
                    )
                    Text(
                        "Leave by ${viewModel.formatTime(leaveByMin)} (45m safety buffer before ${viewModel.formatTime(effectiveReturnMin)})",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            Text("Where are you waiting?", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                cities.forEach { c ->
                    FilterChip(
                        selected = city.equals(c.cityName, ignoreCase = true),
                        onClick = { city = c.cityName },
                        label = { Text(c.cityName) }
                    )
                }
            }

            Text("Free Window Start: ${viewModel.formatTime(startHour * 60)}", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = startHour.toFloat(),
                onValueChange = { startHour = it.roundToInt().coerceAtMost(departHour - 1) },
                valueRange = 7f..20f
            )

            Text("Bus / Train Departure: ${viewModel.formatTime(departHour * 60)}", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = departHour.toFloat(),
                onValueChange = { departHour = it.roundToInt().coerceAtLeast(startHour + 1) },
                valueRange = 10f..23f
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Bus / Train delayed by 2 hours", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = busDelayed2h, onCheckedChange = { busDelayed2h = it })
            }

            Button(
                onClick = {
                    val gapHours = ((effectiveReturnMin - startHour * 60) / 60).coerceAtLeast(1)
                    viewModel.generateItinerary(
                        TripRequest(
                            destination = city,
                            mode = TripMode.FREE_TIME,
                            durationHours = gapHours,
                            windowStartMinute = startHour * 60,
                            mustReturnByMinute = effectiveReturnMin,
                            returnBufferMinutes = 45,
                            budgetInr = 1200
                        )
                    )
                    onOpenItinerary()
                },
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("freetime_fill_button")
            ) {
                Text("Fill My Free Window Safely")
            }

            OutlinedButton(
                onClick = { viewModel.scheduleLeaveByNudge() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Arm Background Reminder & Notification")
            }

            itinerary?.let { plan ->
                Text("Current Fitted Stops (${plan.days.firstOrNull()?.stops?.size ?: 0})", style = MaterialTheme.typography.titleMedium)
                plan.days.firstOrNull()?.stops?.forEach { s ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("${s.name.userScript} • ${s.name.localScript}", style = MaterialTheme.typography.titleMedium)
                                Text("${viewModel.formatTime(s.startMinuteOfDay)} – ${viewModel.formatTime(s.endMinuteOfDay)} • Return ${s.returnMinutesToHub}m", style = MaterialTheme.typography.bodyMedium)
                            }
                            Text("₹${s.entryFeeInr + s.estimatedCostInr}", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
