package com.smartappmanager.data.database.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "app_actions",
    indices = [
        Index(value = ["packageName"]),
        Index(value = ["actionTimestamp"])
    ]
)
data class AppActionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val packageName: String,
    val appName: String,
    val actionType: String,
    val previousState: String,
    val resultingState: String,
    val actionTimestamp: Long,
    val operationSuccess: Boolean,
    val errorMessage: String?,
    val restorationMethod: String?
)
