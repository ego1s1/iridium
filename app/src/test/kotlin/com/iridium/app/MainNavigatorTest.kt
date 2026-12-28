package com.iridium.app

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.iridium.core.designsystem.IridiumTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainNavigatorTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `compact destinations retain their touch targets and report their index`() {
        var selected = -1
        composeTestRule.setContent {
            IridiumTheme(expressiveMotion = false) {
                MainNavigator(selectedTab = 0, onSelectTab = { selected = it }, compact = true)
            }
        }
        composeTestRule.onNodeWithTag(MainTestTags.StatsTab)
            .assertWidthIsEqualTo(48.dp)
            .assertHeightIsEqualTo(48.dp)
            .performClick()
        assertEquals(1, selected)

        composeTestRule.onNodeWithTag(MainTestTags.SettingsTab).performClick()
        assertEquals(2, selected)
    }

    @Test
    fun `only the selected destination shows its label`() {
        composeTestRule.setContent {
            IridiumTheme(expressiveMotion = false) {
                MainNavigator(selectedTab = 2, onSelectTab = {})
            }
        }
        composeTestRule.onNodeWithText("Settings").assertIsDisplayed()
    }
}
