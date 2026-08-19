package com.informedcitizen.ui.reps

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun RepsTab(
    onMemberClick: (String) -> Unit,
    onSettingsClick: () -> Unit,  // accepted for parity, currently unused (Settings is reachable from Bills tab)
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: RepsListViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPicker by remember { mutableStateOf(false) }
    val effectivePicker = showPicker || state == RepsListUiState.NoLocation
    if (effectivePicker) {
        // The picker is a form, not a scroll container that wants to bleed
        // under the bars, so the shell's insets stay plain layout padding here.
        LocationPickerScreen(
            onSaved = { showPicker = false },
            modifier = modifier.padding(contentPadding),
        )
    } else {
        RepsListScreen(
            onMemberClick = onMemberClick,
            onChangeLocation = { showPicker = true },
            modifier = modifier,
            contentPadding = contentPadding,
        )
    }
}
