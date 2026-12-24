package com.gsbtechnologies.lotto642modeltracker.network

import java.net.URI
import java.time.LocalDate
import java.time.ZoneId

/** Accept only user-selected, dated Lotto 6/42 rows from the official HTTPS search page. */
internal object PcsoBrowserImport {
    fun isOfficialUrl(url: String): Boolean = runCatching {
        val uri = URI(url)
        uri.scheme.equals("https", true) && uri.host?.lowercase() in setOf("pcso.gov.ph", "www.pcso.gov.ph") &&
            uri.userInfo == null && uri.port in setOf(-1, 443)
    }.getOrDefault(false)

    fun parsePage(url: String, html: String, today: LocalDate = LocalDate.now(ZoneId.of("Asia/Manila"))): List<Pcso642Result> {
        require(isOfficialUrl(url) && URI(url).path.equals("/SearchLottoResult.aspx", true)) {
            "Open the official PCSO results search before importing."
        }
        require(html.length <= 2_000_000) { "The page is too large. Search a shorter date range." }
        val parsed = Pcso642ResultParser.parseResults(html)
        require(parsed.isNotEmpty()) { "No dated Lotto 6/42 results found. Select Lotto 6/42, search a date range, then add the displayed results." }
        return validate(parsed, today)
    }

    fun validate(results: List<Pcso642Result>, today: LocalDate = LocalDate.now(ZoneId.of("Asia/Manila"))): List<Pcso642Result> {
        require(results.isNotEmpty() && results.size <= 1000) { "Select between 1 and 1000 results." }
        results.forEach { result ->
            val date = LocalDate.parse(result.drawDate)
            require(!date.isAfter(today)) { "A result has a future draw date; no results were imported." }
            require(result.jackpotCentavos == null || result.jackpotCentavos > 0) { "Invalid jackpot amount." }
            require(result.jackpotWinners == null || result.jackpotWinners >= 0) { "Invalid jackpot winner count." }
            require(result.numbers.size == 6 && result.numbers.distinct().size == 6 && result.numbers.all { it in 1..42 }) {
                "Each result needs six unique numbers from 1 to 42."
            }
        }
        require(results.groupBy { it.drawDate }.values.none { group -> group.map { it.numbers.sorted() }.distinct().size > 1 }) {
            "Different results were found for the same date; no results were imported."
        }
        return results.groupBy { it.drawDate }.values.map { group ->
            val amounts=group.mapNotNull { it.jackpotCentavos }.distinct()
            val winners=group.mapNotNull { it.jackpotWinners }.distinct()
            require(amounts.size<=1 && winners.size<=1) { "Conflicting jackpot details were found for the same draw date." }
            group.first().copy(numbers=group.first().numbers.sorted(),jackpotCentavos=amounts.singleOrNull(),jackpotWinners=winners.singleOrNull())
        }.sortedBy { it.drawDate }
    }

    fun decodeRows(rows: List<String>): List<Pcso642Result> = validate(rows.map { row ->
        val parts = row.split('|')
        require(parts.size == 2 || parts.size == 4) { "Invalid result data." }
        Pcso642Result(parts[0], parts[1].split(',').map { it.toInt() },
            parts.getOrNull(2)?.takeIf { it.isNotEmpty() }?.toLong(),
            parts.getOrNull(3)?.takeIf { it.isNotEmpty() }?.toInt())
    })
}
