package com.gsbtechnologies.lotto642modeltracker.data

const val TICKET_DELETE_BATCH_SIZE = 900

/** Only visible model tickets may be selected; delete controls only for their matching run/line. */
data class TicketDeletionPlan(val modelIds: Set<Long>, val controlIds: Set<Long>) {
    val allIds: Set<Long> get() = modelIds + controlIds
    fun batches(): List<List<Long>> = allIds.toList().chunked(TICKET_DELETE_BATCH_SIZE)
    companion object {
        fun create(tickets: List<TicketEntity>, selected: Set<Long>): TicketDeletionPlan {
            val models=tickets.filter { !it.isRandomControl }
            val chosen=models.filter { it.id in selected }
            val chosenIds=chosen.map { it.id }.toSet()
            val chosenKeys=chosen.map { it.modelRunId to it.lineNumber }.toSet()
            val retainedKeys=models.filter { it.id !in chosenIds }.map { it.modelRunId to it.lineNumber }.toSet()
            val controls=tickets.filter {
                it.isRandomControl && (it.modelRunId to it.lineNumber) in chosenKeys && (it.modelRunId to it.lineNumber) !in retainedKeys
            }.map { it.id }.toSet()
            return TicketDeletionPlan(chosenIds,controls)
        }
    }
}
