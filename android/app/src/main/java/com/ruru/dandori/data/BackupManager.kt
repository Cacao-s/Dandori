package com.ruru.dandori.data

import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import com.ruru.dandori.db.DandoriDatabase
import java.io.File

sealed interface Inspection {
    data class Ok(val candidate: File) : Inspection
    data class Rejected(val problem: BackupProblem) : Inspection
}

/** 備份檔就是整個 SQLite 檔（D-13）：匯出、檢查、換檔 */
class BackupManager(private val context: Context, private val driver: SqlDriver) {

    private val dbFile: File get() = context.getDatabasePath(DB_NAME)
    private val candidateFile: File get() = File(context.cacheDir, "restore-candidate.db")

    /** 先做完整快照再寫到老闆選的位置；VACUUM INTO 需要 SQLite 3.27（Android 11），舊系統改成先 checkpoint 再複製 */
    fun exportTo(uri: Uri) {
        val temp = File(context.cacheDir, "export-${System.nanoTime()}.db")
        try {
            val vacuumed = runCatching { driver.execute(null, "VACUUM INTO '${temp.absolutePath.replace("'", "''")}'", 0) }.isSuccess
            if (!vacuumed) {
                driver.executeQuery(null, "PRAGMA wal_checkpoint(TRUNCATE)", { QueryResult.Value(Unit) }, 0)
                dbFile.copyTo(temp, overwrite = true)
            }
            context.contentResolver.openOutputStream(uri, "wt")?.use { out -> temp.inputStream().use { it.copyTo(out) } }
                ?: error("cannot open $uri")
        } finally {
            temp.delete()
        }
    }

    fun inspect(uri: Uri): Inspection {
        val target = candidateFile
        target.delete()
        context.contentResolver.openInputStream(uri)?.use { input -> target.outputStream().use { input.copyTo(it) } }
            ?: return Inspection.Rejected(BackupProblem.NOT_DANDORI)
        val head = target.inputStream().use { it.readNBytesCompat(16) }
        if (!BackupCheck.isSqlite(head)) return reject(target, BackupProblem.NOT_DANDORI)
        val problem = runCatching {
            SQLiteDatabase.openDatabase(target.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                BackupCheck.check(AndroidProbe(db), DandoriDatabase.Schema.version)
            }
        }.getOrElse { BackupProblem.CORRUPTED }
        return if (problem == null) Inspection.Ok(target) else reject(target, problem)
    }

    /** 換掉資料庫；呼叫端接著要重新啟動 App */
    fun replaceWith(candidate: File) {
        driver.close()
        File(dbFile.path + "-wal").delete()
        File(dbFile.path + "-shm").delete()
        candidate.copyTo(dbFile, overwrite = true)
        candidate.delete()
    }

    private fun reject(file: File, problem: BackupProblem): Inspection {
        file.delete()
        return Inspection.Rejected(problem)
    }

    private class AndroidProbe(private val db: SQLiteDatabase) : SqlProbe {
        override fun long(sql: String): Long? = db.rawQuery(sql, null).use { c -> if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null }
        override fun text(sql: String): String? = db.rawQuery(sql, null).use { c -> if (c.moveToFirst() && !c.isNull(0)) c.getString(0) else null }
    }

    companion object {
        const val DB_NAME = "dandori.db"

        fun restartApp(context: Context) {
            val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)!!
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            context.startActivity(intent)
            Runtime.getRuntime().exit(0)
        }
    }
}

private fun java.io.InputStream.readNBytesCompat(n: Int): ByteArray {
    val buffer = ByteArray(n)
    var read = 0
    while (read < n) {
        val count = read(buffer, read, n - read)
        if (count < 0) break
        read += count
    }
    return buffer.copyOf(read)
}
