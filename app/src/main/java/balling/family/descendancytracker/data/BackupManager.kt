package balling.family.descendancytracker.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.sqlite.db.SupportSQLiteDatabase
import balling.family.descendancytracker.data.db.AppDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

class BackupException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Export and import of the SQLite backup file, in the same format the desktop app writes.
 * Import replaces the current data, as on desktop, after making a safety copy.
 */
@Singleton
class BackupManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val db: AppDatabase,
    private val repository: FamilyRepository,
) {
    /** Tables copied on import, parents before children. */
    private val tables = listOf("person", "parent_child_link", "spouse_link", "person_ordinance_status", "external_link")
    private val requiredTables = listOf("person", "parent_child_link", "spouse_link")

    suspend fun export(target: Uri) = withContext(Dispatchers.IO) {
        val file = writeCleanCopy(File(context.cacheDir, "export-${System.nanoTime()}.db"))
        try {
            // Replace the whole file. Some cloud providers only take "w", which they treat as a full replacement.
            val out = runCatching { context.contentResolver.openOutputStream(target, "wt") }.getOrNull()
                ?: context.contentResolver.openOutputStream(target, "w")
                ?: throw BackupException("Could not open the chosen file for writing.")
            out.use { o -> file.inputStream().use { it.copyTo(o) } }
        } finally {
            file.delete()
        }
    }

    /** Imports [source], replacing all data. Returns the safety copy made beforehand. */
    suspend fun import(source: Uri): File = withContext(Dispatchers.IO) {
        val incoming = File(context.cacheDir, "import.db")
        context.contentResolver.openInputStream(source)?.use { input -> incoming.outputStream().use { input.copyTo(it) } }
            ?: throw BackupException("Could not open the chosen file.")
        try {
            val sourceDb = try {
                SQLiteDatabase.openDatabase(incoming.path, null, SQLiteDatabase.OPEN_READONLY)
            } catch (e: Exception) {
                throw BackupException("The selected file is not a valid DescendencyTracker backup.", e)
            }
            sourceDb.use { src ->
                validate(src)
                val safety = safetyCopy()
                replaceAllFrom(src)
                repository.applyChildRule()
                safety
            }
        } finally {
            incoming.delete()
        }
    }

    private fun validate(src: SQLiteDatabase) {
        val check = try {
            src.rawQuery("PRAGMA integrity_check", null).use { if (it.moveToFirst()) it.getString(0) else null }
        } catch (e: Exception) {
            throw BackupException("The selected file is not a valid DescendencyTracker backup.", e)
        }
        if (!check.equals("ok", ignoreCase = true)) throw BackupException("The selected backup file did not pass SQLite integrity checking.")
        for (table in requiredTables) {
            if (!src.hasTable(table)) throw BackupException("The backup file is missing the $table table.")
        }
    }

    private fun replaceAllFrom(src: SQLiteDatabase) {
        db.runInTransaction {
            val dst = db.openHelper.writableDatabase
            dst.execSQL("PRAGMA defer_foreign_keys = ON")
            for (table in tables.reversed()) dst.execSQL("DELETE FROM $table")
            dst.execSQL("DELETE FROM sqlite_sequence WHERE name IN ('person', 'parent_child_link', 'spouse_link', 'external_link')")
            for (table in tables) {
                if (!src.hasTable(table)) continue
                // Copy only columns both sides know; columns the backup lacks take their defaults.
                val shared = dst.columns(table).intersect(src.columns(table).toSet()).toList()
                src.rawQuery("SELECT ${shared.joinToString()} FROM $table", null).use { cursor ->
                    while (cursor.moveToNext()) {
                        dst.insert(table, SQLiteDatabase.CONFLICT_ABORT, cursor.toContentValues(shared))
                    }
                }
            }
        }
    }

    private fun safetyCopy(): File {
        val dir = File(context.filesDir, "backups").apply { mkdirs() }
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
        return writeCleanCopy(File(dir, "descendency-tracker-before-import-$stamp.db"))
    }

    /**
     * Writes a standalone copy of the database: WAL checkpointed, journal mode DELETE, Room's own
     * bookkeeping table removed, and the desktop's partial PID index and user_version added.
     */
    private fun writeCleanCopy(target: File): File {
        db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }
        target.delete()
        context.getDatabasePath(db.openHelper.databaseName ?: AppDatabase.NAME).copyTo(target, overwrite = true)
        SQLiteDatabase.openDatabase(target.path, null, SQLiteDatabase.OPEN_READWRITE).use { copy ->
            copy.rawQuery("PRAGMA journal_mode = DELETE", null).use { it.moveToFirst() }
            copy.execSQL("DROP TABLE IF EXISTS room_master_table")
            // The desktop allows a PID on one row only, deleted or not. A deleted person whose PID was entered again gives
            // it up in the copy (the active one keeps it; between deleted ones, the newest), so the index can be made.
            copy.execSQL(
                """
                UPDATE person SET fs_pid = NULL WHERE fs_pid IS NOT NULL AND EXISTS (
                    SELECT 1 FROM person o WHERE o.fs_pid = person.fs_pid AND o.person_id != person.person_id
                    AND (o.is_deleted < person.is_deleted OR (o.is_deleted = person.is_deleted AND o.person_id > person.person_id))
                )
                """.trimIndent(),
            )
            copy.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_person_fs_pid_unique ON person (fs_pid) WHERE fs_pid IS NOT NULL")
            copy.execSQL("PRAGMA user_version = 2")
        }
        File(target.path + "-journal").delete()
        return target
    }

    private fun SQLiteDatabase.hasTable(name: String): Boolean =
        rawQuery("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf(name)).use { it.moveToFirst() }

    private fun SQLiteDatabase.columns(table: String): List<String> =
        rawQuery("PRAGMA table_info($table)", null).use { c -> buildList { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) } }

    private fun SupportSQLiteDatabase.columns(table: String): List<String> =
        query("PRAGMA table_info($table)").use { c -> buildList { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) } }

    private fun Cursor.toContentValues(columns: List<String>) = ContentValues(columns.size).also { values ->
        columns.forEachIndexed { i, column ->
            when (getType(i)) {
                Cursor.FIELD_TYPE_NULL -> values.putNull(column)
                Cursor.FIELD_TYPE_INTEGER -> values.put(column, getLong(i))
                Cursor.FIELD_TYPE_FLOAT -> values.put(column, getDouble(i))
                Cursor.FIELD_TYPE_BLOB -> values.put(column, getBlob(i))
                else -> values.put(column, getString(i))
            }
        }
    }
}
