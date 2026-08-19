package com.informedcitizen.ui.calendar

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.informedcitizen.pipeline.model.ChamberCalendar
import com.informedcitizen.pipeline.model.SessionCalendar
import com.informedcitizen.pipeline.model.SessionCalendarSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * The session calendar applied its whole window-inset [PaddingValues] outside
 * the scroll container, which reserved the space but froze it: the calendar
 * grid could never travel under the gesture bar and the screen read as
 * letterboxed.
 *
 * The insets are now split — top outside the scroll, bottom and horizontal as
 * the scroll's *inner* padding. These tests assert the resulting geometry
 * rather than which modifier was used.
 *
 * The mdpi qualifier makes one pixel one dp, so the constants below read
 * directly as dp in the assertions.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-mdpi")
class SessionCalendarInsetsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private companion object {
        const val VIEWPORT_HEIGHT = 400
        const val TOP_INSET = 24
        /** The gesture-bar edge. */
        const val BOTTOM_INSET = 48
        /** A landscape display cutout, which sits on the horizontal edge. */
        const val START_INSET = 90
        /** The screen's own fixed gutter, which the insets add to. */
        const val GUTTER = 16

        val TODAY: LocalDate = LocalDate.of(2026, 3, 10)
        const val SOURCE_FOOTER =
            "Calendar published by the Office of the House Majority Leader and the U.S. Senate."
    }

    private fun calendar() = SessionCalendar(
        generatedAt = "2026-03-01T00:00:00Z",
        source = SessionCalendarSource(
            house = "https://example.invalid/house",
            senate = "https://example.invalid/senate",
        ),
        chambers = mapOf(
            "house" to ChamberCalendar(
                sessionDays = (1..20).map { TODAY.plusDays(it.toLong()).toString() },
            ),
            "senate" to ChamberCalendar(
                sessionDays = (1..20).map { TODAY.plusDays(it.toLong()).toString() },
            ),
        ),
    )

    // A viewport smaller than the calendar, so scrolling is genuinely required
    // and the inset geometry is observable.
    private fun setContent() {
        composeRule.setContent {
            Box(modifier = Modifier.width(360.dp).height(VIEWPORT_HEIGHT.dp)) {
                SessionCalendarContent(
                    state = SessionCalendarUiState.Success(calendar = calendar()),
                    innerPadding = PaddingValues(
                        start = START_INSET.dp,
                        top = TOP_INSET.dp,
                        bottom = BOTTOM_INSET.dp,
                    ),
                    onRetry = {},
                    today = TODAY,
                    onOpenSource = {},
                )
            }
        }
        composeRule.waitForIdle()
    }

    private fun scroller() =
        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy))

    @Test
    fun `the scroll container reaches the window edge instead of being letterboxed`() {
        setContent()

        val rootBottom = composeRule.onRoot().fetchSemanticsNode().boundsInRoot.bottom
        val scrollerBottom = scroller().fetchSemanticsNode().boundsInRoot.bottom

        assertTrue(
            "the scroll container stops at $scrollerBottom instead of reaching the window " +
                "bottom at $rootBottom, so the ${BOTTOM_INSET}dp gesture-bar inset is a dead band",
            scrollerBottom >= rootBottom - 1,
        )
    }

    @Test
    fun `the top inset stays outside the scroll container`() {
        setContent()

        assertEquals(
            TOP_INSET.toFloat(),
            scroller().fetchSemanticsNode().boundsInRoot.top,
            1f,
        )
    }

    @Test
    fun `the calendar comes to rest above the gesture bar`() {
        setContent()

        val rootBottom = composeRule.onRoot().fetchSemanticsNode().boundsInRoot.bottom
        scroller().performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 1_000_000f) }
        composeRule.waitForIdle()

        val footerBottom = composeRule.onNodeWithText(SOURCE_FOOTER)
            .fetchSemanticsNode().boundsInRoot.bottom

        assertTrue(
            "at rest the source footer ends at $footerBottom, inside the ${BOTTOM_INSET}dp " +
                "gesture-bar inset below $rootBottom",
            footerBottom <= rootBottom - BOTTOM_INSET + 1,
        )
    }

    @Test
    fun `content clears a landscape display cutout on the leading edge`() {
        setContent()
        // The footer sits below this deliberately short viewport, so it has no
        // laid-out bounds until it is scrolled into view.
        scroller().performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 1_000_000f) }
        composeRule.waitForIdle()

        val footerLeft = composeRule.onNodeWithText(SOURCE_FOOTER)
            .fetchSemanticsNode().boundsInRoot.left

        // The cutout adds to the screen's own gutter rather than replacing it,
        // so a flat `start = 16.dp` here would leave the camera clipping text.
        assertTrue(
            "content starts at $footerLeft, short of the ${START_INSET}dp display cutout " +
                "plus the ${GUTTER}dp gutter",
            footerLeft >= START_INSET + GUTTER - 1,
        )
    }
}
