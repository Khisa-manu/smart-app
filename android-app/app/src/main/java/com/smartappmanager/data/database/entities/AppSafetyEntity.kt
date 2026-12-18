package com.smartappmanager.data.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_safety")
data class AppSafetyEntity(
    @PrimaryKey
    val packageName: String,
    val riskLevel: String,
    val safetyReason: String,
    val dependencyInformation: String
)
