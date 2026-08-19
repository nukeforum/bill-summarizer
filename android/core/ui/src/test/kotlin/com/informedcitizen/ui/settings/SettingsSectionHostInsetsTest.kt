package com.informedcitizen.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * [SettingsSectionHost] used to apply the whole window-inset [PaddingValues]
 * outside its scroll container. That reserves the space but freezes it: the
 * scrollable region stops short of the window edge, so settings rows can never
 * travel under the gesture bar and the screen reads as letterboxed.
 *
 * The host now splits the insets — top outside the scroll, bottom and
 * horizontal as the scroll's *inner* padding — so content bleeds under the
 * bars while scrolling and still comes to rest clear of them. These tests
 * assert the resulting geometry rather than which modifier was used.
 *
 * The mdpi qualifier makes one pixel one dp, so the constants below read
 * directly as dp in the assertions.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-mdpi")
class SettingsSectionHostInsetsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private companion object {
        const val VIEWPORT_HEIGHT = 400
        const val TOP_INSET = 24
        const val BOTTOM_INSET = 48
        /** A landscape display cutout, which sits on the horizontal edge. */
        const val START_INSET = 90
        const val ROW_HEIGHT = 120
        const val ROW_COUNT = 6
    }

    private class FixedSection(override val order: Int) : SettingsSection {
        @Composable
        override fun Content() {
            Text(
                text = "Row $order",
                modifier = Modifier.fillMaxWidth().height(ROW_HEIGHT.dp),
            )
        }
    }

    // A viewport smaller than the sections it holds, so scrolling is genuinely
    // required and the inset geometry is observable.
    private fun setContent() {
        composeRule.setContent {
            Box(modifier = Modifier.width(360.dp).height(VIEWPORT_HEIGHT.dp)) {
                SettingsSectionHost(
                    sections = (0 until ROW_COUNT).map { FixedSection(it) }.toSet(),
                    innerPadding = PaddingValues(
                        start = START_INSET.dp,
                        top = TOP_INSET.dp,
                        bottom = BOTTOM_INSET.dp,
                    ),
                )
            }
        }
        composeRule.waitForIdle()
    }

    private fun scroller() =
        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy))

    private fun scrollToEnd() {
        scroller().performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 1_000_000f) }
        composeRule.waitForIdle()
    }

    @Test
    fun `the scroll container reaches the window edge instead of being letterboxed`() {
        setContent()

        val rootBottom = composeRule.onRoot().fetchSemanticsNode().boundsInRoot.bottom
        val scrollerBottom = scroller().fetchSemanticsNode().boundsInRoot.bottom

        assertTrue(
            "the scroll container stops at $scrollerBottom instead of reaching the window " +
                "bottom at $rootBottom, so the ${BOTTOM_INSET}dp inset is a dead band",
            scrollerBottom >= rootBottom - 1,
        )
    }

    @Test
    fun `the top inset stays outside the scroll container`() {
        setContent()

        // The gesture region has to start below the top app bar, so unlike the
        // bottom inset this one is layout padding, not inner padding.
        assertEquals(
            TOP_INSET.toFloat(),
            scroller().fetchSemanticsNode().boundsInRoot.top,
            1f,
        )
    }

    @Test
    fun `content scrolls under the bottom inset but comes to rest above it`() {
        setContent()

        val rootBottom = composeRule.onRoot().fetchSemanticsNode().boundsInRoot.bottom
        val lastRow = "Row ${ROW_COUNT - 1}"

        // Mid-scroll a row has to remain visible *inside* the bottom inset band
        // rather than being clipped at its top edge — that is the whole point
        // of moving the inset inside the scroll container. Row 3 straddles the
        // band at this offset, so its visible bounds reach the window bottom
        // when the inset scrolls through and stop at `rootBottom - BOTTOM_INSET`
        // when it is a reserved dead band.
        scroller().performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 40f) }
        composeRule.waitForIdle()
        val straddlingRowBottom = composeRule.onNodeWithText("Row 3")
            .fetchSemanticsNode().boundsInRoot.bottom
        assertTrue(
            "mid-scroll the lowest visible row is cut off at $straddlingRowBottom, above the " +
                "${BOTTOM_INSET}dp band ending at $rootBottom, so the inset is reserved rather " +
                "than scrolled through",
            straddlingRowBottom > rootBottom - BOTTOM_INSET + 1,
        )

        scrollToEnd()
        val lastRowBottom = composeRule.onNodeWithText(lastRow)
            .fetchSemanticsNode().boundsInRoot.bottom
        assertTrue(
            "at rest the last row ends at $lastRowBottom, inside the ${BOTTOM_INSET}dp " +
                "gesture-bar inset below $rootBottom",
            lastRowBottom <= rootBottom - BOTTOM_INSET + 1,
        )
    }

    @Test
    fun `rows clear a landscape display cutout on the leading edge`() {
        setContent()

        val rowLeft = composeRule.onNodeWithText("Row 0").fetchSemanticsNode().boundsInRoot.left

        assertTrue(
            "the row starts at $rowLeft, inside the ${START_INSET}dp display cutout",
            rowLeft >= START_INSET,
        )
    }
}
