package com.ruru.dandori.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.ruru.dandori.TestShop
import com.ruru.dandori.db.DandoriDatabase
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 備份檔的檢查（auth-design〈備份與還原〉）：在真的 SQLite 檔上跑 */
class BackupCheckTest {

    private class DriverProbe(private val driver: SqlDriver) : SqlProbe {
        override fun long(sql: String): Long? =
            driver.executeQuery(null, sql, { c -> QueryResult.Value(if (c.next().value) c.getLong(0) else null) }, 0).value

        override fun text(sql: String): String? =
            driver.executeQuery(null, sql, { c -> QueryResult.Value(if (c.next().value) c.getString(0) else null) }, 0).value
    }

    private val dir: File = Files.createTempDirectory("dandori-backup").toFile()

    private fun check(file: File): BackupProblem? {
        val driver = JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}")
        return try {
            BackupCheck.check(DriverProbe(driver), DandoriDatabase.Schema.version)
        } finally {
            driver.close()
        }
    }

    private fun snapshot(t: TestShop, version: Long = 1): File {
        t.driver.execute(null, "PRAGMA user_version = $version", 0)
        val file = File(dir, "dandori-$version-${System.nanoTime()}.db")
        t.driver.execute(null, "VACUUM INTO '${file.absolutePath.replace("'", "''")}'", 0)
        return file
    }

    @Test
    fun snapshotOfShopPasses() {
        val file = snapshot(TestShop())
        assertTrue(BackupCheck.isSqlite(file.readBytes().copyOf(16)))
        assertNull(check(file))
    }

    @Test
    fun newerSchemaIsRejected() {
        assertEquals(BackupProblem.TOO_NEW, check(snapshot(TestShop(), version = DandoriDatabase.Schema.version + 1)))
    }

    @Test
    fun otherDatabasesAreNotDandori() {
        val file = File(dir, "other.db")
        val driver = JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}")
        driver.execute(null, "CREATE TABLE notes (id TEXT)", 0)
        driver.close()
        assertEquals(BackupProblem.NOT_DANDORI, check(file))
    }

    @Test
    fun shopWithoutActiveOwnerIsRejected() {
        val t = TestShop()
        t.driver.execute(null, "UPDATE staff SET active = 0", 0)
        assertEquals(BackupProblem.NOT_DANDORI, check(snapshot(t)))
    }

    @Test
    fun nonSqliteFilesFailHeaderCheck() {
        assertFalse(BackupCheck.isSqlite("%PDF-1.7 not a database".toByteArray()))
        assertFalse(BackupCheck.isSqlite(ByteArray(3)))
    }
}
