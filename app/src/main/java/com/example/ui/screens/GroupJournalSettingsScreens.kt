package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.HowToVote
import androidx.compose.material.icons.rounded.Payment
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.preferences.ThemeModePref
import com.example.domain.model.AppLanguage
import com.example.domain.model.Expense
import com.example.domain.model.ExpenseCategory
import com.example.platform.ExternalIntentHelper
import com.example.ui.auth.GoogleSignInButton
import com.example.ui.auth.signOut
import com.example.ui.components.TourMateTopBar
import com.example.ui.theme.AlertRed
import com.example.ui.theme.SafeGreen
import com.example.ui.viewmodel.GroupAndCommunityViewModel
import com.example.ui.viewmodel.TourMateMainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GroupTripScreen(
    communityVm: GroupAndCommunityViewModel,
    isSignedIn: Boolean = false,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val trips by communityVm.groupTrips.collectAsStateWithLifecycle()
    val expenses by communityVm.activeExpenses.collectAsStateWithLifecycle()

    var title by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("Kodaikanal") }
    var budgetStr by remember { mutableStateOf("9000") }
    var friendsCsv by remember { mutableStateOf("Arun, Priya, Karthik") }
    var showCreate by remember { mutableStateOf(false) }

    var expTitle by remember { mutableStateOf("") }
    var expAmount by remember { mutableStateOf("") }
    var expCategory by remember { mutableStateOf(ExpenseCategory.FOOD) }
    var expPaidBy by remember { mutableStateOf("You") }
    var upiVpa by remember { mutableStateOf("friend@okicici") }

    val activeTrip = trips.firstOrNull()

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("New Group Trip") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Trip Name") }, singleLine = true)
                    OutlinedTextField(value = destination, onValueChange = { destination = it }, label = { Text("Destination") }, singleLine = true)
                    OutlinedTextField(value = budgetStr, onValueChange = { budgetStr = it }, label = { Text("Common Budget (₹)") }, singleLine = true)
                    OutlinedTextField(value = friendsCsv, onValueChange = { friendsCsv = it }, label = { Text("Friends (comma separated)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    communityVm.createGroupTrip(
                        title = title.ifBlank { "$destination Squad" },
                        destination = destination,
                        commonBudgetInr = budgetStr.toIntOrNull() ?: 8000,
                        friendsCsv = friendsCsv
                    )
                    showCreate = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )
    }

    Scaffold(
        topBar = {
            TourMateTopBar(
                title = "Group Trips & Split",
                subtitle = "Place voting, common budget & UPI settle",
                onBack = onBack,
                actions = {
                    if (isSignedIn) {
                        FilledTonalButton(onClick = { showCreate = true }, modifier = Modifier.testTag("create_group_trip_btn")) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New")
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!isSignedIn) {
                item {
                    var authErr by remember { mutableStateOf<String?>(null) }
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Google Sign-In Needed for Multi-User Sync", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Everything else in TourMate works without login! Sign in with Google only when you want to create shared Group Trips, vote with friends, and split bills across devices.")
                            authErr?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall) }
                            GoogleSignInButton(onAuthSuccess = { authErr = null }, onAuthError = { authErr = it })
                        }
                    }
                }
            } else if (activeTrip == null) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Plan together with friends", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Create a shared group trip to vote on stops, track a common ₹ budget, and split bills fairly via UPI / Google Pay.")
                            Button(onClick = { showCreate = true }) { Text("Create First Group Trip") }
                        }
                    }
                }
            } else {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(activeTrip.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("Destination: ${activeTrip.destination} • Invite Code: ${activeTrip.inviteCode}", fontWeight = FontWeight.SemiBold)
                            val totalSpent = expenses.sumOf { it.amountInr }
                            Text("Common Budget: ₹${activeTrip.commonBudgetInr}  |  Spent: ₹$totalSpent")
                            Text("Members: ${activeTrip.memberNames.joinToString(", ")}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                // Voting section
                item {
                    Text("Vote for Stops", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        activeTrip.candidatePlaces.forEach { place ->
                            val votes = activeTrip.voteCounts[place] ?: 0
                            AssistChip(
                                onClick = { communityVm.voteForPlace(activeTrip, place) },
                                leadingIcon = { Icon(Icons.Rounded.HowToVote, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("$place ($votes)") }
                            )
                        }
                    }
                }

                // Category breakdown bar chart
                if (expenses.isNotEmpty()) {
                    item {
                        ExpenseCategoryChart(expenses = expenses)
                    }
                }

                // Add Expense form
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Add Group Expense", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            OutlinedTextField(value = expTitle, onValueChange = { expTitle = it }, label = { Text("Item (e.g. Tea & Dinner)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = expAmount, onValueChange = { expAmount = it }, label = { Text("Amount ₹") }, modifier = Modifier.weight(1f), singleLine = true)
                                OutlinedTextField(value = expPaidBy, onValueChange = { expPaidBy = it }, label = { Text("Paid by") }, modifier = Modifier.weight(1f), singleLine = true)
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ExpenseCategory.entries.forEach { cat ->
                                    FilterChip(selected = expCategory == cat, onClick = { expCategory = cat }, label = { Text(cat.label) })
                                }
                            }
                            Button(
                                onClick = {
                                    val amt = expAmount.toIntOrNull() ?: 0
                                    if (amt > 0) {
                                        communityVm.addExpense(activeTrip, expPaidBy, expTitle.ifBlank { expCategory.label }, expCategory, amt)
                                        expTitle = ""
                                        expAmount = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Split Equally & Save") }
                        }
                    }
                }

                // Settlements + UPI handoff
                item {
                    val settlements = communityVm.calculateSettlements(activeTrip, expenses)
                    Text("Settlement Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    settlements.forEach { s ->
                        val status = if (s.netBalanceInr >= 0) "owed ₹${s.netBalanceInr}" else "owes ₹${abs(s.netBalanceInr)}"
                        Text("• ${s.memberName}: paid ₹${s.paidInr} ($status)", style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = upiVpa,
                        onValueChange = { upiVpa = it },
                        label = { Text("Receiver UPI ID (for GPay / UPI app)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(6.dp))
                    val settleAmt = settlements.minOfOrNull { it.netBalanceInr }?.let { abs(it) }?.takeIf { it > 0 } ?: 250
                    Button(
                        onClick = {
                            ExternalIntentHelper.launchUpiPayment(
                                context = context,
                                payeeVpa = upiVpa,
                                payeeName = activeTrip.title,
                                amountInr = settleAmt,
                                note = "TourMate split for ${activeTrip.destination}"
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("upi_pay_button")
                    ) {
                        Icon(Icons.Rounded.Payment, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Pay ₹$settleAmt via Google Pay / UPI")
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun ExpenseCategoryChart(expenses: List<Expense>) {
    val grouped = remember(expenses) {
        ExpenseCategory.entries.map { cat ->
            cat to expenses.filter { it.category == cat }.sumOf { it.amountInr }
        }.filter { it.second > 0 }
    }
    val maxAmt = (grouped.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
    val barColor = MaterialTheme.colorScheme.primary

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Category Breakdown", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            grouped.forEach { (cat, amt) ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(cat.label, modifier = Modifier.width(84.dp), style = MaterialTheme.typography.labelLarge)
                    Canvas(modifier = Modifier.weight(1f).height(14.dp)) {
                        val w = size.width * (amt.toFloat() / maxAmt)
                        drawRect(color = barColor, topLeft = Offset.Zero, size = Size(w, size.height))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("₹$amt", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun SavedTripsAndJournalScreen(
    viewModel: TourMateMainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val savedTrips by viewModel.savedTrips.collectAsStateWithLifecycle()
    val cached by viewModel.cachedItineraries.collectAsStateWithLifecycle()
    val packing by viewModel.packingItems.collectAsStateWithLifecycle()
    val journal by viewModel.journalEntries.collectAsStateWithLifecycle()
    val city = viewModel.getSelectedCity()

    var journalNote by remember { mutableStateOf("") }
    var pickedPhotoUri by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        pickedPhotoUri = uri?.toString()
    }

    Scaffold(
        topBar = {
            TourMateTopBar(
                title = "Saved Trips, Packing & Journal",
                subtitle = "Offline Room cache + Android Photo Picker",
                onBack = onBack
            )
        }
    ) { padding ->
        val offlineOnly = remember(savedTrips, cached) {
            val cloudIds = savedTrips.map { it.id }.toSet()
            cached.filter { it.id !in cloudIds }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Text("Saved Trips (Device & Cloud)", style = MaterialTheme.typography.titleLarge) }
            if (savedTrips.isEmpty() && offlineOnly.isEmpty()) {
                item {
                    Text("No saved trips yet. Open any itinerary and tap 'Save Offline & Cloud'.", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                items(savedTrips, key = { "cloud_${it.id}" }) { trip ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${trip.title} • ${trip.destinationLocalName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${trip.durationLabel} • Est ₹${trip.estimatedSpendInr} • Return by ${trip.mustReturnByLabel}", style = MaterialTheme.typography.bodyMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    ExternalIntentHelper.shareTextRecap(
                                        context,
                                        trip.title,
                                        "My TourMate AI trip to ${trip.destination}: ${trip.stopsSummary.joinToString(" -> ")}"
                                    )
                                }) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Share Recap")
                                }
                                TextButton(onClick = { viewModel.deleteSavedTrip(trip.id) }) { Text("Delete") }
                            }
                        }
                    }
                }
                items(offlineOnly, key = { "local_${it.id}" }) { trip ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${trip.title} • ${trip.destinationLocalScript}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${trip.durationLabel} • Est ₹${trip.totalCostInr} • Return by ${trip.mustReturnByLabel} (Offline)", style = MaterialTheme.typography.bodyMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    ExternalIntentHelper.shareTextRecap(
                                        context,
                                        trip.title,
                                        "My TourMate AI trip to ${trip.city}: ${trip.stopsSummaryPipe.replace("|", " -> ")}"
                                    )
                                }) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Share Recap")
                                }
                                TextButton(onClick = { viewModel.deleteSavedTrip(trip.id) }) { Text("Delete") }
                            }
                        }
                    }
                }
            }

            item { Text("Smart Packing Checklist (${city.cityName})", style = MaterialTheme.typography.titleLarge) }
            items(packing, key = { it.id }) { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = item.checked, onCheckedChange = { viewModel.togglePackingItem(item.id, it) })
                    Column {
                        Text(item.label, style = MaterialTheme.typography.bodyLarge)
                        Text(item.reason, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            item {
                Text("Trip Journal", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = journalNote,
                    onValueChange = { journalNote = it },
                    label = { Text("Memory or travel note") },
                    modifier = Modifier.fillMaxWidth().testTag("journal_note_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.testTag("journal_pick_photo_btn")
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (pickedPhotoUri == null) "Attach Photo" else "Photo Ready")
                    }
                    Button(
                        onClick = {
                            viewModel.addJournalNote(city.cityName, journalNote, pickedPhotoUri)
                            journalNote = ""
                            pickedPhotoUri = null
                        },
                        modifier = Modifier.testTag("journal_save_btn")
                    ) { Text("Save Memory") }
                }
            }

            items(journal, key = { it.id }) { entry ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f))) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${entry.city} — ${entry.tripTitle}", style = MaterialTheme.typography.labelLarge)
                        if (entry.note.isNotBlank()) Text(entry.note, style = MaterialTheme.typography.bodyMedium)
                        entry.photoUriString?.let { uri ->
                            AsyncImage(
                                model = uri,
                                contentDescription = "Trip memory photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(12.dp))
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: TourMateMainViewModel,
    isSignedIn: Boolean = false,
    onBack: () -> Unit,
    onDataDeleted: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val prefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete All Personal Data?") },
            text = { Text("This deletes your Firestore profile, saved trips, and local Room/DataStore preferences permanently.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = AlertRed),
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteAllMyData(onDataDeleted)
                    }
                ) { Text("Delete Everything") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }

    Scaffold(
        topBar = {
            TourMateTopBar(
                title = "Settings & Accessibility",
                subtitle = "Languages, theme, privacy & API status",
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
            Text("Preferred Language", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = prefs.language == lang,
                        onClick = { viewModel.selectLanguage(lang) },
                        label = { Text("${lang.nativeName} (${lang.englishName})") }
                    )
                }
            }

            Text("Theme & Material You", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeModePref.entries.forEach { mode ->
                    FilterChip(
                        selected = prefs.themeMode == mode,
                        onClick = { viewModel.updateTheme(mode, prefs.dynamicColorEnabled) },
                        label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }
            SettingToggle("Material 3 Dynamic Color (Wallpaper)", prefs.dynamicColorEnabled) {
                viewModel.updateTheme(prefs.themeMode, it)
            }

            Text("Voice & Accessibility", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            SettingToggle("Auto-Speak AI Replies (Voice-First)", prefs.voiceAutoSpeak) {
                viewModel.updateAccessibility(voiceAutoSpeak = it)
            }
            SettingToggle("Senior-Friendly Mode", prefs.seniorFriendlyMode) {
                viewModel.updateAccessibility(seniorFriendly = it)
            }
            SettingToggle("Large Text Scaling", prefs.largeTextMode) {
                viewModel.updateAccessibility(largeText = it)
            }
            SettingToggle("Wheelchair-Accessible Spots Only", prefs.wheelchairOnlyFilter) {
                viewModel.updateAccessibility(wheelchairOnly = it)
            }
            SettingToggle("Low-Bandwidth Mode (Skip Map Tiles)", prefs.lowBandwidthMode) {
                viewModel.updateAccessibility(lowBandwidth = it)
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Connected Live Services", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("• Voice & Trip AI Assistant: Active via App Check", color = SafeGreen)
                    Text("• Open-Meteo Live Weather: Active (Keyless)", color = SafeGreen)
                    Text("• Google Maps / Places / Routes Key: ${if (viewModel.isMapsKeySet()) "Configured" else "Using Seeded Fallback (set MAPS_API_KEY in Secrets)"}")
                    Text("• YouTube Data API Key: ${if (viewModel.isYoutubeKeySet()) "Configured" else "Using Seeded Fallback (set YOUTUBE_API_KEY in Secrets)"}")
                }
            }

            val currentUser = Firebase.auth.currentUser
            if (isSignedIn && currentUser != null) {
                Text(
                    "Signed in as ${currentUser.displayName ?: currentUser.email ?: "Google User"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SafeGreen
                )
                OutlinedButton(
                    onClick = { signOut(credentialManager, scope) },
                    modifier = Modifier.fillMaxWidth().testTag("settings_sign_out_btn")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out of Google")
                }
            } else {
                var signInErr by remember { mutableStateOf<String?>(null) }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f))) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Optional Google Account Sync", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("You are using TourMate without login. Sign in only if you want cloud trip sync, community tips, or multi-user Group Trips.")
                        signInErr?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall) }
                        GoogleSignInButton(onAuthSuccess = { signInErr = null }, onAuthError = { signInErr = it })
                    }
                }
            }

            Button(
                onClick = { showDeleteConfirm = true },
                colors = ButtonDefaults.buttonColors(containerColor = AlertRed),
                modifier = Modifier.fillMaxWidth().testTag("settings_delete_data_btn")
            ) {
                Icon(Icons.Rounded.DeleteForever, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Delete All My Cloud & Local Data")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SettingToggle(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
