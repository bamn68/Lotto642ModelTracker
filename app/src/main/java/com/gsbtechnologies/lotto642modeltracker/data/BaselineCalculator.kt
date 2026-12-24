package com.gsbtechnologies.lotto642modeltracker.data

import java.time.LocalDate
import java.time.ZoneId

/** Rebuild from an immutable anchor, never from previously incremented counts. */
object BaselineCalculator {
    const val ANCHOR_DATE = "2026-09-10"
    const val ANCHOR_TOTAL = 2678
    const val ANCHOR_ID = "lotto642-2026-09-10-2678"

    fun calculate(draws: List<DrawEntity>, today: LocalDate = LocalDate.now(ZoneId.of("Asia/Manila"))): List<BaselineFrequencyEntity> {
        val unique = linkedMapOf<String, List<Int>>()
        for (draw in draws.filter { it.verified }) {
            val date = LocalDate.parse(draw.drawDate)
            require(!date.isAfter(today)) { "A verified draw has a future date: ${draw.drawDate}" }
            val numbers = draw.numbersCsv.split(',').map { it.trim().toInt() }.sorted()
            require(numbers.size == 6 && numbers.distinct().size == 6 && numbers.all { it in 1..42 }) {
                "Invalid verified numbers for ${draw.drawDate}"
            }
            val previous = unique.put(draw.drawDate, numbers)
            require(previous == null || previous == numbers) { "Conflicting verified results for ${draw.drawDate}" }
        }
        val added = unique.filterKeys { it > ANCHOR_DATE }
        val counts = SeedData.baselineCounts.toMutableMap()
        added.values.forEach { numbers -> numbers.forEach { counts[it] = counts.getValue(it) + 1 } }
        val total = ANCHOR_TOTAL + added.size
        val cutoff = added.keys.maxOrNull() ?: ANCHOR_DATE
        check(counts.values.sum().toLong() == total.toLong() * 6) { "Baseline frequency totals are inconsistent" }
        return (1..42).map { BaselineFrequencyEntity(it, counts.getValue(it), total, cutoff) }
    }

    /** Old backups contain the fixed seed; new ones contain the matching rebuilt snapshot. */
    fun validateBackup(rows: List<BaselineFrequencyEntity>, draws: List<DrawEntity>) {
        val seed = calculate(emptyList())
        val rebuilt = calculate(draws)
        val stored = rows.sortedBy { it.number }
        require(stored == seed || stored == rebuilt) {
            "The backup baseline does not match its recorded draw history or the original baseline. Existing data has not been changed."
        }
    }
}
