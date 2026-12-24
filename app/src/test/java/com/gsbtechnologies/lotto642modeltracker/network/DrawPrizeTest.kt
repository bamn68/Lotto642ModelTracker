package com.gsbtechnologies.lotto642modeltracker.network

import com.gsbtechnologies.lotto642modeltracker.data.*
import org.junit.Assert.*
import org.junit.Test

class DrawPrizeTest {
    private fun row(extra:String="<td>6,000,000.25</td><td>0</td>") =
        "<tr><td>Lotto 6/42</td><td>01-02-03-04-05-06</td><td>9/12/2026</td>$extra</tr>"
    @Test fun `jackpot amount is stored as exact integer centavos`() {
        assertEquals(600000025L,DrawPrize.parseCentavos("₱6,000,000.25"))
        assertEquals(1000000000L,DrawPrize.parseCentavos("PHP 10000000"))
    }
    @Test fun `invalid money values remain unknown`() {
        listOf("0","-1","N/A","","1e6","6,00,000","1.001","9999999999999999999999999999999").forEach {
            assertNull(it,DrawPrize.parseCentavos(it))
        }
    }
    @Test fun `zero winners is distinct from unknown winners`() {
        assertEquals(0,DrawPrize.parseWinners("0"))
        assertEquals(2,DrawPrize.parseWinners("2"))
        listOf("","N/A","-1","0.0","99999999999999999").forEach { assertNull(DrawPrize.parseWinners(it)) }
    }
    @Test fun `PCSO result contains jackpot amount winners and source date`() {
        val result=Pcso642ResultParser.parseResults(row()).single()
        assertEquals("2026-09-12",result.drawDate)
        assertEquals(600000025L,result.jackpotCentavos)
        assertEquals(0,result.jackpotWinners)
    }
    @Test fun `jackpot and winner columns follow their headers`() {
        val header="<tr><th>Game</th><th>Combination</th><th>Draw Date</th><th>Winners</th><th>Jackpot Prize (PHP)</th></tr>"
        val result=Pcso642ResultParser.parseResults("<table>$header${row("<td>2</td><td>10,000,000.00</td>")}</table>").single()
        assertEquals(1000000000L,result.jackpotCentavos)
        assertEquals(2,result.jackpotWinners)
    }
    @Test fun `older rows without optional details do not invent zero values`() {
        val result=Pcso642ResultParser.parseResults(row("")).single()
        assertNull(result.jackpotCentavos);assertNull(result.jackpotWinners)
    }
    @Test fun `malformed optional details do not discard valid winning numbers`() {
        val result=Pcso642ResultParser.parseResults(row("<td>N/A</td><td>unknown</td>")).single()
        assertEquals(listOf(1,2,3,4,5,6),result.numbers)
        assertNull(result.jackpotCentavos);assertNull(result.jackpotWinners)
    }
    @Test fun `browser payload preserves both prize fields and accepts legacy rows`() {
        val result=PcsoBrowserImport.decodeRows(listOf("2026-09-12|1,2,3,4,5,6|600000025|0")).single()
        assertEquals(600000025L,result.jackpotCentavos);assertEquals(0,result.jackpotWinners)
        val old=PcsoBrowserImport.decodeRows(listOf("2026-09-12|1,2,3,4,5,6")).single()
        assertNull(old.jackpotCentavos);assertNull(old.jackpotWinners)
        val unknown=PcsoBrowserImport.decodeRows(listOf("2026-09-12|1,2,3,4,5,6||")).single()
        assertNull(unknown.jackpotCentavos);assertNull(unknown.jackpotWinners)
    }
    @Test fun `repeated page merges enrich missing metadata`() {
        val old=Pcso642Result("2026-09-12",listOf(1,2,3,4,5,6))
        val enriched=old.copy(jackpotCentavos=600000025L,jackpotWinners=0)
        assertEquals(listOf(enriched),PcsoBrowserImport.validate(listOf(old,enriched)))
        assertTrue(runCatching{PcsoBrowserImport.validate(listOf(enriched,enriched.copy(jackpotWinners=1)))}.isFailure)
    }
    @Test fun `prize enrichment preserves draw identity numbers and baseline totals`() {
        val old=DrawEntity(7,"2026-09-12","1,2,3,4,5,6","Manual verified",true,1234)
        val updated=old.withPrizeDetails(600000025L,0)
        assertEquals(old.id,updated.id);assertEquals(old.numbersCsv,updated.numbersCsv)
        assertEquals(old.createdAt,updated.createdAt);assertEquals(old.source,updated.source)
        assertEquals(BaselineCalculator.calculate(listOf(old)),BaselineCalculator.calculate(listOf(updated)))
    }
    @Test fun `missing new metadata does not erase a previously imported prize`() {
        val row=DrawEntity(drawDate="2026-09-12",numbersCsv="1,2,3,4,5,6",source="PCSO",verified=true,jackpotCentavos=600000025L,jackpotWinners=0)
        assertEquals(row,row.withPrizeDetails(null,null))
    }
    @Test fun `currency display keeps two decimal places`() {
        assertTrue(DrawPrize.formatCentavos(600000025L).contains("6,000,000.25"))
    }
    @Test fun `winner header is never misread as a jackpot amount`() {
        val header="<tr><th>Game</th><th>Combination</th><th>Date</th><th>Jackpot Winners</th></tr>"
        val result=Pcso642ResultParser.parseResults("<table>$header${row("<td>2</td>")}</table>").single()
        assertNull(result.jackpotCentavos);assertEquals(2,result.jackpotWinners)
    }

}
