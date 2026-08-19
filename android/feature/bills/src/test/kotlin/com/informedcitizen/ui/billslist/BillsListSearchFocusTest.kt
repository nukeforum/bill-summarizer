package com.informedcitizen.ui.billslist

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.informedcitizen.pipeline.model.Bill
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Instant

/**
 * The search field lives in the bills list's own header items, so that the
 * chrome scrolls with the rows instead of starving them in a short window (see
 * [BillsListShortWindowTest]). That places it *inside* the list — which is only
 * safe while there is exactly one list.
 *
 * The first keystroke flips the body from the paged stream to the
 * relevance-ranked one ([BillsListUiState.Success.searchQuery] goes non-blank).
 * If those two bodies were separate `LazyColumn` call sites, that flip would
 * swap one list for another, tearing down the shared header — and the focused
 * search field with it — after a single character: the IME would close and the
 * citizen would have to tap back in for every letter. [BillsListContent] owns a
 * single `LazyColumn` and the two bodies contribute items to it precisely so
 * that cannot happen; this test is what keeps it that way.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BillsListSearchFocusTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var focusManager: FocusManager? = null

    /**
     * Hands focus back before the rule tears the content down. A test that ends
     * with a focused, typed-into text field leaves the Robolectric window in a
     * state the next Compose test in the same JVM fork inherits — it comes up
     * measuring 0x0, which fails every later render test in the module for
     * reasons that have nothing to do with what they assert.
     */
    @After
    fun releaseFocus() {
        focusManager?.let { composeRule.runOnIdle { it.clearFocus(force = true) } }
        composeRule.waitForIdle()
    }

    @Composable
    private fun Subject() {
        focusManager = LocalFocusManager.current
        var query by remember { mutableStateOf("") }
        // Remembered, not rebuilt per composition: this subject recomposes on
        // every keystroke, and a fresh flow each time would re-collect the
        // paging stream and leak a collector per character — which starves the
        // LazyPagingItems of any test that shares the JVM fork afterwards.
        val paged = remember { flowOf(pagedData()) }
        val items = paged.collectAsLazyPagingItems()
        MaterialTheme {
            BillsListContent(
                state = BillsListUiState.Success(
                    bills = listOf(BILL),
                    filter = BillsListFilter.ALL,
                    isRefreshing = false,
                    sessionStatusLine = "House in session today.",
                    dataGeneratedAt = Instant.parse("2026-08-01T00:00:00Z"),
                    searchQuery = query,
                    availablePolicyAreas = listOf("Health"),
                    selectedPolicyArea = null,
                    availableSubjects = listOf("Immigration"),
                    selectedSubject = null,
                    statusFilterAvailable = true,
                ),
                bills = items,
                innerPadding = PaddingValues(top = 88.dp, bottom = 80.dp),
                onFilterChange = {},
                onRefresh = {},
                onBillClick = {},
                onCalendarClick = {},
                onSearchQueryChange = { query = it },
                searchQuery = query,
            )
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-port")
    fun `search field keeps focus across the switch to the ranked body`() {
        composeRule.setContent { Subject() }

        val field = composeRule.onNodeWithText(SEARCH_PLACEHOLDER)
        field.performClick()
        field.assertIsFocused()

        field.performTextInput("t")
        composeRule.waitForIdle()

        // Same field, now carrying the query — and still holding focus, so the
        // IME stays up for the second character.
        composeRule.onNodeWithText("t").assertIsFocused()
    }

    private companion object {
        const val BILL_TITLE = "First paged bill"
        const val SEARCH_PLACEHOLDER = "Search bills by topic or keyword"

        val BILL = billFixture("hr-1", title = BILL_TITLE)

        fun pagedData(): PagingData<Bill> = PagingData.from(
            listOf(BILL),
            sourceLoadStates = LoadStates(
                refresh = LoadState.NotLoading(endOfPaginationReached = true),
                prepend = LoadState.NotLoading(endOfPaginationReached = true),
                append = LoadState.NotLoading(endOfPaginationReached = true),
            ),
        )
    }
}
