package com.informedcitizen.ui.reps

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The member-detail search field is an item of the profile's own `LazyColumn`
 * (so the profile scrolls as one surface — see [MemberDetailShortWindowTest]),
 * which means each keystroke re-emits the list around it as the legislation
 * rows filter down.
 *
 * The field has to survive that. It keeps a stable item key inside a single
 * list, so it does; this test is what keeps the profile from being split back
 * into per-tab lists, which would swap one list for another mid-word and drop
 * focus — closing the IME after every character.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class MemberDetailSearchFocusTest {

    @get:Rule
    val composeRule = createComposeRule()

    /** The one vertically scrolling container — the profile list itself. */
    private val profileList =
        SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

    private var focusManager: FocusManager? = null

    /**
     * Hands focus back before the rule tears the content down. A test that ends
     * with a focused, typed-into text field leaves the Robolectric window in a
     * state the next Compose test in the same JVM fork inherits — it comes up
     * measuring 0x0, which fails every later render test in the module for
     * reasons that have nothing to do with what they assert.
     */
    @After
    fun releaseFocus() {
        focusManager?.let { composeRule.runOnIdle { it.clearFocus(force = true) } }
        composeRule.waitForIdle()
    }

    @Composable
    private fun Subject() {
        focusManager = LocalFocusManager.current
        var query by remember { mutableStateOf("") }
        MaterialTheme {
            MemberDetailContent(
                state = loadedMemberDetailState(searchQuery = query),
                innerPadding = PaddingValues(top = 88.dp, bottom = 80.dp),
                onLegislationClick = {},
                onCallPhone = {},
                onOpenUrl = {},
                onSearchQueryChange = { query = it },
            )
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-port")
    fun `search field keeps focus while the legislation list filters`() {
        composeRule.setContent { Subject() }

        // The field is hidden on the votes tab, where it would be a no-op.
        composeRule.onNodeWithText(SPONSORED_TAB, substring = true).performClick()
        // Switching tabs parks the pinned tab row at the top of the list, so the
        // search field above it starts off-screen; scroll it back into view.
        composeRule.onNode(profileList).performScrollToKey("search")

        val field = composeRule.onNodeWithText(SEARCH_PLACEHOLDER)
        field.performClick()
        field.assertIsFocused()

        field.performTextInput("S")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("S").assertIsFocused()
    }

    private companion object {
        const val SPONSORED_TAB = "Sponsored ("
        const val SEARCH_PLACEHOLDER = "Search bills by topic or keyword"
    }
}
