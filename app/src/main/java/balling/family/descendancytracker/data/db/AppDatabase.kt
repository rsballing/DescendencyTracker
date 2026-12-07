package balling.family.descendancytracker.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [PersonEntity::class, ParentChildLinkEntity::class, SpouseLinkEntity::class, OrdinanceEntity::class, ExternalLinkEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun familyDao(): FamilyDao

    companion object {
        /** Same file name as the desktop database. */
        const val NAME = "descendency-tracker.db"

        /** Version 2 adds whether more children are still to be found. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE person ADD COLUMN children_listed TEXT NOT NULL DEFAULT 'UNKNOWN'")
            }
        }
    }
}
