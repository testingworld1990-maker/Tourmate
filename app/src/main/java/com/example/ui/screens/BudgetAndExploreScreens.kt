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
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
    val city = viewModel.getSelectedCity()
    val stays = itinerary?.stays ?: city.stays
    val transportOptions = itinerary?.transportOptions.orEmpty()

    Scaffold(
        topBar = {
            TourMateTopBar(
                title = "Budget & Transport Optimizer",
                subtitle = "${city.cityName} • Outskirts stays + ride mixes",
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

            item { Text("Transport Mix Comparison", style = MaterialTheme.typography.titleLarge) }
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

            item { Text("Stay Savings & Live Crowd Balancing", style = MaterialTheme.typography.titleLarge) }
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
