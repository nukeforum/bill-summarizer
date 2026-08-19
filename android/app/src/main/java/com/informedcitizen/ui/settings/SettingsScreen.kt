package com.informedcitizen.ui.settings

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onCalendarClick: () -> Unit = {},
    onDataSourcesClick: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val navigation = remember(onCalendarClick, onDataSourcesClick) {
        SettingsNavigation(
            onOpenCalendar = onCalendarClick,
            onOpenDataSources = onDataSourcesClick,
        )
    }
    Scaffold(
        modifier = modifier,
        // safeDrawing rather than the systemBars-plus-cutout default: it also
        // carries the IME, which an edge-to-edge window has to account for
        // itself now that adjustResize is inert (see CongressShell), and it
        // states the intent rather than inheriting whichever edges the Material
        // default happens to cover.
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        CompositionLocalProvider(LocalSettingsNavigation provides navigation) {
            SettingsSectionHost(
                sections = viewModel.sections,
                innerPadding = innerPadding,
            )
        }
    }
}
