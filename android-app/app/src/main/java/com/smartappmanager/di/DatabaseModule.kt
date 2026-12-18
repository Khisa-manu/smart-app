package com.smartappmanager.di

import android.content.Context
import androidx.room.Room
import com.smartappmanager.data.database.SmartAppDatabase
import com.smartappmanager.data.database.dao.AppActionDao
import com.smartappmanager.data.database.dao.AppActivityDao
import com.smartappmanager.data.database.dao.AppSafetyDao
import com.smartappmanager.data.database.dao.ApplicationDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SmartAppDatabase =
        Room.databaseBuilder(
            context,
            SmartAppDatabase::class.java,
            SmartAppDatabase.DATABASE_NAME
        )
            .addMigrations(SmartAppDatabase.MIGRATION_1_2)
            .build()

    @Provides
    fun provideApplicationDao(db: SmartAppDatabase): ApplicationDao = db.applicationDao()

    @Provides
    fun provideAppActivityDao(db: SmartAppDatabase): AppActivityDao = db.appActivityDao()

    @Provides
    fun provideAppActionDao(db: SmartAppDatabase): AppActionDao = db.appActionDao()

    @Provides
    fun provideAppSafetyDao(db: SmartAppDatabase): AppSafetyDao = db.appSafetyDao()
}
