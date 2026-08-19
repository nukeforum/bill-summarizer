package com.informedcitizen.ui.reps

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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The location picker is the other half of the reps tab inside
 * [com.informedcitizen.ui.shell.CongressShell], so its window insets arrive as
 * the shell Scaffold's content padding. They used to be pre-applied by the tab
 * as plain layout padding outside the picker's scroll container, which
 * reserved the space but froze it: the form could never travel under the
 * navigation bar, and the horizontal inset never reached the fields at all.
 *
 * The insets are now split the same way as [RepsListContent] — top outside the
 * scroll, bottom and horizontal as the scroll's *inner* padding, added to the
 * screen's own gutter. These tests assert the resulting geometry rather than
 * which modifier was used.
 *
 * The mdpi qualifier makes one pixel one dp, so the constants below read
 * directly as dp in the assertions.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-mdpi")
class LocationPickerInsetsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private companion object {
        const val VIEWPORT_HEIGHT = 300
        const val TOP_INSET = 24
        /** The navigation-bar edge the shell hands down. */
        const val BOTTOM_INSET = 48
        /** A landscape display cutout, which sits on the horizontal edge. */
        const val START_INSET = 90
        /** The screen's own fixed gutter, which the insets add to. */
        const val GUTTER = 16
    }

    // A viewport smaller than the form, so scrolling is genuinely required and
    // the inset geometry is observable. Lookup mode keeps the district grid —
    // a scroll container of its own — out of the tree.
    private fun setContent() {
        composeRule.setContent {
            Box(modifier = Modifier.width(360.dp).height(VIEWPORT_HEIGHT.dp)) {
                LocationPickerContent(
                    state = LocationPickerUiState(mode = LocationPickerMode.Lookup),
                    onSelectState = {},
                    onSelectMode = {},
                    onSelectDistrict = {},
                    onZipChanged = {},
                    onLookupZip = {},
                    onOpenHouseGov = {},
                    onSave = {},
                    onConfirmZipSave = {},
                    onDismissZipConfirm = {},
                    contentPadding = PaddingValues(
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

    @Test
    fun `the scroll container reaches the window edge instead of being letterboxed`() {
        setContent()

        val rootBottom = composeRule.onRoot().fetchSemanticsNode().boundsInRoot.bottom
        val scrollerBottom = scroller().fetchSemanticsNode().boundsInRoot.bottom

        assertTrue(
            "the scroll container stops at $scrollerBottom instead of reaching the window " +
                "bottom at $rootBottom, so the ${BOTTOM_INSET}dp navigation-bar inset is a dead band",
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
    fun `the form comes to rest above the navigation bar`() {
        setContent()

        val rootBottom = composeRule.onRoot().fetchSemanticsNode().boundsInRoot.bottom
        scroller().performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 1_000_000f) }
        composeRule.waitForIdle()

        val saveBottom = composeRule.onNodeWithText("Save")
            .fetchSemanticsNode().boundsInRoot.bottom

        assertTrue(
            "at rest Save ends at $saveBottom, inside the ${BOTTOM_INSET}dp navigation-bar " +
                "inset below $rootBottom",
            saveBottom <= rootBottom - BOTTOM_INSET + 1,
        )
    }

    @Test
    fun `content clears a landscape display cutout on the leading edge`() {
        setContent()

        val headingLeft = composeRule.onNodeWithText("Where do you live?")
            .fetchSemanticsNode().boundsInRoot.left

        // The cutout adds to the screen's own gutter rather than replacing it,
        // so a flat `start = 16.dp` here would leave the camera clipping text.
        assertTrue(
            "the heading starts at $headingLeft, short of the ${START_INSET}dp display " +
                "cutout plus the ${GUTTER}dp gutter",
            headingLeft >= START_INSET + GUTTER - 1,
        )
    }
}
