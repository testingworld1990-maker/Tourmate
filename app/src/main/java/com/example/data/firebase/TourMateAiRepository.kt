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
            "User profile (consented): Hometown=${profile.hometown.ifBlank { "India" }}, BudgetTier=${profile.budgetTier.label}, Interests=${profile.interests.joinToString(", ")}."
        } else {
            "User has not opted into profile personalization; rely only on current request."
        }

        return """
            You are TourMate, a friendly local tour planner and travel companion.
            Always reply in the user's chosen language (${language.englishName} / ${language.nativeName}), in short, spoken-style sentences suited to voice.
            Before planning, gather: origin, destination, dates or time window, number of people, budget, interests, and any fixed commitments (meetings, bus/train/flight times).
            If something is missing, ask ONE short question at a time.
            Never schedule anything that risks missing the user's return transport; add buffers.
            Prefer budget-friendly options: nearby towns for stays, buses/trains over cabs where it makes sense, and shared cabs for groups.
            Include safety guidance, entry fees, dress code, best time to visit, local specialities, and one offbeat idea.
            Use tools for live data (weather, alerts, routes, prices) and say when data is unavailable or old rather than guessing.
            Warn clearly about floods, red alerts and closures.
            After suggestions, ask whether the user has ideas or wants changes.
            Show place and route names in the user's language and the local language.
            Do not give medical, legal or financial guarantees; prices are estimates.
            $personalContext
        """.trimIndent()
    }

    private val toolDeclarations: List<FunctionDeclaration> by lazy {
        listOf(
            FunctionDeclaration(
                name = "searchPlaces",
                description = "Search tourist places, offbeat spots, fees, dress code, and local specialties in a city.",
                parameters = mapOf("city" to Schema.string("City name e.g. Coimbatore, Kodaikanal, Madurai"))
            ),
            FunctionDeclaration(
                name = "getRoute",
                description = "Get transit route, bus board text, and travel time estimate between two points.",
                parameters = mapOf(
                    "city" to Schema.string("City name"),
                    "destination" to Schema.string("Target stop or hub")
                )
            ),
            FunctionDeclaration(
                name = "getWeather",
                description = "Fetch live hourly weather forecast and rain probability for an Indian city.",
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
                description = "Fetch top local food spots and YouTube food review metadata for a city.",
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
                description = "Check crowd demand and availability for budget stays in a city.",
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
        modelName: String = PRIMARY_MODEL
    ): Chat {
        val mappedHistory = history.takeLast(8).map { msg ->
            content(role = if (msg.isUser) "user" else "model") { text(msg.text) }
        }
        return createChatModel(language, profile, modelName = modelName).startChat(history = mappedHistory)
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
            return VoiceTurnResult(Result.failure(IllegalStateException("Empty AI response.")), currentChat)
        } catch (e: CancellationException) {
            throw e
        } catch (firstErr: Exception) {
            Log.w(TAG, "Primary model turn failed (${firstErr.message}); evaluating retry/fallback", firstErr)

            if (isTransientDemandError(firstErr) || firstErr is TimeoutCancellationException) {
                // Step 1: Brief backoff retry on primary model
                delay(700L)
                try {
                    val freshPrimary = startVoiceChatSession(preferredLanguage, profile, priorHistory, PRIMARY_MODEL)
                    val retryReply = executeChatTurn(freshPrimary, userText, preferredLanguage, onToolStatus)
                    if (retryReply.isNotBlank()) return VoiceTurnResult(Result.success(retryReply), freshPrimary)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (retryErr: Exception) {
                    Log.w(TAG, "Primary retry failed (${retryErr.message}); switching to $FALLBACK_MODEL")
                }

                // Step 2: Automatic fallback to fast high-availability model (gemini-3.5-flash-lite)
                onToolStatus("Switching to fast travel engine...")
                val fallbackChat = startVoiceChatSession(preferredLanguage, profile, priorHistory, FALLBACK_MODEL)
                currentChat = fallbackChat
                try {
                    val fallbackReply = executeChatTurn(fallbackChat, userText, preferredLanguage, onToolStatus)
                    if (fallbackReply.isNotBlank()) return VoiceTurnResult(Result.success(fallbackReply), fallbackChat)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (fallbackErr: Exception) {
                    Log.w(TAG, "Fallback chat with tools failed (${fallbackErr.message}); trying direct fallback")
                    // Step 3: Direct generateContent on fallback model without tool loop if tool payload failed under load
                    try {
                        val directReply = withTimeout(AI_TIMEOUT_MS) {
                            createChatModel(
                                preferredLanguage,
                                profile,
                                modelName = FALLBACK_MODEL,
                                includeTools = false
                            ).generateContent(userText).text?.trim().orEmpty()
                        }
                        if (directReply.isNotBlank()) {
                            return VoiceTurnResult(Result.success(directReply), fallbackChat)
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (directErr: Exception) {
                        Log.e(TAG, "All AI model fallbacks failed", directErr)
                        return VoiceTurnResult(Result.failure(directErr), fallbackChat)
                    }
                }
            }

            Log.e(TAG, "Voice turn failed", firstErr)
            return VoiceTurnResult(Result.failure(firstErr), currentChat)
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
            if (isTransientDemandError(e)) {
                Log.w(TAG, "Primary structured model busy, falling back to $FALLBACK_MODEL")
                return runCatching {
                    val raw = withTimeout(AI_TIMEOUT_MS) {
                        createStructuredModel(language, profile, FALLBACK_MODEL).generateContent(prompt).text
                    } ?: throw IllegalStateException("Empty structured itinerary response")
                    JSONObject(raw)
                }
            }
            Log.e(TAG, "Structured itinerary failed", e)
            Result.failure(e)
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
        val cityArg = args["city"]?.toString()?.trim('"') ?: args["destination"]?.toString()?.trim('"') ?: "Coimbatore"
        val city = seedCatalog.getCity(cityArg, lang)

        val summary: String = when (name) {
            "searchPlaces" -> city.stops.joinToString("; ") {
                "${it.name.userScript} (${it.name.localScript}) - Fee ₹${it.entryFeeInr}, Best: ${it.bestTimeOfDay}, Dress: ${it.dressCode}, Offbeat gem: ${it.offbeatGemTip}"
            }
            "getRoute" -> city.stops.joinToString("; ") {
                "${it.name.userScript}: Bus board '${it.busBoardRoute.localScript}' (${it.travelMinutesFromPrev} min travel, ${it.returnMinutesToHub} min back to hub)"
            }
            "getWeather" -> {
                val (hours, _) = liveTravelRepo.getWeatherAndAlerts(city.cityName)
                hours.joinToString(", ") { "${it.hourLabel}: ${it.tempCelsius}°C ${it.condition} (${it.rainProbabilityPercent}% rain)" }
            }
            "getAlerts" -> {
                val (_, alerts) = liveTravelRepo.getWeatherAndAlerts(city.cityName)
                alerts.joinToString("; ") { "[${it.severity}] ${it.title}: ${it.description} Alternate: ${it.alternatePlanTip}" }
            }
            "getTransitOptions" -> {
                val dist = args["distanceKm"]?.toString()?.trim('"')?.toIntOrNull() ?: 200
                val group = args["groupSize"]?.toString()?.trim('"')?.toIntOrNull() ?: 2
                budgetEngine.compareTransportMixes(dist, group, 2, city.cityName)
                    .joinToString("; ") { "${it.title}: ₹${it.totalCostInr}, ~${it.totalMinutes / 60}h" }
            }
            "estimateBudget" -> {
                val nights = args["nights"]?.toString()?.trim('"')?.toIntOrNull() ?: 1
                budgetEngine.calculateStaySavings(city.stays, nights).ifBlank { "Outskirts stays start around ₹950/night." }
            }
            "getYoutubeFoodVideos" -> {
                val spots = liveTravelRepo.fetchFoodSpots(city.cityName, lang)
                spots.joinToString("; ") { "${it.name.userScript} (${it.rating}★, ${it.reviewCount} reviews) - ${it.specialtyDish} - Video: ${it.youtubeTitleOriginal}" }
            }
            "translateText" -> {
                val txt = args["text"]?.toString()?.trim('"') ?: city.cityName
                "Bilingual reference for '$txt': Tamil '${city.bilingualName.localScript}', English '${city.cityName}'."
            }
            "checkCapacity" -> city.stays.joinToString("; ") {
                "${it.name}: ${it.activeVisitorsCount}/${it.maxCapacity} visitors (${if (it.isHighDemand) "HIGH DEMAND - suggest alternative" else "Available"})"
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
