package balling.family.descendancytracker

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import balling.family.descendancytracker.data.BackupException
import balling.family.descendancytracker.data.BackupManager
import balling.family.descendancytracker.data.db.AppDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Imports a database built with the desktop schema and checks an export can go back to desktop. */
@RunWith(AndroidJUnit4::class)
class DesktopBackupTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var db: AppDatabase
    private lateinit var backup: BackupManager
    /** Work the repository starts by itself; stopped before the database closes. */
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default)

    @Before
    fun setUp() {
        context.deleteDatabase(TEST_DB)
        db = Room.databaseBuilder(context, AppDatabase::class.java, TEST_DB).build()
        backup = BackupManager(context, db, balling.family.descendancytracker.data.FamilyRepository(db, scope))
    }

    @After
    fun tearDown() {
        runBlocking { scope.coroutineContext[kotlinx.coroutines.Job]!!.cancelAndJoin() }
        db.close()
        context.deleteDatabase(TEST_DB)
    }

    @Test
    fun importsDesktopBackupWithAlteredColumnOrder() = runBlocking {
        backup.import(Uri.fromFile(desktopBackup(alteredOrder = true)))
        val dao = db.familyDao()
        val people = dao.observeActivePeople().first().sortedBy { it.personId }
        assertEquals(listOf("Mary Ann Jones", "John Jones"), people.map { it.preferredName })
        assertEquals("KWJ1-ABC", people[0].fsPid)
        assertEquals("14 Jun 1850", people[0].birthDateText)
        assertEquals("EXACT", people[0].birthDatePrecision)
        assertEquals(null, people[0].birthPlace) // Android-only column takes its default.
        assertTrue(people[0].isRoot)
        assertEquals(1, dao.observeActiveSpouseLinks().first().size)
        assertEquals(1, dao.observeActiveParentLinks().first().size)
        val ordinances = dao.ordinances(1)!!
        assertEquals("COMPLETE", ordinances.baptismStatus)
        assertFalse(ordinances.baptismReserved)
    }

    @Test
    fun importsFreshDesktopSchema() = runBlocking {
        backup.import(Uri.fromFile(desktopBackup(alteredOrder = false)))
        assertEquals(2, db.familyDao().observeActivePeople().first().size)
    }

    @Test
    fun exportMatchesDesktopColumnOrder() = runBlocking {
        backup.import(Uri.fromFile(desktopBackup(alteredOrder = false)))
        val out = File(context.cacheDir, "exported.db").apply { delete() }
        backup.export(Uri.fromFile(out))
        SQLiteDatabase.openDatabase(out.path, null, SQLiteDatabase.OPEN_READONLY).use { exported ->
            // The desktop imports with INSERT ... SELECT *, so its columns must come first and in order.
            for ((table, columns) in DESKTOP_COLUMNS) {
                val actual = exported.rawQuery("PRAGMA table_info($table)", null).use { c ->
                    buildList { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) }
                }
                assertEquals(table, columns, actual.take(columns.size))
            }
            val objects = exported.rawQuery("SELECT name FROM sqlite_master", null).use { c ->
                buildList { while (c.moveToNext()) add(c.getString(0)) }
            }
            assertTrue("idx_person_fs_pid_unique" in objects)
            assertFalse("room_master_table" in objects)
            assertEquals(2, exported.rawQuery("SELECT COUNT(*) FROM person", null).use { it.moveToFirst(); it.getInt(0) })
        }
    }

    /** A deleted person whose PID was entered again on someone new still exports; the new person keeps the PID. */
    @Test
    fun exportsWhenADeletedPersonSharesAPid() = runBlocking {
        val repository = balling.family.descendancytracker.data.FamilyRepository(db, scope)
        val old = repository.savePerson(balling.family.descendancytracker.core.model.Person(preferredName = "Old", fsPid = "KWJ1-AAA"))
        repository.deletePerson(old)
        repository.awaitGraph { it.person(old) == null }
        val new = repository.savePerson(balling.family.descendancytracker.core.model.Person(preferredName = "New", fsPid = "KWJ1-AAA"))
        val out = File(context.cacheDir, "exported-dup.db").apply { delete() }
        backup.export(Uri.fromFile(out))
        SQLiteDatabase.openDatabase(out.path, null, SQLiteDatabase.OPEN_READONLY).use { exported ->
            val pids = exported.rawQuery("SELECT person_id, fs_pid FROM person", null).use { c ->
                buildMap { while (c.moveToNext()) put(c.getLong(0), c.getString(1)) }
            }
            assertEquals(mapOf(old to null, new to "KWJ1-AAA"), pids)
        }
        // The device's own data is untouched.
        assertEquals("KWJ1-AAA", db.familyDao().person(old)?.fsPid)
    }

    @Test
    fun rejectsFilesThatAreNotBackups() = runBlocking {
        val junk = File(context.cacheDir, "junk.db").apply { writeText("not a database") }
        try {
            backup.import(Uri.fromFile(junk))
            fail("Expected BackupException")
        } catch (_: BackupException) {
        }
    }

    /** Builds a backup with the desktop SchemaMigrator's tables; [alteredOrder] mimics a database upgraded with ALTER TABLE. */
    private fun desktopBackup(alteredOrder: Boolean): File {
        val file = File(context.cacheDir, "desktop.db").apply { delete() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { d ->
            if (alteredOrder) {
                d.execSQL(
                    """CREATE TABLE person (person_id INTEGER PRIMARY KEY AUTOINCREMENT, stable_uuid TEXT NOT NULL UNIQUE,
                    preferred_name TEXT NOT NULL, given_names TEXT, surname TEXT, sex TEXT NOT NULL DEFAULT 'UNKNOWN',
                    is_living INTEGER NOT NULL DEFAULT 0, birth_date_text TEXT, death_date_text TEXT,
                    birth_date_precision TEXT NOT NULL DEFAULT 'UNKNOWN', death_date_precision TEXT NOT NULL DEFAULT 'UNKNOWN',
                    reviewed_status TEXT NOT NULL DEFAULT 'NOT_REVIEWED', notes TEXT, is_root INTEGER NOT NULL DEFAULT 0,
                    is_deleted INTEGER NOT NULL DEFAULT 0, created_at TEXT NOT NULL, updated_at TEXT NOT NULL,
                    fs_pid TEXT, last_reviewed_on TEXT, stewardship_status TEXT NOT NULL DEFAULT 'UNASSIGNED', deleted_at TEXT,
                    version INTEGER NOT NULL DEFAULT 1, sync_status TEXT NOT NULL DEFAULT 'LOCAL_ONLY', last_synced_at TEXT,
                    last_modified_by_device TEXT)"""
                )
            } else {
                d.execSQL(
                    """CREATE TABLE person (person_id INTEGER PRIMARY KEY AUTOINCREMENT, stable_uuid TEXT NOT NULL UNIQUE, fs_pid TEXT,
                    preferred_name TEXT NOT NULL, given_names TEXT, surname TEXT, sex TEXT NOT NULL DEFAULT 'UNKNOWN',
                    is_living INTEGER NOT NULL DEFAULT 0, birth_date_text TEXT, death_date_text TEXT,
                    birth_date_precision TEXT NOT NULL DEFAULT 'UNKNOWN', death_date_precision TEXT NOT NULL DEFAULT 'UNKNOWN',
                    reviewed_status TEXT NOT NULL DEFAULT 'NOT_REVIEWED', last_reviewed_on TEXT,
                    stewardship_status TEXT NOT NULL DEFAULT 'UNASSIGNED', notes TEXT, is_root INTEGER NOT NULL DEFAULT 0,
                    is_deleted INTEGER NOT NULL DEFAULT 0, created_at TEXT NOT NULL, updated_at TEXT NOT NULL, deleted_at TEXT,
                    version INTEGER NOT NULL DEFAULT 1, sync_status TEXT NOT NULL DEFAULT 'LOCAL_ONLY', last_synced_at TEXT,
                    last_modified_by_device TEXT)"""
                )
            }
            d.execSQL(
                """CREATE TABLE parent_child_link (link_id INTEGER PRIMARY KEY AUTOINCREMENT, stable_uuid TEXT NOT NULL UNIQUE,
                parent_person_id INTEGER NOT NULL, child_person_id INTEGER NOT NULL, child_order INTEGER, notes TEXT,
                is_deleted INTEGER NOT NULL DEFAULT 0, created_at TEXT NOT NULL, updated_at TEXT NOT NULL, deleted_at TEXT,
                version INTEGER NOT NULL DEFAULT 1, sync_status TEXT NOT NULL DEFAULT 'LOCAL_ONLY', last_synced_at TEXT,
                last_modified_by_device TEXT, FOREIGN KEY(parent_person_id) REFERENCES person(person_id),
                FOREIGN KEY(child_person_id) REFERENCES person(person_id), UNIQUE(parent_person_id, child_person_id))"""
            )
            d.execSQL(
                """CREATE TABLE spouse_link (spouse_link_id INTEGER PRIMARY KEY AUTOINCREMENT, stable_uuid TEXT NOT NULL UNIQUE,
                person_a_id INTEGER NOT NULL, person_b_id INTEGER NOT NULL, marriage_date_text TEXT, marriage_notes TEXT,
                sealing_to_spouse_status TEXT NOT NULL DEFAULT 'UNKNOWN', sealing_status_date TEXT, sealing_notes TEXT,
                is_deleted INTEGER NOT NULL DEFAULT 0, created_at TEXT NOT NULL, updated_at TEXT NOT NULL, deleted_at TEXT,
                version INTEGER NOT NULL DEFAULT 1, sync_status TEXT NOT NULL DEFAULT 'LOCAL_ONLY', last_synced_at TEXT,
                last_modified_by_device TEXT, UNIQUE(person_a_id, person_b_id))"""
            )
            d.execSQL(
                """CREATE TABLE person_ordinance_status (person_id INTEGER PRIMARY KEY, baptism_status TEXT NOT NULL DEFAULT 'UNKNOWN',
                confirmation_status TEXT NOT NULL DEFAULT 'UNKNOWN', initiatory_status TEXT NOT NULL DEFAULT 'UNKNOWN',
                endowment_status TEXT NOT NULL DEFAULT 'UNKNOWN', sealed_to_parents_status TEXT NOT NULL DEFAULT 'UNKNOWN',
                ordinance_notes TEXT, updated_at TEXT NOT NULL, version INTEGER NOT NULL DEFAULT 1,
                sync_status TEXT NOT NULL DEFAULT 'LOCAL_ONLY', last_synced_at TEXT, last_modified_by_device TEXT)"""
            )
            val now = "2026-01-01T00:00:00Z"
            d.execSQL(
                "INSERT INTO person (person_id, stable_uuid, fs_pid, preferred_name, given_names, surname, sex, birth_date_text, birth_date_precision, is_root, created_at, updated_at) " +
                    "VALUES (1, 'u1', 'KWJ1-ABC', 'Mary Ann Jones', 'Mary Ann', 'Jones', 'FEMALE', '14 Jun 1850', 'EXACT', 1, '$now', '$now')"
            )
            d.execSQL(
                "INSERT INTO person (person_id, stable_uuid, preferred_name, sex, death_date_text, death_date_precision, created_at, updated_at) " +
                    "VALUES (2, 'u2', 'John Jones', 'MALE', '1920', 'YEAR_ONLY', '$now', '$now')"
            )
            d.execSQL("INSERT INTO spouse_link (stable_uuid, person_a_id, person_b_id, created_at, updated_at) VALUES ('s1', 1, 2, '$now', '$now')")
            d.execSQL("INSERT INTO parent_child_link (stable_uuid, parent_person_id, child_person_id, created_at, updated_at) VALUES ('l1', 2, 1, '$now', '$now')")
            d.execSQL("INSERT INTO person_ordinance_status (person_id, baptism_status, updated_at) VALUES (1, 'COMPLETE', '$now')")
        }
        return file
    }

    companion object {
        const val TEST_DB = "backup-test.db"

        /** Column order of a database freshly created by the desktop SchemaMigrator. */
        val DESKTOP_COLUMNS = mapOf(
            "person" to listOf(
                "person_id", "stable_uuid", "fs_pid", "preferred_name", "given_names", "surname", "sex", "is_living",
                "birth_date_text", "death_date_text", "birth_date_precision", "death_date_precision", "reviewed_status",
                "last_reviewed_on", "stewardship_status", "notes", "is_root", "is_deleted", "created_at", "updated_at",
                "deleted_at", "version", "sync_status", "last_synced_at", "last_modified_by_device",
            ),
            "parent_child_link" to listOf(
                "link_id", "stable_uuid", "parent_person_id", "child_person_id", "child_order", "notes", "is_deleted",
                "created_at", "updated_at", "deleted_at", "version", "sync_status", "last_synced_at", "last_modified_by_device",
            ),
            "spouse_link" to listOf(
                "spouse_link_id", "stable_uuid", "person_a_id", "person_b_id", "marriage_date_text", "marriage_notes",
                "sealing_to_spouse_status", "sealing_status_date", "sealing_notes", "is_deleted", "created_at", "updated_at",
                "deleted_at", "version", "sync_status", "last_synced_at", "last_modified_by_device",
            ),
            "person_ordinance_status" to listOf(
                "person_id", "baptism_status", "confirmation_status", "initiatory_status", "endowment_status",
                "sealed_to_parents_status", "ordinance_notes", "updated_at", "version", "sync_status", "last_synced_at",
                "last_modified_by_device",
            ),
        )
    }
}
