package balling.family.descendancytracker

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import balling.family.descendancytracker.core.model.ChildrenListed
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.data.FamilyRepository
import balling.family.descendancytracker.data.db.AppDatabase
import balling.family.descendancytracker.data.toModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** A database from before "More children to find" opens with its people intact and the new column at its default. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before fun setUp() { context.deleteDatabase(DB) }
    @After fun tearDown() { context.deleteDatabase(DB) }

    @Test
    fun version1KeepsEveryoneAndGainsTheChildrenColumn() = runBlocking {
        // Build today's database with two people, then turn it back into version 1 by dropping the new column.
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        var db = Room.databaseBuilder(context, AppDatabase::class.java, DB).build()
        val repo = FamilyRepository(db, scope)
        repo.savePerson(Person(preferredName = "Ole Hansen", birthDateText = "1850", confirmedNoChildren = true))
        repo.savePerson(Person(preferredName = "Ingrid Hansen", isLiving = true))
        scope.coroutineContext[kotlinx.coroutines.Job]!!.cancelAndJoin()
        db.close()
        SQLiteDatabase.openDatabase(context.getDatabasePath(DB).path, null, SQLiteDatabase.OPEN_READWRITE).use { raw ->
            raw.execSQL("ALTER TABLE person DROP COLUMN children_listed")
            raw.version = 1
        }

        db = Room.databaseBuilder(context, AppDatabase::class.java, DB).addMigrations(AppDatabase.MIGRATION_1_2).build()
        try {
            val people = db.familyDao().observeActivePeople().first().map { it.toModel() }.sortedBy { it.preferredName }
            assertEquals(listOf("Ingrid Hansen", "Ole Hansen"), people.map { it.preferredName })
            assertEquals(true, people[1].confirmedNoChildren)
            assertEquals(listOf(ChildrenListed.UNKNOWN, ChildrenListed.UNKNOWN), people.map { it.childrenListed })
            // And the new value is kept.
            val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            FamilyRepository(db, scope2).savePerson(people[0].copy(childrenListed = ChildrenListed.MORE))
            scope2.coroutineContext[kotlinx.coroutines.Job]!!.cancelAndJoin()
            assertEquals(ChildrenListed.MORE, db.familyDao().observeActivePeople().first().map { it.toModel() }.first { it.preferredName == "Ingrid Hansen" }.childrenListed)
        } finally {
            db.close()
        }
    }

    private companion object { const val DB = "migration-test.db" }
}
