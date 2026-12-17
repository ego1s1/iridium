package com.iridium.feature.onboarding.impl

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.iridium.core.designsystem.IridiumTheme
import com.iridium.core.model.ThemePreferences
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OnboardingScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `welcome offers a way in and a way out`() {
        composeTestRule.setContent {
            IridiumTheme(expressiveMotion = false) {
                OnboardingScreen(
                    uiState = OnboardingUiState.Welcome,
                    onAction = {},
                    onOnboardingComplete = {},
                )
            }
        }
        // The hero staggers in, so the CTA appears a beat after composition.
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText("Get started").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Get started").assertIsDisplayed()
        composeTestRule.onNodeWithText("Skip").assertIsDisplayed()
        composeTestRule.onNodeWithText("No account, no ads, no tracking.").assertDoesNotExist()
    }

    @Test
    fun `get started reports the action`() {
        var started = false
        composeTestRule.setContent {
            IridiumTheme(expressiveMotion = false) {
                OnboardingScreen(
                    uiState = OnboardingUiState.Welcome,
                    onAction = { if (it == OnboardingAction.GetStarted) started = true },
                    onOnboardingComplete = {},
                )
            }
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText("Get started").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Get started").performClick()
        assertTrue(started)
    }

    @Test
    fun `the access step leads with its title and folder picker`() {
        composeTestRule.setContent {
            IridiumTheme(expressiveMotion = false) {
                OnboardingScreen(
                    uiState = OnboardingUiState.Access(emptyList()),
                    onAction = {},
                    onOnboardingComplete = {},
                )
            }
        }
        composeTestRule.onNodeWithText("Where are your books?")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        composeTestRule.onNodeWithText("Choose folders").assertIsDisplayed()
        composeTestRule.onNodeWithText("Continue").assertIsDisplayed()
        composeTestRule.onNodeWithText("Only EPUB discovery uses this. Your files never leave the device.")
            .assertDoesNotExist()
    }

    @Test
    fun `linked folders show as rows with remove actions`() {
        composeTestRule.setContent {
            IridiumTheme(expressiveMotion = false) {
                OnboardingScreen(
                    uiState = OnboardingUiState.Access(
                        listOf(
                            LinkedFolder("content://tree/a", "Books"),
                            LinkedFolder("content://tree/b", "Downloads"),
                        ),
                    ),
                    onAction = {},
                    onOnboardingComplete = {},
                )
            }
        }
        composeTestRule.onNodeWithText("Books").assertIsDisplayed()
        composeTestRule.onNodeWithText("Downloads").assertIsDisplayed()
        composeTestRule.onNodeWithText("Add another folder").assertIsDisplayed()
        composeTestRule.onAllNodesWithTag(OnboardingTestTags.RemoveFolder).assertCountEquals(2)
    }

    @Test
    fun `the reading step shows text size spacing and colors`() {
        composeTestRule.setContent {
            IridiumTheme(expressiveMotion = false) {
                OnboardingScreen(
                    uiState = OnboardingUiState.Reading(
                        com.iridium.core.model.ReaderPreferences(),
                    ),
                    onAction = {},
                    onOnboardingComplete = {},
                )
            }
        }
        composeTestRule.onNodeWithText("Make reading yours")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        // Lower rows may sit below the fold in the small test window.
        composeTestRule.onNodeWithText("Text size").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Line spacing").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Book colors").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `the appearance step shows the theme controls`() {
        composeTestRule.setContent {
            IridiumTheme(expressiveMotion = false) {
                OnboardingScreen(
                    uiState = OnboardingUiState.Appearance(ThemePreferences()),
                    onAction = {},
                    onOnboardingComplete = {},
                )
            }
        }
        composeTestRule.onNodeWithText("Make it yours")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        composeTestRule.onNodeWithText("Theme").assertIsDisplayed()
        composeTestRule.onNodeWithText("Continue").assertIsDisplayed()
        composeTestRule.onNodeWithText("Everything stays on this device.").assertDoesNotExist()
    }
}
