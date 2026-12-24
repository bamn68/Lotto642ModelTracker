package com.gsbtechnologies.lotto642modeltracker

import com.gsbtechnologies.lotto642modeltracker.data.AppDatabase
import com.gsbtechnologies.lotto642modeltracker.data.SeedData
import java.sql.DriverManager
import org.junit.Assert.*
import org.junit.Test

class BaselineMigrationTest {
    @Test fun `schema upgrade adds cutoff and preserves all baseline and ticket data`() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { db ->
            db.createStatement().use { sql ->
                sql.execute("CREATE TABLE baseline_frequency (number INTEGER NOT NULL PRIMARY KEY, count INTEGER NOT NULL, totalDraws INTEGER NOT NULL)")
                sql.execute("CREATE TABLE tickets (id INTEGER PRIMARY KEY, numbersCsv TEXT NOT NULL)")
                sql.execute("INSERT INTO tickets VALUES (7, '1,2,3,4,5,6')")
                SeedData.baselineCounts.forEach { (n,c) -> sql.execute("INSERT INTO baseline_frequency VALUES ($n,$c,2678)") }
                sql.execute(AppDatabase.BASELINE_CUTOFF_MIGRATION_SQL)
                sql.executeQuery("SELECT * FROM baseline_frequency ORDER BY number").use { result ->
                    var count=0
                    while(result.next()) {
                        count++
                        assertEquals(SeedData.baselineCounts[result.getInt("number")],result.getInt("count"))
                        assertEquals(2678,result.getInt("totalDraws"))
                        assertEquals("2026-09-10",result.getString("cutoffDate"))
                    }
                    assertEquals(42,count)
                }
                sql.executeQuery("SELECT * FROM tickets WHERE id=7").use { result ->
                    assertTrue(result.next());assertEquals("1,2,3,4,5,6",result.getString("numbersCsv"))
                }
                sql.executeQuery("PRAGMA table_info(baseline_frequency)").use { result ->
                    var found=false
                    while(result.next()) if(result.getString("name")=="cutoffDate") {
                        found=true;assertEquals("TEXT",result.getString("type"));assertEquals(1,result.getInt("notnull"))
                        assertEquals("'2026-09-10'",result.getString("dflt_value"))
                    }
                    assertTrue(found)
                }
            }
        }
    }
}
