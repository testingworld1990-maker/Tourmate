package com.example.data.remote

import com.squareup.moshi.JsonClass
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class OpenMeteoResponse(
    val hourly: OpenMeteoHourly? = null
)

@JsonClass(generateAdapter = true)
data class OpenMeteoHourly(
    val time: List<String> = emptyList(),
    val temperature_2m: List<Double> = emptyList(),
    val precipitation_probability: List<Int> = emptyList()
)

interface OpenMeteoApi {
    @GET("v1/forecast")
    suspend fun getForecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("hourly") hourly: String = "temperature_2m,precipitation_probability",
        @Query("forecast_days") days: Int = 1,
        @Query("timezone") timezone: String = "Asia/Kolkata"
    ): OpenMeteoResponse
}

@JsonClass(generateAdapter = true)
data class YouTubeSearchResponse(
    val items: List<YouTubeSearchItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YouTubeSearchItem(
    val id: YouTubeVideoId? = null,
    val snippet: YouTubeSnippet? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeVideoId(
    val videoId: String? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeSnippet(
    val title: String? = null,
    val description: String? = null,
    val channelTitle: String? = null
)

interface YouTubeDataApi {
    @GET("youtube/v3/search")
    suspend fun searchFoodVideos(
        @Query("part") part: String = "snippet",
        @Query("type") type: String = "video",
        @Query("maxResults") maxResults: Int = 5,
        @Query("q") query: String,
        @Query("key") apiKey: String
    ): YouTubeSearchResponse
}

@JsonClass(generateAdapter = true)
data class PlacesTextSearchRequest(
    val textQuery: String,
    val maxResultCount: Int = 5
)

@JsonClass(generateAdapter = true)
data class PlacesSearchResponse(
    val places: List<GooglePlaceItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GooglePlaceItem(
    val displayName: LocalizedTextDto? = null,
    val formattedAddress: String? = null,
    val rating: Double? = null,
    val userRatingCount: Int? = null
)

@JsonClass(generateAdapter = true)
data class LocalizedTextDto(
    val text: String? = null
)

interface GooglePlacesApi {
    @POST("v1/places:searchText")
    suspend fun searchText(
        @Header("X-Goog-Api-Key") apiKey: String,
        @Header("X-Goog-FieldMask") fieldMask: String = "places.displayName,places.formattedAddress,places.rating,places.userRatingCount",
        @Body body: PlacesTextSearchRequest
    ): PlacesSearchResponse
}

@JsonClass(generateAdapter = true)
data class RoutesComputeRequest(
    val origin: RouteWaypointDto,
    val destination: RouteWaypointDto,
    val travelMode: String = "DRIVE"
)

@JsonClass(generateAdapter = true)
data class RouteWaypointDto(
    val location: RouteLatLngWrapperDto
)

@JsonClass(generateAdapter = true)
data class RouteLatLngWrapperDto(
    val latLng: RouteLatLngDto
)

@JsonClass(generateAdapter = true)
data class RouteLatLngDto(
    val latitude: Double,
    val longitude: Double
)

@JsonClass(generateAdapter = true)
data class RoutesComputeResponse(
    val routes: List<RouteResultDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class RouteResultDto(
    val distanceMeters: Int? = null,
    val duration: String? = null
)

interface GoogleRoutesApi {
    @POST("directions/v2:computeRoutes")
    suspend fun computeRoutes(
        @Header("X-Goog-Api-Key") apiKey: String,
        @Header("X-Goog-FieldMask") fieldMask: String = "routes.distanceMeters,routes.duration",
        @Body body: RoutesComputeRequest
    ): RoutesComputeResponse
}
