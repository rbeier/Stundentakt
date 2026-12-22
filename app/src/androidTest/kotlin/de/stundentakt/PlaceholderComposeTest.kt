package de.stundentakt

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.stundentakt.ui.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Platzhalter der Oberflächenschicht (ADR-0013): die App startet und zeigt den leeren Bildschirm. */
@RunWith(AndroidJUnit4::class)
class PlaceholderComposeTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun composeLayerRunsAndMainScreenIsShown() {
        rule.onNodeWithTag(MainActivity.ROOT_TAG).assertIsDisplayed()
    }
}
