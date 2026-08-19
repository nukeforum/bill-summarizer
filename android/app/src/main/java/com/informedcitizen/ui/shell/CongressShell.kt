package com.informedcitizen.ui.shell

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

enum class ShellTab { Bills, Reps }

@Composable
fun CongressShell(
    billsContent: @Composable (PaddingValues) -> Unit,
    repsContent: @Composable (PaddingValues) -> Unit,
) {
    var selected by rememberSaveable { mutableStateOf(ShellTab.Bills) }
    Scaffold(
        // `enableEdgeToEdge()` sets decorFitsSystemWindows = false, so the
        // manifest's windowSoftInputMode="adjustResize" is inert and the window
        // no longer shrinks for the keyboard. A Scaffold that has a bottomBar
        // derives its content bottom padding from that bar's height and ignores
        // contentWindowInsets' bottom edge entirely, so safeDrawing alone would
        // never surface the IME inset here. Padding the whole shell reproduces
        // adjustResize: bar and content both come to rest above the keyboard.
        modifier = Modifier.imePadding(),
        // The default (systemBars) excludes displayCutout, which in landscape
        // sits on the long edge outside the system bars -- content laid out
        // edge-to-edge then renders under the camera.
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            NavigationBar(
                // NavigationBarDefaults.windowInsets is systemBars-only for the
                // same reason as above; in landscape the cutout can overlap the
                // leading tab.
                windowInsets = WindowInsets.safeDrawing
                    .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
            ) {
                NavigationBarItem(
                    selected = selected == ShellTab.Bills,
                    onClick = { selected = ShellTab.Bills },
                    icon = { Icon(Icons.Filled.Description, contentDescription = null) },
                    label = { Text("Bills") },
                )
                NavigationBarItem(
                    selected = selected == ShellTab.Reps,
                    onClick = { selected = ShellTab.Reps },
                    icon = { Icon(Icons.Filled.AccountBalance, contentDescription = null) },
                    label = { Text("Reps") },
                )
            }
        },
    ) { padding ->
        when (selected) {
            // The insets reach the tabs as PaddingValues rather than a
            // pre-padded Modifier so a tab can fold the bottom edge into its
            // scroll container's inner padding and let content scroll under the
            // gesture bar instead of being letterboxed by it.
            ShellTab.Bills -> billsContent(padding)
            ShellTab.Reps -> repsContent(padding)
        }
    }
}
