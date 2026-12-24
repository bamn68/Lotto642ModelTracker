package com.gsbtechnologies.lotto642modeltracker

import com.gsbtechnologies.lotto642modeltracker.data.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class BaselineCalculatorTest {
    private val today = LocalDate.of(2026,12,24)
    private fun history(): List<DrawEntity> = javaClass.getResourceAsStream("/baseline_history_2026-12-24.tsv")!!.bufferedReader().useLines { lines ->
        lines.map { it.split('\t') }.map { DrawEntity(drawDate=it[0],numbersCsv=it[1],source="test history",verified=true) }.toList()
    }
    private fun calculate(draws: List<DrawEntity>) = BaselineCalculator.calculate(draws, today)
    private fun rejected(block: () -> Unit) { assertTrue(runCatching(block).isFailure) }

    @Test fun `catch up all 45 later draws to 2723 with all 42 expected frequencies`() {
        val rows=calculate(history())
        val expected=javaClass.getResourceAsStream("/baseline_expected_2026-12-24.tsv")!!.bufferedReader().useLines { lines ->
            lines.map { it.split('\t') }.associate { it[0].toInt() to it[1].toInt() }
        }
        assertEquals(expected, rows.associate { it.number to it.count })
        assertEquals(setOf(2723), rows.map { it.totalDraws }.toSet())
        assertEquals(setOf("2026-12-24"), rows.map { it.cutoffDate }.toSet())
        assertEquals(2723*6, rows.sumOf { it.count })
    }
    @Test fun `original 31 historical rows are not added again`() {
        val seed=calculate(emptyList())
        assertEquals(seed,calculate(history().filter { it.drawDate<=BaselineCalculator.ANCHOR_DATE }))
        assertEquals(2678,seed.first().totalDraws)
    }
    @Test fun `repeated refresh and duplicate import do not increase totals`() {
        val history=history()
        val first=calculate(history)
        repeat(5) { assertEquals(first,calculate(history+history)) }
    }
    @Test fun `late backfill before latest included date is still counted once`() {
        val all=history()
        val partial=calculate(all.filter { it.drawDate!="2026-09-12" })
        assertEquals(2722,partial.first().totalDraws)
        assertEquals("2026-12-24",partial.first().cutoffDate)
        assertEquals(2723,calculate(all).first().totalDraws)
    }
    @Test fun `correcting a recorded result changes frequency but not total draws`() {
        val all=history()
        val original=calculate(all)
        val changed=calculate(all.map { if(it.drawDate=="2026-12-24") it.copy(numbersCsv="1,2,3,4,5,6") else it })
        assertEquals(original.first().totalDraws,changed.first().totalDraws)
        assertEquals(original.first().count+1,changed.first().count)
        assertEquals(original.single{it.number==24}.count-1,changed.single{it.number==24}.count)
    }
    @Test fun `unverified rows are excluded until verified`() {
        val row=DrawEntity(drawDate="2026-09-12",numbersCsv="1,2,3,4,5,6",source="test",verified=false)
        assertEquals(2678,calculate(listOf(row)).first().totalDraws)
        assertEquals(2679,calculate(listOf(row.copy(verified=true))).first().totalDraws)
    }
    @Test fun `conflicting duplicate dates are rejected`() {
        val row=history().last()
        rejected { calculate(listOf(row,row.copy(numbersCsv="1,2,3,4,5,6"))) }
    }
    @Test fun `invalid or future results cannot change the baseline`() {
        val row=history().last()
        rejected { calculate(listOf(row.copy(numbersCsv="1,2,3,4,5,43"))) }
        rejected { calculate(listOf(row.copy(numbersCsv="1,2,3,4,5,5"))) }
        rejected { calculate(listOf(row.copy(drawDate="2026-02-30"))) }
        rejected { calculate(listOf(row.copy(drawDate="2026-12-26"))) }
    }
    @Test fun `result arrival order does not change the snapshot`() {
        assertEquals(calculate(history()),calculate(history().reversed()))
    }
    @Test fun `old and new backup baselines are accepted without double counting`() {
        val all=history()
        BaselineCalculator.validateBackup(calculate(emptyList()),all)
        BaselineCalculator.validateBackup(calculate(all),all)
        assertEquals(2723,calculate(all).first().totalDraws)
    }
    @Test fun `inconsistent backup baseline is rejected before restore`() {
        val all=history()
        val invalid=calculate(all).map { if(it.number==1) it.copy(count=it.count+1) else it }
        rejected { BaselineCalculator.validateBackup(invalid,all) }
        rejected { BaselineCalculator.validateBackup(emptyList(),all) }
        rejected { BaselineCalculator.validateBackup(calculate(all).drop(1),all) }
    }
}
