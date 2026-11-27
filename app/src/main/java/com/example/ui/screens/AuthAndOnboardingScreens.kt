package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.domain.model.AppLanguage
import com.example.domain.model.BudgetTier
import com.example.ui.auth.GoogleSignInButton
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.components.TourMateTopBar

@Composable
fun AuthAndSplashScreen(
    onAuthenticated: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var authError by remember { mutableStateOf<String?>(null) }
    var checkingSilentAuth by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                checkingSilentAuth = false
                onAuthenticated()
            },
            onUnauthenticated = {
                checkingSilentAuth = false
            },
            scope = scope
        )
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_coimbatore),
                    contentDescription = "South India travel landscape",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, MaterialTheme.colorScheme.surface)
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Explore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Voice-First India Travel Companion", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "TourMate AI",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    "Turn any 1-hour layover or 3-day leave into a safe, budget-smart trip in Tamil, English, or Hindi.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Why sign in with Google?", style = MaterialTheme.typography.titleMedium)
                        Text("• Sync your saved itineraries across devices", style = MaterialTheme.typography.bodyMedium)
                        Text("• Share group trip voting & expense splits", style = MaterialTheme.typography.bodyMedium)
                        Text("• Keep offline emergency numbers & SOS ready", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                if (authError != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = authError.orEmpty(),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                GoogleSignInButton(
                    onAuthSuccess = onAuthenticated,
                    onAuthError = { authError = it }
                )

                if (checkingSilentAuth) {
                    Text(
                        "Checking saved Google session...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun LanguageSelectionScreen(
    selectedLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onContinue: () -> Unit
) {
    val priorityLangs = AppLanguage.entries.filter { it.isPriority }
    val otherLangs = AppLanguage.entries.filter { !it.isPriority }

    Scaffold(
        topBar = {
            TourMateTopBar(
                title = "Choose Your Language",
                subtitle = "AI speaks & replies in your language + local bus script"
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
            Text(
                "Priority Languages",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            priorityLangs.forEach { lang ->
                LanguageChoiceCard(
                    lang = lang,
                    selected = lang == selectedLanguage,
                    onClick = { onSelectLanguage(lang) }
                )
            }

            Spacer(Modifier.height(6.dp))
            Text(
                "More Indian Languages",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            otherLangs.forEach { lang ->
                LanguageChoiceCard(
                    lang = lang,
                    selected = lang == selectedLanguage,
                    onClick = { onSelectLanguage(lang) }
                )
            }

            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("language_continue_button")
            ) {
                Text("Continue in ${selectedLanguage.nativeName}")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun LanguageChoiceCard(
    lang: AppLanguage,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .testTag("lang_card_${lang.code}"),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Translate, contentDescription = null)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(lang.nativeName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("${lang.englishName} • Voice (${lang.bcp47Locale})", style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (selected) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary
                )
            } else {
                Icon(
                    Icons.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialName: String,
    onComplete: (
        displayName: String,
        hometown: String,
        educationOrRole: String,
        budgetTier: BudgetTier,
        interests: List<String>,
        emergencyName: String,
        emergencyPhone: String,
        consent: Boolean,
        wheelchairOnly: Boolean,
        largeText: Boolean
    ) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var hometown by remember { mutableStateOf("Coimbatore") }
    var role by remember { mutableStateOf("") }
    var budgetTier by remember { mutableStateOf(BudgetTier.BUDGET) }
    val allInterests = listOf("Adventure", "Spiritual", "Nature", "Food", "Heritage", "Relaxation", "Offbeat")
    val selectedInterests = remember { mutableStateListOf("Nature", "Food", "Heritage") }
    var emergencyName by remember { mutableStateOf("") }
    var emergencyPhone by remember { mutableStateOf("") }
    var consent by remember { mutableStateOf(true) }
    var wheelchairOnly by remember { mutableStateOf(false) }
    var largeText by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TourMateTopBar(
                title = "Personalize TourMate",
                subtitle = "Requires your explicit consent • Delete anytime"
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
                value = name,
                onValueChange = { name = it },
                label = { Text("Your Name") },
                modifier = Modifier.fillMaxWidth().testTag("onboarding_name_input"),
                singleLine = true
            )

            OutlinedTextField(
                value = hometown,
                onValueChange = { hometown = it },
                label = { Text("Hometown (for smart origin routes)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = role,
                onValueChange = { role = it },
                label = { Text("Travel Style / Occupation (optional)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Text("Preferred Budget Level", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BudgetTier.entries.forEach { tier ->
                    FilterChip(
                        selected = budgetTier == tier,
                        onClick = { budgetTier = tier },
                        label = { Text("${tier.label} (~₹${tier.dailyBaselineInr}/day)") }
                    )
                }
            }

            Text("Interests", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                allInterests.forEach { tag ->
                    val picked = tag in selectedInterests
                    FilterChip(
                        selected = picked,
                        onClick = {
                            if (picked && selectedInterests.size > 1) selectedInterests.remove(tag)
                            else if (!picked) selectedInterests.add(tag)
                        },
                        label = { Text(tag) }
                    )
                }
            }

            Text("Safety Emergency Contact (Optional)", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = emergencyName,
                onValueChange = { emergencyName = it },
                label = { Text("Trusted Contact Name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = emergencyPhone,
                onValueChange = { emergencyPhone = it },
                label = { Text("Contact Phone (+91...)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Accessibility Options", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Wheelchair-accessible spots only", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = wheelchairOnly, onCheckedChange = { wheelchairOnly = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Large Text / Senior-Friendly UI", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = largeText, onCheckedChange = { largeText = it })
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { consent = !consent }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = consent,
                    onCheckedChange = { consent = it },
                    modifier = Modifier.testTag("onboarding_consent_checkbox")
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "I consent to TourMate using my preferences & trip history to personalize suggestions. I can delete all data anytime in Settings.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Button(
                onClick = {
                    onComplete(
                        name,
                        hometown,
                        role,
                        budgetTier,
                        selectedInterests.toList(),
                        emergencyName,
                        emergencyPhone,
                        consent,
                        wheelchairOnly,
                        largeText
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("onboarding_finish_button")
            ) {
                Text("Start Exploring with TourMate")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
