package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.LocalPolice
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sos
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.AlertSeverity
import com.example.domain.model.ReplanTrigger
import com.example.platform.ExternalIntentHelper
import com.example.ui.components.SafetyScoreBadge
import com.example.ui.components.TourMateTopBar
import com.example.ui.theme.AlertOrange
import com.example.ui.theme.AlertRed
import com.example.ui.theme.SafeGreen
import com.example.ui.viewmodel.TourMateMainViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SafetySosScreen(
    viewModel: TourMateMainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val prefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val stations by viewModel.emergencyContacts.collectAsStateWithLifecycle()
    val lastLatLng by viewModel.lastLatLng.collectAsStateWithLifecycle()
    val city = viewModel.getSelectedCity()
    val scope = rememberCoroutineScope()
    val emergencyPhone = profile?.emergencyContactPhone?.ifBlank { prefs.emergencyContactPhone }
        ?: prefs.emergencyContactPhone

    fun launchSosWithFreshCoords() {
        scope.launch {
            val coords = viewModel.refreshLocationNow() ?: lastLatLng
            ExternalIntentHelper.shareSosLocation(
                context = context,
                emergencyContactPhone = emergencyPhone,
                city = city.cityName,
                lat = coords?.first,
                lng = coords?.second
            )
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.any { it }) {
            launchSosWithFreshCoords()
        } else {
            ExternalIntentHelper.shareSosLocation(
                context = context,
                emergencyContactPhone = emergencyPhone,
                city = city.cityName,
                lat = lastLatLng?.first,
                lng = lastLatLng?.second
            )
        }
    }

    Scaffold(
        topBar = {
            TourMateTopBar(
                title = "Safety & Emergency SOS",
                subtitle = "${city.cityName} • Offline numbers ready",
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
                Button(
                    onClick = {
                        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (fine || coarse) {
                            launchSosWithFreshCoords()
                        } else {
                            locationLauncher.launch(
                                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertRed, contentColor = Color.White),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth().height(64.dp).testTag("sos_trigger_button")
                ) {
                    Icon(Icons.Rounded.Sos, contentDescription = null, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("SEND LIVE LOCATION SOS", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${city.cityName} Safety Brief", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            SafetyScoreBadge(city.safetyScoreDay)
                        }
                        Text("Daytime Safety: ${city.safetyScoreDay}/100  •  Night Safety: ${city.safetyScoreNight}/100", fontWeight = FontWeight.SemiBold)
                        Text("Women-Safety Tips:", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        city.womenSafetyTips.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                        Text("Night-Travel & Safe Transport:", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        city.nightTravelTips.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                        city.safeTransportModes.forEach { Text("✓ $it", style = MaterialTheme.typography.bodyMedium, color = SafeGreen) }
                    }
                }
            }

            item {
                Text("Nearest Hospitals & Police (${city.cityName})", style = MaterialTheme.typography.titleLarge)
            }
            items(city.emergencyStations, key = { "${it.type}_${it.name}" }) { st ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                if (st.type == "Hospital") Icons.Rounded.LocalHospital else Icons.Rounded.LocalPolice,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(st.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("${st.type} • ${st.area} • ${st.distanceKm} km", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        FilledTonalButton(onClick = { ExternalIntentHelper.dialEmergencyNumber(context, st.phone) }) {
                            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Call")
                        }
                    }
                }
            }

            item { Text("Offline India Emergency Helplines", style = MaterialTheme.typography.titleLarge) }
            items(stations, key = { it.id }) { hel ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f))) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("${hel.name} (${hel.phone})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${hel.category} • ${hel.notes}", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(onClick = { ExternalIntentHelper.dialEmergencyNumber(context, hel.phone) }) {
                            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Dial ${hel.phone}")
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { viewModel.refreshLocation() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        lastLatLng?.let { "GPS Ready: ${"%.4f".format(it.first)}, ${"%.4f".format(it.second)}" }
                            ?: "Verify GPS Coordinates"
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun AlertsCenterScreen(
    viewModel: TourMateMainViewModel,
    onBack: () -> Unit,
    onApplyAlternateToItinerary: () -> Unit
) {
    val alerts by viewModel.liveAlerts.collectAsStateWithLifecycle()
    val timeFormatter = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TourMateTopBar(
                title = "Live Risk & Weather Alerts",
                subtitle = "Flood, landslide, road closure & festival crowds",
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
            items(alerts, key = { it.id }) { alert ->
                val badgeColor = when (alert.severity) {
                    AlertSeverity.RED -> AlertRed
                    AlertSeverity.ORANGE -> AlertOrange
                    AlertSeverity.ADVISORY -> MaterialTheme.colorScheme.primary
                }
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = badgeColor.copy(alpha = 0.12f))
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Surface(color = badgeColor, shape = RoundedCornerShape(50)) {
                                Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(alert.severity.name, color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                "Last updated: ${timeFormatter.format(Date(alert.lastUpdatedEpochMillis))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text("${alert.city} — ${alert.title}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(alert.description, style = MaterialTheme.typography.bodyMedium)
                        Text("Source: ${alert.source}", style = MaterialTheme.typography.labelSmall)
                        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(12.dp)) {
                            Text(
                                "Alternate Plan: ${alert.alternatePlanTip}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                val trig = if (alert.title.contains("Rain", ignoreCase = true) || alert.title.contains("Monsoon", ignoreCase = true)) {
                                    ReplanTrigger.RAINING
                                } else {
                                    ReplanTrigger.TIRED
                                }
                                viewModel.replanCurrent(trig)
                                onApplyAlternateToItinerary()
                            },
                            modifier = Modifier.testTag("apply_alert_alt_${alert.id}")
                        ) {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Apply Safe Alternate Plan")
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
