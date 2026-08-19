package com.informedcitizen.ui.reps

import com.informedcitizen.pipeline.model.Action
import com.informedcitizen.pipeline.model.Member
import com.informedcitizen.pipeline.model.MemberLegislationItem
import com.informedcitizen.pipeline.model.MemberVoteRow
import com.informedcitizen.pipeline.model.SocialHandle
import com.informedcitizen.pipeline.model.VotePosition

/**
 * A member carrying every contact method the profile card can render — the
 * tallest [com.informedcitizen.ui.components.MemberCard] a real profile
 * produces, which is what makes the short-window layout worth testing.
 */
internal fun memberFixture(
    bioguideId: String = "C000127",
    name: String = "Maria Cantwell",
): Member = Member(
    bioguideId = bioguideId,
    name = name,
    party = "D",
    state = "WA",
    district = null,
    chamber = "senate",
    photoUrl = null,
    officialUrl = "https://www.cantwell.senate.gov",
    sponsoredCount = 24,
    cosponsoredCount = 132,
    address = "511 Hart Senate Office Building, Washington, DC 20510",
    phone = "(202) 224-3441",
    contactForm = "https://www.cantwell.senate.gov/contact",
    socials = listOf(SocialHandle(platform = "x", handle = "SenatorCantwell")),
    website = "https://www.cantwell.senate.gov",
)

internal fun voteRowFixture(
    voteId: String,
    shortTitle: String,
    billId: String? = "119-hr-7008",
    position: VotePosition = VotePosition.YEA,
): MemberVoteRow = MemberVoteRow(
    voteId = voteId,
    congress = 119,
    date = "2026-07-22",
    question = "On Passage",
    result = "Passed",
    position = position,
    billId = billId,
    type = "hr",
    number = "7008",
    shortTitle = shortTitle,
)

internal fun legislationFixture(
    id: String,
    title: String,
): MemberLegislationItem = MemberLegislationItem(
    id = id,
    type = "s",
    number = id.substringAfterLast('-'),
    congress = 119,
    title = title,
    introducedDate = "2026-03-02",
    latestAction = Action(date = "2026-04-01", text = "Read twice and referred to committee."),
    policyArea = "Government Operations and Politics",
)

/**
 * A fully-populated loaded profile: tall card, a voting record several rows
 * deep, and both legislation tabs. The record is deliberately longer than one
 * short window so that reaching its last row requires scrolling the profile
 * card away — the thing a non-scrolling header made impossible.
 */
internal fun loadedMemberDetailState(
    searchQuery: String = "",
    bioguideId: String = "C000127",
    name: String = "Maria Cantwell",
): MemberDetailUiState = MemberDetailUiState(
    isLoading = false,
    member = memberFixture(bioguideId = bioguideId, name = name),
    sponsored = List(RECORD_DEPTH) { index ->
        legislationFixture("119-s-${1000 + index}", "Sponsored bill ${index + 1}")
    },
    cosponsored = List(RECORD_DEPTH) { index ->
        legislationFixture("119-s-${2000 + index}", "Cosponsored bill ${index + 1}")
    },
    recentVotes = List(RECORD_DEPTH) { index ->
        voteRowFixture("house-119-2-${index + 1}", "Recorded vote ${index + 1}")
    },
    ballotBadge = "Up for election · Nov 3, 2026",
    searchQuery = searchQuery,
)

/**
 * Rows per tab in [loadedMemberDetailState] — deep enough that a short window
 * scrolled to the last row of one tab is scrolled past the last row of another,
 * which is what makes a shared scroll offset across a tab switch observable.
 */
internal const val RECORD_DEPTH = 10
