package com.gsbtechnologies.lotto642modeltracker

import com.gsbtechnologies.lotto642modeltracker.data.AppDatabase
import com.gsbtechnologies.lotto642modeltracker.data.UPDATE_DRAW_PRIZE_SQL
import java.sql.DriverManager
import org.junit.Assert.*
import org.junit.Test

class DrawPrizeMigrationTest {
    @Test fun `upgrade preserves existing draws and enriches prizes without deleting matches`() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { db ->
            db.createStatement().use { sql ->
                sql.execute("PRAGMA foreign_keys=ON")
                sql.execute("CREATE TABLE draws (id INTEGER PRIMARY KEY, drawDate TEXT NOT NULL, numbersCsv TEXT NOT NULL)")
                sql.execute("CREATE TABLE matches (id INTEGER PRIMARY KEY, drawId INTEGER REFERENCES draws(id) ON DELETE CASCADE)")
                sql.execute("INSERT INTO draws VALUES (7,'2026-09-12','1,2,3,4,5,6')")
                sql.execute("INSERT INTO matches VALUES (91,7)")
                sql.execute(AppDatabase.DRAW_JACKPOT_MIGRATION_SQL)
                sql.execute(AppDatabase.DRAW_WINNERS_MIGRATION_SQL)
                sql.executeQuery("SELECT * FROM draws WHERE id=7").use { row ->
                    assertTrue(row.next());assertNull(row.getObject("jackpotCentavos"));assertNull(row.getObject("jackpotWinners"))
                    assertEquals("1,2,3,4,5,6",row.getString("numbersCsv"))
                }
                db.prepareStatement(UPDATE_DRAW_PRIZE_SQL).use { update ->
                    update.setLong(1,600000025L);update.setInt(2,0);update.setLong(3,7)
                    assertEquals(1,update.executeUpdate())
                }
                sql.executeQuery("SELECT * FROM draws WHERE id=7").use { row ->
                    assertTrue(row.next());assertEquals(600000025L,row.getLong("jackpotCentavos"));assertEquals(0,row.getInt("jackpotWinners"))
                    assertEquals("2026-09-12",row.getString("drawDate"))
                }
                sql.executeQuery("SELECT COUNT(*) FROM matches WHERE id=91 AND drawId=7").use { row ->
                    assertTrue(row.next());assertEquals(1,row.getInt(1))
                }
            }
        }
    }
}
