package com.ruru.dandori.data

/** 對一個資料庫檔下查詢；Android 用 SQLiteDatabase，測試用 JDBC */
interface SqlProbe {
    fun long(sql: String): Long?
    fun text(sql: String): String?
}

enum class BackupProblem { NOT_DANDORI, CORRUPTED, TOO_NEW }

/** 還原前的檢查（auth-design〈備份與還原〉）；回傳 null 表示可以還原 */
object BackupCheck {
    private val HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    fun isSqlite(head: ByteArray): Boolean = head.size >= HEADER.size && HEADER.indices.all { head[it] == HEADER[it] }

    fun check(probe: SqlProbe, currentVersion: Long): BackupProblem? {
        val integrity = runCatching { probe.text("PRAGMA integrity_check") }.getOrNull()
        if (integrity != "ok") return BackupProblem.CORRUPTED
        val tables = runCatching {
            probe.long("SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name IN ('shop', 'staff', 'orders')")
        }.getOrNull()
        if (tables != 3L) return BackupProblem.NOT_DANDORI
        val version = probe.long("PRAGMA user_version") ?: 0
        if (version < 1) return BackupProblem.NOT_DANDORI
        if (version > currentVersion) return BackupProblem.TOO_NEW
        if (probe.long("SELECT COUNT(*) FROM shop") != 1L) return BackupProblem.NOT_DANDORI
        if ((probe.long("SELECT COUNT(*) FROM staff WHERE role = 'owner' AND active = 1") ?: 0) < 1) return BackupProblem.NOT_DANDORI
        return null
    }
}
