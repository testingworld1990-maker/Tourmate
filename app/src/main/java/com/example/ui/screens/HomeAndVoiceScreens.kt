package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Sos
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.ChatMessage
import com.example.domain.model.CityIntelligence
import com.example.domain.model.ReplanTrigger
import com.example.platform.VoiceIoState
import com.example.ui.components.BilingualPlaceBox
import com.example.ui.components.PulsingMicButton
import com.example.ui.components.SafetyScoreBadge
import com.example.ui.components.TourMateTopBar
import com.example.ui.theme.AlertRed
import com.example.ui.viewmodel.TourMateMainViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    viewModel: TourMateMainViewModel,
    onOpenVoiceChat: (String?) -> Unit,
    onOpenFreeTime: () -> Unit,
    onOpenPlannerForm: () -> Unit,
    onOpenItinerary: () -> Unit,
    onOpenBudgetCompare: () -> Unit,
    onOpenFoodExplorer: () -> Unit,
    onOpenCameraTranslator: () -> Unit,
    onOpenSafetySos: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenGroupTrip: () -> Unit,
    onOpenSavedJournal: () -> Unit
) {
    val prefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val itinerary by viewModel.currentItinerary.collectAsStateWithLifecycle()
    val alerts by viewModel.liveAlerts.collectAsStateWithLifecycle()
    val cities = remember(prefs.language) { viewModel.getCities() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        // Editorial Hero Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(225.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_hero_coimbatore),
                contentDescription = "TourMate South India Scenic Route",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.25f), MaterialTheme.colorScheme.surface)
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "${prefs.language.nativeName} • ${prefs.language.englishName}",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenSafetySos,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = AlertRed,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.testTag("home_sos_button")
                    ) {
                        Icon(Icons.Rounded.Sos, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("SOS")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Where to today?",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Big Voice-First Mic Card
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "Tap & speak naturally — no typing needed",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "\"Meeting is 9 to 2, night bus at 8, what can I do in Coimbatore?\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    PulsingMicButton(
                        isListening = false,
                        isSpeaking = false,
                        onClick = { onOpenVoiceChat(null) },
                        testTagName = "home_mic_button"
                    )
                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AssistChip(
                            onClick = { onOpenVoiceChat("I have 2 free hours near Gandhipuram") },
                            label = { Text("I have 2 free hours") }
                        )
                        AssistChip(
                            onClick = { onOpenVoiceChat("I have 3 days leave, I like adventure, budget 8000 in Kodaikanal") },
                            label = { Text("Plan a weekend") }
                        )
                        AssistChip(
                            onClick = { onOpenVoiceChat("Cheapest way to reach Madurai and safe stay") },
                            label = { Text("Cheapest way to reach") }
                        )
                    }
                }
            }

            // Active Risk Alert Banner (if any)
            alerts.firstOrNull()?.let { topAlert ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenAlerts)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(topAlert.title, style = MaterialTheme.typography.labelLarge)
                            Text(topAlert.alternatePlanTip, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                        }
                    }
                }
            }

            // Active Return-Time Guard Card
            itinerary?.let { plan ->
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenItinerary)
                        .testTag("home_active_trip_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Active Guard • ${plan.title}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            SafetyScoreBadge(plan.safetyScore)
                        }
                        Text(
                            "Must return to ${plan.returnHub.userScript} (${plan.returnHub.localScript}) by ${viewModel.formatTime(plan.mustReturnByMinute)}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = onOpenItinerary) {
                                Text("View Timeline")
                            }
                            OutlinedButton(onClick = { viewModel.scheduleLeaveByNudge() }) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Arm Nudge")
                            }
                        }
                    }
                }
            }

            // Quick Toolkit Grid
            Text("Companion Toolkit", style = MaterialTheme.typography.titleLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                maxItemsInEachRow = 2,
                modifier = Modifier.fillMaxWidth()
            ) {
                ToolTile("Free Time Mode", "Gap filler & timer", Icons.Rounded.AccessTime, onOpenFreeTime, Modifier.weight(1f))
                ToolTile("Trip Form", "1h to 3+ days", Icons.Rounded.Tune, onOpenPlannerForm, Modifier.weight(1f))
                ToolTile("Budget Mix", "Outskirts & rides", Icons.Rounded.Savings, onOpenBudgetCompare, Modifier.weight(1f))
                ToolTile("Food & Videos", "Local + AI translate", Icons.Rounded.Restaurant, onOpenFoodExplorer, Modifier.weight(1f))
                ToolTile("Sign Translator", "Camera OCR + phrases", Icons.Rounded.CameraAlt, onOpenCameraTranslator, Modifier.weight(1f))
                ToolTile("Group & Split", "Votes & UPI split", Icons.Rounded.Groups, onOpenGroupTrip, Modifier.weight(1f))
                ToolTile("Saved & Journal", "Offline kit & pack", Icons.Rounded.Bookmark, onOpenSavedJournal, Modifier.weight(1f))
                ToolTile("Alerts Center", "IMD / Crowd feeds", Icons.Rounded.Warning, onOpenAlerts, Modifier.weight(1f))
            }

            // Seeded Destinations Carousel
            Text("Featured Indian Destinations", style = MaterialTheme.typography.titleLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(cities, key = { it.cityId }) { city ->
                    CityPreviewCard(city = city, onClick = {
                        viewModel.selectCity(city.cityId)
                        onOpenItinerary()
                    })
                }
            }
        }
    }
}

@Composable
private fun ToolTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.padding(8.dp).size(20.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun CityPreviewCard(city: CityIntelligence, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .width(230.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column {
            Image(
                painter = painterResource(id = city.heroResId),
                contentDescription = city.cityName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(120.dp)
            )
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${city.bilingualName.userScript} • ${city.bilingualName.localScript}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(city.tagline, style = MaterialTheme.typography.bodyMedium, maxLines = 2, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SafetyScoreBadge(city.safetyScoreDay)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceChatScreen(
    viewModel: TourMateMainViewModel,
    initialPrompt: String? = null,
    onBack: () -> Unit,
    onViewItinerary: () -> Unit
) {
    val context = LocalContext.current
    val prefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val messages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isAiBusy.collectAsStateWithLifecycle()
    val statusMsg by viewModel.aiStatusMessage.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    var showMicRationale by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startVoiceListening()
    }

    var handledInitialPrompt by rememberSaveable(initialPrompt) { mutableStateOf(false) }
    LaunchedEffect(initialPrompt) {
        if (!initialPrompt.isNullOrBlank() && !handledInitialPrompt) {
            handledInitialPrompt = true
            viewModel.sendVoiceOrTextMessage(initialPrompt)
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    if (showMicRationale) {
        AlertDialog(
            onDismissRequest = { showMicRationale = false },
            title = { Text("Microphone Access") },
            text = { Text("TourMate uses your microphone to hear your travel questions in ${prefs.language.englishName} and reply hands-free.") },
            confirmButton = {
                Button(onClick = {
                    showMicRationale = false
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }) { Text("Allow Mic") }
            },
            dismissButton = {
                TextButton(onClick = { showMicRationale = false }) { Text("Not Now") }
            }
        )
    }

    Scaffold(
        topBar = {
            TourMateTopBar(
                title = "TourMate Voice",
                subtitle = "${prefs.language.nativeName} • Multilingual Travel Intake",
                onBack = {
                    viewModel.stopVoiceIo()
                    onBack()
                },
                actions = {
                    if (messages.isNotEmpty()) {
                        IconButton(
                            onClick = { viewModel.resetVoiceConversation() },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("voice_reset_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Start new trip chat")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Instant Re-Plan Chips
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReplanTrigger.entries.forEach { trigger ->
                    AssistChip(
                        onClick = { viewModel.replanCurrent(trigger) },
                        label = { Text(trigger.promptLabel, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            // Messages Stream
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Namaste / Vanakkam!", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Tell me your starting point, destination, timing, budget, and preferred itinerary language in ${prefs.language.nativeName}, Tanglish, Hinglish, or English. I'll ask quick spoken follow-ups, confirm in one line, output clean JSON, and build your plan.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
                items(messages, key = { it.id }) { msg ->
                    ChatBubble(
                        msg = msg,
                        onOpenItinerary = onViewItinerary,
                        onRetry = if (msg.id.startsWith("e")) {
                            { viewModel.retryFailedMessage(msg) }
                        } else null
                    )
                }
                if (isBusy) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(statusMsg ?: "Thinking...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            // Voice Controls & Optional Text Input
            Surface(
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (val vs = voiceState) {
                        is VoiceIoState.Listening -> Text(
                            if (vs.partialText.isBlank()) "Listening in ${prefs.language.nativeName}..." else vs.partialText,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        is VoiceIoState.Speaking -> Text(
                            "Speaking reply... Tap button to interrupt",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        is VoiceIoState.Error -> Text(
                            vs.message,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        VoiceIoState.Idle -> {}
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text("Or type in ${prefs.language.englishName}...") },
                            modifier = Modifier.weight(1f).testTag("voice_chat_input"),
                            singleLine = true
                        )
                        IconButton(
                            onClick = {
                                if (inputText.isNotBlank()) {
                                    viewModel.sendVoiceOrTextMessage(inputText)
                                    inputText = ""
                                }
                            },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("voice_send_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send message")
                        }
                    }

                    PulsingMicButton(
                        isListening = voiceState is VoiceIoState.Listening,
                        isSpeaking = voiceState is VoiceIoState.Speaking,
                        onClick = {
                            if (voiceState is VoiceIoState.Listening || voiceState is VoiceIoState.Speaking) {
                                viewModel.stopVoiceIo()
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) viewModel.startVoiceListening()
                                else showMicRationale = true
                            }
                        },
                        testTagName = "voice_chat_mic_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(
    msg: ChatMessage,
    onOpenItinerary: () -> Unit,
    onRetry: (() -> Unit)? = null
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember(msg.id) { mutableStateOf(false) }

    val codeFenceMatch = remember(msg.text) {
        Regex("```(?:markdown)?\\s*([\\s\\S]*?)```").find(msg.text)
    }
    val promptBlock = codeFenceMatch?.groupValues?.getOrNull(1)?.trim()
    val leadText = remember(msg.text, codeFenceMatch) {
        if (codeFenceMatch != null) {
            msg.text.removeRange(codeFenceMatch.range).trim()
        } else {
            msg.text
        }
    }

    val align = if (msg.isUser) Alignment.End else Alignment.Start
    val bg = if (msg.isUser) MaterialTheme.colorScheme.primaryContainer
    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = align) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = bg,
            modifier = Modifier.fillMaxWidth(0.92f)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (leadText.isNotBlank() && msg.intakeSpec == null) {
                    Text(leadText, style = MaterialTheme.typography.bodyLarge)
                }
                val intakeSpec = msg.intakeSpec
                val intakeJson = msg.intakeJsonRaw
                if (intakeSpec != null && !intakeJson.isNullOrBlank()) {
                    var jsonCopied by remember(msg.id) { mutableStateOf(false) }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth().testTag("intake_json_card")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        "Confirmed Trip Intake (JSON)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                FilledTonalButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(intakeJson))
                                        jsonCopied = true
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("copy_intake_json_button")
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy JSON", modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (jsonCopied) "Copied" else "Copy JSON", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "${intakeSpec.origin} -> ${intakeSpec.destinations} (${intakeSpec.duration})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "${intakeSpec.startTime} - ${intakeSpec.endTime} • ${intakeSpec.budgetAmount} ${intakeSpec.currency} (${intakeSpec.budgetScope}) • ${intakeSpec.language}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "Stay: ${intakeSpec.stayPlan} • ${intakeSpec.groupType} (${intakeSpec.groupSize}) • ${intakeSpec.transportMode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = intakeJson,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
                if (!promptBlock.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Optimized Travel Prompt",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                FilledTonalButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(promptBlock))
                                        copied = true
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy prompt", modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (copied) "Copied" else "Copy", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Text(
                                text = promptBlock,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
                            )
                        }
                    }
                }
                msg.bilingualHighlight?.let {
                    BilingualPlaceBox(bilingualText = it, label = "Local Script Reference")
                }
                msg.attachedItinerary?.let { itin ->
                    OutlinedButton(onClick = onOpenItinerary, modifier = Modifier.fillMaxWidth()) {
                        Text("Open ${itin.title} (${itin.days.firstOrNull()?.stops?.size ?: 0} stops)")
                    }
                }
                if (onRetry != null) {
                    FilledTonalButton(
                        onClick = onRetry,
                        modifier = Modifier.fillMaxWidth().testTag("voice_retry_button")
                    ) {
                        Text("Retry AI Reply")
                    }
                }
            }
        }
    }
}
