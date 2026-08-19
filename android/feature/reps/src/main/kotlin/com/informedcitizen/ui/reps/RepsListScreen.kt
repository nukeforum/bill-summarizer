package com.informedcitizen.ui.reps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.informedcitizen.ui.components.MemberCard
import com.informedcitizen.ui.util.dialPhone
import com.informedcitizen.ui.util.openInCustomTab

@Composable
fun RepsListScreen(
    onMemberClick: (String) -> Unit,
    onChangeLocation: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: RepsListViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    RepsListContent(
        state = state,
        modifier = modifier,
        contentPadding = contentPadding,
        onMemberClick = onMemberClick,
        onChangeLocation = onChangeLocation,
        onDeleteSavedReps = viewModel::deleteSavedReps,
        onCallPhone = { phone -> dialPhone(context, phone) },
        onOpenUrl = { url -> openInCustomTab(context, url) },
    )
}

@Composable
internal fun RepsListContent(
    state: RepsListUiState,
    onMemberClick: (String) -> Unit,
    onChangeLocation: () -> Unit,
    onDeleteSavedReps: () -> Unit,
    onCallPhone: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val scroll = rememberScrollState()
    var showHelp by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val layoutDirection = LocalLayoutDirection.current

    // Only the top inset is layout padding; the bottom one is folded into the
    // scroll container's inner padding so the list bleeds under the navigation
    // bar while scrolling and still comes to rest clear of it.
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = contentPadding.calculateTopPadding())
            .verticalScroll(scroll)
            .padding(
                start = 16.dp + contentPadding.calculateStartPadding(layoutDirection),
                end = 16.dp + contentPadding.calculateEndPadding(layoutDirection),
                top = 16.dp,
                bottom = 16.dp + contentPadding.calculateBottomPadding(),
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                modifier = Modifier.weight(1f),
                text = "Your representatives",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Start,
            )

            IconButton(onClick = { showHelp = true }) {
                Icon(
                    Icons.AutoMirrored.Filled.HelpOutline,
                    contentDescription = "Contact options help",
                )
            }

            if (state is RepsListUiState.Loaded) {
                IconButton(onClick = { showDeleteConfirm = true }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete saved representatives")
                }
            }
        }

        when (state) {
            RepsListUiState.Loading -> CircularProgressIndicator()
            RepsListUiState.NoLocation ->
                Text("Set your location to see your representatives.")

            RepsListUiState.StaleSavedReps -> {
                Text(
                    "Your saved representatives aren't in the current Congress.",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    "This usually means a new election cycle or redistricting. Pick again to refresh them.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = onChangeLocation) { Text("Update my location") }
            }

            is RepsListUiState.Loaded -> {
                Text(
                    "Senators",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (state.senators.isEmpty()) {
                    Text(
                        "Your senators' data can't be located",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    state.senators.forEach { m ->
                        MemberCard(
                            member = m,
                            onClick = { onMemberClick(m.bioguideId) },
                            onCallPhone = onCallPhone,
                            onOpenContactForm = onOpenUrl,
                            onOpenWebsite = onOpenUrl,
                            onOpenSocial = onOpenUrl,
                            upForElection = state.ballotBadges[m.bioguideId],
                        )
                    }
                }

                Text(
                    "House Representatives",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (state.house.isEmpty()) {
                    Text(
                        "Your House representatives' data can't be located",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    state.house.forEach { m ->
                        MemberCard(
                            member = m,
                            onClick = { onMemberClick(m.bioguideId) },
                            onCallPhone = onCallPhone,
                            onOpenContactForm = onOpenUrl,
                            onOpenWebsite = onOpenUrl,
                            onOpenSocial = onOpenUrl,
                            upForElection = state.ballotBadges[m.bioguideId],
                        )
                    }
                }
            }

            is RepsListUiState.Error ->
                Text("Couldn't load: ${state.message}", color = MaterialTheme.colorScheme.error)
        }

        if (showHelp) {
            ContactHelpDialog(onDismiss = { showHelp = false })
        }

        if (showDeleteConfirm) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                title = { Text("Remove saved representatives?") },
                text = {
                    Text(
                        "This clears the representatives saved to this device. " +
                            "You can add them again by setting your location.",
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showDeleteConfirm = false
                            onDeleteSavedReps()
                        },
                    ) { Text("Remove") }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
                },
            )
        }
    }
}
