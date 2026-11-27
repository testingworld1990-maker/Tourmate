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

    val localPrefs: StateFlow<LocalAppPrefs> = prefsStore.prefsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), LocalAppPrefs())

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
        if (activeUid.value == uid) return
        activeUid.value = uid
        viewModelScope.launch {
            val lang = localPrefs.value.language
            voiceManager.initializeTts(lang)
            val fbUser = Firebase.auth.currentUser
            if (fbUser != null && userProfile.value == null) {
                val seededProfile = UserProfile(
                    userId = uid,
                    displayName = fbUser.displayName ?: "Traveler",
                    preferredLanguage = lang,
                    onboardingDone = localPrefs.value.onboardingSeen
                )
                firestoreRepo.upsertUserProfile(seededProfile)
            }
        }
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
            userProfile.value?.let { current ->
                firestoreRepo.upsertUserProfile(current.copy(preferredLanguage = language))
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
            prefsStore.markOnboardingSeen(true)
            prefsStore.updateAccessibility(wheelchairOnly = wheelchairOnly, largeText = largeText)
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
            val leaveLabel = scriptEngine.formatMinutesOfDay(plan.mustReturnByMinute)
            val res = firestoreRepo.saveTrip(plan, groupSize = 2, mustReturnByLabel = leaveLabel)
            _feedbackBanner.value = if (res.isSuccess) {
                "Trip saved to Cloud & Offline cache!"
            } else {
                "Saved offline. Cloud sync failed: ${res.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun deleteSavedTrip(tripId: String) {
        viewModelScope.launch {
            offlineRepo.deleteCachedItinerary(tripId)
            firestoreRepo.deleteSavedTrip(tripId)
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

    fun sendVoiceOrTextMessage(userPrompt: String) {
        if (userPrompt.isBlank()) return
        val lang = localPrefs.value.language
        val userMsg = ChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = userPrompt
        )
        _chatMessages.value = _chatMessages.value + userMsg
        _isAiBusy.value = true
        _aiStatusMessage.value = "TourMate is thinking..."

        viewModelScope.launch {
            // Auto-infer city & free-time mode if user asks naturally
            val lower = userPrompt.lowercase()
            val inferredCity = when {
                lower.contains("kodaikanal") || lower.contains("kodai") -> "Kodaikanal"
                lower.contains("madurai") -> "Madurai"
                lower.contains("coimbatore") || lower.contains("kovai") -> "Coimbatore"
                else -> getSelectedCity().cityName
            }
            val inferredMode = when {
                lower.contains("hour") || lower.contains("meeting") || lower.contains("delay") || lower.contains("gap") -> TripMode.FREE_TIME
                lower.contains("3 day") || lower.contains("weekend") || lower.contains("leave") -> TripMode.MULTI_DAY
                else -> TripMode.SINGLE_DAY
            }
            val req = TripRequest(
                destination = inferredCity,
                mode = inferredMode,
                durationHours = if (inferredMode == TripMode.FREE_TIME) 6 else 48,
                budgetInr = Regex("(\\d{3,5})").find(lower)?.groupValues?.get(1)?.toIntOrNull() ?: 3500
            )
            val generatedPlan = itineraryUseCase.buildSafeItinerary(req, lang)
            _currentItinerary.value = generatedPlan
            val inferredCityObj = seedCatalog.getCity(inferredCity, lang)
            _selectedCityId.value = inferredCityObj.cityId

            val priorHistory = _chatMessages.value.dropLast(1)
            val chat = activeChat ?: aiRepo.startVoiceChatSession(lang, userProfile.value, priorHistory).also { activeChat = it }
            val turnOutcome = aiRepo.sendVoiceTurn(
                chat = chat,
                userText = userPrompt,
                preferredLanguage = lang,
                profile = userProfile.value,
                priorHistory = priorHistory,
                onToolStatus = { _aiStatusMessage.value = it }
            )
            activeChat = turnOutcome.activeChat

            _isAiBusy.value = false
            _aiStatusMessage.value = null

            turnOutcome.reply.onSuccess { replyText ->
                val aiMsg = ChatMessage(
                    id = "a_${System.currentTimeMillis()}",
                    isUser = false,
                    text = replyText,
                    bilingualHighlight = inferredCityObj.bilingualName,
                    attachedItinerary = generatedPlan
                )
                _chatMessages.value = _chatMessages.value + aiMsg
                if (localPrefs.value.voiceAutoSpeak) {
                    voiceManager.speak(replyText, lang)
                }
            }.onFailure { err ->
                val errMsg = ChatMessage(
                    id = "e_${System.currentTimeMillis()}",
                    isUser = false,
                    text = "AI assistant temporarily unavailable (${err.localizedMessage ?: "high demand"}). Your safe ${generatedPlan.title} is ready below — tap to view or try again shortly.",
                    bilingualHighlight = inferredCityObj.bilingualName,
                    attachedItinerary = generatedPlan
                )
                _chatMessages.value = _chatMessages.value + errMsg
            }
        }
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

    fun deleteAllMyData(onComplete: () -> Unit) {
        viewModelScope.launch {
            firestoreRepo.deleteAllUserCloudData()
            offlineRepo.clearAllUserLocalData()
            prefsStore.clearAll()
            _chatMessages.value = emptyList()
            _feedbackBanner.value = "All cloud profile, trip, and local data deleted."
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
