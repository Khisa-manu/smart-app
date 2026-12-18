package com.smartappmanager.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.smartappmanager.data.database.entities.AppActionEntity
import com.smartappmanager.data.database.entities.AppSafetyEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AppActionDao {
    @Query("SELECT * FROM app_actions ORDER BY actionTimestamp DESC")
    fun observeAll(): Flow<List<AppActionEntity>>

    @Query("SELECT * FROM app_actions WHERE packageName = :packageName ORDER BY actionTimestamp DESC")
    suspend fun getForPackage(packageName: String): List<AppActionEntity>

    @Insert
    suspend fun insert(action: AppActionEntity)

    @Query("DELETE FROM app_actions")
    suspend fun clearAll()
}

@Dao
interface AppSafetyDao {
    @Query("SELECT * FROM app_safety")
    fun observeAll(): Flow<List<AppSafetyEntity>>

    @Query("SELECT * FROM app_safety WHERE packageName = :packageName LIMIT 1")
    suspend fun getByPackage(packageName: String): AppSafetyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<AppSafetyEntity>)
}
