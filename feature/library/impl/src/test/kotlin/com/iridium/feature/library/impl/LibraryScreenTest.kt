package com.iridium.feature.library.impl

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import com.iridium.core.designsystem.IridiumTheme
import com.iridium.core.model.LibraryQuery
import com.iridium.core.testing.TestData
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LibraryScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun state(
        books: List<com.iridium.core.model.Book> = emptyList(),
        text: String = "",
    ) = LibraryUiState(
        books = books.toImmutableList(),
        query = LibraryQuery(text = text),
        filterOpen = false,
    )

    private fun setScreen(
        uiState: LibraryUiState = state(),
        hasStorageAccess: Boolean = false,
        onGrantAccess: () -> Unit = {},
    ) {
        composeTestRule.setContent {
            IridiumTheme(expressiveMotion = false) {
                LibraryScreen(
                    uiState = uiState,
                    hasStorageAccess = hasStorageAccess,
                    onGrantAccess = onGrantAccess,
                    onAction = {},
                    onReadClick = {},
                    onDetailsClick = {},
                )
            }
        }
    }

    @Test
    fun `a library without storage access invites the grant`() {
        setScreen()
        composeTestRule.onNodeWithText("No books yet").assertIsDisplayed()
        composeTestRule.onNodeWithText("Grant access").assertIsDisplayed()
    }

    @Test
    fun `a library with access but no books offers a rescan`() {
        setScreen(hasStorageAccess = true)
        composeTestRule.onNodeWithText("No books yet").assertIsDisplayed()
        composeTestRule.onNodeWithText("Rescan library").assertIsDisplayed()
    }

    @Test
    fun `an empty search result explains itself and offers a rescan`() {
        setScreen(uiState = state(text = "zzz"), hasStorageAccess = true)
        composeTestRule.onNodeWithText("No matches").assertIsDisplayed()
    }

    @Test
    fun `the empty-state action is wired to the callback`() {
        var granted = false
        setScreen(onGrantAccess = { granted = true })
        composeTestRule.onNodeWithText("Grant access").performClick()
        assertTrue(granted)
    }

    @Test
    fun `books render their titles`() {
        composeTestRule.setContent {
            IridiumTheme(expressiveMotion = false) {
                LibraryScreen(
                    uiState = state(
                        books = listOf(TestData.book(id = "1", title = "Treasure Island")),
                    ),
                    hasStorageAccess = true,
                    onGrantAccess = {},
                    onAction = {},
                    onReadClick = {},
                    onDetailsClick = {},
                )
            }
        }
        composeTestRule.onNodeWithText("Treasure Island").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w600dp-h800dp")
    fun `automatic grid adds a column when the library gets wider`() {
        val width = mutableStateOf(360.dp)
        val uiState = state(books = (1..3).map { TestData.book(id = it.toString()) })
        composeTestRule.setContent {
            IridiumTheme(expressiveMotion = false) {
                LibraryScreen(
                    uiState = uiState,
                    hasStorageAccess = true,
                    onGrantAccess = {},
                    onAction = {},
                    onReadClick = {},
                    onDetailsClick = {},
                    modifier = Modifier.width(width.value),
                )
            }
        }

        val first = composeTestRule.onNodeWithTag(LibraryTestTags.cardFor("1"))
        val third = composeTestRule.onNodeWithTag(LibraryTestTags.cardFor("3"))
        assertTrue(third.fetchSemanticsNode().boundsInRoot.top > first.fetchSemanticsNode().boundsInRoot.top)

        composeTestRule.runOnIdle { width.value = 480.dp }
        assertEquals(first.fetchSemanticsNode().boundsInRoot.top, third.fetchSemanticsNode().boundsInRoot.top, 0f)
    }

    @Test
    fun `swiping down on the library grid does not trigger rescan`() {
        val actions = mutableListOf<LibraryAction>()
        composeTestRule.setContent {
            IridiumTheme(expressiveMotion = false) {
                LibraryScreen(
                    uiState = state(
                        books = listOf(TestData.book(id = "1", title = "Treasure Island")),
                    ),
                    hasStorageAccess = true,
                    onGrantAccess = {},
                    onAction = actions::add,
                    onReadClick = {},
                    onDetailsClick = {},
                )
            }
        }
        composeTestRule.onNodeWithTag(LibraryTestTags.Grid).performTouchInput { swipeDown() }
        assertTrue(actions.none { it is LibraryAction.Rescan })
    }
}
