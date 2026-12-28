package com.iridium.feature.settings.impl

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.iridium.core.designsystem.IridiumTheme
import com.iridium.core.model.AppColorScheme
import com.iridium.core.model.ReaderPreferences
import com.iridium.core.model.ThemeMode
import com.iridium.core.model.ThemePreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun sectionsAndExpressiveCardsRender() {
        val actions = mutableListOf<SettingsAction>()
        composeTestRule.setContent {
            IridiumTheme(expressiveMotion = false) {
                SettingsScreen(
                    state = SettingsUiState(
                        theme = ThemePreferences(mode = ThemeMode.SYSTEM),
                        reader = ReaderPreferences(
                            fontScale = 1.0f,
                            pageMargins = 1.0f,
                            lineHeight = 1.4f,
                        ),
                    ),
                    appVersion = "1.0.0-test",
                    onAction = actions::add,
                )
            }
        }

        // Section cards
        composeTestRule.onNodeWithText("Appearance").assertIsDisplayed()
        composeTestRule.onNodeWithText("Motion").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Library").performScrollTo().assertIsDisplayed()

        // Reading section with slider values
        composeTestRule.onNodeWithText("Reading").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Font size").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("100%").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Margins").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("1.0×").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Line height").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("1.40").performScrollTo().assertIsDisplayed()

        // Modular Storage section
        composeTestRule.onNodeWithText("Storage").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Link a folder").performScrollTo().assertIsDisplayed()

        // About section
        composeTestRule.onNodeWithText("About").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Version 1.0.0-test").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun appearanceAndPaletteOptionsRender() {
        composeTestRule.setContent {
            IridiumTheme(expressiveMotion = false) {
                SettingsScreen(
                    state = SettingsUiState(),
                    appVersion = "1.0.0-test",
                    onAction = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Appearance").assertIsDisplayed()
        composeTestRule.onNodeWithText("System").assertIsDisplayed()
        composeTestRule.onNodeWithText("Light").assertIsDisplayed()
        composeTestRule.onNodeWithText("Dark").assertIsDisplayed()
        composeTestRule.onNodeWithText("Wallpaper color").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Pure black").performScrollTo().assertIsDisplayed()
        // Anchor the outer scroll below the picker first: a node inside the
        // nested horizontal picker row cannot drive the outer scroll itself,
        // so scroll to Motion (next card down) to bring the row into view.
        composeTestRule.onNodeWithText("Motion").performScrollTo()
        composeTestRule.onNodeWithText("Dynamic").performScrollTo().assertIsDisplayed()
        // Two "Iridium" texts exist (scheme preset + About hero); [0] is the
        // preset, first in composition order.
        composeTestRule.onAllNodesWithText("Iridium")[0].performScrollTo().assertIsDisplayed()
    }

    @Test
    fun readingToggleDispatchesAction() {
        val actions = mutableListOf<SettingsAction>()
        composeTestRule.setContent {
            IridiumTheme(expressiveMotion = false) {
                SettingsScreen(
                    state = SettingsUiState(),
                    appVersion = "1.0.0-test",
                    onAction = actions::add,
                )
            }
        }

        composeTestRule.onNodeWithText("Keep screen on").performScrollTo().performClick()
        assertTrue(actions.any { it is SettingsAction.SetKeepScreenOn && !it.enabled })
    }

    @Test
    fun driveRowsHiddenWhenTheBuildHasNoTransport() {
        composeTestRule.setContent {
            IridiumTheme(expressiveMotion = false) {
                SettingsScreen(
                    state = SettingsUiState(),
                    appVersion = "1.0.0-test",
                    onAction = {},
                    driveAvailable = false,
                )
            }
        }

        // Local export/import stay; nothing offers a sign-in that cannot work.
        composeTestRule.onNodeWithText("Backup").performScrollTo().assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Sync with Drive").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Sign out of Drive").assertCountEquals(0)
    }

    @Test
    fun driveRowsShownWhenTheBuildHasATransport() {
        composeTestRule.setContent {
            IridiumTheme(expressiveMotion = false) {
                SettingsScreen(
                    state = SettingsUiState(),
                    appVersion = "1.0.0-test",
                    onAction = {},
                    driveAvailable = true,
                )
            }
        }

        composeTestRule.onNodeWithText("Sync with Drive").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aboutSectionRendersOwnerCardVersionAndLinks() {
        var licensesClicked = false
        composeTestRule.setContent {
            IridiumTheme(expressiveMotion = false) {
                SettingsScreen(
                    state = SettingsUiState(),
                    appVersion = "1.0.0-test",
                    onAction = {},
                    onLicensesClick = { licensesClicked = true },
                )
            }
        }

        composeTestRule.onNodeWithText("About").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Offline EPUB reader").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Version 1.0.0-test").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithText("Repository owner", substring = true).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Priyanshu Sharma")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHasClickAction()
        composeTestRule.onNodeWithText("@ego1s1").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithText("Privacy").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Close").assertIsDisplayed().performClick()

        composeTestRule.onNodeWithText("Open-source licenses").performScrollTo().performClick()
        assertTrue(licensesClicked)
    }
}
