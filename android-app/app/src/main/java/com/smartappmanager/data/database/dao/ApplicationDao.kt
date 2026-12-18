package com.smartappmanager.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.smartappmanager.data.database.entities.ApplicationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ApplicationDao {
    @Query("SELECT * FROM applications ORDER BY appName COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<ApplicationEntity>>

    @Query("SELECT * FROM applications WHERE packageName = :packageName LIMIT 1")
    suspend fun getByPackage(packageName: String): ApplicationEntity?

    @Query("SELECT * FROM applications WHERE isHidden = 1 OR isDisabled = 1 OR isSuspended = 1 OR isRemovedForUser = 1 ORDER BY appName COLLATE NOCASE ASC")
    fun observeManagedOrHidden(): Flow<List<ApplicationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(apps: List<ApplicationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(app: ApplicationEntity)

    @Query("UPDATE applications SET isHidden = :hidden WHERE packageName = :packageName")
    suspend fun setLauncherHidden(packageName: String, hidden: Boolean)

    @Query("UPDATE applications SET isDisabled = :disabled WHERE packageName = :packageName")
    suspend fun setDisabled(packageName: String, disabled: Boolean)

    @Query("UPDATE applications SET isSuspended = :suspended WHERE packageName = :packageName")
    suspend fun setSuspended(packageName: String, suspended: Boolean)

    @Query("UPDATE applications SET isRemovedForUser = :removed WHERE packageName = :packageName")
    suspend fun setRemovedForUser(packageName: String, removed: Boolean)

    @Query("DELETE FROM applications WHERE packageName = :packageName AND isRemovedForUser = 0")
    suspend fun deleteUninstalled(packageName: String)
}
