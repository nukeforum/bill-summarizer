package com.informedcitizen.ui.billslist

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.informedcitizen.pipeline.model.Bill
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Instant

/**
 * Short-window (landscape phone, split screen, desktop windowing) regression
 * cover for [BillsListContent].
 *
 * The chrome used to sit in a non-scrolling `Column` above a `fillMaxSize()`
 * list body. Measured at 891x411 with the insets `CongressShell` really hands
 * this screen (88 px status bar, 80 px navigation + gesture bar), the 384 px of
 * chrome consumed the entire window: the list container measured **0 px**, the
 * bill row reported `displayed = false`, and the lifecycle-status chip row was
 * pushed off-screen — with nothing scrollable, a citizen who rotated the phone
 * on the app's home screen could not reach the record again without rotating
 * back. These tests fail against that layout and pass with the chrome hoisted
 * into the list's own header item.
 *
 * The short window is not enough to show chrome *and* rows at once, so the
 * contract asserted here is reachability: every part of the screen is on one
 * scrolling surface.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BillsListShortWindowTest {

    @get:Rule
    val composeRule = createComposeRule()

    /**
     * The insets `CongressShell`'s Scaffold plus this screen's own TopAppBar
     * leave for [BillsListContent] on a gesture-navigation phone.
     */
    private val realisticInsets = PaddingValues(top = 88.dp, bottom = 80.dp)

    /** The one vertically scrolling container — the bills list itself. */
    private val billsList =
        SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

    @Composable
    private fun Subject(innerPadding: PaddingValues, fontScale: Float = 1f) {
        // Remembered, not rebuilt per composition: a fresh flow would re-collect
        // the paging stream on every recomposition and leak a collector each
        // time — which starves the LazyPagingItems of any test that shares the
        // JVM fork afterwards (see BillsListSearchFocusTest).
        val paged = remember { flowOf(PAGED_DATA) }
        val items = paged.collectAsLazyPagingItems()
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(density.density, fontScale),
        ) {
            MaterialTheme {
                BillsListContent(
                    state = fullChrome(),
                    bills = items,
                    innerPadding = innerPadding,
                    onFilterChange = {},
                    onRefresh = {},
                    onBillClick = {},
                    onCalendarClick = {},
                )
            }
        }
    }

    /** Every facet row populated — the tallest the chrome legitimately gets. */
    private fun fullChrome(): BillsListUiState.Success = BillsListUiState.Success(
        bills = emptyList(),
        filter = BillsListFilter.ALL,
        isRefreshing = false,
        sessionStatusLine = "House in session today.",
        dataGeneratedAt = Instant.parse("2026-08-01T00:00:00Z"),
        searchQuery = "",
        availablePolicyAreas = listOf("Health", "Taxation"),
        selectedPolicyArea = null,
        availableSubjects = listOf("Immigration", "Voting rights"),
        selectedSubject = null,
        statusFilterAvailable = true,
    )

    /** Reachable by scrolling the one list surface to the row carrying [text]. */
    private fun assertReachable(text: String) {
        composeRule.onNode(billsList).performScrollToNode(hasText(text))
        composeRule.onNodeWithText(text).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land")
    fun `landscape phone can reach the bill rows`() {
        composeRule.setContent { Subject(realisticInsets) }

        assertReachable(BILL_TITLE)
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land")
    fun `landscape phone can reach the lifecycle status filter`() {
        composeRule.setContent { Subject(realisticInsets) }

        assertReachable(BillStatusFilter.IN_COMMITTEE.displayName)
    }

    /**
     * The largest accessibility font scale grows every chrome row at once, so
     * it is where a fixed-height header starves the list soonest.
     */
    @Test
    @Config(qualifiers = "w891dp-h411dp-land")
    fun `landscape phone at the largest font scale can reach the bill rows`() {
        composeRule.setContent { Subject(realisticInsets, fontScale = LARGEST_FONT_SCALE) }

        assertReachable(BILL_TITLE)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-port")
    fun `portrait phone still shows the bill rows without scrolling`() {
        composeRule.setContent { Subject(realisticInsets) }

        composeRule.onNodeWithText(BILL_TITLE).assertIsDisplayed()
    }

    private companion object {
        const val BILL_TITLE = "First paged bill"

        /** Android's largest accessibility font scale (200%). */
        const val LARGEST_FONT_SCALE = 2f

        val PAGED_DATA: PagingData<Bill> = PagingData.from(
            listOf(billFixture("hr-1", title = BILL_TITLE)),
            sourceLoadStates = LoadStates(
                refresh = LoadState.NotLoading(endOfPaginationReached = true),
                prepend = LoadState.NotLoading(endOfPaginationReached = true),
                append = LoadState.NotLoading(endOfPaginationReached = true),
            ),
        )
    }
}
