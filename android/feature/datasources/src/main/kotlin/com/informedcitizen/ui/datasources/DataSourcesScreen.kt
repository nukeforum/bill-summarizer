package com.informedcitizen.ui.datasources

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.informedcitizen.data.byok.BYOK_BILLS_COVERAGE_STATEMENT
import com.informedcitizen.ui.util.openInCustomTab

/**
 * Where users plug in their own Congress.gov API key so the app
 * fetches data directly from the source instead of (only) the
 * project's published JSON. See TODO "BYOK".
 */
const val API_KEY_GUIDE_URL: String =
    "https://github.com/nukeforum/bill-summarizer/blob/main/pipeline/docs/api-keys.md"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataSourcesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: DataSourcesViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    DataSourcesScaffold(
        state = state,
        onBack = onBack,
        modifier = modifier,
        onKeyInputChange = viewModel::onKeyInputChange,
        onSaveKey = viewModel::onSaveKey,
        onClearKey = viewModel::onClearKey,
        onFetchNow = viewModel::onFetchNow,
        onOpenGuide = { openInCustomTab(context, API_KEY_GUIDE_URL) },
    )
}

/**
 * Hosts the [Scaffold] and the scrollable key-entry form. Split out from
 * [DataSourcesScreen] so the window-inset behaviour is renderable — and
 * testable — without a Hilt [DataSourcesViewModel].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DataSourcesScaffold(
    state: DataSourcesUiState,
    onBack: () -> Unit,
    onKeyInputChange: (String) -> Unit,
    onSaveKey: () -> Unit,
    onClearKey: () -> Unit,
    onFetchNow: () -> Unit,
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        // The Scaffold default covers the system bars and the display cutout
        // but not the IME, and the IME is what matters here: enableEdgeToEdge()
        // clears decorFitsSystemWindows, so the manifest's adjustResize is
        // inert and nothing else would lift the "Verify and save" button --
        // which sits *below* the API-key field -- clear of the keyboard.
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Data sources") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        DataSourcesContent(
            state = state,
            innerPadding = innerPadding,
            onKeyInputChange = onKeyInputChange,
            onSaveKey = onSaveKey,
            onClearKey = onClearKey,
            onFetchNow = onFetchNow,
            onOpenGuide = onOpenGuide,
        )
    }
}

@Composable
private fun DataSourcesContent(
    state: DataSourcesUiState,
    innerPadding: PaddingValues,
    onKeyInputChange: (String) -> Unit,
    onSaveKey: () -> Unit,
    onClearKey: () -> Unit,
    onFetchNow: () -> Unit,
    onOpenGuide: () -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    // Top inset as layout padding (the scroll gesture region starts below the
    // app bar); bottom and horizontal insets as the scroll container's inner
    // padding, so the form bleeds under the gesture bar while scrolling and the
    // keyboard inset becomes scrollable headroom rather than a dead band.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = innerPadding.calculateTopPadding())
            .verticalScroll(rememberScrollState())
            .padding(
                start = 16.dp + innerPadding.calculateStartPadding(layoutDirection),
                end = 16.dp + innerPadding.calculateEndPadding(layoutDirection),
                top = 8.dp,
                bottom = 8.dp + innerPadding.calculateBottomPadding(),
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "By default this app reads data the project publishes for everyone. " +
                "With your own free Congress.gov API key, the app fetches bills, " +
                "representatives, and the session calendar directly from the source " +
                "on your schedule.",
            style = MaterialTheme.typography.bodyMedium,
        )

        TextButton(onClick = onOpenGuide) {
            Text("How to get an API key")
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                modifier = Modifier.width(16.dp),
            )
        }

        when (state.keyState) {
            KeyUiState.Stored -> StoredKeyBlock(onClearKey)
            else -> KeyEntryBlock(state, onKeyInputChange, onSaveKey)
        }

        if (state.keyState == KeyUiState.Stored) {
            HorizontalDivider()
            FetchBlock(state, onFetchNow)
        }
    }
}

@Composable
private fun StoredKeyBlock(onClearKey: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "Congress.gov key saved ✓",
            style = MaterialTheme.typography.bodyLarge,
        )
        OutlinedButton(onClick = onClearKey) { Text("Remove key") }
    }
}

@Composable
private fun KeyEntryBlock(
    state: DataSourcesUiState,
    onKeyInputChange: (String) -> Unit,
    onSaveKey: () -> Unit,
) {
    OutlinedTextField(
        value = state.keyInput,
        onValueChange = onKeyInputChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Congress.gov API key") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        isError = state.keyState is KeyUiState.Rejected,
        supportingText = {
            when (val keyState = state.keyState) {
                is KeyUiState.Rejected -> Text(keyState.message)
                is KeyUiState.Unreachable -> Text(keyState.message)
                else -> Text("Verified with a test request before saving; stored encrypted on this device.")
            }
        },
    )
    Button(
        onClick = onSaveKey,
        enabled = state.keyInput.isNotBlank() && state.keyState != KeyUiState.Checking,
    ) {
        if (state.keyState == KeyUiState.Checking) {
            CircularProgressIndicator(modifier = Modifier.width(16.dp))
            Spacer(Modifier.width(8.dp))
            Text("Checking…")
        } else {
            Text("Verify and save")
        }
    }
}

@Composable
private fun FetchBlock(
    state: DataSourcesUiState,
    onFetchNow: () -> Unit,
) {
    Text("Your data", style = MaterialTheme.typography.titleMedium)
    for (artifact in state.artifacts) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(artifact.label, style = MaterialTheme.typography.bodyMedium)
            Text(
                artifact.lastSuccessText ?: "never fetched",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Button(onClick = onFetchNow, enabled = !state.fetching) {
        if (state.fetching) {
            CircularProgressIndicator(modifier = Modifier.width(16.dp))
            Spacer(Modifier.width(8.dp))
            Text("Fetching…")
        } else {
            Text("Fetch now")
        }
    }
    state.fetchMessage?.let {
        Text(it, style = MaterialTheme.typography.bodySmall)
    }
    Text(
        BYOK_BILLS_COVERAGE_STATEMENT,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        "Background refresh runs daily for bills and weekly for representatives " +
            "and the calendar, on Wi-Fi or mobile data. Historical bill archives " +
            "are not fetched on-device.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
