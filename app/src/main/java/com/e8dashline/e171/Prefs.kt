// Copyright (C) 2026 Metehan Kaygısız
// SPDX-License-Identifier: GPL-3.0-only

package com.e8dashline.e171

import android.content.Context

class Prefs(context: Context) {

    private val sp = context.getSharedPreferences("radio_launcher", Context.MODE_PRIVATE)

    var setupDone: Boolean
        get() = sp.getBoolean(KEY_SETUP_DONE, false)
        set(v) = sp.edit().putBoolean(KEY_SETUP_DONE, v).apply()

    var phoneApp: String?
        get() = sp.getString(KEY_PHONE, null)
        set(v) = sp.edit().putString(KEY_PHONE, v).apply()

    var navApp: String
        get() = sp.getString(KEY_NAV, DEFAULT_NAV) ?: DEFAULT_NAV
        set(v) = sp.edit().putString(KEY_NAV, v).apply()

    var radioApp: String?
        get() = sp.getString(KEY_RADIO, null)
        set(v) = sp.edit().putString(KEY_RADIO, v).apply()

    var mediaApp: String?
        get() = sp.getString(KEY_MEDIA, null)
        set(v) = sp.edit().putString(KEY_MEDIA, v).apply()

    var carPlayApp: String?
        get() = sp.getString(KEY_CARPLAY, null)
        set(v) = sp.edit().putString(KEY_CARPLAY, v).apply()

    var askedLocation: Boolean
        get() = sp.getBoolean(KEY_ASKED_LOCATION, false)
        set(v) = sp.edit().putBoolean(KEY_ASKED_LOCATION, v).apply()

    var language: String
        get() = sp.getString(KEY_LANGUAGE, "") ?: ""
        set(v) = sp.edit().putString(KEY_LANGUAGE, v).apply()

    var keepScreenOn: Boolean
        get() = sp.getBoolean(KEY_KEEP_ON, true)
        set(v) = sp.edit().putBoolean(KEY_KEEP_ON, v).apply()

    var showSystemApps: Boolean
        get() = sp.getBoolean("show_system_apps", false)
        set(v) = sp.edit().putBoolean("show_system_apps", v).apply()

    // ===== 保养模式 =====
    var maintenanceMode: Boolean
        get() = sp.getBoolean(KEY_MAINTENANCE_MODE, false)
        set(v) = sp.edit().putBoolean(KEY_MAINTENANCE_MODE, v).apply()

    var maintenanceBootId: String
        get() = sp.getString(KEY_MAINTENANCE_BOOT_ID, "") ?: ""
        set(v) = sp.edit().putString(KEY_MAINTENANCE_BOOT_ID, v).apply()

    fun currentBootId(): String = try {
        java.io.File("/proc/sys/kernel/random/boot_id").readText().trim()
    } catch (e: Exception) {
        ""
    }

    val hiddenApps: Set<String>
        get() = HashSet(sp.getStringSet(KEY_HIDDEN, emptySet()) ?: emptySet())

    fun hideApp(target: String) =
        sp.edit().putStringSet(KEY_HIDDEN, hiddenApps + target).apply()

    fun clearHiddenApps() = sp.edit().remove(KEY_HIDDEN).apply()

    fun recordUsage(target: String) {
        val current = sp.getStringSet(KEY_USAGE, emptySet())?.toMutableList() ?: mutableListOf()
        current.remove(target)
        current.add(0, target)
        val list = current.take(12).toSet()
        sp.edit().putStringSet(KEY_USAGE, list).apply()
    }

    fun getUsageList(): List<String> {
        return sp.getStringSet(KEY_USAGE, emptySet())?.toList() ?: emptyList()
    }

    fun removeUsage(target: String) {
        val current = sp.getStringSet(KEY_USAGE, emptySet())?.toMutableSet() ?: mutableSetOf()
        current.remove(target)
        sp.edit().putStringSet(KEY_USAGE, current).apply()
    }

    fun candidatesFor(role: String): List<String> = when (role) {
        ROLE_PHONE -> listOfNotNull(phoneApp) + Defaults.PHONE
        ROLE_NAV -> listOf(navApp) + Defaults.NAV
        ROLE_RADIO -> listOfNotNull(radioApp) + Defaults.RADIO
        ROLE_MEDIA -> listOfNotNull(mediaApp) + Defaults.MEDIA
        ROLE_CARPLAY -> listOfNotNull(carPlayApp) + Defaults.CARPLAY
        else -> emptyList()
    }

    fun setForRole(role: String, target: String) {
        when (role) {
            ROLE_PHONE -> phoneApp = target
            ROLE_NAV -> navApp = target
            ROLE_RADIO -> radioApp = target
            ROLE_MEDIA -> mediaApp = target
            ROLE_CARPLAY -> carPlayApp = target
        }
    }

    companion object {
        const val DEFAULT_NAV = "com.google.android.apps.maps"

        private const val KEY_SETUP_DONE = "setup_done"
        private const val KEY_PHONE = "phone_app"
        private const val KEY_NAV = "nav_app"
        private const val KEY_RADIO = "radio_app"
        private const val KEY_MEDIA = "media_app"
        private const val KEY_CARPLAY = "carplay_app"
        private const val KEY_KEEP_ON = "keep_screen_on"
        private const val KEY_HIDDEN = "hidden_apps"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_ASKED_LOCATION = "asked_location"
        private const val KEY_USAGE = "usage_list"
        private const val KEY_MAINTENANCE_MODE = "maint_active"
        private const val KEY_MAINTENANCE_BOOT_ID = "maint_boot_id"

        const val ROLE_PHONE = "phone"
        const val ROLE_NAV = "nav"
        const val ROLE_RADIO = "radio"
        const val ROLE_MEDIA = "media"
        const val ROLE_CARPLAY = "carplay"
        const val ROLE_FAVORITE = "favorite"
    }
}

object Defaults {
    val PHONE = listOf("com.google.android.dialer", "com.android.dialer", "com.samsung.android.dialer")
    val NAV = listOf("com.google.android.apps.maps", "com.waze", "com.sygic.aura")
    val RADIO = listOf("com.mtk.fm", "com.microntek.radio", "com.android.fmradio", "com.rtk.fmradio")
    val MEDIA = listOf("com.spotify.music", "com.google.android.apps.youtube.music", "com.google.android.music")
    val CARPLAY = listOf("com.zjinnova.zlink", "net.easyconn")
}