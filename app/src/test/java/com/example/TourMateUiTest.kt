package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.domain.model.AppLanguage
import com.example.domain.model.BilingualText
import com.example.ui.components.SafetyScoreBadge
import com.example.ui.components.ShowToDriverDialog
import com.example.ui.screens.LanguageSelectionScreen
import com.example.ui.theme.TourMateTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class TourMateUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun languageSelectionScreen_selectsTamilAndContinues() {
        var chosen = AppLanguage.ENGLISH
        var continued = false

        composeRule.setContent {
            TourMateTheme(dynamicColor = false) {
                LanguageSelectionScreen(
                    selectedLanguage = chosen,
                    onSelectLanguage = { chosen = it },
                    onContinue = { continued = true }
                )
            }
        }

        composeRule.onNodeWithTag("lang_card_ta").performClick()
        assertEquals(AppLanguage.TAMIL, chosen)

        composeRule.onNodeWithTag("language_continue_button").performClick()
        assertEquals(true, continued)
    }

    @Test
    fun showToDriverDialog_displaysDualScriptAndBusBoard() {
        var dismissed = false
        composeRule.setContent {
            TourMateTheme(dynamicColor = false) {
                ShowToDriverDialog(
                    place = BilingualText("Marudhamalai Temple", "மருதமலை கோவில்", "Marudhamalai Kovil"),
                    busBoard = BilingualText("Route 70 -> Marudhamalai", "70 எண் பேருந்து • மருதமலை", "70 Number Bus"),
                    returnHub = BilingualText("Gandhipuram", "காந்திபுரம்", "Gandhipuram"),
                    onDismiss = { dismissed = true }
                )
            }
        }

        composeRule.onNodeWithText("மருதமலை கோவில்").assertIsDisplayed()
        composeRule.onNodeWithText("70 எண் பேருந்து • மருதமலை").assertIsDisplayed()
        composeRule.onNodeWithTag("close_driver_card").performClick()
        assertEquals(true, dismissed)
    }

    @Test
    fun safetyScoreBadge_displaysScore() {
        composeRule.setContent {
            TourMateTheme(dynamicColor = false) {
                SafetyScoreBadge(score = 92)
            }
        }
        composeRule.onNodeWithText("Safety 92/100").assertIsDisplayed()
    }
}
