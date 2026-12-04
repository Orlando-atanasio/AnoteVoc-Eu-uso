package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class MainActivitySmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `main activity full navigation smoke test does not crash or blank`() {
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithTag("open_sidebar_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("open_sidebar_button").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_list_new_note_button").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_count_label").assertIsDisplayed()

        // Toggle compact grid view and wait for DataStore emission
        composeRule.onNodeWithTag("notes_view_mode_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithTag("notes_compact_grid").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("notes_compact_grid").assertIsDisplayed()

        composeRule.onNodeWithTag("notes_view_mode_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithTag("notes_compact_grid").fetchSemanticsNodes().isEmpty()
        }

        // Create a new note from the main list and ensure editor never shows a blank screen
        composeRule.onNodeWithTag("notes_list_new_note_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithTag("editor_back_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("editor_back_button").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_title_input").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_body_input").assertIsDisplayed()

        // Go back to notes list
        composeRule.onNodeWithTag("editor_back_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithTag("open_sidebar_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("open_sidebar_button").assertIsDisplayed()

        // Open sidebar drawer and wait for slide animation to finish completely
        composeRule.onNodeWithTag("open_sidebar_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            val nodes = composeRule.onAllNodesWithTag("folders_lazy_list").fetchSemanticsNodes()
            nodes.isNotEmpty() && nodes.first().boundsInRoot.left >= 0f
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("folders_lazy_list").assertIsDisplayed()
        composeRule.onNodeWithTag("folders_settings_button").assertIsDisplayed()

        // Open settings and toggle Night / Day mode
        composeRule.onNodeWithTag("folders_settings_button")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithTag("settings_theme_night_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("settings_theme_night_button")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_theme_day_button")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_done_button")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()

        // Tap new note from sidebar
        composeRule.onNodeWithTag("folders_new_note_button")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithTag("editor_back_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("editor_back_button").assertIsDisplayed()
    }
}
