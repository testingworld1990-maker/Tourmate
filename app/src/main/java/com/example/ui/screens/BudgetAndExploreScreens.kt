package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.platform.ExternalIntentHelper
import com.example.platform.VoiceAssistantManager
import com.example.ui.auth.GoogleSignInButton
import com.example.ui.components.BilingualPlaceBox
import com.example.ui.components.EcoLocalBadge
import com.example.ui.components.SafetyScoreBadge
import com.example.ui.components.TourMateTopBar
import com.example.ui.theme.AlertOrange
import com.example.ui.theme.SafeGreen
import com.example.ui.viewmodel.GroupAndCommunityViewModel
import com.example.ui.viewmodel.TourMateMainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BudgetCompareScreen(
    viewModel: TourMateMainViewModel,
    communityVm: GroupAndCommunityViewModel,
    isSignedIn: Boolean = false,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val itinerary by viewModel.currentItinerary.collectAsStateWithLifecycle()
    val capacities by communityVm.placeCapacities.collectAsStateWithLifecycle()
    val selectedTier by viewModel.selectedWhatIfTier.collectAsStateWithLifecycle()

    val city = viewModel.getSelectedCity()
    val stays = itinerary?.stays ?: city.stays
    val transportOptions = itinerary?.transportOptions.orEmpty()
    val fareTable = remember(itinerary, city, selectedTier) { viewModel.getClearFareTable() }
    val roomTiers = remember(itinerary, city, selectedTier) { viewModel.getRoomRentTiers() }

    val expandedWhyMap = remember { mutableStateMapOf<String, Boolean>() }

    Scaffold(
        topBar = {
            TourMateTopBar(
                title = "Budget & Transport Optimizer",
                subtitle = "${city.cityName} • ${selectedTier.label} mode",
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Interactive What-If Budget Tier Switcher
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("What-If Budget Tier", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            itinerary?.let { itin ->
                                Text(
                                    "Est. ₹${itin.budgetBreakdown.totalInr}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            val tiers = com.example.domain.model.WhatIfBudgetTier.entries
                            tiers.forEachIndexed { idx, tier ->
                                SegmentedButton(
                                    selected = selectedTier == tier,
                                    onClick = { viewModel.selectWhatIfTier(tier) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, tiers.size),
                                    modifier = Modifier.testTag("tier_switch_${tier.name.lowercase()}")
                                ) {
                                    Text(tier.label, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        Text(selectedTier.tagline, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (!itinerary?.moneySavedNote.isNullOrBlank()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SafeGreen.copy(alpha = 0.14f)),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Savings, contentDescription = null, tint = SafeGreen)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                itinerary?.moneySavedNote.orEmpty(),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = SafeGreen
                            )
                        }
                    }
                }
            }

            item { Text("Bus Fare vs Cab Fare & Train Comparison", style = MaterialTheme.typography.titleLarge) }
            items(fareTable, key = { it.modeName }) { item ->
                val whyKey = "fare_${item.modeName}"
                val isExpanded = expandedWhyMap[whyKey] == true
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (item.isRecommendedForTier) SafeGreen.copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(item.modeName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("₹${item.farePerPersonInr}/head", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            "Group est: ₹${item.totalGroupFareInr} • ${item.estDurationLabel}" +
                                if (item.isRecommendedForTier) " • ${selectedTier.label} Pick"
                                else if (item.isBestBudget) " • Lowest Fare" else "",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (item.isRecommendedForTier || item.isBestBudget) SafeGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(item.bestForNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        WhyAiPickedExpandableBadge(
                            whyPicked = item.whyPicked,
                            expanded = isExpanded,
                            onToggle = { expandedWhyMap[whyKey] = !isExpanded },
                            testTag = "why_fare_${item.modeName.hashCode()}"
                        )
                    }
                }
            }

            item { Text("Room Rents & Stay Comparison", style = MaterialTheme.typography.titleLarge) }
            items(roomTiers, key = { it.tierName }) { tier ->
                val whyKey = "room_${tier.tierName}"
                val isExpanded = expandedWhyMap[whyKey] == true
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (tier.isRecommendedForTier) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(tier.tierName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("₹${tier.rentPerNightInr}/night", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            tier.areaLabel +
                                (if (tier.savingsVsCenterInr > 0) " • Saves ₹${tier.savingsVsCenterInr}/nt vs center" else "") +
                                (if (tier.isRecommendedForTier) " • ${selectedTier.label} Pick" else ""),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (tier.savingsVsCenterInr > 0 || tier.isRecommendedForTier) SafeGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(tier.highlightNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        WhyAiPickedExpandableBadge(
                            whyPicked = tier.whyPicked,
                            expanded = isExpanded,
                            onToggle = { expandedWhyMap[whyKey] = !isExpanded },
                            testTag = "why_room_${tier.tierName.hashCode()}"
                        )
                    }
                }
            }

            // Offline Group Expense Splitter (Zero Login Required)
            item {
                OfflineExpenseSplitterCard(viewModel = viewModel)
            }

            // One-Tap WhatsApp Share Summary Button
            item {
                Button(
                    onClick = {
                        val cardText = viewModel.buildWhatsAppTripCard()
                        ExternalIntentHelper.shareTripCardToWhatsApp(context, cardText)
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("share_trip_card_budget_btn")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Share Trip Card to WhatsApp")
                }
            }

            if (transportOptions.isNotEmpty()) {
                item { Text("Full Trip Transit Mixes", style = MaterialTheme.typography.titleLarge) }
            }
            items(transportOptions, key = { it.id }) { opt ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (opt.isRecommended) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(opt.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("₹${opt.totalCostInr}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(opt.modeSummary, style = MaterialTheme.typography.bodyMedium)
                        Text("Travel ~${opt.totalMinutes / 60}h ${opt.totalMinutes % 60}m • Comfort ${opt.comfortScore}/10 • ${opt.recommendedForGroup}", style = MaterialTheme.typography.labelSmall)
                        OutlinedButton(onClick = { ExternalIntentHelper.openBookingPartner(context, opt.bookingUrl) }) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Check ${opt.bookingPartner}")
                        }
                    }
                }
            }

            item { Text("Live Crowd Balancing & Stay Details", style = MaterialTheme.typography.titleLarge) }
            items(stays, key = { it.id }) { stay ->
                val liveDoc = capacities.firstOrNull { it.placeId == stay.id }
                val activeCount = liveDoc?.activeVisitorsCount?.toInt() ?: stay.activeVisitorsCount
                val maxCap = liveDoc?.maxCapacity?.toInt() ?: stay.maxCapacity
                val highDemand = activeCount >= (maxCap * 0.8f).toInt()

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Hotel, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(stay.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("${stay.areaName} (${stay.commuteMinutesToCenter}m to center)", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Text("₹${stay.pricePerNightInr}/nt", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }

                        if (stay.savingsPerNightInr > 0) {
                            Text("Saves ₹${stay.savingsPerNightInr}/night vs city center (₹${stay.cityCenterBaselineInr})", style = MaterialTheme.typography.labelLarge, color = SafeGreen)
                        }
                        Text(stay.comfortSummary, style = MaterialTheme.typography.bodyMedium)
                        stay.ecoLocalBadge?.let { EcoLocalBadge(it) }

                        Text("Area Demand: $activeCount / $maxCap active TourMate travelers", style = MaterialTheme.typography.labelSmall)
                        LinearProgressIndicator(
                            progress = { (activeCount.toFloat() / maxCap.coerceAtLeast(1)).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (highDemand && !stay.alternateRecommendation.isNullOrBlank()) {
                            Surface(color = AlertOrange.copy(alpha = 0.14f), shape = RoundedCornerShape(10.dp)) {
                                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = AlertOrange, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Busy zone! Crowd-balance tip: ${stay.alternateRecommendation}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        if (isSignedIn) {
                            FilledTonalButton(
                                onClick = { communityVm.registerStayDemand(stay.id, city.cityName, stay.name, maxCap) },
                                modifier = Modifier.testTag("stay_interest_${stay.id}")
                            ) {
                                Text("Check Crowd & Reserve Intent")
                            }
                        } else {
                            Text(
                                "Using local crowd estimates. Sign in with Google in Settings to sync live demand counters.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun WhyAiPickedExpandableBadge(
    whyPicked: com.example.domain.model.WhyPickedDetail,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String
) {
    if (whyPicked.summary.isBlank()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onToggle)
                .minimumInteractiveComponentSize()
                .testTag(testTag)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text(
                    "Why AI picked this",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse reason" else "Expand reason",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(animationSpec = spring()),
            exit = shrinkVertically()
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(whyPicked.summary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("Trade-off: ${whyPicked.costVsTimeTradeOff}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Comfort: ${whyPicked.comfortLevel} • Night Safety: ${whyPicked.nightSafetyScore}/100", style = MaterialTheme.typography.labelSmall, color = SafeGreen, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OfflineExpenseSplitterCard(
    viewModel: TourMateMainViewModel
) {
    val members by viewModel.offlineMembers.collectAsStateWithLifecycle()
    val expenses by viewModel.offlineExpenses.collectAsStateWithLifecycle()

    var membersDraft by remember(members) { mutableStateOf(members.joinToString(", ")) }
    var expTitle by remember { mutableStateOf("") }
    var expAmount by remember { mutableStateOf("") }
    var expCategory by remember { mutableStateOf(com.example.domain.model.ExpenseCategory.TRANSPORT) }
    var expPaidBy by remember(members) {
        mutableStateOf(members.firstOrNull() ?: "You")
    }

    val totalSpent = remember(expenses) { expenses.sumOf { it.amountInr } }
    val balances = remember(expenses, members) { viewModel.getOfflineGroupBalances() }
    val settlements = remember(expenses, members) { viewModel.getOfflinePairwiseSettlements() }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Offline Group Expense Splitter", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Zero login • Auto-calculates who owes whom", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text("₹$totalSpent", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = membersDraft,
                    onValueChange = { membersDraft = it },
                    label = { Text("Travelers (comma separated)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = { viewModel.updateOfflineMembers(membersDraft) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Set")
                }
            }

            OutlinedTextField(
                value = expTitle,
                onValueChange = { expTitle = it },
                label = { Text("Expense item (e.g. Shared Cab, Room, Lunch)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("offline_expense_title")
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = expAmount,
                    onValueChange = { ch -> expAmount = ch.filter { it.isDigit() } },
                    label = { Text("Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("offline_expense_amount")
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("Paid by:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        members.forEach { member ->
                            FilterChip(
                                selected = expPaidBy == member,
                                onClick = { expPaidBy = member },
                                label = { Text(member, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                com.example.domain.model.ExpenseCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = expCategory == cat,
                        onClick = { expCategory = cat },
                        label = { Text(cat.label) }
                    )
                }
            }

            Button(
                onClick = {
                    val amt = expAmount.toIntOrNull() ?: 0
                    if (amt > 0) {
                        viewModel.addOfflineExpense(
                            title = expTitle.ifBlank { expCategory.label },
                            category = expCategory,
                            amountInr = amt,
                            paidByName = expPaidBy
                        )
                        expTitle = ""
                        expAmount = ""
                    }
                },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_offline_expense_btn")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add & Split Equally")
            }

            if (expenses.isNotEmpty()) {
                HorizontalDivider()
                Text("Logged Shared Costs (${expenses.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                expenses.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${item.title} (${item.category.label})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("Paid ₹${item.amountInr} by ${item.paidByName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(
                            onClick = { viewModel.removeOfflineExpense(item.id) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Remove expense")
                        }
                    }
                }

                Surface(
                    color = SafeGreen.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Who Owes Whom", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = SafeGreen)
                        if (settlements.isEmpty()) {
                            Text("All group members are settled equally!", style = MaterialTheme.typography.bodySmall)
                        } else {
                            settlements.forEach { st ->
                                Text("• ${st.fromName} owes ${st.toName} ₹${st.amountInr}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        balances.forEach { b ->
                            val signText = if (b.netBalanceInr >= 0) "+₹${b.netBalanceInr}" else "-₹${kotlin.math.abs(b.netBalanceInr)}"
                            Text("${b.memberName}: paid ₹${b.paidInr} (net $signText)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlaceDetailScreen(
    cityId: String,
    stopId: String,
    viewModel: TourMateMainViewModel,
    communityVm: GroupAndCommunityViewModel,
    isSignedIn: Boolean = false,
    onBack: () -> Unit
) {
    val prefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val weather by viewModel.weatherHourly.collectAsStateWithLifecycle()
    val allTips by communityVm.communityTips.collectAsStateWithLifecycle()
    val city = remember(cityId, prefs.language) { viewModel.getCities().firstOrNull { it.cityId == cityId } ?: viewModel.getSelectedCity() }
    val stop = remember(stopId, city) { city.stops.firstOrNull { it.id == stopId } ?: city.stops.first() }
    val cityTips = remember(allTips, city) { allTips.filter { it.city.equals(city.cityName, ignoreCase = true) } }

    var newTipText by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TourMateTopBar(
                title = stop.name.userScript,
                subtitle = "${city.cityName} • Local Intelligence",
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BilingualPlaceBox(bilingualText = stop.name, label = "Bilingual Place Name")
            BilingualPlaceBox(bilingualText = stop.busBoardRoute, label = "Bus Board & Route")

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                SafetyScoreBadge(stop.safetyScore)
                Text("Offbeat Gem Score: ${stop.offbeatScore}/100", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Visitor Rules & Practical Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("• Entry Fee: ₹${stop.entryFeeInr} • Typical Spend: ₹${stop.estimatedCostInr}")
                    Text("• Hours: ${stop.openingHours} • Closed: ${stop.closedDays}")
                    Text("• Best Time: ${stop.bestTimeOfDay}")
                    Text("• Dress Code: ${stop.dressCode}")
                    Text("• Photography: ${stop.photographyRules}")
                    Text("• Restricted / No-Go: ${stop.restrictedAreas}")
                    Text("• Famous Local Products: ${stop.famousLocalProducts.joinToString(", ")}")
                    Text("• Offbeat Secret: ${stop.offbeatGemTip}", fontWeight = FontWeight.SemiBold, color = SafeGreen)
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f))) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Season, Weather & Price Calendar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    val s = city.seasonIntelligence
                    Text("• Peak: ${s.peakMonths} | Off-season: ${s.offSeasonMonths}")
                    Text("• Best Time: ${s.bestTimeToVisit}")
                    Text("• Crowd Calendar: ${s.crowdCalendarSummary}")
                    Text("• Weekday vs Weekend: ${s.weekdayVsWeekendNote}")
                    Text("• Holiday Pricing: ${s.holidayPriceNote}")
                    Text("• Festivals: ${s.upcomingFestivals.joinToString(" • ")}")
                    if (weather.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text("Hourly Weather:", fontWeight = FontWeight.Bold)
                        weather.take(4).forEach { w ->
                            Text("  ${w.hourLabel}: ${w.tempCelsius}°C (${w.condition}, ${w.rainProbabilityPercent}% rain)")
                        }
                    }
                }
            }

            // Community Tips & Moderation (Cloud-synced when signed in)
            Text("Community Traveler Tips", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (!isSignedIn) {
                var signInErr by remember { mutableStateOf<String?>(null) }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Optional: Sign in with Google to view and post live traveler tips for ${city.cityName}.")
                        signInErr?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall) }
                        GoogleSignInButton(onAuthSuccess = { signInErr = null }, onAuthError = { signInErr = it })
                    }
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newTipText,
                        onValueChange = { newTipText = it },
                        label = { Text("Share an authentic local tip") },
                        modifier = Modifier.weight(1f).testTag("community_tip_input"),
                        singleLine = true
                    )
                    Button(
                        onClick = {
                            if (newTipText.trim().length >= 5) {
                                communityVm.postTip(city.cityName, stop.name.userScript, newTipText)
                                newTipText = ""
                            }
                        },
                        modifier = Modifier.testTag("post_tip_button")
                    ) { Text("Post") }
                }

                cityTips.forEach { tip ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${tip.authorName} • ${tip.placeName}", style = MaterialTheme.typography.labelLarge)
                            Text(tip.tipText, style = MaterialTheme.typography.bodyMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AssistChip(
                                    onClick = { communityVm.upvoteTip(tip.id) },
                                    leadingIcon = { Icon(Icons.Rounded.ThumbUp, contentDescription = "Upvote tip", modifier = Modifier.size(16.dp)) },
                                    label = { Text("Helpful (${tip.helpfulCount})") }
                                )
                                AssistChip(
                                    onClick = { communityVm.reportTip(tip) },
                                    leadingIcon = { Icon(Icons.Rounded.Flag, contentDescription = "Report tip", modifier = Modifier.size(16.dp)) },
                                    label = { Text("Report") }
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun FoodExplorerScreen(
    viewModel: TourMateMainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val prefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val spots by viewModel.foodSpots.collectAsStateWithLifecycle()
    val summaries by viewModel.translatedVideoSummary.collectAsStateWithLifecycle()
    val city = viewModel.getSelectedCity()

    Scaffold(
        topBar = {
            TourMateTopBar(
                title = "Local Food & Video Guide",
                subtitle = "${city.cityName} • Reviews translated to ${prefs.language.nativeName}",
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(shape = RoundedCornerShape(20.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.img_food_south_india),
                        contentDescription = "Local Indian food platter",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(170.dp)
                    )
                }
            }

            items(spots, key = { it.id }) { spot ->
                val summary = summaries[spot.id] ?: spot.translatedSummaryFallback
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BilingualPlaceBox(bilingualText = spot.name)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(spot.specialtyDish, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Star, contentDescription = null, tint = AlertOrange, modifier = Modifier.size(18.dp))
                                Text(" ${spot.rating} (${spot.reviewCount})", fontWeight = FontWeight.Bold)
                            }
                        }
                        Text("${spot.priceRangeInr} • ${spot.hygieneNote} • ${spot.localBadge}", style = MaterialTheme.typography.labelSmall, color = SafeGreen)

                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.PlayCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(6.dp))
                                    Text("${spot.youtubeChannel}: ${spot.youtubeTitleOriginal}", style = MaterialTheme.typography.labelLarge)
                                }
                                Text(summary, style = MaterialTheme.typography.bodyMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilledTonalButton(
                                        onClick = { viewModel.translateFoodVideo(spot) },
                                        modifier = Modifier.testTag("translate_food_${spot.id}")
                                    ) {
                                        Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("AI Translate to ${prefs.language.nativeName}")
                                    }
                                    if (spot.youtubeVideoId.isNotBlank()) {
                                        OutlinedButton(
                                            onClick = {
                                                ExternalIntentHelper.openBookingPartner(context, "https://www.youtube.com/watch?v=${spot.youtubeVideoId}")
                                            }
                                        ) { Text("Watch") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
fun CameraTranslatorScreen(
    viewModel: TourMateMainViewModel,
    voiceManager: VoiceAssistantManager,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val ocrResult by viewModel.ocrResult.collectAsStateWithLifecycle()
    val phrases by viewModel.phrases.collectAsStateWithLifecycle()

    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var customSignText by remember { mutableStateOf("") }
    var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }
    var cameraBindError by remember { mutableStateOf<String?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPerm = granted }

    Scaffold(
        topBar = {
            TourMateTopBar(
                title = "Sign, Menu & Phrase Translator",
                subtitle = "On-device ML Kit OCR + offline phrasebook",
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                if (hasCameraPerm && cameraBindError == null) {
                    Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().height(230.dp)) {
                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx)
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener({
                                    runCatching {
                                        val provider = cameraProviderFuture.get()
                                        val preview = Preview.Builder().build().also {
                                            it.surfaceProvider = previewView.surfaceProvider
                                        }
                                        val capture = ImageCapture.Builder().build()
                                        imageCaptureRef = capture
                                        provider.unbindAll()
                                        provider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            capture
                                        )
                                    }.onFailure {
                                        Log.w("CameraX", "Camera bind error", it)
                                        cameraBindError = it.localizedMessage ?: "Back camera unavailable on this device."
                                    }
                                }, ContextCompat.getMainExecutor(ctx))
                                previewView
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            val capture = imageCaptureRef ?: return@Button
                            capture.takePicture(
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageCapturedCallback() {
                                    override fun onCaptureSuccess(image: ImageProxy) {
                                        val bmp = image.toBitmap()
                                        image.close()
                                        viewModel.analyzeCameraBitmap(bmp)
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        Log.w("CameraX", "Capture failed", exception)
                                    }
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("capture_ocr_button")
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Scan & Translate Signboard")
                    }
                } else if (cameraBindError != null) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Camera Preview Unavailable", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("No rear camera feed detected on this device/emulator. Paste or type any signboard text below to translate offline!")
                        }
                    }
                } else {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Camera Signboard OCR", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Grant camera permission to scan bus boards, temple rules, and menus offline with ML Kit.")
                            Button(onClick = { cameraLauncher.launch(Manifest.permission.CAMERA) }) {
                                Text("Enable Camera Scanner")
                            }
                        }
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = customSignText,
                        onValueChange = { customSignText = it },
                        label = { Text("Or paste signboard / menu text") },
                        modifier = Modifier.weight(1f).testTag("manual_translate_input"),
                        singleLine = true
                    )
                    FilledTonalButton(onClick = { viewModel.translateCustomText(customSignText) }) {
                        Text("Translate")
                    }
                }
            }

            ocrResult?.let { res ->
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Detected (${res.detectedLanguageCode}): ${res.detectedText}", style = MaterialTheme.typography.bodyMedium)
                            Text("Translated (${prefs.language.nativeName}): ${res.translatedText}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            FilledTonalButton(onClick = { voiceManager.speak(res.translatedText, prefs.language) }) {
                                Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Speak Translation")
                            }
                        }
                    }
                }
            }

            item { Text("Offline Essential Phrasebook", style = MaterialTheme.typography.titleLarge) }
            items(phrases, key = { it.id }) { p ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${p.category} • ${p.english}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("தமிழ்: ${p.tamil} (${p.tamilTranslit})", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                            Text("हिन्दी: ${p.hindi} (${p.hindiTranslit})", style = MaterialTheme.typography.bodyMedium)
                        }
                        IconButton(
                            onClick = {
                                val textToSpeak = when (prefs.language.code) {
                                    "ta" -> p.tamil
                                    "hi" -> p.hindi
                                    else -> p.english
                                }
                                voiceManager.speak(textToSpeak, prefs.language)
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = "Speak phrase")
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
