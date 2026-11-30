package org.example.project.feature.schemas.infrastructure.jwpub

import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

object MeetingWorkbookIssueDiscovery {
    private val issueFormat = DateTimeFormatter.ofPattern("uuuuMM", Locale.ROOT)

    fun candidatesFrom(month: YearMonth): Sequence<String> {
        require(month.year in 1000..9999) { "year out of range: ${month.year}" }
        val firstIssue = if (month.monthValue % 2 == 0) month.minusMonths(1) else month
        return generateSequence(firstIssue) { it.plusMonths(2) }
            .takeWhile { it.year <= 9999 }
            .map(issueFormat::format)
    }
}
