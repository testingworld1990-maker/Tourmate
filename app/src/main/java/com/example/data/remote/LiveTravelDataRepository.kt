package com.example.data.remote

import android.util.Log
import com.example.BuildConfig
import com.example.data.seed.SeedCityCatalog
import com.example.domain.model.AlertSeverity
import com.example.domain.model.AppLanguage
import com.example.domain.model.BilingualText
import com.example.domain.model.FoodSpot
import com.example.domain.model.LiveAlert
import com.example.domain.model.WeatherHour
import kotlinx.coroutines.delay
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "LiveTravelRepo"

@Singleton
class LiveTravelDataRepository @Inject constructor(
    private val openMeteoApi: OpenMeteoApi,
    private val youTubeDataApi: YouTubeDataApi,
    private val googlePlacesApi: GooglePlacesApi,
    private val googleRoutesApi: GoogleRoutesApi,
    private val seedCatalog: SeedCityCatalog
) {
    private fun hasValidMapsKey(): Boolean {
        val key = BuildConfig.MAPS_API_KEY
        return key.isNotBlank() && !key.startsWith("YOUR_")
    }

    private fun hasValidYoutubeKey(): Boolean {
        val key = BuildConfig.YOUTUBE_API_KEY
        return key.isNotBlank() && !key.startsWith("YOUR_")
    }

    fun isMapsKeyConfigured(): Boolean = hasValidMapsKey()
    fun isYoutubeKeyConfigured(): Boolean = hasValidYoutubeKey()

    suspend fun <T> withRetry(times: Int = 2, block: suspend () -> T): T {
        var lastError: Exception? = null
        var waitMs = 400L
        repeat(times) { attempt ->
            try {
                return block()
            } catch (e: Exception) {
                lastError = e
                if (attempt < times - 1) {
                    delay(waitMs)
                    waitMs *= 2
                }
            }
        }
        throw lastError ?: IllegalStateException("Retry failed")
    }

    suspend fun getWeatherAndAlerts(cityName: String): Pair<List<WeatherHour>, List<LiveAlert>> {
        val city = seedCatalog.getCity(cityName)
        val baseAlerts = seedCatalog.getDefaultAlerts().filter {
            it.city.equals(city.cityName, ignoreCase = true)
        }.ifEmpty { seedCatalog.getDefaultAlerts() }

        return try {
            val response = withRetry {
                openMeteoApi.getForecast(city.latitude, city.longitude)
            }
            val hourly = response.hourly
            if (hourly != null && hourly.time.isNotEmpty()) {
                val hours = hourly.time.indices.step(3).take(5).map { idx ->
                    val rawTime = hourly.time[idx]
                    val hourLabel = rawTime.substringAfter("T", "12:00")
                    val temp = hourly.temperature_2m.getOrNull(idx)?.toInt() ?: 26
                    val rain = hourly.precipitation_probability.getOrNull(idx) ?: 10
                    val cond = when {
                        rain >= 65 -> "Rain Likely"
                        rain >= 35 -> "Cloudy / Drizzle"
                        temp <= 18 -> "Cool Mist"
                        else -> "Clear"
                    }
                    WeatherHour(hourLabel, temp, cond, rain)
                }
                val highRain = hours.maxOfOrNull { it.rainProbabilityPercent } ?: 0
                val liveAlert = if (highRain >= 60) {
                    listOf(
                        LiveAlert(
                            id = "live_rain_${city.cityId}",
                            city = city.cityName,
                            title = "Live Weather Warning: ${highRain}% Rain Chance",
                            description = "Open-Meteo live hourly feed shows heavy showers expected in ${city.cityName}.",
                            severity = AlertSeverity.ORANGE,
                            source = "Open-Meteo Live Forecast",
                            lastUpdatedEpochMillis = System.currentTimeMillis(),
                            alternatePlanTip = "Use TourMate's 'It started raining' instant re-plan to swap outdoor stops indoors."
                        )
                    )
                } else emptyList()

                hours to (liveAlert + baseAlerts)
            } else {
                city.weatherHourly to baseAlerts
            }
        } catch (e: Exception) {
            Log.w(TAG, "Using seeded weather fallback for ${city.cityName}: ${e.message}")
            city.weatherHourly to baseAlerts
        }
    }

    suspend fun fetchFoodSpots(cityName: String, userLang: AppLanguage): List<FoodSpot> {
        val city = seedCatalog.getCity(cityName, userLang)
        val seeded = city.foodSpots.toMutableList()

        if (hasValidMapsKey()) {
            runCatching {
                val placesResp = withRetry {
                    googlePlacesApi.searchText(
                        apiKey = BuildConfig.MAPS_API_KEY,
                        body = PlacesTextSearchRequest("famous local vegetarian and traditional food in ${city.cityName}")
                    )
                }
                placesResp.places.take(3).forEachIndexed { i, place ->
                    val title = place.displayName?.text ?: return@forEachIndexed
                    if (seeded.none { it.name.userScript.equals(title, ignoreCase = true) }) {
                        seeded.add(
                            FoodSpot(
                                id = "places_${city.cityId}_$i",
                                cityId = city.cityId,
                                name = BilingualText(title, title, title),
                                specialtyDish = place.formattedAddress ?: "Local Specialty Restaurant",
                                priceRangeInr = "₹150 – ₹350",
                                rating = place.rating ?: 4.3,
                                reviewCount = place.userRatingCount ?: 250,
                                hygieneNote = "Verified via Google Places",
                                localBadge = "Live Places Rating",
                                youtubeVideoId = "",
                                youtubeTitleOriginal = "$title food review ${city.cityName}",
                                youtubeChannel = "Local Reviews",
                                translatedSummaryFallback = "Rated ${place.rating ?: 4.3}★ from ${place.userRatingCount ?: 250} reviews on Google Places."
                            )
                        )
                    }
                }
            }.onFailure { Log.w(TAG, "Places API fallback: ${it.message}") }
        }

        if (hasValidYoutubeKey() && seeded.isNotEmpty()) {
            runCatching {
                val ytResp = withRetry {
                    youTubeDataApi.searchFoodVideos(
                        query = "${city.cityName} street food review Tamil",
                        apiKey = BuildConfig.YOUTUBE_API_KEY
                    )
                }
                val topYt = ytResp.items.firstOrNull()
                val vidId = topYt?.id?.videoId
                val title = topYt?.snippet?.title
                if (!vidId.isNullOrBlank() && !title.isNullOrBlank()) {
                    val first = seeded.first()
                    seeded[0] = first.copy(
                        youtubeVideoId = vidId,
                        youtubeTitleOriginal = title,
                        youtubeChannel = topYt.snippet.channelTitle ?: first.youtubeChannel
                    )
                }
            }.onFailure { Log.w(TAG, "YouTube API fallback: ${it.message}") }
        }

        return seeded
    }

    suspend fun estimateTravelMinutes(
        originLat: Double,
        originLng: Double,
        destLat: Double,
        destLng: Double,
        fallbackMinutes: Int
    ): Int {
        if (!hasValidMapsKey()) return fallbackMinutes
        return runCatching {
            val resp = googleRoutesApi.computeRoutes(
                apiKey = BuildConfig.MAPS_API_KEY,
                body = RoutesComputeRequest(
                    origin = RouteWaypointDto(RouteLatLngWrapperDto(RouteLatLngDto(originLat, originLng))),
                    destination = RouteWaypointDto(RouteLatLngWrapperDto(RouteLatLngDto(destLat, destLng)))
                )
            )
            val secStr = resp.routes.firstOrNull()?.duration?.removeSuffix("s")
            val seconds = secStr?.toIntOrNull() ?: return@runCatching fallbackMinutes
            (seconds / 60).coerceAtLeast(5)
        }.getOrElse { fallbackMinutes }
    }
}
