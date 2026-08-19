package com.informedcitizen.theme

import android.content.Context
import android.util.TypedValue
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.informedcitizen.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The platform theme parents `android:Theme.Material.Light.NoActionBar`
 * unconditionally, so every frame where the platform window shows through
 * rather than Compose — configuration change, activity recreate, the
 * window-reveal frames of a predictive-back gesture — used to flash light on a
 * dark device.
 *
 * There is no AppCompat or Material-Components dependency in this app to
 * supply a DayNight parent, so the fix is the one attribute that is actually
 * visible in those frames: `android:windowBackground`, pointed at a colour
 * resource that resolves through `values-night`.
 *
 * Note what this does *not* cover: the resource qualifier tracks the *system*
 * dark mode, so a user who forces dark in-app via [ThemePreference] while the
 * OS is light still sees a light window behind Compose for those few frames.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class WindowBackgroundNightTest {

    private fun context(): Context = ApplicationProvider.getApplicationContext()

    private fun themeWindowBackground(context: Context): Int {
        val typed = TypedValue()
        val theme = context.resources.newTheme()
        theme.applyStyle(R.style.Theme_InformedCitizen, true)
        assertTrue(
            "Theme.InformedCitizen does not resolve android:windowBackground at all",
            theme.resolveAttribute(android.R.attr.windowBackground, typed, true),
        )
        return typed.resourceId
    }

    @Test
    @Config(qualifiers = "notnight")
    fun `the app theme paints an explicit window background`() {
        // Without this the window falls back to the light Material parent's
        // background, which is what produced the flash.
        assertEquals(R.color.window_background, themeWindowBackground(context()))
    }

    @Test
    fun `the window background is darker in night mode than in day mode`() {
        RuntimeEnvironment.setQualifiers("notnight")
        val day = ContextCompat.getColor(context(), R.color.window_background)

        RuntimeEnvironment.setQualifiers("night")
        val night = ContextCompat.getColor(context(), R.color.window_background)

        assertNotEquals(
            "window_background resolves identically in day and night, so the platform " +
                "window still flashes light on a dark device",
            day,
            night,
        )
        assertTrue(
            "the night window background (${Integer.toHexString(night)}) is not darker than " +
                "the day one (${Integer.toHexString(day)})",
            luminance(night) < luminance(day),
        )
    }

    private fun luminance(color: Int): Int {
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        return (r * 299 + g * 587 + b * 114) / 1000
    }
}
