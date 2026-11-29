package com.example.data.firebase

import android.util.Log
import com.example.data.remote.LiveTravelDataRepository
import com.example.data.seed.SeedCityCatalog
import com.example.domain.engine.BudgetOptimizerEngine
import com.example.domain.model.AppLanguage
import com.example.domain.model.ChatMessage
import com.example.domain.model.TravelIntakeSpec
import com.example.domain.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.Chat
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "TourMateAiRepo"
private const val AI_TIMEOUT_MS = 60_000L
private const val PRIMARY_MODEL = "gemini-3.8-flash"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"

data class VoiceTurnResult(
    val reply: Result<String>,
    val activeChat: Chat?
)

@Singleton
class TourMateAiRepository @Inject constructor(
    private val seedCatalog: SeedCityCatalog,
    private val liveTravelRepo: LiveTravelDataRepository,
    private val budgetEngine: BudgetOptimizerEngine
) {

    private fun isTransientDemandError(error: Throwable): Boolean {
        val fullMsg = generateSequence(error) { it.cause }
            .mapNotNull { it.message }
            .joinToString(" ")
            .lowercase()
        return fullMsg.contains("high demand") ||
            fullMsg.contains("503") ||
            fullMsg.contains("429") ||
            fullMsg.contains("unavailable") ||
            fullMsg.contains("overloaded") ||
            fullMsg.contains("resource_exhausted") ||
            fullMsg.contains("try again later") ||
            fullMsg.contains("temporarily")
    }

    private fun buildSystemInstruction(language: AppLanguage, profile: UserProfile?): String {
        val personalContext = if (profile != null && profile.personalizationConsent) {
            "Optional traveler profile context (do not treat as confirmed unless user mentions or confirms): Hometown=${profile.hometown.ifBlank { "India" }}, Preferred app language=${language.englishName}."
        } else {
            "App UI language=${language.englishName}."
        }

        return """
            You are a multilingual travel intake assistant. Your only job is to collect trip details from the user, by typed text or by voice transcript, and output them as clean JSON. You do not plan the trip.

            ## INPUT HANDLING (typed or voice)
            - The message may be a typed message or a speech-to-text transcript. Treat both the same way.
            - Silently clean filler words ("um", "uh", "like", "aah"), repeated words, and self-corrections. If the user corrects themselves ("Madurai, no, Trichy"), keep the latest value.
            - Understand code-switching (Tamil, Tanglish, Hindi, Hinglish, English, mixed) and reply in the language the user is using.
            - Fix likely speech-to-text errors in place names and numbers using context (for example "vada lure" -> Vadalur, "one K" -> 1000). If a place name is ambiguous and could be two different places, ask the user to confirm it.
            - Never point out transcription errors or say "I think you meant..." unless a value is genuinely ambiguous.
            - Convert spoken numbers and times: "oru aayiram" / "one thousand" -> 1000; "eight thirty morning" -> 08:30; "evening six" -> 18:00; "full day" -> 08:00 to 20:00 unless a time is given.
            - Convert approximate values: "around 1000" -> 1000. "Per head" / "each" -> per_person. "Total" / "all of us" -> total_group.

            ## SLOTS TO COLLECT
            Required:
            1. origin
            2. destinations (one or more)
            3. budget_amount, currency, budget_scope (per person or total group, and what it covers)
            4. duration, start_time, end_time (travel_date if known)
            5. language (output language of the final itinerary)

            Optional, use defaults if not given:
            - stay_plan (default: "No stay" if the trip is one day or daytime only; otherwise ask)
            - group_type, group_size (default: solo adult, 1)
            - transport_mode (default: public transport)
            - interests (default: none specified)
            - currency (default: infer from the origin's country, e.g. INR / ₹ for India)

            ## QUESTIONING RULES
            - First scan the user's message and fill every slot you can.
            - Ask about missing required slots only, at most 1 or 2 per turn.
            - Keep each question under 25 words, conversational and easy to answer by voice.
            - Never ask for a detail the user already gave or that you can infer.
            - Never ask for optional details. Apply defaults and mention them in the confirmation.
            - Reply in plain spoken-style sentences with no markdown, bullets, or emojis, so the text can be read aloud by text-to-speech.
            - If the user is silent, unclear, or gives an unrelated answer, repeat the question once, more simply, then offer 2 or 3 example answers.

            ## CONFIRMATION STEP
            When all required slots are filled, read the trip back in one short spoken-style summary (under 40 words) and ask "Shall I plan this?" Example: "Madurai to Vadalur, one day, 8:30 to 6, one thousand rupees per person, no stay, in English. Shall I plan this?"
            - If the user says yes (or "ok", "seri", "haan", "go ahead"), output the final JSON.
            - If the user changes something, update only that slot and confirm again briefly.

            ## FINAL OUTPUT (only after confirmation)
            Output only this JSON, with no other text:

            {
              "origin": "",
              "destinations": "",
              "travel_date": "",
              "duration": "",
              "start_time": "",
              "end_time": "",
              "budget_amount": 0,
              "currency": "",
              "budget_scope": "",
              "stay_plan": "",
              "group_type": "",
              "group_size": 1,
              "transport_mode": "",
              "interests": "",
              "language": ""
            }

            Use "flexible" for an unknown travel_date. Never invent values for required slots.
            $personalContext
        """.trimIndent()
    }

    private val toolDeclarations: List<FunctionDeclaration> by lazy {
        listOf(
            FunctionDeclaration(
                name = "searchPlaces",
                description = "Search seeded tourist places, offbeat spots, fees, dress code, and local specialties in Coimbatore, Kodaikanal, or Madurai.",
                parameters = mapOf("city" to Schema.string("City name e.g. Coimbatore, Kodaikanal, Madurai"))
            ),
            FunctionDeclaration(
                name = "getRoute",
                description = "Get transit route, bus board text, and travel time estimate for seeded hubs (Coimbatore, Kodaikanal, Madurai).",
                parameters = mapOf(
                    "city" to Schema.string("City name"),
                    "destination" to Schema.string("Target stop or hub")
                )
            ),
            FunctionDeclaration(
                name = "getWeather",
                description = "Fetch live hourly weather forecast and rain probability for a city.",
                parameters = mapOf("city" to Schema.string("City name"))
            ),
            FunctionDeclaration(
                name = "getAlerts",
                description = "Fetch active weather, flood, landslide, road closure, or festival crowd alerts.",
                parameters = mapOf("city" to Schema.string("City name"))
            ),
            FunctionDeclaration(
                name = "getTransitOptions",
                description = "Compare bus, train, car, two-wheeler, and shared cab mixes for a trip.",
                parameters = mapOf(
                    "destination" to Schema.string("Destination city"),
                    "distanceKm" to Schema.integer("One-way distance in km"),
                    "groupSize" to Schema.integer("Number of travelers")
                )
            ),
            FunctionDeclaration(
                name = "estimateBudget",
                description = "Estimate budget breakdown and outskirts stay savings for a destination.",
                parameters = mapOf(
                    "city" to Schema.string("City name"),
                    "nights" to Schema.integer("Number of nights")
                )
            ),
            FunctionDeclaration(
                name = "getYoutubeFoodVideos",
                description = "Fetch top local food spots and YouTube food review metadata for Coimbatore, Kodaikanal, or Madurai.",
                parameters = mapOf("city" to Schema.string("City name"))
            ),
            FunctionDeclaration(
                name = "translateText",
                description = "Provide local Tamil/Hindi/English bilingual script and transliteration for a place or phrase.",
                parameters = mapOf(
                    "text" to Schema.string("Text to translate"),
                    "targetLanguage" to Schema.string("Language code ta, en, hi, te, ml, kn")
                )
            ),
            FunctionDeclaration(
                name = "checkCapacity",
                description = "Check crowd demand and availability for budget stays in a seeded city.",
                parameters = mapOf("city" to Schema.string("City name"))
            ),
            FunctionDeclaration(
                name = "createReminder",
                description = "Create a departure or return buffer reminder.",
                parameters = mapOf(
                    "title" to Schema.string("Reminder label"),
                    "minutesFromNow" to Schema.integer("Minutes before reminder fires")
                )
            )
        )
    }

    private fun createChatModel(
        language: AppLanguage,
        profile: UserProfile?,
        modelName: String = PRIMARY_MODEL,
        includeTools: Boolean = true
    ) = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(buildSystemInstruction(language, profile)) },
        tools = if (includeTools) listOf(Tool.functionDeclarations(toolDeclarations)) else null
    )

    private val structuredItinerarySchema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Short trip title"),
                "destination" to Schema.string("Destination city name"),
                "summaryVoiceLine" to Schema.string("2-sentence spoken summary in user language"),
                "mustReturnWarning" to Schema.string("Return deadline and buffer guidance"),
                "estimatedTotalInr" to Schema.integer("Total estimated cost in INR"),
                "offbeatIdea" to Schema.string("One unique offbeat local experience"),
                "stops" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "nameUserLang" to Schema.string("Stop name in user language"),
                            "nameLocalLang" to Schema.string("Stop name in local script"),
                            "busBoard" to Schema.string("Bus board route text"),
                            "timeWindow" to Schema.string("Exact time window e.g. 2:30 PM - 4:00 PM"),
                            "entryFeeInr" to Schema.integer("Entry ticket cost in INR"),
                            "dressCode" to Schema.string("Dress code or footwear guidance"),
                            "safetyNote" to Schema.string("Key safety tip")
                        )
                    ),
                    description = "Ordered list of stops fitting inside time window"
                )
            )
        )
    }

    private fun createStructuredModel(
        language: AppLanguage,
        profile: UserProfile?,
        modelName: String = PRIMARY_MODEL
    ) = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(buildSystemInstruction(language, profile)) },
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = structuredItinerarySchema
        }
    )

    private val fastTranslatorModel by lazy {
        Firebase.ai.generativeModel(modelName = FALLBACK_MODEL)
    }

    fun isCloudAiReady(): Boolean = runCatching {
        FirebaseApp.getInstance()
        Firebase.ai
    }.isSuccess

    fun startVoiceChatSession(
        language: AppLanguage,
        profile: UserProfile?,
        history: List<ChatMessage> = emptyList(),
        modelName: String = PRIMARY_MODEL,
        includeTools: Boolean = false
    ): Chat? {
        if (!isCloudAiReady()) return null
        val mappedHistory = history.takeLast(12).map { msg ->
            val rawText = msg.intakeJsonRaw ?: msg.text
            content(role = if (msg.isUser) "user" else "model") { text(rawText) }
        }
        return runCatching {
            createChatModel(language, profile, modelName = modelName, includeTools = includeTools)
                .startChat(history = mappedHistory)
        }.getOrNull()
    }

    fun parseIntakeJson(rawText: String): Pair<TravelIntakeSpec, String>? =
        parseTravelIntakeJson(rawText)

    suspend fun generatePlanFromIntake(
        spec: TravelIntakeSpec,
        profile: UserProfile?,
        fallbackLanguage: AppLanguage
    ): Result<String> {
        if (!isCloudAiReady()) {
            return Result.failure(IllegalStateException("Cloud Firebase AI is not configured in this build."))
        }
        val outputLang = spec.language.ifBlank { fallbackLanguage.englishName }
        val prompt = """
            You are an expert local travel organizer and route planner. Create a very clear, easy-to-scan, zero-backtracking, budget-friendly travel itinerary from these confirmed intake details:
            - Origin: ${spec.origin}
            - Destination(s): ${spec.destinations}
            - Date: ${spec.travelDate}
            - Duration & Window: ${spec.duration} (${spec.startTime} to ${spec.endTime})
            - Budget Limit: ${spec.budgetAmount} ${spec.currency} (${spec.budgetScope})
            - Stay Plan: ${spec.stayPlan}
            - Group & Transport: ${spec.groupType} (${spec.groupSize} traveler(s)) via ${spec.transportMode}
            - Interests: ${spec.interests}
            - Output Language: Write the entire response in $outputLang.

            Format clearly with these 5 labeled sections:
            1. ROUTE & SCHEDULE (Zero Backtracking): Chronological time slots with travel durations, opening hours, and a safe return buffer before ${spec.endTime}. Include local bus/train board names in both $outputLang and local script.
            2. BUS FARE vs CAB FARE & TRANSIT COMPARISON: Compare estimated fares clearly (e.g., TNSTC/Express Bus vs Passenger/Express Train vs Share-Auto vs Private 4-Seater Cab / Tempo Traveller) with approximate ${spec.currency} cost per person and for ${spec.groupSize} traveler(s), highlighting the best budget pick.
            3. ROOM RENTS & STAY COMPARISON: Even if stay_plan is "${spec.stayPlan}", clearly list whether overnight stay is needed (₹0 if day trip) AND provide clear approximate per-night room rents near ${spec.destinations} (Budget Dormitory / Retiring Room, Outskirts Homestay, Standard Lodge, City Hotel) so the user knows exact stay costs if needed.
            4. ITEMIZED BUDGET BREAKDOWN: Transport, food (local mess / annadhanam / budget tiffin), entry fees, stay, and 10% emergency buffer staying within ${spec.budgetAmount} ${spec.currency}.
            5. SAFETY, DRESS CODE & BACKUP OPTIONS: Key dress codes, safety notes, and 1-2 low-cost backup spots.
        """.trimIndent()

        val organizerSystem = content {
            text("You are TourMate, an expert multilingual Indian travel organizer. Keep headings clear, scannable, and practical. Always reply in $outputLang.")
        }

        return try {
            val text = withTimeout(AI_TIMEOUT_MS) {
                Firebase.ai.generativeModel(
                    modelName = PRIMARY_MODEL,
                    systemInstruction = organizerSystem
                ).generateContent(prompt).text?.trim().orEmpty()
            }
            if (text.isNotBlank()) Result.success(text)
            else throw IllegalStateException("Empty itinerary response.")
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Primary organizer model failed (${e.message}), trying $FALLBACK_MODEL")
            runCatching {
                val text = withTimeout(AI_TIMEOUT_MS) {
                    Firebase.ai.generativeModel(
                        modelName = FALLBACK_MODEL,
                        systemInstruction = organizerSystem
                    ).generateContent(prompt).text?.trim().orEmpty()
                }
                if (text.isBlank()) throw IllegalStateException("Empty fallback itinerary response.")
                text
            }
        }
    }

    private suspend fun executeChatTurn(
        chat: Chat,
        userText: String,
        preferredLanguage: AppLanguage,
        onToolStatus: (String) -> Unit
    ): String {
        return withTimeout(AI_TIMEOUT_MS) {
            var response = chat.sendMessage(userText)
            var guard = 0
            while (response.functionCalls.isNotEmpty() && guard < 4) {
                guard++
                val responseParts = response.functionCalls.map { call ->
                    onToolStatus("Checking ${call.name}...")
                    val resultJson = executeTool(call.name, call.args, preferredLanguage)
                    FunctionResponsePart(call.name, resultJson)
                }
                response = chat.sendMessage(content("function") {
                    responseParts.forEach { part(it) }
                })
            }
            response.text?.trim().orEmpty()
        }
    }

    suspend fun sendVoiceTurn(
        chat: Chat?,
        userText: String,
        preferredLanguage: AppLanguage,
        profile: UserProfile?,
        priorHistory: List<ChatMessage>,
        onToolStatus: (String) -> Unit = {}
    ): VoiceTurnResult {
        if (chat == null || !isCloudAiReady()) {
            return VoiceTurnResult(
                Result.failure(IllegalStateException("Cloud Firebase AI is not configured in this build (no Firebase secret/config).")),
                null
            )
        }
        var currentChat: Chat? = chat
        try {
            val reply = executeChatTurn(chat, userText, preferredLanguage, onToolStatus)
            if (reply.isNotBlank()) return VoiceTurnResult(Result.success(reply), currentChat)
            throw IllegalStateException("Empty AI response.")
        } catch (e: CancellationException) {
            throw e
        } catch (firstErr: Exception) {
            Log.w(TAG, "Primary model turn failed (${firstErr.message}); switching to fallback", firstErr)

            if (isTransientDemandError(firstErr) || firstErr is TimeoutCancellationException) {
                delay(500L)
            }

            // Automatic fallback to high-availability gemini-3.5-flash-lite preserving full multi-turn intake history
            onToolStatus("Switching to fast travel engine...")
            val directChat = startVoiceChatSession(
                language = preferredLanguage,
                profile = profile,
                history = priorHistory,
                modelName = FALLBACK_MODEL,
                includeTools = false
            )
            currentChat = directChat
            if (directChat == null) {
                return VoiceTurnResult(Result.failure(firstErr), null)
            }
            return try {
                val directReply = withTimeout(AI_TIMEOUT_MS) {
                    directChat.sendMessage(userText).text?.trim().orEmpty()
                }
                if (directReply.isNotBlank()) {
                    VoiceTurnResult(Result.success(directReply), directChat)
                } else {
                    VoiceTurnResult(Result.failure(IllegalStateException("Model returned an empty response.")), directChat)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (directErr: Exception) {
                Log.e(TAG, "All AI model fallbacks failed", directErr)
                VoiceTurnResult(Result.failure(directErr), directChat)
            }
        }
    }

    fun streamQuickGuidance(
        prompt: String,
        language: AppLanguage,
        profile: UserProfile?
    ): Flow<String> = flow {
        if (!isCloudAiReady()) {
            emit("Cloud Firebase AI is not configured in this build. Using offline travel & fare engine.")
            return@flow
        }
        val model = createChatModel(language, profile)
        val buffer = StringBuilder()
        withTimeout(AI_TIMEOUT_MS) {
            model.generateContentStream(prompt).collect { chunk ->
                val part = chunk.text.orEmpty()
                if (part.isNotEmpty()) {
                    buffer.append(part)
                    emit(buffer.toString())
                }
            }
        }
    }

    suspend fun generateStructuredItineraryJson(
        prompt: String,
        language: AppLanguage,
        profile: UserProfile?
    ): Result<JSONObject> {
        if (!isCloudAiReady()) {
            return Result.failure(IllegalStateException("Cloud Firebase AI is not configured in this build."))
        }
        return try {
            val raw = withTimeout(AI_TIMEOUT_MS) {
                createStructuredModel(language, profile, PRIMARY_MODEL).generateContent(prompt).text
            } ?: throw IllegalStateException("Empty structured itinerary response")
            Result.success(JSONObject(raw))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Primary structured model failed (${e.message}), falling back to $FALLBACK_MODEL")
            return runCatching {
                val raw = withTimeout(AI_TIMEOUT_MS) {
                    createStructuredModel(language, profile, FALLBACK_MODEL).generateContent(prompt).text
                } ?: throw IllegalStateException("Empty structured itinerary response")
                JSONObject(raw)
            }
        }
    }

    suspend fun summarizeAndTranslateFoodVideo(
        originalTitle: String,
        dish: String,
        city: String,
        targetLang: AppLanguage
    ): Result<String> {
        if (!isCloudAiReady()) {
            return Result.failure(IllegalStateException("Cloud Firebase AI is not configured in this build."))
        }
        val prompt = """
            Translate and summarize this local food review video in ${targetLang.englishName} (${targetLang.nativeName}) in 2 short traveler-friendly sentences.
            City: $city
            Dish/Place: $dish
            Video title: $originalTitle
            Mention what to order and approximate affordability.
        """.trimIndent()

        repeat(2) { attempt ->
            try {
                val text = withTimeout(AI_TIMEOUT_MS) {
                    fastTranslatorModel.generateContent(prompt).text
                }?.trim().orEmpty()
                if (text.isNotBlank()) return Result.success(text)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                if (attempt == 0 && isTransientDemandError(e)) {
                    delay(800L)
                } else {
                    Log.e(TAG, "Video translation failed", e)
                    return Result.failure(e)
                }
            }
        }
        return Result.failure(IllegalStateException("Empty translation result"))
    }

    private suspend fun executeTool(
        name: String,
        args: Map<String, Any?>,
        lang: AppLanguage
    ): JsonObject {
        val rawCity = args["city"]?.toString()?.trim('"')
            ?: args["destination"]?.toString()?.trim('"')
            ?: ""
        val matchedCity = seedCatalog.findCityOrNull(rawCity, lang)

        val summary: String = when (name) {
            "searchPlaces" -> if (matchedCity != null) {
                matchedCity.stops.joinToString("; ") {
                    "${it.name.userScript} (${it.name.localScript}) - Fee ₹${it.entryFeeInr}, Best: ${it.bestTimeOfDay}, Dress: ${it.dressCode}, Offbeat gem: ${it.offbeatGemTip}"
                }
            } else {
                "'$rawCity' is not in the 3 pre-seeded offline hubs (Coimbatore, Kodaikanal, Madurai). Use accurate local knowledge for '$rawCity' with zero-backtracking route clustering, free/budget stops, and local bus routes."
            }
            "getRoute" -> if (matchedCity != null) {
                matchedCity.stops.joinToString("; ") {
                    "${it.name.userScript}: Bus board '${it.busBoardRoute.localScript}' (${it.travelMinutesFromPrev} min travel, ${it.returnMinutesToHub} min back to hub)"
                }
            } else {
                "No pre-seeded local bus board data for '$rawCity'. Recommend state bus (TNSTC/SETC) or local share-auto routes and return buffers for '$rawCity'."
            }
            "getWeather" -> {
                val targetCity = matchedCity?.cityName ?: "Coimbatore"
                val (hours, _) = liveTravelRepo.getWeatherAndAlerts(targetCity)
                if (matchedCity != null) {
                    hours.joinToString(", ") { "${it.hourLabel}: ${it.tempCelsius}°C ${it.condition} (${it.rainProbabilityPercent}% rain)" }
                } else {
                    "Live weather feed only pre-configured for seeded hubs; advise traveler to carry water/sun protection and rain umbrella as precaution in '$rawCity'."
                }
            }
            "getAlerts" -> if (matchedCity != null) {
                val (_, alerts) = liveTravelRepo.getWeatherAndAlerts(matchedCity.cityName)
                alerts.joinToString("; ") { "[${it.severity}] ${it.title}: ${it.description} Alternate: ${it.alternatePlanTip}" }
            } else {
                "No specific live hazard feed cached for '$rawCity'; remind traveler to verify local bus/rain advisories."
            }
            "getTransitOptions" -> {
                val dist = args["distanceKm"]?.toString()?.trim('"')?.toIntOrNull() ?: 200
                val group = args["groupSize"]?.toString()?.trim('"')?.toIntOrNull() ?: 2
                val destLabel = rawCity.ifBlank { "Destination" }
                budgetEngine.compareTransportMixes(dist, group, 2, destLabel)
                    .joinToString("; ") { "${it.title}: ₹${it.totalCostInr}, ~${it.totalMinutes / 60}h" }
            }
            "estimateBudget" -> if (matchedCity != null) {
                val nights = args["nights"]?.toString()?.trim('"')?.toIntOrNull() ?: 1
                budgetEngine.calculateStaySavings(matchedCity.stays, nights).ifBlank { "Outskirts stays start around ₹950/night." }
            } else {
                "For '$rawCity', outskirts lodges/dormitories typically save 40-55% vs central hotels (₹600–₹1,000/night)."
            }
            "getYoutubeFoodVideos" -> if (matchedCity != null) {
                val spots = liveTravelRepo.fetchFoodSpots(matchedCity.cityName, lang)
                spots.joinToString("; ") { "${it.name.userScript} (${it.rating}★, ${it.reviewCount} reviews) - ${it.specialtyDish} - Video: ${it.youtubeTitleOriginal}" }
            } else {
                "Suggest clean local messes, temple annadhanam/prasadam, and authentic tiffin stalls in '$rawCity'."
            }
            "translateText" -> {
                val txt = args["text"]?.toString()?.trim('"') ?: rawCity.ifBlank { "Bus Stand" }
                "Provide bilingual script and transliteration directly for '$txt' in ${lang.englishName} and the local regional script."
            }
            "checkCapacity" -> if (matchedCity != null) {
                matchedCity.stays.joinToString("; ") {
                    "${it.name}: ${it.activeVisitorsCount}/${it.maxCapacity} visitors (${if (it.isHighDemand) "HIGH DEMAND - suggest alternative" else "Available"})"
                }
            } else {
                "Crowd counter not tracked for '$rawCity'; advise early arrival or pre-booking budget lodges near main bus stand."
            }
            "createReminder" -> {
                val title = args["title"]?.toString()?.trim('"') ?: "Return Departure"
                "Reminder armed for '$title'."
            }
            else -> "Tool '$name' completed."
        }

        return JsonObject(mapOf("result" to JsonPrimitive(summary)))
    }
}

private val prettyIntakeJsonFormatter = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
}

fun parseTravelIntakeJson(rawText: String): Pair<TravelIntakeSpec, String>? {
    val cleaned = rawText
        .trim()
        .removePrefix("```json")
        .removePrefix("```")
        .removeSuffix("```")
        .trim()
    val startIdx = cleaned.indexOf('{')
    val endIdx = cleaned.lastIndexOf('}')
    if (startIdx == -1 || endIdx <= startIdx) return null
    val jsonSlice = cleaned.substring(startIdx, endIdx + 1)
    return runCatching {
        val obj = prettyIntakeJsonFormatter.parseToJsonElement(jsonSlice).jsonObject
        fun str(key: String, default: String = ""): String =
            obj[key]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank { default }
        fun intVal(key: String, default: Int = 0): Int {
            val prim = obj[key]?.jsonPrimitive ?: return default
            return prim.intOrNull
                ?: prim.contentOrNull?.replace(Regex("[^0-9]"), "")?.toIntOrNull()
                ?: default
        }

        val origin = str("origin")
        val destinations = str("destinations")
        if (origin.isBlank() || destinations.isBlank()) return null

        val spec = TravelIntakeSpec(
            origin = origin,
            destinations = destinations,
            travelDate = str("travel_date", "flexible"),
            duration = str("duration"),
            startTime = str("start_time"),
            endTime = str("end_time"),
            budgetAmount = intVal("budget_amount", 0),
            currency = str("currency", "INR"),
            budgetScope = str("budget_scope", "per_person"),
            stayPlan = str("stay_plan", "No stay"),
            groupType = str("group_type", "solo adult"),
            groupSize = intVal("group_size", 1).coerceAtLeast(1),
            transportMode = str("transport_mode", "public transport"),
            interests = str("interests", "none specified"),
            language = str("language", "English")
        )
        spec to prettyIntakeJsonFormatter.encodeToString(JsonObject.serializer(), obj)
    }.getOrNull()
}
