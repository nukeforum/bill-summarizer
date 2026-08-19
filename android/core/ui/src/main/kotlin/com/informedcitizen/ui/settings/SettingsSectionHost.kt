package com.informedcitizen.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection

@Composable
fun SettingsSectionHost(
    sections: Set<SettingsSection>,
    innerPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val sorted = sections.sortedBy { it.order }
    val layoutDirection = LocalLayoutDirection.current
    // The top inset is layout padding so the scroll gesture region starts below
    // the top app bar; the bottom and horizontal insets are the scroll
    // container's *inner* padding so settings rows pass under the gesture bar
    // (and clear of a landscape display cutout) instead of being letterboxed by
    // a reserved band that never scrolls.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = innerPadding.calculateTopPadding())
            .verticalScroll(rememberScrollState())
            .padding(
                start = innerPadding.calculateStartPadding(layoutDirection),
                end = innerPadding.calculateEndPadding(layoutDirection),
                bottom = innerPadding.calculateBottomPadding(),
            ),
    ) {
        sorted.forEach { section -> section.Content() }
    }
}
