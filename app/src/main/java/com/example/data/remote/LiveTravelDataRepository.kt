package com.example.data.remote

import android.util.Log
import com.example.data.seed.SeedCityCatalog
import com.example.domain.model.AlertSeverity
import com.example.domain.model.AppLanguage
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
    private val seedCatalog: SeedCityCatalog
) {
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
        return seedCatalog.getCity(cityName, userLang).foodSpots
    }

    suspend fun estimateTravelMinutes(
        originLat: Double,
        originLng: Double,
        destLat: Double,
        destLng: Double,
        fallbackMinutes: Int
    ): Int = fallbackMinutes
}
