package com.example.domain.engine

import com.example.domain.model.PackingItem
import com.example.domain.model.TripMode
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PackingListGenerator @Inject constructor() {

    fun generate(
        cityId: String,
        mode: TripMode,
        interests: List<String>,
        rainLikely: Boolean,
        durationLabel: String = "",
        transportMode: String = ""
    ): List<PackingItem> {
        val items = mutableListOf(
            PackingItem("id_doc", "Govt ID & Digital Bus/Train Ticket", "Required for check-in and TNSTC/IRCTC boarding"),
            PackingItem("powerbank", "10,000mAh Power Bank & Cable", "Keeps offline maps and SOS ready during transit"),
            PackingItem("cash", "Small ₹50 / ₹100 Cash Notes + UPI", "Bus conductors and village tea stalls prefer small change")
        )

        if (cityId.equals("kodaikanal", ignoreCase = true) || rainLikely) {
            items += PackingItem("jacket", "Warm Fleece / Windcheater", "Kodaikanal evenings drop to 11–14°C")
            items += PackingItem("poncho", "Foldable Rain Poncho", "Sudden mist showers expected in hills")
        } else {
            items += PackingItem("sunscreen", "Light Cotton Scarf & Sunscreen", "Midday sun in Coimbatore & Madurai plains")
        }

        if (interests.any { it.contains("Spiritual", true) || it.contains("Heritage", true) } ||
            cityId.equals("madurai", ignoreCase = true)
        ) {
            items += PackingItem("modest_wear", "Modest Attire & Extra Socks", "Temple dress code & hot stone courtyard floors")
        }

        if (interests.any { it.contains("Adventure", true) || it.contains("Nature", true) }) {
            items += PackingItem("shoes", "Grip Walking Shoes & Water Bottle", "Comfort for forest trails and hill steps")
        }

        val lowerMode = transportMode.lowercase()
        when {
            lowerMode.contains("bus") || lowerMode.contains("train") -> {
                items += PackingItem("transit_comfort", "Light Neck Pillow & Earplugs", "Comfortable rest on express $transportMode rides")
            }
            lowerMode.contains("two") || lowerMode.contains("bike") || lowerMode.contains("scooter") -> {
                items += PackingItem("rider_gear", "Driving Licence, UV Sleeves & Sunglasses", "Safe & sun-protected two-wheeler sightseeing")
            }
            lowerMode.contains("cab") || lowerMode.contains("car") || lowerMode.contains("tempo") -> {
                items += PackingItem("car_kit", "12V USB Car Charger & Motion Mint", "Convenient cab charging & ghat road comfort")
            }
        }

        val isMultiDay = mode == TripMode.MULTI_DAY || durationLabel.contains("day", ignoreCase = true) && !durationLabel.startsWith("1 ")
        if (isMultiDay) {
            items += PackingItem("medkit", "Basic Motion Sickness & First-Aid Kit", "Essential for hairpin bends and multi-day trips")
            items += PackingItem("toiletry", "Compact Toiletry Pouch & Quick-Dry Towel", "Handy for budget dorms and outskirts homestays")
        } else {
            items += PackingItem("daypack", "Light Sling / Daypack + 1L Bottle", "Hands-free hopping for ${durationLabel.ifBlank { "short day" }} window")
        }

        return items
    }
}
