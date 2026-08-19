package com.informedcitizen.ui.reps

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Where a tab switch lands the reader.
 *
 * All three tabs of [MemberDetailContent] contribute rows to one `LazyColumn`
 * (so the profile scrolls as a single surface — see
 * [MemberDetailShortWindowTest]) and the tab row is pinned, so the switch stays
 * reachable from deep in a long voting record. Sharing one list means sharing
 * one scroll offset: a reader 40 rows into the voting record who taps
 * "Sponsored" would otherwise be dropped 40 rows into the sponsored list, with
 * neither the profile card nor the top of the tab they just chose in sight.
 * These tests fail against that shared offset and pass with the switch scrolling
 * back to the pinned tab row.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class MemberDetailTabSwitchTest {

    @get:Rule
    val composeRule = createComposeRule()

    /** The one vertically scrolling container — the profile list itself. */
    private val profileList =
        SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

    @Composable
    private fun Subject() {
        MaterialTheme {
            MemberDetailContent(
                state = loadedMemberDetailState(),
                innerPadding = PaddingValues(top = 88.dp, bottom = 80.dp),
                onLegislationClick = {},
                onCallPhone = {},
                onOpenUrl = {},
            )
        }
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land")
    fun `switching tabs from deep in the voting record lands at the top of the new tab`() {
        composeRule.setContent { Subject() }
        composeRule.onNode(profileList).performScrollToNode(hasText(LAST_VOTE_TITLE))

        composeRule.onNodeWithText(SPONSORED_TAB, substring = true).performClick()

        composeRule.onNodeWithText(FIRST_SPONSORED_TITLE).assertIsDisplayed()
        composeRule.onNodeWithText(SPONSORED_TAB, substring = true).assertIsDisplayed()
    }

    /**
     * Switching back covers the other tab-row index: the votes tab hides the
     * search field, so its tab row sits one item higher than the legislation
     * tabs'. A single hardcoded index gets one of these two directions wrong.
     */
    @Test
    @Config(qualifiers = "w891dp-h411dp-land")
    fun `switching back to the voting record lands at the top of the record`() {
        composeRule.setContent { Subject() }
        composeRule.onNodeWithText(SPONSORED_TAB, substring = true).performClick()
        composeRule.onNode(profileList).performScrollToNode(hasText(LAST_SPONSORED_TITLE))

        composeRule.onNodeWithText(VOTES_TAB, substring = true).performClick()

        composeRule.onNodeWithText(FIRST_VOTE_TITLE).assertIsDisplayed()
        composeRule.onNodeWithText(VOTES_TAB, substring = true).assertIsDisplayed()
    }

    /**
     * The corrective scroll is for readers who are past the tab row. From the
     * top of the profile there is nothing to correct, and scrolling anyway would
     * hide the member card and — on the legislation tabs — the search field that
     * is the only way to filter the tab just chosen.
     */
    @Test
    @Config(qualifiers = "w411dp-h891dp-port")
    fun `switching tabs from an unscrolled profile keeps the card and the search field`() {
        composeRule.setContent { Subject() }

        composeRule.onNodeWithText(SPONSORED_TAB, substring = true).performClick()

        composeRule.onNodeWithText(MEMBER_NAME).assertIsDisplayed()
        composeRule.onNodeWithText(SEARCH_PLACEHOLDER).assertIsDisplayed()
    }

    /**
     * Rotation recreates the activity. `rememberLazyListState` saves the scroll
     * offset, so the tab it was taken in has to be saved too — otherwise the
     * profile comes back on its default tab with the other tab's offset applied
     * to it, dropping the reader deep into a record they never scrolled.
     */
    @Test
    @Config(qualifiers = "w891dp-h411dp-land")
    fun `a configuration change keeps the reader in the tab they scrolled`() {
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent { Subject() }
        composeRule.onNodeWithText(SPONSORED_TAB, substring = true).performClick()
        composeRule.onNode(profileList).performScrollToNode(hasText(LAST_SPONSORED_TITLE))

        restorationTester.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithText(LAST_SPONSORED_TITLE).assertIsDisplayed()
    }

    /**
     * Process death, unlike a rotation, also takes the ViewModel: the profile is
     * recomposed once with nothing loaded (`MemberDetailUiState()` defaults —
     * isLoading, member = null) and the member id only appears when load()
     * finishes. The saved scroll offset is restored across that whole sequence,
     * so the saved tab has to survive it too; a restore keyed on the member id
     * is consumed by the first, member-less composition and gone by the time the
     * id arrives, leaving the sponsored offset applied to the voting record.
     */
    @Test
    @Config(qualifiers = "w891dp-h411dp-land")
    fun `a process death restore keeps the reader in the tab they scrolled`() {
        val restorationTester = StateRestorationTester(composeRule)
        var loaded by mutableStateOf(true)
        restorationTester.setContent {
            MaterialTheme {
                MemberDetailContent(
                    state = if (loaded) loadedMemberDetailState() else MemberDetailUiState(),
                    innerPadding = PaddingValues(top = 88.dp, bottom = 80.dp),
                    onLegislationClick = {},
                    onCallPhone = {},
                    onOpenUrl = {},
                )
            }
        }
        composeRule.onNodeWithText(SPONSORED_TAB, substring = true).performClick()
        composeRule.onNode(profileList).performScrollToNode(hasText(LAST_SPONSORED_TITLE))

        // The process is killed and the reader returns: saved state comes back
        // before the recreated ViewModel has loaded the member.
        loaded = false
        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        loaded = true
        composeRule.waitForIdle()

        composeRule.onNodeWithText(LAST_SPONSORED_TITLE).assertIsDisplayed()
    }

    /**
     * The reader who never touches the tab row is the common one, and the tab
     * they are left on is not a choice — it is whatever the loaded record makes
     * the default. That default is computed from an empty state during the frame
     * before load() answers, where it is Sponsored rather than the voting record,
     * so it must not be mistaken for a tab switch: doing so scrolls away the very
     * offset the restore just brought back.
     */
    @Test
    @Config(qualifiers = "w891dp-h411dp-land")
    fun `a process death restore keeps a reader who never chose a tab where they were`() {
        val restorationTester = StateRestorationTester(composeRule)
        var loaded by mutableStateOf(true)
        restorationTester.setContent {
            MaterialTheme {
                MemberDetailContent(
                    state = if (loaded) loadedMemberDetailState() else MemberDetailUiState(),
                    innerPadding = PaddingValues(top = 88.dp, bottom = 80.dp),
                    onLegislationClick = {},
                    onCallPhone = {},
                    onOpenUrl = {},
                )
            }
        }
        composeRule.onNode(profileList).performScrollToNode(hasText(LAST_VOTE_TITLE))

        loaded = false
        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        loaded = true
        composeRule.waitForIdle()

        composeRule.onNodeWithText(LAST_VOTE_TITLE).assertIsDisplayed()
    }

    /**
     * The other half of the restore contract: saved state coming back onto a
     * profile that is already showing a different member. The stored choice
     * belongs to the member that is gone, so the tab falls back to the new
     * member's default and the restored offset now belongs to a tab the reader
     * is not on — the correction has to run off the tab the offset was taken in,
     * which is only still known because it is saved alongside it.
     *
     * The member is swapped through a plain captured variable rather than a
     * snapshot state so that no composition observes it before the restore: the
     * point of the case is a restore that comes back already loaded, with no
     * member-less frame in between.
     */
    @Test
    @Config(qualifiers = "w891dp-h411dp-land")
    fun `a restore onto a different member corrects the foreign offset`() {
        val restorationTester = StateRestorationTester(composeRule)
        var current = loadedMemberDetailState()
        restorationTester.setContent {
            MaterialTheme {
                MemberDetailContent(
                    state = current,
                    innerPadding = PaddingValues(top = 88.dp, bottom = 80.dp),
                    onLegislationClick = {},
                    onCallPhone = {},
                    onOpenUrl = {},
                )
            }
        }
        composeRule.onNodeWithText(SPONSORED_TAB, substring = true).performClick()
        composeRule.onNode(profileList).performScrollToNode(hasText(LAST_SPONSORED_TITLE))

        current = loadedMemberDetailState(bioguideId = OTHER_ID, name = OTHER_NAME)
        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(FIRST_VOTE_TITLE).assertIsDisplayed()
    }

    private companion object {
        const val OTHER_ID = "P000145"
        const val OTHER_NAME = "Patty Murray"
        const val MEMBER_NAME = "Maria Cantwell"
        const val SEARCH_PLACEHOLDER = "Search bills by topic or keyword"
        const val VOTES_TAB = "Voting record ("
        const val SPONSORED_TAB = "Sponsored ("
        const val FIRST_VOTE_TITLE = "Recorded vote 1"
        const val FIRST_SPONSORED_TITLE = "Sponsored bill 1"
        val LAST_VOTE_TITLE = "Recorded vote $RECORD_DEPTH"
        val LAST_SPONSORED_TITLE = "Sponsored bill $RECORD_DEPTH"
    }
}
