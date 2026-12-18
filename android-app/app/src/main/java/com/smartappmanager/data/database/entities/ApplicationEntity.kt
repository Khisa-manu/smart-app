package com.smartappmanager.data.database.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "applications",
    indices = [
        Index(value = ["isSystemApp"]),
        Index(value = ["isDisabled"]),
        Index(value = ["isHidden"]),
        Index(value = ["originCategory"])
    ]
)
data class ApplicationEntity(
    @PrimaryKey
    val packageName: String,
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val isSystemApp: Boolean,
    val isUpdatedSystemApp: Boolean,
    val isDisabled: Boolean,
    val isHidden: Boolean,
    val isProtected: Boolean,
    val isSuspended: Boolean = false,
    val isRemovedForUser: Boolean = false,
    val installationSource: String?,
    val originCategory: String,
    val targetSdk: Int,
    val appCategory: Int,
    val firstInstallTime: Long,
    val lastUpdateTime: Long,
    val launchActivityName: String?,
    val requestedPermissionsSummary: String,
    val lastScanned: Long
)
