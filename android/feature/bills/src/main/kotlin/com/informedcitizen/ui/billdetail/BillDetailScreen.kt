package com.informedcitizen.ui.billdetail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.informedcitizen.pipeline.model.Bill
import com.informedcitizen.share.LlmShareHelper
import com.informedcitizen.share.LlmTarget
import com.informedcitizen.ui.components.OutcomeChip
import com.informedcitizen.ui.util.formatBillRef
import com.informedcitizen.ui.util.formatDate
import com.informedcitizen.ui.util.openInCustomTab
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillDetailScreen(
    billId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BillDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val fullTextState by viewModel.fullTextState.collectAsStateWithLifecycle()
    val repVotes by viewModel.repVotes.collectAsStateWithLifecycle()

    LaunchedEffect(billId) { viewModel.load(billId) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showSheet by remember { mutableStateOf(false) }

    val successBill = (uiState as? BillDetailUiState.Success)?.bill
    val hasShareableBody = successBill != null &&
        (!successBill.summaryCrs.isNullOrBlank() || !successBill.textUrlHtml.isNullOrBlank())

    // Full text arrives already stripped (BillTextFetcher); the CRS summary is
    // light HTML, so plain-text-ify it before it becomes the LLM prompt body.
    fun resolveBody(useFullText: Boolean): String? = when {
        useFullText -> (fullTextState as? FullTextState.Loaded)?.text
        else -> successBill?.summaryCrs?.let(LlmShareHelper::crsSummaryToPlainText)
    }

    fun closeSheet(after: () -> Unit = {}) {
        scope.launch {
            sheetState.hide()
            showSheet = false
            viewModel.resetFullText()
            after()
        }
    }

    BillDetailScaffold(
        modifier = modifier,
        uiState = uiState,
        repVotes = repVotes,
        hasShareableBody = hasShareableBody,
        onBack = onBack,
        onSummarizeClick = { showSheet = true },
        onOpenFullText = { url -> openInCustomTab(context, url) },
    )

    if (showSheet && successBill != null) {
        SummarizeBottomSheet(
            sheetState = sheetState,
            fullTextState = fullTextState,
            hasHtmlText = !successBill.textUrlHtml.isNullOrBlank(),
            hasOfficialSummary = !successBill.summaryCrs.isNullOrBlank(),
            onDismiss = { closeSheet() },
            onIncludeFullTextChange = { include ->
                if (include) viewModel.fetchFullText() else viewModel.resetFullText()
            },
            onShareToTarget = { target, useFullText ->
                val payload = LlmShareHelper.buildPrompt(successBill, resolveBody(useFullText))
                closeSheet { LlmShareHelper.shareTo(context, target, payload) }
            },
            onShareToOther = { useFullText ->
                val payload = LlmShareHelper.buildPrompt(successBill, resolveBody(useFullText))
                closeSheet { LlmShareHelper.shareToOther(context, payload) }
            },
            // The official summary lives on the detail page behind the sheet.
            onReadOfficialSummary = { closeSheet() },
        )
    }
}

/**
 * Hosts the [Scaffold], the "Summarize with AI" FAB, and the scrollable
 * content. Split out from [BillDetailScreen] so it renders — and its FAB
 * clearance fix (issue #85) is directly testable — without a Hilt
 * [BillDetailViewModel].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BillDetailScaffold(
    uiState: BillDetailUiState,
    repVotes: RepVotesUiState,
    hasShareableBody: Boolean,
    onBack: () -> Unit,
    onSummarizeClick: () -> Unit,
    onOpenFullText: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val density = LocalDensity.current
    // Measured, not assumed: an ExtendedFloatingActionButton grows taller as
    // the system font scale grows (issue #85 was worst at the largest
    // accessibility font size), so the clearance reserved below the scrollable
    // content tracks the FAB's actual rendered height rather than a constant
    // that would under-reserve at large font scales.
    var fabHeight by remember { mutableStateOf(0.dp) }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        // safeDrawing rather than the systemBars-plus-cutout default: it also
        // carries the IME, which an edge-to-edge window has to account for
        // itself now that adjustResize is inert (see CongressShell), and it
        // states the intent rather than inheriting whichever edges the Material
        // default happens to cover.
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { DetailTopBar(state = uiState, onBack = onBack, scrollBehavior = scrollBehavior) },
        floatingActionButton = {
            if (hasShareableBody) {
                ExtendedFloatingActionButton(
                    modifier = Modifier.onSizeChanged { size ->
                        fabHeight = with(density) { size.height.toDp() }
                    },
                    text = { Text("Summarize with AI") },
                    icon = {},
                    onClick = onSummarizeClick,
                )
            }
        },
    ) { innerPadding ->
        BillDetailContent(
            state = uiState,
            innerPadding = innerPadding,
            onOpenFullText = onOpenFullText,
            repVotes = repVotes,
            // Scaffold's innerPadding accounts for the top/bottom bars only —
            // a floating action button overlaps content by design and is not
            // reflected there — so the FAB's measured height, plus a margin,
            // is reserved separately. Without this the FAB permanently
            // covers the tail of the scrollable content (issue #85).
            extraBottomPadding = if (hasShareableBody) fabHeight + FabClearance else 0.dp,
        )
    }
}

private val FabClearance = 24.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailTopBar(
    state: BillDetailUiState,
    onBack: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    val (title, subtitle) = when (state) {
        is BillDetailUiState.Success -> {
            val bill = state.bill
            formatBillRef(bill.type, bill.number) to (bill.shortTitle ?: bill.title)
        }
        else -> "Bill" to null
    }
    LargeTopAppBar(
        title = {
            Column {
                Text(text = title, style = MaterialTheme.typography.titleLarge)
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                }
            }
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                )
            }
        },
        scrollBehavior = scrollBehavior,
    )
}

@Composable
internal fun BillDetailContent(
    state: BillDetailUiState,
    innerPadding: PaddingValues,
    onOpenFullText: (String) -> Unit,
    repVotes: RepVotesUiState = RepVotesUiState.Empty,
    extraBottomPadding: Dp = 0.dp,
) {
    when (state) {
        BillDetailUiState.Loading -> CenteredMessage(
            innerPadding = innerPadding,
            text = "Loading bill…",
            showSpinner = true,
        )
        is BillDetailUiState.Error -> CenteredMessage(
            innerPadding = innerPadding,
            text = "Couldn't load bill:\n${state.message}",
        )
        is BillDetailUiState.Success -> BillDetailSuccessBody(
            bill = state.bill,
            votesCoverage = state.votesCoverage,
            repVotes = repVotes,
            innerPadding = innerPadding,
            onOpenFullText = onOpenFullText,
            extraBottomPadding = extraBottomPadding,
        )
    }
}

@Composable
private fun BillDetailSuccessBody(
    bill: Bill,
    votesCoverage: Boolean,
    repVotes: RepVotesUiState,
    innerPadding: PaddingValues,
    onOpenFullText: (String) -> Unit,
    extraBottomPadding: Dp = 0.dp,
) {
    val fullTextUrl = bill.textUrlHtml ?: bill.congressGovUrl

    // Top inset is applied as layout padding (so the verticalScroll's
    // gesture region starts below the LargeTopAppBar). The bottom inset —
    // gesture-pill area from Scaffold, plus [extraBottomPadding] reserved by
    // the caller for the floating "Summarize with AI" button (issue #85) —
    // is rolled into the inner padding so scrolling to the end leaves space
    // above the FAB instead of the FAB covering the last paragraph. The
    // horizontal insets ride along with it: in landscape they carry the
    // display cutout, and a fixed 16.dp gutter alone would let the camera
    // clip the leading edge of every line.
    val layoutDirection = LocalLayoutDirection.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = innerPadding.calculateTopPadding())
            .verticalScroll(rememberScrollState())
            .padding(
                start = 16.dp + innerPadding.calculateStartPadding(layoutDirection),
                end = 16.dp + innerPadding.calculateEndPadding(layoutDirection),
                top = 8.dp,
                bottom = 8.dp + innerPadding.calculateBottomPadding() + extraBottomPadding,
            ),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // The LargeTopAppBar subtitle is capped at two lines and collapses on
        // scroll, so long official titles (common for CRA disapproval
        // resolutions — "…of the rule submitted by the Department of …") get
        // truncated with the substance lost. Render the full title here,
        // untruncated, so it is always readable even with no official summary.
        TitleHeader(bill = bill)

        Section(title = "Status") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutcomeChip(outcome = bill.outcome)
                Text(
                    text = formatDate(bill.latestAction.date),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(text = bill.latestAction.text, style = MaterialTheme.typography.bodyMedium)
        }

        // Placed ahead of Votes/Sponsor (issue #102): on a bill with many
        // roll-call votes, the vote list can run long, and the plain-language
        // summary is what most readers want first. Leading with it here means
        // reaching it never requires scrolling past the whole vote list.
        Section(title = "Official summary") {
            val summary = bill.summaryCrs
            if (summary.isNullOrBlank()) {
                Text(
                    text = "No official summary available yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = "Plain-English summary from the Congressional Research Service — no AI account needed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val annotated = remember(summary) { AnnotatedString.fromHtml(summary) }
                Text(text = annotated, style = MaterialTheme.typography.bodyMedium)
            }
        }

        // Vote refs ride on the bill record itself, so this section needs
        // no extra fetch. Without manifest coverage an empty list is
        // ambiguous ("no roll call" vs "votes not published yet"), so the
        // whole section stays hidden until coverage is on.
        if (votesCoverage) {
            Section(title = "Votes") {
                if (bill.votes.isEmpty()) {
                    Text(
                        text = "No recorded roll call — passed by voice vote or unanimous consent.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    // Published newest-first; the bill's story reads oldest-first.
                    bill.votes.asReversed().forEach { vote ->
                        RollCallCard(
                            vote = vote,
                            repPositions = repVotes.positionsByVoteId[vote.id].orEmpty(),
                        )
                    }
                    // Honest partial data: totals render even when the
                    // saved reps' shards couldn't be loaded.
                    if (repVotes.fetchFailed) {
                        Text(
                            text = "Couldn't load your reps' positions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Section(title = "Sponsor") {
            Text(
                text = "${bill.sponsor.name} (${bill.sponsor.party}-${bill.sponsor.state})",
                style = MaterialTheme.typography.bodyLarge,
            )
        }

        Section(title = "Full text") {
            FilledTonalButton(onClick = { onOpenFullText(fullTextUrl) }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.size(8.dp))
                Text(text = "Open full text")
            }
        }
    }
}

@Composable
private fun TitleHeader(bill: Bill) {
    val shortTitle = bill.shortTitle?.takeIf { it.isNotBlank() && it != bill.title }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
        Text(
            text = shortTitle ?: bill.title,
            style = MaterialTheme.typography.titleLarge,
        )
        // When a short (popular) title leads, still show the complete official
        // title beneath it so nothing is hidden.
        if (shortTitle != null) {
            Text(
                text = bill.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        content()
    }
}

@Composable
private fun CenteredMessage(innerPadding: PaddingValues, text: String, showSpinner: Boolean = false) {
    Box(
        modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (showSpinner) CircularProgressIndicator()
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
