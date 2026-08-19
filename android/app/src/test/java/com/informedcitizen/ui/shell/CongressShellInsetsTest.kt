package com.informedcitizen.ui.shell

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.informedcitizen.testutil.dispatchWindowInsetsForTest
import com.informedcitizen.testutil.simulatedWindowInsets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * `enableEdgeToEdge()` clears `decorFitsSystemWindows`, which is exactly the
 * condition under which the window stops resizing for the keyboard — so the
 * manifest's `windowSoftInputMode="adjustResize"` is inert and nothing lifts
 * the UI off the IME by itself.
 *
 * The shell is the hard case. A Material3 [androidx.compose.material3.Scaffold]
 * that has a `bottomBar` derives its content bottom padding from that bar's
 * height and never consults `contentWindowInsets`' bottom edge, so switching
 * to `safeDrawing` alone would not surface the IME here at all. The shell
 * therefore reproduces `adjustResize` with `Modifier.imePadding()`, and these
 * tests push a real IME inset through the view hierarchy to check that both
 * the tab bar and the tab content actually come to rest above it.
 *
 * The mdpi qualifier makes one pixel one dp, so the constants below read
 * directly as dp in the assertions.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-mdpi")
class CongressShellInsetsTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private companion object {
        const val STATUS_BAR = 24
        const val NAV_BAR = 32
        const val IME = 280
        const val BILLS_MARKER = "bills-tab-content"
    }

    private fun setContent() {
        composeRule.setContent {
            CongressShell(
                billsContent = { padding ->
                    // Fills the region the shell hands down, so this node's own
                    // bounds *are* the area the shell considers usable. The
                    // padding has to be applied here rather than assumed: the
                    // shell passes insets down as PaddingValues so a real tab
                    // can fold the bottom edge into its scroll container.
                    Text(
                        text = BILLS_MARKER,
                        modifier = Modifier.padding(padding).fillMaxSize(),
                    )
                },
                repsContent = {},
            )
        }
        composeRule.waitForIdle()
    }

    private fun applyInsets(ime: Int) {
        composeRule.runOnUiThread {
            composeRule.activity.dispatchWindowInsetsForTest(
                simulatedWindowInsets(
                    statusBar = STATUS_BAR,
                    navigationBar = NAV_BAR,
                    ime = ime,
                ),
            )
        }
        composeRule.waitForIdle()
    }

    private fun rootBottom() = composeRule.onRoot().fetchSemanticsNode().boundsInRoot.bottom

    @Test
    fun `the tab bar comes to rest above the keyboard`() {
        setContent()
        applyInsets(ime = IME)

        val keyboardTop = rootBottom() - IME
        val tabBottom = composeRule.onNodeWithText("Bills")
            .fetchSemanticsNode().boundsInRoot.bottom

        assertTrue(
            "the Bills tab ends at $tabBottom, under the keyboard starting at $keyboardTop — " +
                "adjustResize is inert under enableEdgeToEdge, so nothing lifted the shell",
            tabBottom <= keyboardTop,
        )
    }

    @Test
    fun `tab content comes to rest above the keyboard`() {
        setContent()
        applyInsets(ime = IME)

        val keyboardTop = rootBottom() - IME
        val contentBottom = composeRule.onNodeWithText(BILLS_MARKER)
            .fetchSemanticsNode().boundsInRoot.bottom

        assertTrue(
            "the tab content extends to $contentBottom, under the keyboard starting at $keyboardTop",
            contentBottom <= keyboardTop,
        )
    }

    @Test
    fun `the keyboard inset is applied exactly once`() {
        setContent()

        applyInsets(ime = 0)
        val tabBottomNoIme = composeRule.onNodeWithText("Bills")
            .fetchSemanticsNode().boundsInRoot.bottom
        // With no keyboard the tab bar rests on the navigation-bar inset.
        assertEquals(rootBottom() - NAV_BAR, tabBottomNoIme, 1f)

        applyInsets(ime = IME)
        val tabBottomWithIme = composeRule.onNodeWithText("Bills")
            .fetchSemanticsNode().boundsInRoot.bottom

        // With the keyboard up the tab bar rests exactly on its top edge: the
        // shell is lifted once by imePadding, and the navigation bar's own
        // inset is correctly excluded rather than stacked on top (the gesture
        // bar is behind the keyboard, so reserving for it again would leave a
        // visible dead band). A second, independent application of the IME
        // would put this another 280px higher still.
        assertEquals(rootBottom() - IME, tabBottomWithIme, 1f)
    }
}
