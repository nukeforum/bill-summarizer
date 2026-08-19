package com.informedcitizen.ui.billslist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.informedcitizen.data.ai.BillTopic
import com.informedcitizen.pipeline.model.Bill
import com.informedcitizen.ui.components.BillSearchField
import java.time.Instant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillsListScreen(
    onBillClick: (Bill) -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
    onCalendarClick: () -> Unit = {},
    viewModel: BillsListViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val pagedBills = viewModel.pagedBills.collectAsLazyPagingItems()

    Scaffold(
        modifier = modifier,
        // Hosted inside CongressShell.Scaffold which already consumes system bar insets.
        // Without these zero-overrides, the nested Scaffold + TopAppBar reserve status-bar
        // inset again, leaving a tall dead band above the title.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Recently Voted On") },
                actions = {
                    IconButton(onClick = onSettingsClick) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                    }
                },
                windowInsets = WindowInsets(0, 0, 0, 0),
            )
        },
    ) { innerPadding ->
        BillsListContent(
            state = uiState,
            bills = pagedBills,
            searchQuery = searchQuery,
            innerPadding = innerPadding,
            onFilterChange = viewModel::setFilter,
            onRefresh = viewModel::refresh,
            onBillClick = onBillClick,
            onCalendarClick = onCalendarClick,
            onTopicSelected = viewModel::selectTopic,
            onResummarize = viewModel::resummarize,
            onSearchQueryChange = viewModel::setSearchQuery,
            onPolicyAreaSelected = viewModel::selectPolicyArea,
            onSubjectSelected = viewModel::selectSubject,
            onStatusSelected = viewModel::setStatusFilter,
        )
    }
}

/**
 * The bills-list body.
 *
 * Everything on this screen — the session line, freshness line, search field
 * and every facet-chip row — is emitted as the *header item* of the list's own
 * `LazyColumn`, so the whole screen scrolls as one surface. The chrome used to
 * sit in a non-scrolling [Column] above a `fillMaxSize()` list body, which
 * starved the list to zero height in a short window (landscape phone, split
 * screen, desktop windowing): at 891x411 with realistic system-bar insets the
 * 384 px of chrome consumed the whole window, the list measured 0 px, and the
 * lifecycle-status row was pushed off-screen with nothing scrollable to bring
 * either back.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BillsListContent(
    state: BillsListUiState,
    bills: LazyPagingItems<Bill>,
    innerPadding: PaddingValues,
    onFilterChange: (BillsListFilter) -> Unit,
    onRefresh: () -> Unit,
    onBillClick: (Bill) -> Unit,
    onCalendarClick: () -> Unit,
    onTopicSelected: (BillTopic?) -> Unit = {},
    onResummarize: (String) -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    onPolicyAreaSelected: (String?) -> Unit = {},
    onSubjectSelected: (String?) -> Unit = {},
    onStatusSelected: (BillStatusFilter) -> Unit = {},
    searchQuery: String = (state as? BillsListUiState.Success)?.searchQuery.orEmpty(),
) {
    val topPadding = innerPadding.calculateTopPadding()
    when (state) {
        BillsListUiState.Loading -> PreSuccessBody(topPadding, onFilterChange) {
            CenteredMessage("Loading bills…", modifier = Modifier.fillMaxSize(), showSpinner = true)
        }
        is BillsListUiState.Error -> PreSuccessBody(topPadding, onFilterChange) {
            CenteredMessage("Couldn't load bills:\n${state.message}", modifier = Modifier.fillMaxSize())
        }
        is BillsListUiState.Success -> {
            // With a free-text query active the result set is small and wants
            // relevance ordering, so render the in-memory ranked list
            // (state.bills, sorted by searchRelevance) instead of the
            // latest-action-date-ordered paged stream, which cannot be
            // globally reordered across page boundaries.
            val ranked = state.searchQuery.isNotBlank()
            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                // Refresh both channels: the paged stream repopulates the list
                // body while viewModel.refresh() re-pulls the session line and
                // the in-memory chrome path (policy areas, freshness).
                onRefresh = {
                    bills.refresh()
                    onRefresh()
                },
                modifier = Modifier.fillMaxSize().padding(top = topPadding),
            ) {
                // One list for the whole screen — chrome and bill rows alike.
                // A single `LazyColumn` call site rather than one per body is
                // load-bearing: `ranked` flips on the first keystroke in the
                // search field, and two call sites would make that a swap
                // between two different lists, tearing down the chrome — and
                // the focused search field with it — mid-word.
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    // Vertical only: the per-row horizontal inset lives on the
                    // bill cards so the chrome stays full-bleed (see
                    // BILL_ROW_PADDING).
                    contentPadding = PaddingValues(
                        top = 8.dp,
                        bottom = 8.dp + innerPadding.calculateBottomPadding(),
                    ),
                ) {
                    billsListChrome(
                        state = state,
                        searchQuery = searchQuery,
                        onFilterChange = onFilterChange,
                        onCalendarClick = onCalendarClick,
                        onSearchQueryChange = onSearchQueryChange,
                        onPolicyAreaSelected = onPolicyAreaSelected,
                        onSubjectSelected = onSubjectSelected,
                        onStatusSelected = onStatusSelected,
                        onTopicSelected = onTopicSelected,
                    )
                    val message = emptyBodyMessage(state, bills, ranked)
                    if (message != null) {
                        item(key = "body-message") {
                            CenteredMessage(
                                text = message.text,
                                modifier = Modifier.fillMaxWidth(),
                                showSpinner = message.showSpinner,
                            )
                        }
                    } else if (ranked) {
                        billsRankedItems(
                            bills = state.bills,
                            summaries = state.summaries,
                            aiTitlesEnabled = state.aiTitlesEnabled,
                            deviceCapable = state.deviceCapable,
                            onBillClick = onBillClick,
                            onResummarize = onResummarize,
                        )
                    } else {
                        billsPagedItems(
                            bills = bills,
                            summaries = state.summaries,
                            aiTitlesEnabled = state.aiTitlesEnabled,
                            deviceCapable = state.deviceCapable,
                            onBillClick = onBillClick,
                            onResummarize = onResummarize,
                        )
                    }
                }
            }
        }
    }
}

/** A placeholder rendered in place of bill rows, below the chrome. */
private data class BodyMessage(val text: String, val showSpinner: Boolean = false)

/**
 * The message that replaces the bill rows when there are none — the paging
 * refresh load state drives it on the paged path, the in-memory result set on
 * the ranked (search) path. Null once there is at least one row to show.
 */
private fun emptyBodyMessage(
    state: BillsListUiState.Success,
    bills: LazyPagingItems<Bill>,
    ranked: Boolean,
): BodyMessage? {
    val emptyMessage = when {
        state.searchQuery.isNotBlank() -> "No bills match \"${state.searchQuery.trim()}\""
        state.selectedPolicyArea != null ->
            "No bills with subject \"${state.selectedPolicyArea}\" match this filter"
        state.selectedSubject != null ->
            "No bills about \"${state.selectedSubject}\" match this filter"
        else -> "No bills match this filter"
    }
    if (ranked) return if (state.bills.isEmpty()) BodyMessage(emptyMessage) else null
    if (bills.itemCount > 0) return null
    return when (val refresh = bills.loadState.refresh) {
        is LoadState.Loading -> BodyMessage("Loading bills…", showSpinner = true)
        is LoadState.Error ->
            BodyMessage("Couldn't load bills:\n${refresh.error.localizedMessage.orEmpty()}")
        else -> BodyMessage(emptyMessage)
    }
}

/**
 * The loading and error states carry no facet chrome, so they cannot overflow a
 * short window; they keep the centred-in-the-remaining-space presentation.
 */
@Composable
private fun PreSuccessBody(
    topPadding: Dp,
    onFilterChange: (BillsListFilter) -> Unit,
    message: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().padding(top = topPadding)) {
        FilterChipsRow(selected = BillsListFilter.ALL, onFilterChange = onFilterChange)
        message()
    }
}

/**
 * Every piece of above-the-list chrome, emitted as the leading items of the
 * list itself so it scrolls with the bill rows instead of competing with them
 * for height. One item per row rather than one item for the block: in a short
 * window the chrome is taller than the viewport, and per-row items keep each
 * row independently measurable, recyclable and scrollable-to.
 *
 * Rows are full-bleed — each carries its own horizontal inset, and the chip
 * rows deliberately scroll to the window edge.
 */
private fun LazyListScope.billsListChrome(
    state: BillsListUiState.Success,
    searchQuery: String,
    onFilterChange: (BillsListFilter) -> Unit,
    onCalendarClick: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onPolicyAreaSelected: (String?) -> Unit,
    onSubjectSelected: (String?) -> Unit,
    onStatusSelected: (BillStatusFilter) -> Unit,
    onTopicSelected: (BillTopic?) -> Unit,
) {
    state.sessionStatusLine?.let { line ->
        item(key = "chrome-session") {
            SessionStatusLine(text = line, onClick = onCalendarClick)
        }
    }
    state.dataGeneratedAt?.let { generatedAt ->
        item(key = "chrome-freshness") {
            DataFreshnessLine(generatedAt = generatedAt, now = Instant.now())
        }
    }
    item(key = "chrome-search") {
        BillSearchField(
            query = searchQuery,
            onQueryChange = onSearchQueryChange,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
    item(key = "chrome-outcome-filters") {
        FilterChipsRow(selected = state.filter, onFilterChange = onFilterChange)
    }
    if (state.availablePolicyAreas.isNotEmpty()) {
        item(key = "chrome-policy-areas") {
            PolicyAreaFilterRow(
                policyAreas = state.availablePolicyAreas,
                selected = state.selectedPolicyArea,
                onPolicyAreaSelected = onPolicyAreaSelected,
            )
        }
    }
    if (state.availableSubjects.isNotEmpty()) {
        item(key = "chrome-subjects") {
            SubjectFilterRow(
                subjects = state.availableSubjects,
                selected = state.selectedSubject,
                onSubjectSelected = onSubjectSelected,
            )
        }
    }
    if (state.statusFilterAvailable) {
        item(key = "chrome-statuses") {
            StatusFilterRow(
                selected = state.selectedStatus,
                onStatusSelected = onStatusSelected,
            )
        }
    }
    if (state.aiTitlesEnabled) {
        item(key = "chrome-topics") {
            TopicFilterRow(
                selected = state.selectedTopic,
                onTopicSelected = onTopicSelected,
            )
        }
        if (state.selectedTopic != null && state.hiddenByTopicCount > 0) {
            item(key = "chrome-topic-hidden") {
                Text(
                    text = "${state.hiddenByTopicCount} bills hidden — not yet summarized",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun FilterChipsRow(
    selected: BillsListFilter,
    onFilterChange: (BillsListFilter) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BillsListFilter.entries.forEach { entry ->
            FilterChip(
                selected = entry == selected,
                onClick = { onFilterChange(entry) },
                label = { Text(entry.displayName) },
            )
        }
    }
}

/**
 * Chips over the Congress.gov policy-area taxonomy of the loaded bills —
 * topical narrowing without relying on keyword matches. Only rendered when
 * the feed carries subject data, so older manifests degrade gracefully.
 */
@Composable
private fun PolicyAreaFilterRow(
    policyAreas: List<String>,
    selected: String?,
    onPolicyAreaSelected: (String?) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterChip(
                selected = selected == null,
                onClick = { onPolicyAreaSelected(null) },
                label = { Text("All subjects") },
            )
        }
        items(items = policyAreas, key = { it }) { area ->
            FilterChip(
                selected = selected == area,
                onClick = { onPolicyAreaSelected(if (selected == area) null else area) },
                label = { Text(area) },
            )
        }
    }
}

/**
 * Chips over the finer-grained legislative subjects (#10/#28) present across the
 * loaded bills — first-class topical narrowing over the multi-value `subjects`
 * tags, distinct from the single coarse [PolicyAreaFilterRow]. Only rendered
 * once the feed carries subject terms (see
 * [BillsListUiState.Success.availableSubjects]), so older manifests degrade
 * gracefully to no row rather than an empty one.
 */
@Composable
private fun SubjectFilterRow(
    subjects: List<String>,
    selected: String?,
    onSubjectSelected: (String?) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterChip(
                selected = selected == null,
                onClick = { onSubjectSelected(null) },
                label = { Text("All topics") },
            )
        }
        items(items = subjects, key = { it }) { subject ->
            FilterChip(
                selected = selected == subject,
                onClick = { onSubjectSelected(if (selected == subject) null else subject) },
                label = { Text(subject) },
            )
        }
    }
}

/**
 * Chips over the #39 pre-floor lifecycle statuses (introduced / in committee /
 * reported) — a distinct axis from the outcome chips ([FilterChipsRow]), which
 * slice terminal floor outcomes. Only rendered once the broadened bill set
 * carries lifecycle statuses (see [BillsListUiState.Success.statusFilterAvailable]),
 * so it stays invisible on today's floor-outcome-only feed.
 */
@Composable
private fun StatusFilterRow(
    selected: BillStatusFilter,
    onStatusSelected: (BillStatusFilter) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items = BillStatusFilter.entries, key = { it.name }) { entry ->
            FilterChip(
                selected = entry == selected,
                onClick = { onStatusSelected(entry) },
                label = { Text(entry.displayName) },
            )
        }
    }
}

@Composable
private fun TopicFilterRow(
    selected: BillTopic?,
    onTopicSelected: (BillTopic?) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterChip(
                selected = selected == null,
                onClick = { onTopicSelected(null) },
                label = { Text("All") },
            )
        }
        items(BillTopic.values().toList()) { topic ->
            FilterChip(
                selected = selected == topic,
                onClick = { onTopicSelected(topic) },
                label = { Text(topic.displayName) },
            )
        }
    }
}

@Composable
private fun CenteredMessage(
    text: String,
    modifier: Modifier = Modifier,
    showSpinner: Boolean = false,
) {
    Box(modifier = modifier.padding(24.dp), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (showSpinner) {
                CircularProgressIndicator()
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
