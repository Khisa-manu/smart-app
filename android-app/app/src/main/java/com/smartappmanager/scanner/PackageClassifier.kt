package com.smartappmanager.scanner

import android.content.pm.ApplicationInfo
import com.smartappmanager.domain.models.AppOriginCategory
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PackageClassifier @Inject constructor() {

    private val oemPrefixes = listOf(
        "com.samsung.", "com.sec.", "com.osp.app.signin",
        "com.miui.", "com.xiaomi.", "com.mi.", "com.redmi.",
        "com.transsion.", "com.tecno.", "com.infinix.", "com.itel.", "com.hios.", "com.xos.",
        "com.oppo.", "com.coloros.", "com.oplus.", "com.heytap.",
        "com.vivo.", "com.bbk.", "com.iqoo.",
        "com.realme.", "com.oneplus.", "com.huawei.", "com.honor."
    )

    private val aospPrefixes = listOf(
        "com.android.", "android", "com.google.android."
    )

    fun classify(
        packageName: String,
        applicationInfo: ApplicationInfo?,
        isHiddenByLauncher: Boolean
    ): AppOriginCategory {
        if (applicationInfo == null) return AppOriginCategory.RESTRICTED_OR_UNKNOWN

        val isSystem = (applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        val isUpdatedSystem = (applicationInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0

        if (!applicationInfo.enabled) return AppOriginCategory.DISABLED
        if (isHiddenByLauncher) return AppOriginCategory.LAUNCHER_HIDDEN
        if (isUpdatedSystem) return AppOriginCategory.UPDATED_SYSTEM

        if (isSystem) {
            val isOemPackage = oemPrefixes.any { packageName.startsWith(it) } ||
                isManufacturerPartitionPath(applicationInfo.sourceDir)
            if (isOemPackage) return AppOriginCategory.MANUFACTURER_INSTALLED

            val isCoreAosp = aospPrefixes.any { packageName.startsWith(it) }
            return if (isCoreAosp) AppOriginCategory.ANDROID_SYSTEM else AppOriginCategory.MANUFACTURER_INSTALLED
        }

        // Non-system preloaded OEM partner bloatware sometimes sits in /product or /vendor or carries OEM prefix
        if (oemPrefixes.any { packageName.startsWith(it) }) {
            return AppOriginCategory.MANUFACTURER_INSTALLED
        }

        return AppOriginCategory.USER_INSTALLED
    }

    private fun isManufacturerPartitionPath(sourceDir: String?): Boolean {
        if (sourceDir == null) return false
        return sourceDir.startsWith("/vendor/") ||
            sourceDir.startsWith("/odm/") ||
            sourceDir.startsWith("/oem/") ||
            sourceDir.startsWith("/my_product/") ||
            sourceDir.startsWith("/product/priv-app/Mi") ||
            sourceDir.startsWith("/system/priv-app/Samsung")
    }
}
