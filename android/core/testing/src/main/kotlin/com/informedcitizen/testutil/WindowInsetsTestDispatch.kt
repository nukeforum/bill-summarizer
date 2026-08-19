package com.informedcitizen.testutil

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * Builds a [WindowInsetsCompat] describing a window whose edges are occupied by
 * the given decorations. All values are **pixels**; under Robolectric's default
 * mdpi qualifier one pixel is one dp.
 *
 * [cutoutLeft] / [cutoutRight] model the landscape case that motivated this
 * helper: a display cutout on the long edge, outside `WindowInsets.systemBars`,
 * which only `safeDrawing` accounts for.
 */
fun simulatedWindowInsets(
    statusBar: Int = 0,
    navigationBar: Int = 0,
    ime: Int = 0,
    cutoutLeft: Int = 0,
    cutoutRight: Int = 0,
): WindowInsetsCompat = WindowInsetsCompat.Builder()
    .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, statusBar, 0, 0))
    .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, navigationBar))
    .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, ime))
    .setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.of(cutoutLeft, 0, cutoutRight, 0))
    .build()

/**
 * Delivers [insets] to every view under this activity's decor view.
 *
 * Compose reads window insets through a listener registered on its own
 * `AndroidComposeView`, and Robolectric's decor view swallows a top-level
 * dispatch instead of forwarding it down, so the walk is deliberate: dispatch
 * to each view individually and the composition sees the insets.
 *
 * Must be called on the UI thread (e.g. inside `ComposeTestRule.runOnUiThread`).
 */
fun Activity.dispatchWindowInsetsForTest(insets: WindowInsetsCompat) {
    fun walk(view: View) {
        ViewCompat.dispatchApplyWindowInsets(view, insets)
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) walk(view.getChildAt(i))
        }
    }
    walk(window.decorView)
}
