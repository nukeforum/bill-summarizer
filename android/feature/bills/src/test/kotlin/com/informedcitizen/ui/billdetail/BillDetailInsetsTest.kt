package com.informedcitizen.ui.billdetail

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.informedcitizen.testutil.dispatchWindowInsetsForTest
import com.informedcitizen.testutil.simulatedWindowInsets
import com.informedcitizen.ui.billslist.billFixture
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Bill detail already applied its bottom inset as the scroll container's inner
 * padding — it is the pattern the other screens were brought in line with — but
 * it kept a flat `start = 16.dp` / `end = 16.dp` gutter. In landscape the
 * display cutout sits on the horizontal edge, so a fixed gutter alone lets the
 * camera clip the leading edge of every line of the bill text: the one thing
 * this screen exists to let a citizen read.
 *
 * This pushes a real cutout inset through the view hierarchy and asserts where
 * the text lands.
 *
 * The mdpi qualifier makes one pixel one dp, so the constants below read
 * directly as dp in the assertions.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w640dp-h360dp-mdpi")
class BillDetailInsetsTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private companion object {
        const val STATUS_BAR = 24
        const val NAV_BAR = 32
        /** A landscape display cutout on the leading long edge. */
        const val CUTOUT_LEFT = 90
        /** The screen's own fixed gutter, which the cutout adds to. */
        const val GUTTER = 16
        const val SUMMARY = "A short official summary."
    }

    private fun setContent() {
        composeRule.setContent {
            BillDetailScaffold(
                uiState = BillDetailUiState.Success(
                    bill = billFixture(
                        id = "hr30-119",
                        summaryCrs = "<p>$SUMMARY</p>",
                    ),
                    votesCoverage = true,
                ),
                repVotes = RepVotesUiState.Empty,
                hasShareableBody = true,
                onBack = {},
                onSummarizeClick = {},
                onOpenFullText = {},
            )
        }
        composeRule.waitForIdle()
        composeRule.runOnUiThread {
            composeRule.activity.dispatchWindowInsetsForTest(
                simulatedWindowInsets(
                    statusBar = STATUS_BAR,
                    navigationBar = NAV_BAR,
                    cutoutLeft = CUTOUT_LEFT,
                ),
            )
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `bill text clears a landscape display cutout`() {
        setContent()

        // The summary sits below the fold in this short landscape viewport, so
        // it has no laid-out bounds until it is scrolled into view.
        val summary = composeRule.onNodeWithText(SUMMARY, substring = true)
        summary.performScrollTo()
        composeRule.waitForIdle()

        val summaryLeft = summary.fetchSemanticsNode().boundsInRoot.left

        assertTrue(
            "the summary text starts at $summaryLeft, short of the ${CUTOUT_LEFT}dp display " +
                "cutout plus the ${GUTTER}dp gutter — the camera clips the start of every line",
            summaryLeft >= CUTOUT_LEFT + GUTTER - 1,
        )
    }
}
