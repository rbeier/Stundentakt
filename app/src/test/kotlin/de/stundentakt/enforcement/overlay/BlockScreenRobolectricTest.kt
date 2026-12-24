package de.stundentakt.enforcement.overlay

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "de-w411dp-h915dp")
class BlockScreenRobolectricTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `Sperrbildschirm zeigt Logo, App-Namen, Limit-Hinweis, Planname und Rueckkehr-Button`() {
        var homeClicks = 0
        rule.setContent {
            OverlayTheme {
                BlockScreen(
                    planName = "Social Media",
                    availability = AvailabilityText.Today("09:00"),
                    onGoHome = { homeClicks++ },
                )
            }
        }

        rule.onNodeWithTag(OverlayTags.APP_LOGO).assertIsDisplayed()
        rule.onNodeWithTag(OverlayTags.APP_NAME).assertIsDisplayed().assertTextEquals("Stundentakt")
        rule.onNodeWithTag(OverlayTags.LIMIT_MESSAGE)
            .assertIsDisplayed()
            .assertTextEquals("Das Zeitlimit für diesen Plan ist aufgebraucht:")
        rule.onNodeWithTag(OverlayTags.PLAN_NAME).assertIsDisplayed().assertTextEquals("Social Media")
        rule.onNodeWithTag(OverlayTags.AVAILABILITY).assertIsDisplayed().assertTextEquals("Wieder verfügbar um 09:00")
        rule.onNodeWithTag(OverlayTags.GO_HOME).assertIsDisplayed().assertTextEquals("Zum Startbildschirm")

        // ENF-13, UI-52: exakt eine klickbare Fläche, keine Eingabefelder oder Schalter
        rule.onAllNodes(hasClickAction()).assertCountEquals(1)
        rule.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        rule.onAllNodes(isToggleable()).assertCountEquals(0)
        rule.onAllNodesWithTag(OverlayTags.GO_HOME).assertCountEquals(1)

        rule.onNodeWithTag(OverlayTags.GO_HOME).performClick()
        assertEquals(1, homeClicks)
    }

    @Test
    fun `Sperrbildschirm bleibt bei 200 Prozent Schriftgroesse bedienbar`() {
        var homeClicks = 0
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 2.0f)) {
                OverlayTheme {
                    BlockScreen(
                        planName = "Sehr langer Planname ".repeat(6),
                        availability = AvailabilityText.InMinutes(15),
                        onGoHome = { homeClicks++ },
                    )
                }
            }
        }

        rule.onNodeWithTag(OverlayTags.GO_HOME).performScrollTo().performClick()
        assertEquals(1, homeClicks)
    }

    @Test
    fun `Vorwarnbanner zeigt Text ohne interaktive Elemente`() {
        rule.setContent {
            OverlayTheme {
                WarningBanner(secondsLeft = 60)
            }
        }

        rule.onNodeWithTag(OverlayTags.BANNER).assertIsDisplayed().assertTextEquals("Noch 1 Minute Zeit")
        rule.onAllNodes(hasClickAction()).assertCountEquals(0)
        rule.onAllNodes(isFocusable()).assertCountEquals(0)
    }
}
