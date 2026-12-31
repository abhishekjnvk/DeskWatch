package com.deskwatch.app.core

import android.content.Context
import android.content.SharedPreferences
import android.os.Build

/**
 * Provides device-protected SharedPreferences on API 24+ so alarms, timers, and
 * watch settings are readable during Direct Boot (before first PIN unlock after reboot).
 */
object StorageHelper {

    fun deviceContext(context: Context): Context {
        val appContext = context.applicationContext
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            appContext.createDeviceProtectedStorageContext()
        } else {
            appContext
        }
    }

    fun getDevicePrefs(context: Context, name: String): SharedPreferences {
        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val dpContext = appContext.createDeviceProtectedStorageContext()
            // Migrate legacy credential-encrypted prefs once (silently skipped if user is still locked)
            runCatching {
                dpContext.moveSharedPreferencesFrom(appContext, name)
            }
            return dpContext.getSharedPreferences(name, Context.MODE_PRIVATE)
        }
        return appContext.getSharedPreferences(name, Context.MODE_PRIVATE)
    }
}
