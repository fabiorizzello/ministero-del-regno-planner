package org.example.project.feature.schemas.infrastructure.jwpub

import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals

class MeetingWorkbookIssueDiscoveryTest {

    @Test
    fun `january start includes all six bimesters and the following January`() {
        val issues = MeetingWorkbookIssueDiscovery.candidatesFrom(YearMonth.of(2026, 1))
        assertEquals(
            listOf("202601", "202603", "202605", "202607", "202609", "202611", "202701"),
            issues.take(7).toList(),
        )
    }

    @Test
    fun `april start skips the january-february issue`() {
        val issues = MeetingWorkbookIssueDiscovery.candidatesFrom(YearMonth.of(2026, 4))
        assertEquals(
            listOf("202603", "202605", "202607", "202609", "202611"),
            issues.take(5).toList(),
        )
    }

    @Test
    fun `december start continues from November into January and March of the next year`() {
        val issues = MeetingWorkbookIssueDiscovery.candidatesFrom(YearMonth.of(2026, 12))
        assertEquals(listOf("202611", "202701", "202703"), issues.take(3).toList())
    }

    @Test
    fun `mid-bimester month maps to the containing issue`() {
        val issues = MeetingWorkbookIssueDiscovery.candidatesFrom(YearMonth.of(2026, 2))
        assertEquals("202601", issues.first())
    }
}
