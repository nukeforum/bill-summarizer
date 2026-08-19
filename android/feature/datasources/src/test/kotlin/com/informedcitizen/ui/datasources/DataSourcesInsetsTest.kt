package com.informedcitizen.ui.datasources

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.informedcitizen.testutil.dispatchWindowInsetsForTest
import com.informedcitizen.testutil.simulatedWindowInsets
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The BYOK key-entry form is the screen with the most to lose from missing
 * window insets: the "Verify and save" button sits *below* the key field, so
 * the software keyboard is exactly what covers it, and `enableEdgeToEdge()`
 * has already made the manifest's `windowSoftInputMode="adjustResize"` inert.
 *
 * These tests push real [android.view.WindowInsets] through the view hierarchy
 * and assert where the controls actually land, rather than asserting that some
 * particular modifier was passed.
 *
 * The mdpi qualifier makes one pixel one dp, so the inset constants below read
 * directly as dp in the assertions.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-mdpi")
class DataSourcesInsetsTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private companion object {
        const val STATUS_BAR = 24
        const val NAV_BAR = 32
        const val IME = 280
        const val CUTOUT_LEFT = 90
    }

    private fun setContent(fontScale: Float) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = density.density, fontScale = fontScale),
            ) {
                DataSourcesScaffold(
                    state = DataSourcesUiState(keyInput = "abc123", keyState = KeyUiState.Absent),
                    onBack = {},
                    onKeyInputChange = {},
                    onSaveKey = {},
                    onClearKey = {},
                    onFetchNow = {},
                    onOpenGuide = {},
                )
            }
        }
        composeRule.waitForIdle()
    }

    private fun applyInsets(ime: Int = 0, cutoutLeft: Int = 0) {
        composeRule.runOnUiThread {
            composeRule.activity.dispatchWindowInsetsForTest(
                simulatedWindowInsets(
                    statusBar = STATUS_BAR,
                    navigationBar = NAV_BAR,
                    ime = ime,
                    cutoutLeft = cutoutLeft,
                ),
            )
        }
        composeRule.waitForIdle()
    }

    /** Drives the form's scroll container past its end, clearance included. */
    private fun scrollToEnd() {
        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy))
            .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 1_000_000f) }
        composeRule.waitForIdle()
    }

    private fun assertSaveButtonClearsKeyboard(fontScale: Float) {
        setContent(fontScale)
        applyInsets(ime = IME)
        scrollToEnd()

        val keyboardTop = composeRule.onRoot().fetchSemanticsNode().boundsInRoot.bottom - IME
        val buttonBottom = composeRule.onNodeWithText("Verify and save")
            .fetchSemanticsNode().boundsInRoot.bottom

        assertTrue(
            "at fontScale=$fontScale the \"Verify and save\" button (bottom=$buttonBottom) " +
                "is under the keyboard (top=$keyboardTop)",
            buttonBottom <= keyboardTop,
        )
    }

    @Test
    fun `verify and save stays above the keyboard`() {
        assertSaveButtonClearsKeyboard(fontScale = 1.0f)
    }

    @Test
    fun `verify and save stays above the keyboard at the largest accessibility font scale`() {
        assertSaveButtonClearsKeyboard(fontScale = 2.0f)
    }

    @Test
    fun `keyboard headroom is scrollable, not a reserved dead band`() {
        setContent(fontScale = 1.0f)
        applyInsets(ime = IME)

        // F5: the inset is the scroll container's *inner* padding, so the
        // container itself still reaches the bottom of the window and content
        // travels under the keyboard while scrolling.
        val rootBottom = composeRule.onRoot().fetchSemanticsNode().boundsInRoot.bottom
        val scrollerBottom = composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy))
            .fetchSemanticsNode().boundsInRoot.bottom

        assertTrue(
            "the scroll container stops at $scrollerBottom instead of reaching the window " +
                "bottom at $rootBottom, so the keyboard inset is letterboxing it",
            scrollerBottom >= rootBottom - 1,
        )
    }

    /**
     * Material3 1.4's own Scaffold default already covers the display cutout,
     * so this does not guard the `safeDrawing` switch — it guards the F5
     * restructuring above it. Folding the bottom inset into the scroll
     * container's inner padding means the horizontal insets have to be folded
     * in with it; a refactor that kept a flat `horizontal = 16.dp` there would
     * silently drop the cutout and let the camera clip the field. Verified:
     * doing exactly that fails this test.
     */
    @Test
    fun `form content clears a landscape display cutout`() {
        setContent(fontScale = 1.0f)
        applyInsets(cutoutLeft = CUTOUT_LEFT)

        val fieldLeft = composeRule.onNodeWithText("Congress.gov API key")
            .fetchSemanticsNode().boundsInRoot.left

        assertTrue(
            "the API key field starts at $fieldLeft, inside the ${CUTOUT_LEFT}px display cutout",
            fieldLeft >= CUTOUT_LEFT,
        )
    }
}
