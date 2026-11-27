package com.example.domain.engine

import com.example.domain.model.AppLanguage
import com.example.domain.model.BilingualText
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BilingualScriptEngine @Inject constructor() {

    private data class ScriptSet(
        val tamil: String,
        val hindi: String,
        val english: String,
        val telugu: String = english,
        val malayalam: String = english,
        val kannada: String = english,
        val transliteration: String
    )

    private val dictionary = mapOf(
        "coimbatore" to ScriptSet(
            tamil = "கோயம்புத்தூர்",
            hindi = "कोयंबटूर",
            english = "Coimbatore",
            telugu = "కోయంబత్తూర్",
            malayalam = "കോയമ്പത്തൂർ",
            kannada = "ಕೊಯಮತ್ತೂರು",
            transliteration = "Koyampuththoor / Coimbatore"
        ),
        "kodaikanal" to ScriptSet(
            tamil = "கொடைக்கானல்",
            hindi = "कोडईकनाल",
            english = "Kodaikanal",
            telugu = "కొడైకెనాల్",
            malayalam = "കൊടൈക്കനാൽ",
            kannada = "ಕೊಡೈಕೆನಾಲ್",
            transliteration = "Kodaikkanal / Kodaikanal"
        ),
        "madurai" to ScriptSet(
            tamil = "மதுரை",
            hindi = "मदुरै",
            english = "Madurai",
            telugu = "మధురై",
            malayalam = "മധുരൈ",
            kannada = "ಮದುರೈ",
            transliteration = "Madurai"
        ),
        "gandhipuram bus stand" to ScriptSet(
            tamil = "காந்திபுரம் பேருந்து நிலையம்",
            hindi = "गांधीपुरम बस स्टैंड",
            english = "Gandhipuram Bus Stand",
            transliteration = "Gandhipuram Perunthu Nilaiyam"
        ),
        "marudhamalai temple" to ScriptSet(
            tamil = "மருதமலை முருகன் கோவில்",
            hindi = "मरुदमलै मुरुगन मंदिर",
            english = "Marudhamalai Murugan Temple",
            transliteration = "Marudhamalai Murugan Kovil"
        ),
        "meenakshi amman temple" to ScriptSet(
            tamil = "மதுரை மீனாட்சி அம்மன் கோவில்",
            hindi = "मीनाक्षी अम्मन मंदिर",
            english = "Meenakshi Amman Temple",
            transliteration = "Meenakshi Amman Kovil"
        ),
        "kodaikanal lake" to ScriptSet(
            tamil = "கொடைக்கானல் ஏரி",
            hindi = "कोडईकनाल झील",
            english = "Kodaikanal Lake",
            transliteration = "Kodaikkanal Eri"
        )
    )

    fun formatForUser(
        englishLabel: String,
        localTamilLabel: String,
        userLanguage: AppLanguage,
        transliteration: String = englishLabel
    ): BilingualText {
        val key = englishLabel.trim().lowercase()
        val known = dictionary[key]
        val userScript = when (userLanguage) {
            AppLanguage.TAMIL -> known?.tamil ?: localTamilLabel.ifBlank { englishLabel }
            AppLanguage.HINDI -> known?.hindi ?: englishLabel
            AppLanguage.ENGLISH -> known?.english ?: englishLabel
            AppLanguage.TELUGU -> known?.telugu ?: englishLabel
            AppLanguage.MALAYALAM -> known?.malayalam ?: englishLabel
            AppLanguage.KANNADA -> known?.kannada ?: englishLabel
        }
        val localScript = known?.tamil ?: localTamilLabel.ifBlank { englishLabel }
        return BilingualText(
            userScript = userScript,
            localScript = localScript,
            transliteration = known?.transliteration ?: transliteration
        )
    }

    fun formatMinutesOfDay(minuteOfDay: Int): String {
        val normalized = ((minuteOfDay % (24 * 60)) + (24 * 60)) % (24 * 60)
        val hour24 = normalized / 60
        val min = normalized % 60
        val amPm = if (hour24 >= 12) "PM" else "AM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return "%d:%02d %s".format(hour12, min, amPm)
    }
}
