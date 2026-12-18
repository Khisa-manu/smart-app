package com.smartappmanager.data.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.smartappmanager.data.database.dao.AppActionDao
import com.smartappmanager.data.database.dao.AppActivityDao
import com.smartappmanager.data.database.dao.AppSafetyDao
import com.smartappmanager.data.database.dao.ApplicationDao
import com.smartappmanager.data.database.entities.AppActionEntity
import com.smartappmanager.data.database.entities.AppActivityEntity
import com.smartappmanager.data.database.entities.AppSafetyEntity
import com.smartappmanager.data.database.entities.ApplicationEntity

@Database(
    entities = [
        ApplicationEntity::class,
        AppActivityEntity::class,
        AppActionEntity::class,
        AppSafetyEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class SmartAppDatabase : RoomDatabase() {
    abstract fun applicationDao(): ApplicationDao
    abstract fun appActivityDao(): AppActivityDao
    abstract fun appActionDao(): AppActionDao
    abstract fun appSafetyDao(): AppSafetyDao

    companion object {
        const val DATABASE_NAME = "smart_app_manager.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE applications ADD COLUMN isSuspended INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE applications ADD COLUMN isRemovedForUser INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
