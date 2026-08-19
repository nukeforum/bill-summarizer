package com.informedcitizen.ui.reps

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Short-window (landscape phone, split screen, desktop windowing) regression
 * cover for [MemberDetailContent].
 *
 * The profile card — the tallest header in the app — plus the search field plus
 * the tab row used to sit in a non-scrolling `Column` above a `LazyColumn` that
 * was handed whatever height was left. In a short window that is nothing: the
 * voting record and both legislation tabs collapsed to zero height, and with no
 * scrolling surface a citizen who rotated the phone lost their representative's
 * record entirely. These tests fail against that layout and pass with the whole
 * profile hoisted into one `LazyColumn`.
 *
 * The window is not tall enough to show the card *and* the rows at once, so the
 * contract asserted here is reachability by scrolling.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class MemberDetailShortWindowTest {

    @get:Rule
    val composeRule = createComposeRule()

    /** What the Scaffold's TopAppBar and the system bars leave for the body. */
    private val realisticInsets = PaddingValues(top = 88.dp, bottom = 80.dp)

    /** The one vertically scrolling container — the profile list itself. */
    private val profileList =
        SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

    @Composable
    private fun Subject(fontScale: Float = 1f) {
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(density.density, fontScale),
        ) {
            MaterialTheme {
                MemberDetailContent(
                    state = loadedMemberDetailState(),
                    innerPadding = realisticInsets,
                    onLegislationClick = {},
                    onCallPhone = {},
                    onOpenUrl = {},
                )
            }
        }
    }

    /**
     * The profile is one scrolling surface: scrolling to the end of the record
     * brings [text] into view *and* carries the profile card off the top. The
     * card being pinned instead is exactly the defect — it left the record
     * squeezed into whatever pixels the card and tab row did not take.
     */
    private fun assertRecordScrollsOverTheCard(text: String) {
        composeRule.onNode(profileList).performScrollToNode(hasText(text))
        composeRule.onNodeWithText(text).assertIsDisplayed()
        composeRule.onNodeWithText(MEMBER_NAME).assertIsNotDisplayed()
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land")
    fun `landscape phone can reach the whole voting record`() {
        composeRule.setContent { Subject() }

        assertRecordScrollsOverTheCard(LAST_VOTE_TITLE)
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land")
    fun `landscape phone can reach the whole sponsored legislation tab`() {
        composeRule.setContent { Subject() }

        composeRule.onNodeWithText(SPONSORED_TAB, substring = true).performClick()

        assertRecordScrollsOverTheCard(LAST_SPONSORED_TITLE)
    }

    /**
     * The largest accessibility font scale grows the profile card and every
     * header row at once, so it is where a fixed-height header starves the
     * record soonest.
     */
    @Test
    @Config(qualifiers = "w891dp-h411dp-land")
    fun `landscape phone at the largest font scale can reach the whole voting record`() {
        composeRule.setContent { Subject(fontScale = LARGEST_FONT_SCALE) }

        assertRecordScrollsOverTheCard(LAST_VOTE_TITLE)
    }

    /** The tab row is pinned, so the tab switch survives scrolling the record. */
    @Test
    @Config(qualifiers = "w891dp-h411dp-land")
    fun `landscape phone keeps the tab row pinned while the record scrolls`() {
        composeRule.setContent { Subject() }

        composeRule.onNode(profileList).performScrollToNode(hasText(LAST_VOTE_TITLE))

        composeRule.onNodeWithText(MEMBER_NAME).assertIsNotDisplayed()
        composeRule.onNodeWithText(SPONSORED_TAB, substring = true).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-port")
    fun `portrait phone still shows the card and the record without scrolling`() {
        composeRule.setContent { Subject() }

        composeRule.onNodeWithText(MEMBER_NAME).assertIsDisplayed()
        composeRule.onNodeWithText(FIRST_VOTE_TITLE).assertIsDisplayed()
    }

    private companion object {
        const val MEMBER_NAME = "Maria Cantwell"
        const val SPONSORED_TAB = "Sponsored ("
        const val FIRST_VOTE_TITLE = "Recorded vote 1"
        val LAST_VOTE_TITLE = "Recorded vote $RECORD_DEPTH"
        val LAST_SPONSORED_TITLE = "Sponsored bill $RECORD_DEPTH"

        /** Android's largest accessibility font scale (200%). */
        const val LARGEST_FONT_SCALE = 2f
    }
}
