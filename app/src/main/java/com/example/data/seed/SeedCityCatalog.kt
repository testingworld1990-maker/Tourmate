package com.example.data.seed

import com.example.R
import com.example.domain.model.AlertSeverity
import com.example.domain.model.AppLanguage
import com.example.domain.model.BilingualText
import com.example.domain.model.CityIntelligence
import com.example.domain.model.EmergencyStation
import com.example.domain.model.FoodSpot
import com.example.domain.model.LiveAlert
import com.example.domain.model.PhraseItem
import com.example.domain.model.SeasonIntelligence
import com.example.domain.model.StayOption
import com.example.domain.model.Stop
import com.example.domain.model.WeatherHour
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SeedCityCatalog @Inject constructor() {

    fun getCities(userLanguage: AppLanguage = AppLanguage.ENGLISH): List<CityIntelligence> = listOf(
        coimbatore(userLanguage),
        kodaikanal(userLanguage),
        madurai(userLanguage)
    )

    fun findCityOrNull(cityIdOrName: String, userLanguage: AppLanguage = AppLanguage.ENGLISH): CityIntelligence? {
        val norm = cityIdOrName.trim().lowercase()
        if (norm.isBlank()) return null
        return getCities(userLanguage).firstOrNull {
            it.cityId == norm || it.cityName.lowercase().contains(norm) || norm.contains(it.cityId)
        }
    }

    fun getCity(cityIdOrName: String, userLanguage: AppLanguage = AppLanguage.ENGLISH): CityIntelligence {
        return findCityOrNull(cityIdOrName, userLanguage) ?: coimbatore(userLanguage)
    }

    fun getDefaultAlerts(): List<LiveAlert> {
        val now = System.currentTimeMillis() - 12 * 60_000L
        return listOf(
            LiveAlert(
                id = "alert_kodai_mist",
                city = "Kodaikanal",
                title = "Orange Alert: Evening Dense Fog & Ghat Showers",
                description = "Visibility below 40m on Law's Ghat Road after 5:30 PM. Expect 25–35 min slower downhill bus transit.",
                severity = AlertSeverity.ORANGE,
                source = "IMD / NDMA SACHET Feed",
                lastUpdatedEpochMillis = now,
                alternatePlanTip = "Shift Coaker's Walk before 4:00 PM and move evening stop indoors to Kodaikanal Chocolate Factory & Kurinji Craft Museum."
            ),
            LiveAlert(
                id = "alert_madurai_festival",
                city = "Madurai",
                title = "Festival Crowd Advisory: Chithirai Market Procession",
                description = "Heavy pedestrian crowding around East Masi & Avani Moola streets from 5:00 PM to 9:00 PM.",
                severity = AlertSeverity.ADVISORY,
                source = "Madurai Traffic & Temple Advisory",
                lastUpdatedEpochMillis = now - 18 * 60_000L,
                alternatePlanTip = "Use Periyar Bus Stand side approach or visit Thirumalai Nayakkar Mahal earlier at 3:00 PM."
            ),
            LiveAlert(
                id = "alert_cbe_siruvani",
                city = "Coimbatore",
                title = "Road Maintenance: Marudhamalai Foot-Hill Diversion",
                description = "Minor queue at foothill toll gate on weekends; TNSTC 70A shuttle runs every 12 minutes.",
                severity = AlertSeverity.ADVISORY,
                source = "Coimbatore City Transit",
                lastUpdatedEpochMillis = now - 35 * 60_000L,
                alternatePlanTip = "Park or drop off at foothill and take the temple electric/TNSTC shuttle to save 25 minutes."
            )
        )
    }

    fun getPhrasebook(): List<PhraseItem> = listOf(
        PhraseItem("p1", "Bus & Transit", "Does this bus go to Gandhipuram?", "இந்த பஸ் காந்திபுரம் போகுமா?", "Intha bus Gandhipuram poguma?", "क्या यह बस गांधीपुरम जाती है?", "Kya yeh bus Gandhipuram jaati hai?"),
        PhraseItem("p2", "Bus & Transit", "Please stop at the next stand.", "அடுத்த ஸ்டாப்பில் நிறுத்துங்கள்.", "Adutha stop-il niruththungal.", "कृपया अगले स्टॉप पर रोकें।", "Kripya agle stop par rokein."),
        PhraseItem("p3", "Bus & Transit", "How much is the ticket?", "டிக்கெட் எவ்வளவு?", "Ticket evvalavu?", "टिकट कितने का है?", "Ticket kitne ka hai?"),
        PhraseItem("p4", "Food", "One plate without too much spice.", "காரம் குறைவாக ஒரு பிளேட் கொடுங்கள்.", "Kaaram kuraivaaga oru plate kodungal.", "कम मसाले वाली एक प्लेट दीजिए।", "Kam masaale waali ek plate dijiye."),
        PhraseItem("p5", "Food", "Is filtered drinking water available?", "சுத்தமான குடிநீர் கிடைக்குமா?", "Suththamaana kudineer kidaikkuma?", "क्या पीने का साफ पानी मिलेगा?", "Kya peene ka saaf paani milega?"),
        PhraseItem("p6", "Safety", "Where is the nearest police station?", "அருகிலுள்ள காவல் நிலையம் எங்கே?", "Arugilulla kaaval nilaiyam enge?", "नज़दीकी पुलिस स्टेशन कहाँ है?", "Nazdeeki police station kahan hai?"),
        PhraseItem("p7", "Safety", "Please help, I need a hospital.", "உதவி செய்யுங்கள், மருத்துவமனைக்கு செல்ல வேண்டும்.", "Udhavi seiyungal, maruththuvamanaikku sella vendum.", "मदद कीजिए, मुझे अस्पताल जाना है।", "Madad kijiye, mujhe aspataal jaana hai.")
    )

    private fun b(userLang: AppLanguage, en: String, ta: String, hi: String, translit: String): BilingualText {
        val user = when (userLang) {
            AppLanguage.TAMIL -> ta
            AppLanguage.HINDI -> hi
            else -> en
        }
        return BilingualText(userScript = user, localScript = ta, transliteration = translit)
    }

    private fun coimbatore(lang: AppLanguage) = CityIntelligence(
        cityId = "coimbatore",
        cityName = "Coimbatore",
        bilingualName = b(lang, "Coimbatore", "கோயம்புத்தூர்", "कोयंबटूर", "Koyampuththoor"),
        tagline = "Manchester of South India • Western Ghats Gateway",
        heroResId = R.drawable.img_hero_coimbatore,
        latitude = 11.0168,
        longitude = 76.9558,
        safetyScoreDay = 93,
        safetyScoreNight = 84,
        womenSafetyTips = listOf(
            "Gandhipuram Central Bus Stand & RS Puram are well-lit till 11:30 PM with dedicated Pink Police patrols.",
            "Prefer RedBus/TNSTC AC buses or app-verified autos (meter/fixed fare) over unmarked late-night cabs."
        ),
        nightTravelTips = listOf(
            "Keep a 45-minute buffer before night buses from Gandhipuram / Omni Bus Stand due to 7–8 PM Cross Cut Road traffic."
        ),
        safeTransportModes = listOf("TNSTC City Bus (70A, 1C, 90A)", "Registered Auto / Bike Taxi", "Coimbatore Junction Suburban"),
        seasonIntelligence = SeasonIntelligence(
            peakMonths = "Nov – Feb (pleasant 20–29°C)",
            offSeasonMonths = "Apr – May (warm 35–38°C; great hotel discounts)",
            bestTimeToVisit = "7:00 AM – 10:30 AM & 4:30 PM – 7:30 PM",
            weekdayVsWeekendNote = "Weekdays are 25% cheaper for stays and 40% quieter at Marudhamalai & Gedee Museum.",
            holidayPriceNote = "Long weekends & Pongal push hill-gateway stays up by 35–50%.",
            crowdCalendarSummary = "Low crowd Tue–Thu • Moderate Fri • High Sat–Sun",
            upcomingFestivals = listOf("Thai Poosam at Marudhamalai (Heavy temple crowd)", "Kovai Sangamam Craft Fair (Dec)")
        ),
        weatherHourly = listOf(
            WeatherHour("2 PM", 30, "Partly Cloudy", 15),
            WeatherHour("4 PM", 28, "Breezy", 20),
            WeatherHour("6 PM", 25, "Clear Evening", 10),
            WeatherHour("8 PM", 23, "Cool Night", 5)
        ),
        emergencyStations = listOf(
            EmergencyStation("Coimbatore Medical College Hospital", "Hospital", "0422-2301393", 2.1, "Trichy Road"),
            EmergencyStation("PSG Hospitals (24x7 Trauma)", "Hospital", "0422-2570170", 4.5, "Peelamedu"),
            EmergencyStation("Gandhipuram B-2 Police Station", "Police", "100", 0.6, "Gandhipuram")
        ),
        stops = listOf(
            Stop(
                id = "cbe_marudhamalai",
                cityId = "coimbatore",
                name = b(lang, "Marudhamalai Murugan Temple", "மருதமலை முருகன் கோவில்", "मरुदमलै मुरुगन मंदिर", "Marudhamalai Murugan Kovil"),
                busBoardRoute = b(lang, "Bus 70A: Gandhipuram -> Marudhamalai", "பஸ் 70A: காந்திபுரம் -> மருதமலை", "बस 70A: गांधीपुरम -> मरुदमलै", "70A Gandhipuram - Marudhamalai"),
                category = "Spiritual & Hill View",
                description = "12th-century hilltop Murugan shrine overlooking Western Ghats forests.",
                startMinuteOfDay = 14 * 60 + 25,
                durationMinutes = 90,
                travelMinutesFromPrev = 25,
                returnMinutesToHub = 30,
                estimatedCostInr = 80,
                entryFeeInr = 0,
                openingHours = "6:00 AM – 8:30 PM",
                closedDays = "Open all days",
                bestTimeOfDay = "Early morning or 4:00 PM – 6:00 PM",
                dressCode = "Modest traditional attire; shoulders & knees covered",
                photographyRules = "Allowed in outer courtyard; strictly prohibited inside sanctum",
                restrictedAreas = "Forest edge beyond hilltop parapet is restricted",
                famousLocalProducts = listOf("Panchamirtham", "Herbal Vetiver Crafts", "Kovai Cotton Shawls"),
                offbeatGemTip = "Walk the shaded Paambatti Siddhar cave trail behind the main temple for quiet forest views.",
                offbeatScore = 45,
                safetyScore = 94,
                safetyTip = "Use official foothill shuttle bus rather than steep unlit side paths after dusk.",
                womenSafetyNote = "Busy family crowd and temple police presence until 8:00 PM.",
                wheelchairAccessible = true,
                ecoLocalBadge = "Local Artisan Stalls",
                indoorAlternative = "Gass Forest Museum (Indoor Heritage)",
                isOutdoor = true,
                latitude = 11.0467,
                longitude = 76.8515
            ),
            Stop(
                id = "cbe_gedee",
                cityId = "coimbatore",
                name = b(lang, "Gedee Car Museum", "ஜி.டி. கார் அருங்காட்சியகம்", "जी.डी. कार संग्रहालय", "GD Car Museum"),
                busBoardRoute = b(lang, "Bus 1C / 90A: Avinashi Rd -> Race Course", "பஸ் 1C / 90A: அவிநாசி சாலை -> ரேஸ் கோர்ஸ்", "बस 1C / 90A: अविनाशी रोड", "Avinashi Rd - President Hall"),
                category = "Heritage & Science",
                description = "Rare vintage automobiles from 1886 Benz Patent-Motorwagen to Indian classics.",
                startMinuteOfDay = 16 * 60 + 15,
                durationMinutes = 65,
                travelMinutesFromPrev = 25,
                returnMinutesToHub = 15,
                estimatedCostInr = 40,
                entryFeeInr = 100,
                openingHours = "9:00 AM – 6:30 PM",
                closedDays = "Closed Mondays",
                bestTimeOfDay = "Afternoon (air-conditioned indoor stop)",
                dressCode = "Casual",
                photographyRules = "Mobile photos allowed; no touching exhibits",
                restrictedAreas = "Restoration workshop bay",
                famousLocalProducts = listOf("Mini Brass Vintage Models", "Kovai Engineering Souvenirs"),
                offbeatGemTip = "Visit the adjacent Experimenta hands-on science gallery if traveling with curious minds.",
                offbeatScore = 62,
                safetyScore = 96,
                safetyTip = "15 minutes to Gandhipuram Bus Stand along well-lit Avinashi Road.",
                womenSafetyNote = "Safe central institutional zone.",
                wheelchairAccessible = true,
                ecoLocalBadge = "Local Heritage Preservation",
                indoorAlternative = "Already fully indoors",
                isOutdoor = false,
                latitude = 11.0085,
                longitude = 76.9794
            ),
            Stop(
                id = "cbe_voc_racecourse",
                cityId = "coimbatore",
                name = b(lang, "Race Course Walk & Annapoorna Filter Coffee", "ரேஸ் கோர்ஸ் நடைபாதை & அன்னபூர்ணா காபி", "रेस कोर्स वॉक और अन्नपूर्णा कॉफ़ी", "Race Course & Annapoorna"),
                busBoardRoute = b(lang, "10 min walk / Auto to Gandhipuram Stand", "காந்திபுரம் பஸ் ஸ்டாண்ட் (10 நிமிடம்)", "गांधीपुरम बस स्टैंड (10 मिनट)", "Race Course -> Gandhipuram"),
                category = "Food & Relaxation",
                description = "Tree-lined heritage avenue paired with Coimbatore's iconic ghee roast and degree filter coffee.",
                startMinuteOfDay = 17 * 60 + 35,
                durationMinutes = 60,
                travelMinutesFromPrev = 15,
                returnMinutesToHub = 15,
                estimatedCostInr = 220,
                entryFeeInr = 0,
                openingHours = "6:00 AM – 10:30 PM",
                closedDays = "Open all days",
                bestTimeOfDay = "5:30 PM – 7:30 PM",
                dressCode = "Casual",
                photographyRules = "Open public promenade",
                restrictedAreas = "None",
                famousLocalProducts = listOf("Kumbakonam/Kovai Filter Coffee Powder", "Ghee Mysore Pak", "Kora Silk Sarees"),
                offbeatGemTip = "Order 'Kovai Kalan' (street-style pepper mushroom) at a clean corner cart near VOC Park.",
                offbeatScore = 72,
                safetyScore = 95,
                safetyTip = "Easy 15-minute auto or city bus straight into Gandhipuram before 8 PM night coach.",
                womenSafetyNote = "Lively evening walkers, families, and bright street lighting.",
                wheelchairAccessible = true,
                ecoLocalBadge = "Zero-Waste Steel Tumbler Dining",
                indoorAlternative = "Brookefields Mall Food Atrium",
                isOutdoor = false,
                latitude = 11.0012,
                longitude = 76.9748
            )
        ),
        stays = listOf(
            StayOption(
                id = "cbe_stay_pollachi",
                name = "Pollachi Coconut Grove Homestay",
                areaName = "Pollachi Road Outskirts (35 min)",
                isOutskirts = true,
                pricePerNightInr = 950,
                cityCenterBaselineInr = 2200,
                commuteMinutesToCenter = 35,
                comfortSummary = "Breezy farm stay with home-cooked millet breakfast & cycle rental",
                ecoLocalBadge = "Women-Led Eco Homestay",
                activeVisitorsCount = 6,
                maxCapacity = 20
            ),
            StayOption(
                id = "cbe_stay_saravanampatti",
                name = "Mettupalayam Foothill Residency",
                areaName = "Mettupalayam Highway (30 min)",
                isOutskirts = true,
                pricePerNightInr = 1100,
                cityCenterBaselineInr = 2200,
                commuteMinutesToCenter = 30,
                comfortSummary = "Direct early-morning bus access toward Ooty & Coonoor",
                ecoLocalBadge = "Local Family Lodge",
                activeVisitorsCount = 17,
                maxCapacity = 20,
                alternateRecommendation = "High demand here (17/20)! Try Pollachi Coconut Grove Homestay (₹950/night) for quieter stay."
            ),
            StayOption(
                id = "cbe_stay_center",
                name = "Gandhipuram Central Business Hotel",
                areaName = "City Center (Gandhipuram)",
                isOutskirts = false,
                pricePerNightInr = 2200,
                cityCenterBaselineInr = 2200,
                commuteMinutesToCenter = 5,
                comfortSummary = "Walkable to central bus stand, higher traffic noise",
                ecoLocalBadge = null,
                activeVisitorsCount = 15,
                maxCapacity = 30
            )
        ),
        foodSpots = listOf(
            FoodSpot(
                id = "food_cbe_annapoorna",
                cityId = "coimbatore",
                name = b(lang, "Sree Annapoorna (RS Puram)", "ஸ்ரீ அன்னபூர்ணா (ஆர்.எஸ். புரம்)", "श्री अन्नपूर्णा (आर.एस. पुरम)", "Sree Annapoorna"),
                specialtyDish = "Ghee Roast Dosa, Sambar Vada & Brass Filter Coffee",
                priceRangeInr = "₹140 – ₹280",
                rating = 4.5,
                reviewCount = 18400,
                hygieneNote = "ISO-certified kitchen, purified drinking water",
                localBadge = "Iconic Local Legend since 1968",
                youtubeVideoId = "dQw4w9WgXcQ",
                youtubeTitleOriginal = "கோயம்புத்தூர் அன்னபூர்ணா ஸ்பெஷல் நெய் ரோஸ்ட் & ஃபில்டர் காபி!",
                youtubeChannel = "Kovai Food Trails",
                translatedSummaryFallback = "Host highlights crisp golden ghee dosa dipped in coconut-coriander chutney and frothy brass-tumbler coffee under ₹220."
            ),
            FoodSpot(
                id = "food_cbe_haribhavanam",
                cityId = "coimbatore",
                name = b(lang, "Haribhavanam Kongunadu Kitchen", "ஹரிபவனம் கொங்குநாடு உணவகம்", "हरिभवनम कोंगुनाडु किचन", "Haribhavanam"),
                specialtyDish = "Kongu Pallipalayam Veg/Non-Veg Meals & Elaneer Payasam",
                priceRangeInr = "₹250 – ₹450",
                rating = 4.4,
                reviewCount = 9200,
                hygieneNote = "Clean family dining hall",
                localBadge = "Authentic Kongu Cuisine",
                youtubeVideoId = "ysz5S6PUM-U",
                youtubeTitleOriginal = "Kongunadu Authentic Banana Leaf Feast in Peelamedu",
                youtubeChannel = "South Spice Diaries",
                translatedSummaryFallback = "Reviews the signature Kongu banana-leaf meal, roasted coconut-garlic gravies, and chilled tender-coconut payasam."
            )
        )
    )

    private fun kodaikanal(lang: AppLanguage) = CityIntelligence(
        cityId = "kodaikanal",
        cityName = "Kodaikanal",
        bilingualName = b(lang, "Kodaikanal", "கொடைக்கானல்", "कोडईकनाल", "Kodaikkanal"),
        tagline = "Princess of Hill Stations • Mist, Shola Forests & Pine Valleys",
        heroResId = R.drawable.img_city_kodaikanal,
        latitude = 10.2381,
        longitude = 77.4892,
        safetyScoreDay = 91,
        safetyScoreNight = 78,
        womenSafetyTips = listOf(
            "Avoid walking secluded forest loops (Pillar Rocks / Pine Forest) after 5:15 PM when fog drops visibility.",
            "Stay near Lake Road or Batlagundu/Perumalmalai main road homestays with verified host contact."
        ),
        nightTravelTips = listOf(
            "Downhill TNSTC buses from Kodaikanal Bus Stand depart early; reach 40 min prior when ghat mist is dense."
        ),
        safeTransportModes = listOf("TNSTC Hill Shuttle", "Authorized Hill Sightseeing Cab", "Cycle around Kodaikanal Lake"),
        seasonIntelligence = SeasonIntelligence(
            peakMonths = "Apr – Jun & Oct – Dec",
            offSeasonMonths = "Jul – Sep (Monsoon mist, 45% stay discounts)",
            bestTimeToVisit = "8:30 AM – 12:30 PM (clear valley views before afternoon fog)",
            weekdayVsWeekendNote = "Mon–Thu stays cost 40% less and avoid 2-hour Silver Cascade bottleneck.",
            holidayPriceNote = "Summer holidays & long weekends double lakefront hotel tariffs.",
            crowdCalendarSummary = "Very Quiet Tue–Wed • Pleasant Thu–Fri • Packed Sat–Sun",
            upcomingFestivals = listOf("Kodaikanal Summer Flower Show (May)", "Kurinji Craft & Honey Market (Weekends)")
        ),
        weatherHourly = listOf(
            WeatherHour("9 AM", 17, "Crisp Sun", 10),
            WeatherHour("12 PM", 19, "Valley Mist", 25),
            WeatherHour("4 PM", 15, "Fog & Drizzle", 65),
            WeatherHour("7 PM", 12, "Chilly Mist", 45)
        ),
        emergencyStations = listOf(
            EmergencyStation("Kodaikanal Government Hospital", "Hospital", "04542-241292", 1.2, "Moonjikal"),
            EmergencyStation("Van Allen Hospital", "Hospital", "04542-241273", 0.9, "Anna Salai"),
            EmergencyStation("Kodaikanal Police Station", "Police", "04542-241200", 0.7, "Near Bus Stand")
        ),
        stops = listOf(
            Stop(
                id = "kodai_coakers",
                cityId = "kodaikanal",
                name = b(lang, "Coaker's Walk", "கோக்கர்ஸ் வாக்", "कोकर्स वॉक", "Coaker's Walk"),
                busBoardRoute = b(lang, "10 min walk from Kodaikanal Bus Stand", "கொடைக்கானல் பஸ் ஸ்டாண்ட் (10 நிமிடம்)", "कोडईकनाल बस स्टैंड", "Lake Rd -> Coaker's Walk"),
                category = "Scenic Ridge Walk",
                description = "1-km paved cliffside promenade with panoramic Palani hills & cloud-inversion views.",
                startMinuteOfDay = 9 * 60,
                durationMinutes = 75,
                travelMinutesFromPrev = 15,
                returnMinutesToHub = 15,
                estimatedCostInr = 60,
                entryFeeInr = 20,
                openingHours = "7:00 AM – 7:00 PM",
                closedDays = "Open all days",
                bestTimeOfDay = "8:00 AM – 10:30 AM before mist blankets valley",
                dressCode = "Warm jacket & walking shoes",
                photographyRules = "Camera fee ₹30; no drones",
                restrictedAreas = "Do not cross cliffside safety railings",
                famousLocalProducts = listOf("Homemade Dark & Fig Chocolates", "Eucalyptus Oil", "Wild Forest Honey"),
                offbeatGemTip = "Visit Vattakanal 'Dolphin's Nose' or quiet Poombarai village terraces instead of crowded Bryant Park at noon.",
                offbeatScore = 52,
                safetyScore = 92,
                safetyTip = "Leave ridge before thick 5 PM fog.",
                womenSafetyNote = "Busy tourist promenade with guard posts.",
                wheelchairAccessible = true,
                ecoLocalBadge = "Plastic-Free Hill Zone",
                indoorAlternative = "Kodaikanal Chocolate Museum & Craft House",
                isOutdoor = true,
                latitude = 10.2335,
                longitude = 77.4926
            ),
            Stop(
                id = "kodai_poombarai",
                cityId = "kodaikanal",
                name = b(lang, "Poombarai Terraced Village & Kuzhanthai Velappar Temple", "பூம்பாறை மலை கிராமம்", "पूमबारी पहाड़ी गाँव", "Poombarai Hill Village"),
                busBoardRoute = b(lang, "TNSTC Bus: Kodaikanal -> Poombarai", "பஸ்: கொடைக்கானல் -> பூம்பாறை", "बस: कोडईकनाल -> पूमबारी", "Kodai - Poombarai"),
                category = "Offbeat Village & Heritage",
                description = "3,000-year-old terraced garlic-farming valley 18 km off the crowded tourist loop.",
                startMinuteOfDay = 11 * 60 + 15,
                durationMinutes = 120,
                travelMinutesFromPrev = 40,
                returnMinutesToHub = 45,
                estimatedCostInr = 180,
                entryFeeInr = 0,
                openingHours = "7:00 AM – 6:00 PM",
                closedDays = "Open all days",
                bestTimeOfDay = "10:30 AM – 2:00 PM",
                dressCode = "Modest wear near village temple; warm layers",
                photographyRules = "Ask villagers politely before photographing homes/farms",
                restrictedAreas = "Private terraced farm plots",
                famousLocalProducts = listOf("GI-Tagged Kodaikanal Malai Poondu (Hill Garlic)", "Organic Carrots", "Hand-knit Woolens"),
                offbeatGemTip = "Have hot cardamom tea and steamed corn overlooking the stepped valley farms.",
                offbeatScore = 92,
                safetyScore = 90,
                safetyTip = "Catch the 3:15 PM return bus to Kodaikanal Stand so you don't get stranded after sunset.",
                womenSafetyNote = "Welcoming village community; travel in daylight hours.",
                wheelchairAccessible = false,
                ecoLocalBadge = "Supports Village Farmers",
                indoorAlternative = "Kurinji Craft Collective Indoors",
                isOutdoor = true,
                latitude = 10.2546,
                longitude = 77.4052
            )
        ),
        stays = listOf(
            StayOption(
                id = "kodai_stay_perumalmalai",
                name = "Perumalmalai Shola Mist Homestay",
                areaName = "Perumalmalai (25 min below center)",
                isOutskirts = true,
                pricePerNightInr = 1150,
                cityCenterBaselineInr = 3200,
                commuteMinutesToCenter = 25,
                comfortSummary = "Peaceful valley balcony, bonfire & direct TNSTC bus stop outside gate",
                ecoLocalBadge = "Solar-Heated Eco Stay",
                activeVisitorsCount = 8,
                maxCapacity = 20
            ),
            StayOption(
                id = "kodai_stay_lake",
                name = "Lakefront Boutique Inn",
                areaName = "Kodaikanal Lake Center",
                isOutskirts = false,
                pricePerNightInr = 3200,
                cityCenterBaselineInr = 3200,
                commuteMinutesToCenter = 5,
                comfortSummary = "Steps from boating & shopping, premium weekend pricing",
                ecoLocalBadge = null,
                activeVisitorsCount = 19,
                maxCapacity = 22,
                alternateRecommendation = "Almost full (19/22)! Save ₹2,050/night at Perumalmalai Shola Mist Homestay."
            )
        ),
        foodSpots = listOf(
            FoodSpot(
                id = "food_kodai_altaf",
                cityId = "kodaikanal",
                name = b(lang, "Hilltop Tibetan Momos & Hot Thukpa", "மலை திபெத்திய மோமோஸ் & துக்பா", "हिलटॉप मोमोज़ और थुकपा", "Vattakanal Tibetan Cafe"),
                specialtyDish = "Steamed Veg/Chicken Momos, Hot Ginger Lemon Honey & Thukpa",
                priceRangeInr = "₹160 – ₹320",
                rating = 4.6,
                reviewCount = 4100,
                hygieneNote = "Freshly steamed per order",
                localBadge = "Local Cloud-View Kitchen",
                youtubeVideoId = "jNQXAC9IVRw",
                youtubeTitleOriginal = "கொடைக்கானல் மழையில் சுடச்சுட திபெத்தியன் சூப் & மோமோஸ்",
                youtubeChannel = "Hill Plate Reviews",
                translatedSummaryFallback = "Video showcases piping-hot hand-folded momos, spiced garlic broth, and valley views ideal for foggy 4 PM weather."
            )
        )
    )

    private fun madurai(lang: AppLanguage) = CityIntelligence(
        cityId = "madurai",
        cityName = "Madurai",
        bilingualName = b(lang, "Madurai", "மதுரை", "मदुरै", "Madurai (Thoonga Nagaram)"),
        tagline = "The Sleepless Cultural Capital • 2,500 Years of Tamil Heritage",
        heroResId = R.drawable.img_city_madurai,
        latitude = 9.9252,
        longitude = 78.1198,
        safetyScoreDay = 92,
        safetyScoreNight = 87,
        womenSafetyTips = listOf(
            "Madurai's 'Thoonga Nagaram' central streets around Meenakshi Temple & Anna Nagar stay active till midnight.",
            "Keep valuables zipped in crowded temple lanes; use official temple cloakrooms for phones & bags."
        ),
        nightTravelTips = listOf(
            "Mattuthavani Integrated Bus Terminus is 20–25 min from Meenakshi Temple; board town bus or metered auto early."
        ),
        safeTransportModes = listOf("TNSTC Town Bus (Periyar <-> Mattuthavani)", "App Auto / Cab", "Heritage Cycle Rickshaw"),
        seasonIntelligence = SeasonIntelligence(
            peakMonths = "Oct – Mar",
            offSeasonMonths = "Apr – Jun (Hot midday; visit temples at 6 AM & 6 PM)",
            bestTimeToVisit = "6:00 AM – 9:30 AM & 5:30 PM – 9:00 PM",
            weekdayVsWeekendNote = "Tue–Thu temple darshan queues are half as long as weekends.",
            holidayPriceNote = "Chithirai Festival (Apr/May) & Navaratri triple hotel demand.",
            crowdCalendarSummary = "Peaceful Dawn • Busy Noon • Festive Evenings",
            upcomingFestivals = listOf("Chithirai Thiruvizha (Massive Crowd Alert)", "Float Festival at Teppakulam (Jan/Feb)")
        ),
        weatherHourly = listOf(
            WeatherHour("8 AM", 27, "Warm Sun", 5),
            WeatherHour("1 PM", 34, "Hot & Bright", 5),
            WeatherHour("5 PM", 31, "Breezy", 10),
            WeatherHour("8 PM", 27, "Pleasant Night", 10)
        ),
        emergencyStations = listOf(
            EmergencyStation("Government Rajaji Hospital", "Hospital", "0452-2532535", 1.8, "Panagal Road"),
            EmergencyStation("Meenakshi Mission Hospital", "Hospital", "0452-2588741", 5.2, "Lake Area"),
            EmergencyStation("Thilagar Thidal Police Station", "Police", "0452-2346252", 0.5, "Near Periyar Stand")
        ),
        stops = listOf(
            Stop(
                id = "mdu_meenakshi",
                cityId = "madurai",
                name = b(lang, "Meenakshi Amman Temple", "மதுரை மீனாட்சி அம்மன் கோவில்", "मीनाक्षी अम्मन मंदिर", "Meenakshi Amman Kovil"),
                busBoardRoute = b(lang, "Bus to Periyar Stand (5 min walk)", "பெரியார் பஸ் ஸ்டாண்ட் (5 நிமிடம் நடை)", "पेरियार बस स्टैंड (5 मिनट)", "Mattuthavani -> Periyar"),
                category = "Iconic Heritage",
                description = "Towering 14-gopuram Dravidian marvel with the Hall of Thousand Pillars.",
                startMinuteOfDay = 16 * 60,
                durationMinutes = 110,
                travelMinutesFromPrev = 15,
                returnMinutesToHub = 25,
                estimatedCostInr = 70,
                entryFeeInr = 50,
                openingHours = "5:00 AM – 12:30 PM, 4:00 PM – 10:00 PM",
                closedDays = "Closed 12:30 PM – 4:00 PM daily",
                bestTimeOfDay = "6:00 AM or 5:30 PM (avoid noon closure)",
                dressCode = "Strict modest attire: no shorts, sleeveless tops, or ripped jeans",
                photographyRules = "Phones & cameras banned inside; deposit at official locker counter (₹20)",
                restrictedAreas = "Inner sanctum reserved for devotees",
                famousLocalProducts = listOf("Madurai Sungudi Cotton Sarees", "Madurai Malli (Jasmine)", "Brass Temple Lamps"),
                offbeatGemTip = "Check the musical stone pillars in the Thousand Pillar Hall museum (4:30 PM light is magical).",
                offbeatScore = 25,
                safetyScore = 95,
                safetyTip = "Use East Tower locker counter so exit lines are quick.",
                womenSafetyNote = "High police & women-constable presence inside and around all 4 towers.",
                wheelchairAccessible = true,
                ecoLocalBadge = "Supports Sungudi Weavers",
                indoorAlternative = "Gandhi Memorial Museum (AC Heritage)",
                isOutdoor = false,
                latitude = 9.9195,
                longitude = 78.1193
            ),
            Stop(
                id = "mdu_keeladi_or_teppakulam",
                cityId = "madurai",
                name = b(lang, "Vandiyur Mariamman Teppakulam & Heritage Bazaar", "வண்டியூர் தெப்பக்குளம்", "वंडियूर तेप्पकुलम तालाब", "Vandiyur Teppakulam"),
                busBoardRoute = b(lang, "Bus 18 / 48: Periyar -> Teppakulam", "பஸ் 18 / 48: பெரியார் -> தெப்பக்குளம்", "बस 18 / 48: पेरियार -> तेप्पकुलम", "Periyar - Teppakulam"),
                category = "Offbeat Evening & Local Craft",
                description = "Monumental 17th-century granite tank fed by Vaigai river with peaceful evening breezes.",
                startMinuteOfDay = 18 * 60 + 15,
                durationMinutes = 60,
                travelMinutesFromPrev = 20,
                returnMinutesToHub = 20,
                estimatedCostInr = 100,
                entryFeeInr = 0,
                openingHours = "Open 24 hours (best 5:30 PM – 8:30 PM)",
                closedDays = "Open all days",
                bestTimeOfDay = "Sunset 5:45 PM – 7:30 PM",
                dressCode = "Casual",
                photographyRules = "Allowed everywhere",
                restrictedAreas = "Central mandapam stairs during high water",
                famousLocalProducts = listOf("Jigarthanda", "Paruthi Paal (Cottonseed Health Drink)", "Palm-Leaf Baskets"),
                offbeatGemTip = "Sip hot Paruthi Paal from a traditional brass cauldron cart on the tank promenade.",
                offbeatScore = 78,
                safetyScore = 90,
                safetyTip = "Direct 15-min link road to Mattuthavani Bus Terminus.",
                womenSafetyNote = "Busy local family promenade every evening.",
                wheelchairAccessible = true,
                ecoLocalBadge = "Local Street Artisans",
                indoorAlternative = "Thirumalai Nayakkar Mahal Pavilion",
                isOutdoor = true,
                latitude = 9.9108,
                longitude = 78.1483
            )
        ),
        stays = listOf(
            StayOption(
                id = "mdu_stay_thirumangalam",
                name = "Thirumangalam Heritage Courtyard",
                areaName = "Thirumangalam Outskirts (32 min)",
                isOutskirts = true,
                pricePerNightInr = 890,
                cityCenterBaselineInr = 2100,
                commuteMinutesToCenter = 32,
                comfortSummary = "Quiet traditional Chettinad-style rooms & fast highway bus into Periyar",
                ecoLocalBadge = "Weaver Community Homestay",
                activeVisitorsCount = 5,
                maxCapacity = 18
            ),
            StayOption(
                id = "mdu_stay_center",
                name = "West Tower Residency",
                areaName = "Meenakshi Temple Center",
                isOutskirts = false,
                pricePerNightInr = 2100,
                cityCenterBaselineInr = 2100,
                commuteMinutesToCenter = 5,
                comfortSummary = "5-minute walk to temple West Tower",
                ecoLocalBadge = null,
                activeVisitorsCount = 18,
                maxCapacity = 24,
                alternateRecommendation = "High crowd near temple (18/24). Thirumangalam saves ₹1,210/night."
            )
        ),
        foodSpots = listOf(
            FoodSpot(
                id = "food_mdu_jigarthanda",
                cityId = "madurai",
                name = b(lang, "Famous Jigarthanda & Murugan Idli Shop", "மதுரை ஜிகர்தண்டா & முருகன் இட்லி", "मशहूर जिगरठंडा और मुरुगन इडली", "Famous Jigarthanda"),
                specialtyDish = "Original Almond-Gum Jigarthanda, Fluffy Mallipoo Idli & 4 Chutneys",
                priceRangeInr = "₹90 – ₹220",
                rating = 4.7,
                reviewCount = 24500,
                hygieneNote = "Slow-reduced milk prepared fresh daily",
                localBadge = "GI-Style Madurai Classic",
                youtubeVideoId = "M7lc1UVf-VE",
                youtubeTitleOriginal = "மதுரை ஒரிஜினல் ஜிகர்தண்டா & பன் பரோட்டா நைட் ஃபுட் டூர்",
                youtubeChannel = "Madurai Taste Buds",
                translatedSummaryFallback = "Explains how authentic Madurai Jigarthanda uses badam pisin (almond gum), nannari root syrup, and slow-simmered basundi—no artificial ice cream shortcuts."
            )
        )
    )
}
