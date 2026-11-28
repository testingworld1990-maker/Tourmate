package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.FirestoreRepository
import com.example.data.firebase.TourMateAiRepository
import com.example.data.local.CachedItineraryEntity
import com.example.data.local.EmergencyContactEntity
import com.example.data.local.OfflineRepository
import com.example.data.preferences.LocalAppPrefs
import com.example.data.preferences.ThemeModePref
import com.example.data.preferences.UserPreferencesStore
import com.example.data.remote.LiveTravelDataRepository
import com.example.data.seed.SeedCityCatalog
import com.example.domain.engine.BilingualScriptEngine
import com.example.domain.engine.PackingListGenerator
import com.example.domain.model.AppLanguage
import com.example.domain.model.BudgetTier
import com.example.domain.model.ChatMessage
import com.example.domain.model.CityIntelligence
import com.example.domain.model.FoodSpot
import com.example.domain.model.Itinerary
import com.example.domain.model.JournalEntry
import com.example.domain.model.LiveAlert
import com.example.domain.model.PackingItem
import com.example.domain.model.PhraseItem
import com.example.domain.model.ReplanTrigger
import com.example.domain.model.SavedTripDoc
import com.example.domain.model.TravelIntakeSpec
import com.example.domain.model.TripMode
import com.example.domain.model.TripRequest
import com.example.domain.model.UserProfile
import com.example.domain.model.WeatherHour
import com.example.domain.usecase.TourMateItineraryUseCase
import com.example.platform.LocationHelper
import com.example.platform.MlKitTranslatorHelper
import com.example.platform.OcrTranslationResult
import com.example.platform.TravelAssistantService
import com.example.platform.TravelNotificationHelper
import com.example.platform.VoiceAssistantManager
import com.example.platform.VoiceIoState
import com.example.widget.TourMateWidgetReceiver
import com.google.firebase.Firebase
import com.google.firebase.ai.Chat
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val TAG = "TourMateMainVM"

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TourMateMainViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val prefsStore: UserPreferencesStore,
    private val firestoreRepo: FirestoreRepository,
    private val aiRepo: TourMateAiRepository,
    private val offlineRepo: OfflineRepository,
    private val liveTravelRepo: LiveTravelDataRepository,
    private val seedCatalog: SeedCityCatalog,
    private val itineraryUseCase: TourMateItineraryUseCase,
    private val packingGenerator: PackingListGenerator,
    private val scriptEngine: BilingualScriptEngine,
    private val voiceManager: VoiceAssistantManager,
    private val mlKitHelper: MlKitTranslatorHelper,
    private val locationHelper: LocationHelper
) : ViewModel() {

    private val activeUid = MutableStateFlow("")

    val persistedPrefs: StateFlow<LocalAppPrefs?> = prefsStore.prefsFlow
        .map<LocalAppPrefs, LocalAppPrefs?> { it }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val localPrefs: StateFlow<LocalAppPrefs> = persistedPrefs
        .map { it ?: LocalAppPrefs() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, LocalAppPrefs())

    val userProfile: StateFlow<UserProfile?> = activeUid
        .flatMapLatest { uid ->
            if (uid.isBlank()) flowOf(null)
            else firestoreRepo.observeUserProfile(uid)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "Profile stream error: ${fsErr?.message ?: error.message}")
                    emit(null)
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val savedTrips: StateFlow<List<SavedTripDoc>> = activeUid
        .flatMapLatest { uid ->
            if (uid.isBlank()) flowOf(emptyList())
            else firestoreRepo.observeSavedTrips(uid)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "Saved trips stream error: ${fsErr?.message ?: error.message}")
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val cachedItineraries: StateFlow<List<CachedItineraryEntity>> = offlineRepo.cachedItineraries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val emergencyContacts: StateFlow<List<EmergencyContactEntity>> = offlineRepo.emergencyContacts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val phrases: StateFlow<List<PhraseItem>> = offlineRepo.phrases
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), seedCatalog.getPhrasebook())

    val journalEntries: StateFlow<List<JournalEntry>> = offlineRepo.journalEntries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val packingItems: StateFlow<List<PackingItem>> = offlineRepo.packingItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val voiceState: StateFlow<VoiceIoState> = voiceManager.state

    private val _selectedCityId = MutableStateFlow("coimbatore")
    val selectedCityId: StateFlow<String> = _selectedCityId.asStateFlow()

    private val _currentItinerary = MutableStateFlow<Itinerary?>(null)
    val currentItinerary: StateFlow<Itinerary?> = _currentItinerary.asStateFlow()

    private val _weatherHourly = MutableStateFlow<List<WeatherHour>>(emptyList())
    val weatherHourly: StateFlow<List<WeatherHour>> = _weatherHourly.asStateFlow()

    private val _liveAlerts = MutableStateFlow<List<LiveAlert>>(seedCatalog.getDefaultAlerts())
    val liveAlerts: StateFlow<List<LiveAlert>> = _liveAlerts.asStateFlow()

    private val _foodSpots = MutableStateFlow<List<FoodSpot>>(emptyList())
    val foodSpots: StateFlow<List<FoodSpot>> = _foodSpots.asStateFlow()

    private val _translatedVideoSummary = MutableStateFlow<Map<String, String>>(emptyMap())
    val translatedVideoSummary: StateFlow<Map<String, String>> = _translatedVideoSummary.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _aiStatusMessage = MutableStateFlow<String?>(null)
    val aiStatusMessage: StateFlow<String?> = _aiStatusMessage.asStateFlow()

    private val _isAiBusy = MutableStateFlow(false)
    val isAiBusy: StateFlow<Boolean> = _isAiBusy.asStateFlow()

    private val _feedbackBanner = MutableStateFlow<String?>(null)
    val feedbackBanner: StateFlow<String?> = _feedbackBanner.asStateFlow()

    private val _ocrResult = MutableStateFlow<OcrTranslationResult?>(null)
    val ocrResult: StateFlow<OcrTranslationResult?> = _ocrResult.asStateFlow()

    private val _lastLatLng = MutableStateFlow<Pair<Double, Double>?>(null)
    val lastLatLng: StateFlow<Pair<Double, Double>?> = _lastLatLng.asStateFlow()

    private var activeChat: Chat? = null

    init {
        viewModelScope.launch {
            offlineRepo.ensureSeededOfflineData()
            generateItinerary(TripRequest(destination = "Coimbatore", mode = TripMode.FREE_TIME, durationHours = 6))
            refreshCityLiveData("coimbatore")
        }
    }

    fun bindAuthenticatedUser(uid: String) {
        if (activeUid.value == uid) {
            if (uid.isBlank()) {
                voiceManager.initializeTts(localPrefs.value.language)
            }
            return
        }
        activeUid.value = uid
        viewModelScope.launch {
            val lang = localPrefs.value.language
            voiceManager.initializeTts(lang)
            if (uid.isBlank()) return@launch
            val fbUser = Firebase.auth.currentUser
            if (fbUser != null && userProfile.value == null) {
                val seededProfile = UserProfile(
                    userId = uid,
                    displayName = fbUser.displayName ?: localPrefs.value.displayName,
                    preferredLanguage = lang,
                    budgetTier = localPrefs.value.budgetTier,
                    hometown = localPrefs.value.hometown,
                    interests = localPrefs.value.interests,
                    emergencyContactName = localPrefs.value.emergencyContactName,
                    emergencyContactPhone = localPrefs.value.emergencyContactPhone,
                    personalizationConsent = localPrefs.value.personalizationConsent,
                    onboardingDone = localPrefs.value.onboardingSeen
                )
                firestoreRepo.upsertUserProfile(seededProfile)
            }
        }
    }

    private fun effectiveUserProfile(): UserProfile {
        val cloud = userProfile.value
        if (cloud != null) return cloud
        val p = localPrefs.value
        return UserProfile(
            userId = activeUid.value,
            displayName = p.displayName,
            preferredLanguage = p.language,
            budgetTier = p.budgetTier,
            hometown = p.hometown,
            interests = p.interests,
            emergencyContactName = p.emergencyContactName,
            emergencyContactPhone = p.emergencyContactPhone,
            personalizationConsent = p.personalizationConsent,
            seniorFriendlyMode = p.seniorFriendlyMode,
            largeTextMode = p.largeTextMode,
            wheelchairOnlyFilter = p.wheelchairOnlyFilter,
            lowBandwidthMode = p.lowBandwidthMode,
            voiceEnabled = p.voiceAutoSpeak,
            onboardingDone = p.onboardingSeen
        )
    }

    fun clearBanner() {
        _feedbackBanner.value = null
    }

    fun selectCity(cityId: String) {
        _selectedCityId.value = cityId
        viewModelScope.launch { refreshCityLiveData(cityId) }
    }

    fun getCities(): List<CityIntelligence> = seedCatalog.getCities(localPrefs.value.language)
    fun getSelectedCity(): CityIntelligence = seedCatalog.getCity(_selectedCityId.value, localPrefs.value.language)

    suspend fun refreshCityLiveData(cityId: String) {
        val lang = localPrefs.value.language
        val city = seedCatalog.getCity(cityId, lang)
        val (hours, alerts) = liveTravelRepo.getWeatherAndAlerts(city.cityName)
        _weatherHourly.value = hours
        _liveAlerts.value = alerts
        _foodSpots.value = liveTravelRepo.fetchFoodSpots(city.cityName, lang)
        val packing = packingGenerator.generate(
            cityId = city.cityId,
            mode = _currentItinerary.value?.mode ?: TripMode.SINGLE_DAY,
            interests = userProfile.value?.interests ?: listOf("Nature", "Food"),
            rainLikely = hours.any { it.rainProbabilityPercent >= 50 }
        )
        offlineRepo.savePackingChecklist(city.cityId, packing)
    }

    fun selectLanguage(language: AppLanguage) {
        viewModelScope.launch {
            prefsStore.setLanguage(language)
            voiceManager.initializeTts(language)
            activeChat = null
            if (activeUid.value.isNotBlank()) {
                userProfile.value?.let { current ->
                    firestoreRepo.upsertUserProfile(current.copy(preferredLanguage = language))
                }
            }
            refreshCityLiveData(_selectedCityId.value)
        }
    }

    fun completeOnboarding(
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
    ) {
        viewModelScope.launch {
            prefsStore.saveLocalOnboarding(
                displayName = displayName,
                hometown = hometown,
                budgetTier = budgetTier,
                interests = interests,
                emergencyName = emergencyName,
                emergencyPhone = emergencyPhone,
                consent = consent,
                wheelchairOnly = wheelchairOnly,
                largeText = largeText
            )
            val uid = activeUid.value
            if (uid.isNotBlank()) {
                val profile = UserProfile(
                    userId = uid,
                    displayName = displayName.ifBlank { Firebase.auth.currentUser?.displayName ?: "Traveler" },
                    preferredLanguage = localPrefs.value.language,
                    budgetTier = budgetTier,
                    hometown = hometown,
                    educationOrRole = educationOrRole,
                    interests = interests,
                    emergencyContactName = emergencyName,
                    emergencyContactPhone = emergencyPhone,
                    personalizationConsent = consent,
                    wheelchairOnlyFilter = wheelchairOnly,
                    largeTextMode = largeText,
                    onboardingDone = true
                )
                firestoreRepo.upsertUserProfile(profile)
            }
        }
    }

    fun generateItinerary(request: TripRequest) {
        viewModelScope.launch {
            val lang = localPrefs.value.language
            val effectiveReq = request.copy(wheelchairOnly = request.wheelchairOnly || localPrefs.value.wheelchairOnlyFilter)
            val plan = itineraryUseCase.buildSafeItinerary(effectiveReq, lang)
            _currentItinerary.value = plan
            _selectedCityId.value = seedCatalog.getCity(request.destination, lang).cityId
            refreshCityLiveData(_selectedCityId.value)

            val firstStop = plan.days.firstOrNull()?.stops?.firstOrNull()
            if (firstStop != null) {
                TourMateWidgetReceiver.updateWidgetState(
                    appContext,
                    "${firstStop.name.userScript} • ${firstStop.name.localScript}",
                    "Leave by ${scriptEngine.formatMinutesOfDay(plan.mustReturnByMinute - plan.returnBufferMinutes)}"
                )
            }
        }
    }

    fun replanCurrent(trigger: ReplanTrigger) {
        val current = _currentItinerary.value ?: return
        val updated = itineraryUseCase.replan(current, trigger, localPrefs.value.language)
        _currentItinerary.value = updated
        _feedbackBanner.value = "Updated itinerary for: ${trigger.promptLabel}"
        if (localPrefs.value.voiceAutoSpeak) {
            voiceManager.speak("I updated your plan for ${trigger.promptLabel}.", localPrefs.value.language)
        }
    }

    fun saveCurrentItinerary() {
        val plan = _currentItinerary.value ?: return
        viewModelScope.launch {
            offlineRepo.cacheItineraryOffline(plan)
            if (activeUid.value.isBlank() || Firebase.auth.currentUser == null) {
                _feedbackBanner.value = "Trip saved offline on device! (Optional: sign in in Settings to sync to cloud.)"
                return@launch
            }
            val leaveLabel = scriptEngine.formatMinutesOfDay(plan.mustReturnByMinute)
            val res = firestoreRepo.saveTrip(plan, groupSize = 2, mustReturnByLabel = leaveLabel)
            _feedbackBanner.value = if (res.isSuccess) {
                "Trip saved to Cloud & Offline cache!"
            } else {
                "Saved offline on device."
            }
        }
    }

    fun deleteSavedTrip(tripId: String) {
        viewModelScope.launch {
            offlineRepo.deleteCachedItinerary(tripId)
            if (activeUid.value.isNotBlank() && Firebase.auth.currentUser != null) {
                firestoreRepo.deleteSavedTrip(tripId)
            }
        }
    }

    fun startVoiceListening() {
        val lang = localPrefs.value.language
        voiceManager.startListening(lang) { transcript ->
            sendVoiceOrTextMessage(transcript)
        }
    }

    fun stopVoiceIo() {
        voiceManager.stopListening()
        voiceManager.stopSpeaking()
    }

    fun resetVoiceConversation() {
        voiceManager.stopListening()
        voiceManager.stopSpeaking()
        activeChat = null
        _chatMessages.value = emptyList()
        _aiStatusMessage.value = null
        _isAiBusy.value = false
    }

    fun sendVoiceOrTextMessage(userPrompt: String) {
        if (userPrompt.isBlank()) return
        sendVoiceOrTextInternal(userPrompt.trim(), appendUserBubble = true)
    }

    fun retryFailedMessage(failedMsg: ChatMessage) {
        _chatMessages.value = _chatMessages.value.filterNot { it.id == failedMsg.id }
        if (failedMsg.id.startsWith("ep_")) {
            val lastSpec = _chatMessages.value.lastOrNull { it.intakeSpec != null }?.intakeSpec
            if (lastSpec != null) {
                val lang = localPrefs.value.language
                val effProfile = effectiveUserProfile()
                val matchedDest = seedCatalog.findCityOrNull(lastSpec.destinations, lang)
                _isAiBusy.value = true
                _aiStatusMessage.value = "Building optimized ${lastSpec.destinations} itinerary..."
                viewModelScope.launch {
                    val seededPlan = matchedDest?.let { city ->
                        val req = buildTripRequestFromIntake(lastSpec, "${city.cityName} Bus Stand")
                        itineraryUseCase.buildSafeItinerary(req, lang)
                    }
                    executePlanStage2(lastSpec, effProfile, lang, matchedDest, seededPlan)
                }
                return
            }
        }
        val lastUserText = _chatMessages.value.lastOrNull { it.isUser }?.text
        if (!lastUserText.isNullOrBlank()) {
            sendVoiceOrTextInternal(lastUserText, appendUserBubble = false)
        }
    }

    private fun sendVoiceOrTextInternal(userPrompt: String, appendUserBubble: Boolean) {
        val lang = localPrefs.value.language
        if (appendUserBubble) {
            val userMsg = ChatMessage(
                id = "u_${System.currentTimeMillis()}",
                isUser = true,
                text = userPrompt
            )
            _chatMessages.value = _chatMessages.value + userMsg
        }
        _isAiBusy.value = true
        _aiStatusMessage.value = "Listening & organizing trip details..."

        viewModelScope.launch {
            val priorHistory = _chatMessages.value
                .dropLast(1)
                .filter { !it.id.startsWith("e") }
            val effProfile = effectiveUserProfile()
            val chat = activeChat ?: aiRepo.startVoiceChatSession(lang, effProfile, priorHistory).also { activeChat = it }
            val turnOutcome = aiRepo.sendVoiceTurn(
                chat = chat,
                userText = userPrompt,
                preferredLanguage = lang,
                profile = effProfile,
                priorHistory = priorHistory,
                onToolStatus = { _aiStatusMessage.value = it }
            )
            activeChat = turnOutcome.activeChat

            turnOutcome.reply.onSuccess { replyText ->
                val parsedIntake = aiRepo.parseIntakeJson(replyText)
                if (parsedIntake != null) {
                    val (spec, prettyJson) = parsedIntake
                    val matchedDestCity = seedCatalog.findCityOrNull(spec.destinations, lang)
                    var seededPlan: Itinerary? = null
                    if (matchedDestCity != null) {
                        val req = buildTripRequestFromIntake(spec, "${matchedDestCity.cityName} Bus Stand")
                        seededPlan = itineraryUseCase.buildSafeItinerary(req, lang)
                        _currentItinerary.value = seededPlan
                        _selectedCityId.value = matchedDestCity.cityId
                        refreshCityLiveData(matchedDestCity.cityId)
                    }

                    val intakeMsg = ChatMessage(
                        id = "j_${System.currentTimeMillis()}",
                        isUser = false,
                        text = "Trip details confirmed: ${spec.origin} -> ${spec.destinations}",
                        bilingualHighlight = matchedDestCity?.bilingualName,
                        intakeSpec = spec,
                        intakeJsonRaw = prettyJson
                    )
                    _chatMessages.value = _chatMessages.value + intakeMsg

                    if (localPrefs.value.voiceAutoSpeak) {
                        voiceManager.speak(
                            "Trip details confirmed from ${spec.origin} to ${spec.destinations}. Preparing your travel plan now.",
                            lang
                        )
                    }

                    _aiStatusMessage.value = "Building optimized ${spec.destinations} itinerary..."
                    executePlanStage2(spec, effProfile, lang, matchedDestCity, seededPlan)
                } else {
                    _isAiBusy.value = false
                    _aiStatusMessage.value = null
                    val aiMsg = ChatMessage(
                        id = "a_${System.currentTimeMillis()}",
                        isUser = false,
                        text = replyText
                    )
                    _chatMessages.value = _chatMessages.value + aiMsg
                    if (localPrefs.value.voiceAutoSpeak) {
                        voiceManager.speak(replyText, lang)
                    }
                }
            }.onFailure { err ->
                _isAiBusy.value = false
                _aiStatusMessage.value = null
                val errMsg = ChatMessage(
                    id = "e_${System.currentTimeMillis()}",
                    isUser = false,
                    text = "AI service error: ${err.localizedMessage ?: "Unable to reach Gemini right now."}"
                )
                _chatMessages.value = _chatMessages.value + errMsg
            }
        }
    }

    private suspend fun executePlanStage2(
        spec: TravelIntakeSpec,
        effProfile: UserProfile,
        fallbackLang: AppLanguage,
        matchedDestCity: CityIntelligence?,
        seededPlan: Itinerary?
    ) {
        val planRes = aiRepo.generatePlanFromIntake(spec, effProfile, fallbackLang)
        _isAiBusy.value = false
        _aiStatusMessage.value = null

        planRes.onSuccess { planText ->
            val planMsg = ChatMessage(
                id = "p_${System.currentTimeMillis()}",
                isUser = false,
                text = planText,
                bilingualHighlight = matchedDestCity?.bilingualName,
                attachedItinerary = seededPlan
            )
            _chatMessages.value = _chatMessages.value + planMsg
            if (localPrefs.value.voiceAutoSpeak) {
                voiceManager.speak("Your itinerary for ${spec.destinations} is ready on screen.", fallbackLang)
            }
        }.onFailure { err ->
            val errMsg = ChatMessage(
                id = "ep_${System.currentTimeMillis()}",
                isUser = false,
                text = "Itinerary generation error: ${err.localizedMessage ?: "Unable to build itinerary right now."}",
                bilingualHighlight = matchedDestCity?.bilingualName,
                attachedItinerary = seededPlan
            )
            _chatMessages.value = _chatMessages.value + errMsg
        }
    }

    private fun buildTripRequestFromIntake(spec: TravelIntakeSpec, fallbackHub: String): TripRequest {
        val startMin = parseIntakeTimeMinutes(spec.startTime, defaultMinutes = 8 * 60 + 30)
        val endMin = parseIntakeTimeMinutes(spec.endTime, defaultMinutes = 18 * 60)
            .let { if (it <= startMin) (startMin + 8 * 60).coerceAtMost(22 * 60) else it }
        val durLower = spec.duration.lowercase()
        val multiDayMatch = Regex("([2-9]|\\d{2,})\\s*day").find(durLower)
        val inferredMode = when {
            multiDayMatch != null -> TripMode.MULTI_DAY
            durLower.contains("hour") || durLower.contains("gap") -> TripMode.FREE_TIME
            else -> TripMode.SINGLE_DAY
        }
        val durationHours = when (inferredMode) {
            TripMode.MULTI_DAY -> (multiDayMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 2) * 24
            else -> ((endMin - startMin) / 60).coerceIn(2, 16)
        }
        val totalBudgetInr = when {
            spec.budgetAmount <= 0 -> 1500
            spec.budgetScope.lowercase().contains("person") || spec.budgetScope.lowercase().contains("head") ->
                spec.budgetAmount * spec.groupSize.coerceAtLeast(1)
            else -> spec.budgetAmount
        }
        val interestList = spec.interests
            .takeIf { it.isNotBlank() && !it.equals("none specified", ignoreCase = true) }
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.takeIf { it.isNotEmpty() }
            ?: listOf("Nature", "Food", "Heritage")

        return TripRequest(
            origin = spec.origin.ifBlank { "Current Location" },
            destination = spec.destinations.ifBlank { "Coimbatore" },
            mode = inferredMode,
            durationHours = durationHours,
            windowStartMinute = startMin,
            mustReturnByMinute = endMin,
            returnHubName = fallbackHub,
            budgetInr = totalBudgetInr,
            groupSize = spec.groupSize.coerceAtLeast(1),
            interests = interestList,
            wheelchairOnly = localPrefs.value.wheelchairOnlyFilter
        )
    }

    private fun parseIntakeTimeMinutes(raw: String, defaultMinutes: Int): Int {
        val norm = raw.trim().lowercase()
        if (norm.isBlank()) return defaultMinutes
        val match = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?").find(norm) ?: return defaultMinutes
        var hour = match.groupValues[1].toIntOrNull() ?: return defaultMinutes
        val min = match.groupValues[2].toIntOrNull() ?: 0
        val amPm = match.groupValues[3]
        if (amPm == "pm" && hour in 1..11) hour += 12
        if (amPm == "am" && hour == 12) hour = 0
        return (hour.coerceIn(0, 23) * 60 + min.coerceIn(0, 59))
    }

    fun translateFoodVideo(spot: FoodSpot) {
        viewModelScope.launch {
            _feedbackBanner.value = "Translating review into ${localPrefs.value.language.nativeName}..."
            val res = aiRepo.summarizeAndTranslateFoodVideo(
                originalTitle = spot.youtubeTitleOriginal,
                dish = spot.specialtyDish,
                city = getSelectedCity().cityName,
                targetLang = localPrefs.value.language
            )
            val text = res.getOrElse { spot.translatedSummaryFallback }
            _translatedVideoSummary.value = _translatedVideoSummary.value + (spot.id to text)
            _feedbackBanner.value = null
        }
    }

    fun analyzeCameraBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            val res = mlKitHelper.recognizeAndTranslateBitmap(bitmap, localPrefs.value.language)
            res.onSuccess { _ocrResult.value = it }
                .onFailure { _feedbackBanner.value = it.localizedMessage ?: "No text detected." }
        }
    }

    fun translateCustomText(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val res = mlKitHelper.translateRawText(text, localPrefs.value.language)
            res.onSuccess { _ocrResult.value = it }
                .onFailure { _feedbackBanner.value = it.localizedMessage }
        }
    }

    fun scheduleLeaveByNudge() {
        val itin = _currentItinerary.value
        val stop = itin?.days?.firstOrNull()?.stops?.firstOrNull()?.name?.userScript ?: "Next Stop"
        val leaveBy = itin?.let { scriptEngine.formatMinutesOfDay(it.mustReturnByMinute - it.returnBufferMinutes) } ?: "6:45 PM"
        TravelNotificationHelper.scheduleLeaveReminder(
            appContext,
            "Leave-By Safety Guard",
            "Leave by $leaveBy for ${itin?.returnHub?.userScript ?: "Bus Stand"} so you never miss your ride.",
            delayMinutes = 0L
        )
        TravelAssistantService.start(appContext, stop, "Leave by $leaveBy")
        _feedbackBanner.value = "Background assistant & leave-by reminder activated!"
    }

    fun refreshLocation() {
        viewModelScope.launch {
            _lastLatLng.value = locationHelper.getLastKnownLatLng()
        }
    }

    suspend fun refreshLocationNow(): Pair<Double, Double>? {
        val coords = locationHelper.getLastKnownLatLng()
        if (coords != null) _lastLatLng.value = coords
        return coords ?: _lastLatLng.value
    }

    fun togglePackingItem(id: String, checked: Boolean) {
        viewModelScope.launch { offlineRepo.togglePackingItem(id, checked) }
    }

    fun addJournalNote(city: String, note: String, photoUri: String?) {
        if (note.isBlank() && photoUri == null) return
        viewModelScope.launch {
            offlineRepo.addJournalEntry(
                JournalEntry(
                    id = "j_${System.currentTimeMillis()}",
                    tripTitle = _currentItinerary.value?.title ?: "$city Memories",
                    city = city,
                    note = note.trim(),
                    voiceTranscript = null,
                    photoUriString = photoUri,
                    timestampMillis = System.currentTimeMillis()
                )
            )
            _feedbackBanner.value = "Added to Trip Journal!"
        }
    }

    fun updateTheme(mode: ThemeModePref, dynamicColor: Boolean) {
        viewModelScope.launch {
            prefsStore.setThemeMode(mode)
            prefsStore.setDynamicColor(dynamicColor)
        }
    }

    fun updateAccessibility(
        seniorFriendly: Boolean? = null,
        largeText: Boolean? = null,
        wheelchairOnly: Boolean? = null,
        lowBandwidth: Boolean? = null,
        voiceAutoSpeak: Boolean? = null
    ) {
        viewModelScope.launch {
            prefsStore.updateAccessibility(seniorFriendly, largeText, wheelchairOnly, lowBandwidth, voiceAutoSpeak)
            if (activeUid.value.isNotBlank() && Firebase.auth.currentUser != null) {
                userProfile.value?.let { current ->
                    firestoreRepo.upsertUserProfile(
                        current.copy(
                            seniorFriendlyMode = seniorFriendly ?: current.seniorFriendlyMode,
                            largeTextMode = largeText ?: current.largeTextMode,
                            wheelchairOnlyFilter = wheelchairOnly ?: current.wheelchairOnlyFilter,
                            lowBandwidthMode = lowBandwidth ?: current.lowBandwidthMode,
                            voiceEnabled = voiceAutoSpeak ?: current.voiceEnabled
                        )
                    )
                }
            }
        }
    }

    fun deleteAllMyData(onComplete: () -> Unit) {
        viewModelScope.launch {
            if (activeUid.value.isNotBlank() && Firebase.auth.currentUser != null) {
                firestoreRepo.deleteAllUserCloudData()
            }
            offlineRepo.clearAllUserLocalData()
            prefsStore.clearAll()
            _chatMessages.value = emptyList()
            _feedbackBanner.value = "All personal profile, trip, and local data deleted."
            onComplete()
        }
    }

    fun isMapsKeySet(): Boolean = liveTravelRepo.isMapsKeyConfigured()
    fun isYoutubeKeySet(): Boolean = liveTravelRepo.isYoutubeKeyConfigured()
    fun formatTime(min: Int): String = scriptEngine.formatMinutesOfDay(min)

    override fun onCleared() {
        super.onCleared()
        voiceManager.shutdown()
    }
}
