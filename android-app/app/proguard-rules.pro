# Keep Shizuku IPC provider and reflection target (AdbManager.executeAuthorizedCommand)
-keep class rikka.shizuku.** { *; }
-dontwarn rikka.shizuku.**

# Keep Device Admin receiver declared in AndroidManifest.xml
-keep class com.smartappmanager.management.SmartDeviceAdminReceiver { *; }

# Keep Room entities & DAO projection models
-keep class com.smartappmanager.data.database.entities.** { *; }
-keep class com.smartappmanager.data.database.dao.AppUsageAggregate { *; }
