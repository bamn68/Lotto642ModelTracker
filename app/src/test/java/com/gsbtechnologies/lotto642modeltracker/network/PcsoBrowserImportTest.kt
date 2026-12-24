package com.gsbtechnologies.lotto642modeltracker.network

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class PcsoBrowserImportTest {
    private val url = "https://www.pcso.gov.ph/SearchLottoResult.aspx"
    private val today = LocalDate.of(2026, 12, 24)
    private fun row(numbers: String = "17-24-08-33-37-01", date: String = "12/22/2026", game: String = "Lotto 6/42") =
        "<tr><td>$game</td><td>$numbers</td><td>$date</td></tr>"
    private fun rejected(block: () -> Unit) = assertTrue(runCatching(block).isFailure)

    @Test fun `only exact official HTTPS origins are accepted`() {
        assertTrue(PcsoBrowserImport.isOfficialUrl(url))
        assertTrue(PcsoBrowserImport.isOfficialUrl("https://pcso.gov.ph/SearchLottoResult.aspx"))
        listOf("http://pcso.gov.ph/SearchLottoResult.aspx", "https://pcso.gov.ph.evil.test/SearchLottoResult.aspx", "https://evil.test@pcso.gov.ph/SearchLottoResult.aspx", "https://pcso.gov.ph:444/SearchLottoResult.aspx", "file:///SearchLottoResult.aspx").forEach {
            assertFalse(it, PcsoBrowserImport.isOfficialUrl(it))
        }
        rejected { PcsoBrowserImport.parsePage("https://pcso.gov.ph/other.aspx", row(), today) }
    }

    @Test fun `reads offscreen date cells without relying on viewport`() {
        val html = "<div style='width:200px;overflow:hidden'><table>${row()}</table></div>"
        val result = PcsoBrowserImport.parsePage(url, html, today).single()
        assertEquals("2026-12-22", result.drawDate)
        assertEquals(listOf(1, 8, 17, 24, 33, 37), result.numbers)
    }

    @Test fun `rejects rows without a date or with an impossible date`() {
        rejected { PcsoBrowserImport.parsePage(url, row(date=""), today) }
        rejected { PcsoBrowserImport.parsePage(url, row(date="2/30/2026"), today) }
    }

    @Test fun `rejects extra out of range numbers and duplicate numbers`() {
        rejected { PcsoBrowserImport.parsePage(url, row(numbers="01-02-03-04-05-06-43"), today) }
        rejected { PcsoBrowserImport.parsePage(url, row(numbers="01-02-03-04-05-43"), today) }
        rejected { PcsoBrowserImport.parsePage(url, row(numbers="01-02-03-04-05-05"), today) }
    }

    @Test fun `does not accept other lottery games`() {
        rejected { PcsoBrowserImport.parsePage(url, row(game="Mega Lotto 6/45"), today) }
    }

    @Test fun `future draw dates are rejected`() {
        rejected { PcsoBrowserImport.parsePage(url, row(date="12/26/2026"), today) }
    }

    @Test fun `duplicate imports are normalized and deduplicated`() {
        val results = PcsoBrowserImport.parsePage(url, row() + row(numbers="01-37-33-08-24-17"), today)
        assertEquals(1, results.size)
    }

    @Test fun `conflicting rows for same draw date are rejected`() {
        rejected { PcsoBrowserImport.parsePage(url, row() + row(numbers="01-02-03-04-05-06"), today) }
    }

    @Test fun `results from several pages remain sorted and preserve dates`() {
        val page1 = PcsoBrowserImport.parsePage(url, row(), today)
        val page2 = PcsoBrowserImport.parsePage(url, row(date="12/19/2026"), today)
        val batch = PcsoBrowserImport.validate(page1 + page2, today)
        assertEquals(listOf("2026-12-19", "2026-12-22"), batch.map { it.drawDate })
    }

    @Test fun `malformed activity result data is rejected`() {
        rejected { PcsoBrowserImport.decodeRows(listOf("not-a-result")) }
        rejected { PcsoBrowserImport.decodeRows(listOf("2026-09-12|1,2,3,4,5,43")) }
    }
}
