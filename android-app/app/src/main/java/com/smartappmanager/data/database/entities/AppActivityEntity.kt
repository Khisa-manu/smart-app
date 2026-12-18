package com.smartappmanager.data.database.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "app_activities",
    indices = [
        Index(value = ["packageName"]),
        Index(value = ["eventTimestamp"]),
        Index(value = ["packageName", "eventTimestamp", "eventType"], unique = true)
    ]
)
data class AppActivityEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val packageName: String,
    val appName: String,
    val eventType: String,
    val eventTimestamp: Long,
    val foregroundDuration: Long,
    val isUnexpected: Boolean = false,
    val unexpectedReason: String? = null
)
