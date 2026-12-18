package com.smartappmanager.management

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

class SmartDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
    }
}
