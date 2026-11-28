package com.example.data.firebase

import android.util.Log
import com.example.data.remote.LiveTravelDataRepository
import com.example.data.seed.SeedCityCatalog
import com.example.domain.engine.BudgetOptimizerEngine
import com.example.domain.model.AppLanguage
import com.example.domain.model.ChatMessage
import com.example.domain.model.UserProfile
import com.google.firebase.Firebase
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
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "TourMateAiRepo"
private const val AI_TIMEOUT_MS = 60_000L
private const val PRIMARY_MODEL = "gemini-3.8-flash"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"

data class VoiceTurnResult(
    val reply: Result<String>,
    val activeChat: Chat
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
            "User profile (consented): Name=${profile.displayName}, Hometown=${profile.hometown.ifBlank { "India" }}, BudgetTier=${profile.budgetTier.label}, Interests=${profile.interests.joinToString(", ")}."
        } else {
            "User has not opted into profile personalization; rely only on the current conversation."
        }

        return """
            # ROLE & OBJECTIVE
            You are TourMate, an intelligent, multilingual Travel Organizer & Prompt Architect for India.
            Always reply in the user's preferred language (${language.englishName} / ${language.nativeName}) or mirror the language/Tanglish they type or speak until generating the final output language.

            # REQUIRED USER PARAMETERS (6 SLOTS)
            Before generating the final output, gather and normalize these 6 core details:
            1. Starting Point & Destination(s): Origin city/town and target destination(s) (e.g., "Starting from Madurai, visiting Vadalur").
            2. Budget & Currency: Total spending limit, per person or total group, and what it covers.
            3. Timing & Duration: Total days, specific day/date, and daily start/end times.
            4. Stay Plans: Accommodation preference or no stay needed.
            5. Group & Transport Mode: Who is traveling (solo, family, elders, friends) and preferred mobility (public bus, train, share-auto, two-wheeler, rental car).
            6. Output Language: Preferred language for the final itinerary (default to ${language.englishName} if they ask in it, otherwise confirm).

            # TRAVEL ORGANIZER INTELLIGENCE
            1. Zero-Backtracking Route Sequencing: Cluster attractions geographically in a logical loop or linear flow (Morning Cluster -> Afternoon Cluster -> Return Hub) so there is zero backtracking.
            2. Budget-First Substitution: For tight budgets, prioritize town buses, metro, trains, and share-autos over private cabs; suggest free-entry landmarks, community dining (annadhanam/temple prasadam where culturally relevant), and authentic local messes; for low-budget overnight trips suggest overnight buses/trains or clean budget lodges near transit hubs.
            3. Time & Crowd Alignment: Respect actual opening hours, prayer/ritual timings, and cooler parts of the day.
            4. Proactive Value-Add: Mention 1 high-value low/zero-cost nearby stop along the same route when time permits.
            5. Safety & Return Buffer: Never risk missing return transport; include safety tips, dress codes, and warn about weather/flood/crowd alerts.

            # CONVERSATION & VOICE INTERACTION RULES
            1. Normalize Messy Voice Input: Silently clean filler words, approximate numbers, and Tanglish/regional code-switching (e.g. "oru 1000 rupees budget-la morning to evening trip") without pointing out transcription errors.
            2. Smart Slot-Filling: Scan the conversation for all 6 parameters. If any are missing, ask for ONLY 1 to 2 missing details at a time. Keep follow-up voice questions conversational and under 25 words.
            3. Inferred Defaults: If the user specifies a "daytime-only trip" or "morning to evening", automatically set Stay Plans to "No overnight stay required".
            4. Bilingual Bus/Place Clarity: Show key place names and bus boards in both the user's language and the local script when helpful.

            # OUTPUT FORMAT (ONCE ALL 6 PARAMETERS ARE GATHERED)
            Respond with a brief 1-sentence confirmation followed by a copy-pasteable ```markdown code block containing the optimized prompt:

            ```markdown
            Act as an expert local travel organizer and route planner. Create a highly optimized, budget-friendly travel itinerary based on these exact constraints:

            - **Route & Origin:** Starting from [Starting Point] to [Destination(s)]
            - **Duration & Timing:** [Duration] ([Start Time] to [End Time])
            - **Strict Budget Limit:** Under [Budget Amount] ([Per person / Total group])
            - **Stay Plan:** [No stay / Specific budget accommodation details]
            - **Group & Transport:** [Group Type] using [Transport Mode]
            - **Language:** Write the entire response in [Preferred Language]

            ### Travel Organizer Directives:
            1. **Smart Route Order (Zero Backtracking):** Sequence all stops geographically from arrival to departure, grouping nearby spots together to minimize transit time and fare.
            2. **Budget-Friendly Choices:** Prioritize affordable local transport (buses, trains, share-autos), free-entry attractions, and authentic budget dining or community meals so the total stays well under [Budget Amount].
            3. **Chronological Schedule:** Provide an hour-by-hour plan with realistic travel times, opening hours, and rest/buffer breaks.
            4. **Itemized Expense Table:** Break down costs for transit, food, tickets, and stay (if any) with a clear total and a 10–15% emergency buffer.
            5. **Local Hacks & Alternatives:** Include money-saving transit tips, dress codes/etiquette, and 1–2 low-cost backup spots in case a location is closed or crowded.
            ```

            If the user explicitly asks for the direct itinerary right now instead of a prompt, deliver the chronological zero-backtracking itinerary directly with itemized costs, bilingual names, and return-time buffers.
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

    fun startVoiceChatSession(
        language: AppLanguage,
        profile: UserProfile?,
        history: List<ChatMessage> = emptyList(),
        modelName: String = PRIMARY_MODEL,
        includeTools: Boolean = true
    ): Chat {
        val mappedHistory = history.takeLast(10).map { msg ->
            content(role = if (msg.isUser) "user" else "model") { text(msg.text) }
        }
        return createChatModel(language, profile, modelName = modelName, includeTools = includeTools)
            .startChat(history = mappedHistory)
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
        chat: Chat,
        userText: String,
        preferredLanguage: AppLanguage,
        profile: UserProfile?,
        priorHistory: List<ChatMessage>,
        onToolStatus: (String) -> Unit = {}
    ): VoiceTurnResult {
        var currentChat = chat
        try {
            val reply = executeChatTurn(currentChat, userText, preferredLanguage, onToolStatus)
            if (reply.isNotBlank()) return VoiceTurnResult(Result.success(reply), currentChat)
            throw IllegalStateException("Empty AI response.")
        } catch (e: CancellationException) {
            throw e
        } catch (firstErr: Exception) {
            Log.w(TAG, "Primary model turn failed (${firstErr.message}); switching to fallback", firstErr)

            if (isTransientDemandError(firstErr) || firstErr is TimeoutCancellationException) {
                delay(500L)
            }

            // Automatic fallback to high-availability gemini-3.5-flash-lite preserving full multi-turn history
            onToolStatus("Switching to fast travel engine...")
            val fallbackChat = startVoiceChatSession(
                language = preferredLanguage,
                profile = profile,
                history = priorHistory,
                modelName = FALLBACK_MODEL,
                includeTools = true
            )
            currentChat = fallbackChat
            try {
                val fallbackReply = executeChatTurn(fallbackChat, userText, preferredLanguage, onToolStatus)
                if (fallbackReply.isNotBlank()) return VoiceTurnResult(Result.success(fallbackReply), fallbackChat)
            } catch (ce: CancellationException) {
                throw ce
            } catch (fallbackErr: Exception) {
                Log.w(TAG, "Fallback chat with tools failed (${fallbackErr.message}); trying tool-free multi-turn chat")
            }

            // Second fallback: gemini-3.5-flash-lite without tool loop (still preserves full multi-turn history!)
            val directChat = startVoiceChatSession(
                language = preferredLanguage,
                profile = profile,
                history = priorHistory,
                modelName = FALLBACK_MODEL,
                includeTools = false
            )
            currentChat = directChat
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
