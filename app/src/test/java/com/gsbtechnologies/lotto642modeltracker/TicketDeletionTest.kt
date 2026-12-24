package com.gsbtechnologies.lotto642modeltracker

import com.gsbtechnologies.lotto642modeltracker.data.*
import java.sql.Connection
import java.sql.DriverManager
import org.junit.Assert.*
import org.junit.Test

class TicketDeletionTest {
    private fun ticket(id:Long,run:Long=1,line:Int=1,control:Boolean=false,bought:Boolean=false)=TicketEntity(
        id=id,modelRunId=run,lineNumber=line,numbersCsv="1,2,3,4,5,6",selectionScore=0.0,strategy="test",
        bought=bought,lockedAt=if(bought)1L else null,isRandomControl=control)
    private fun sample()=listOf(ticket(1),ticket(2,line=2),ticket(3,run=2),ticket(101,control=true),ticket(102,line=2,control=true),ticket(103,run=2,control=true))

    @Test fun `individual selection includes only its matching comparison line`() {
        val plan=TicketDeletionPlan.create(sample(),setOf(1))
        assertEquals(setOf(1L),plan.modelIds);assertEquals(setOf(101L),plan.controlIds)
    }
    @Test fun `select all includes every visible model and paired control`() {
        val rows=sample();val plan=TicketDeletionPlan.create(rows,rows.filter{!it.isRandomControl}.map{it.id}.toSet())
        assertEquals(setOf(1L,2L,3L),plan.modelIds);assertEquals(rows.map{it.id}.toSet(),plan.allIds)
    }
    @Test fun `bought and locked tickets may be explicitly selected`() {
        val plan=TicketDeletionPlan.create(listOf(ticket(1,bought=true),ticket(101,control=true)),setOf(1))
        assertEquals(setOf(1L,101L),plan.allIds)
    }
    @Test fun `hidden control or unknown ids cannot select other tickets`() {
        assertTrue(TicketDeletionPlan.create(sample(),setOf(101,999)).allIds.isEmpty())
    }
    @Test fun `shared comparison line remains while another model line still needs it`() {
        val rows=listOf(ticket(1),ticket(4),ticket(101,control=true))
        assertEquals(setOf(1L),TicketDeletionPlan.create(rows,setOf(1)).allIds)
        assertEquals(setOf(1L,4L,101L),TicketDeletionPlan.create(rows,setOf(1,4)).allIds)
    }
    @Test fun `empty selection performs no deletion`() {
        assertTrue(TicketDeletionPlan.create(sample(),emptySet()).batches().isEmpty())
    }

    private fun database(rows:List<TicketEntity>,test:(Connection)->Unit) {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { db ->
            db.createStatement().use { sql ->
                sql.execute("PRAGMA foreign_keys=ON")
                sql.execute("CREATE TABLE tickets (id INTEGER PRIMARY KEY, modelRunId INTEGER NOT NULL, lineNumber INTEGER NOT NULL, isRandomControl INTEGER NOT NULL)")
                sql.execute("CREATE TABLE matches (id INTEGER PRIMARY KEY, ticketId INTEGER NOT NULL REFERENCES tickets(id) ON DELETE CASCADE)")
                sql.execute("CREATE TABLE draws (id INTEGER PRIMARY KEY, drawDate TEXT NOT NULL)")
                sql.execute("CREATE TABLE baseline_frequency (number INTEGER PRIMARY KEY, totalDraws INTEGER NOT NULL)")
                sql.execute("INSERT INTO draws VALUES (76,'2026-12-24')")
                sql.execute("INSERT INTO baseline_frequency VALUES (1,2723)")
                rows.forEach { row ->
                    sql.execute("INSERT INTO tickets VALUES (${row.id},${row.modelRunId},${row.lineNumber},${if(row.isRandomControl)1 else 0})")
                    sql.execute("INSERT INTO matches VALUES (${row.id},${row.id})")
                }
            }
            test(db)
        }
    }
    private fun remove(db:Connection,plan:TicketDeletionPlan):Int {
        db.autoCommit=false
        try {
            var count=0
            plan.batches().forEach { batch ->
                assertTrue(batch.size<=900)
                val sql=DELETE_TICKETS_BY_IDS_SQL.replace(":ids",batch.joinToString(","){"?"})
                db.prepareStatement(sql).use { statement ->
                    batch.forEachIndexed { index,id -> statement.setLong(index+1,id) }
                    count+=statement.executeUpdate()
                }
            }
            db.commit();return count
        } catch(error:Exception) { db.rollback();throw error }
        finally { db.autoCommit=true }
    }
    private fun ids(db:Connection,table:String):Set<Long> = db.createStatement().use { sql ->
        sql.executeQuery("SELECT id FROM $table").use { rows -> buildSet { while(rows.next())add(rows.getLong(1)) } }
    }
    @Test fun `deletion cascades only selected matches and preserves draws baseline and unselected tickets`() {
        val rows=sample();val plan=TicketDeletionPlan.create(rows,setOf(1,3))
        database(rows) { db ->
            assertEquals(4,remove(db,plan))
            assertEquals(setOf(2L,102L),ids(db,"tickets"));assertEquals(setOf(2L,102L),ids(db,"matches"))
            db.createStatement().use { sql ->
                sql.executeQuery("SELECT drawDate FROM draws WHERE id=76").use { r ->assertTrue(r.next());assertEquals("2026-12-24",r.getString(1))}
                sql.executeQuery("SELECT totalDraws FROM baseline_frequency WHERE number=1").use { r ->assertTrue(r.next());assertEquals(2723,r.getInt(1))}
            }
        }
    }
    @Test fun `large selections are safely batched without deleting unselected rows`() {
        val selected=(1L..1200L).map{ticket(it,line=it.toInt())}+(1L..1200L).map{ticket(it+2000,line=it.toInt(),control=true)}
        val retained=listOf(ticket(9000,run=2),ticket(9001,run=2,control=true))
        val plan=TicketDeletionPlan.create(selected+retained,(1L..1200L).toSet())
        assertEquals(listOf(900,900,600),plan.batches().map{it.size})
        database(selected+retained){db->
            assertEquals(2400,remove(db,plan))
            assertEquals(setOf(9000L,9001L),ids(db,"tickets"));assertEquals(setOf(9000L,9001L),ids(db,"matches"))
        }
    }
}
