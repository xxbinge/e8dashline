package com.e8dashline.e171

import android.app.ActivityManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.util.Log
import java.io.File

object GeelyWhitelistManager {

    private const val TAG = "GeelyWhitelist"
    private const val AUTHORITY = "com.geely.appstore.AppstoreProvider"
    private val BASE_URI: Uri = Uri.parse("content://$AUTHORITY/appInfo")

    fun dumpAll(context: Context): String {
        val sb = StringBuilder()
        var cursor: Cursor? = null
        try {
            cursor = context.contentResolver.query(BASE_URI, null, null, null, null)
            if (cursor == null) return "query returned null"
            sb.append("columns: ").append(cursor.columnNames.joinToString(", ")).append("\n")
            var count = 0
            while (cursor.moveToNext() && count < 20) {
                sb.append("row ").append(count).append(": ")
                for (i in 0 until cursor.columnCount) {
                    sb.append(cursor.getColumnName(i)).append("=")
                        .append(cursor.getString(i)).append("; ")
                }
                sb.append("\n")
                count++
            }
            sb.append("totalRows=").append(cursor.count)
        } catch (e: Exception) {
            Log.e(TAG, "dumpAll failed", e)
            sb.append("ERROR: ").append(e.javaClass.simpleName).append(": ").append(e.message)
        } finally {
            cursor?.close()
        }
        return sb.toString()
    }

    fun registerToDesktop(context: Context, packageName: String): Boolean {
        val pm = context.packageManager
        val pkgInfo = try {
            pm.getPackageInfo(packageName, 0)
        } catch (e: Exception) {
            Log.e(TAG, "getPackageInfo failed: $packageName", e)
            return false
        }

        val appInfo = pkgInfo.applicationInfo
        val appLabel = appInfo?.loadLabel(pm)?.toString() ?: packageName
        val versionCode = if (Build.VERSION.SDK_INT >= 28) {
            pkgInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.versionCode.toLong()
        }
        val apkSize = appInfo?.sourceDir?.let { File(it).length() } ?: 0L

        val values = ContentValues().apply {
            put("package_name", packageName)
            put("apk_name", appLabel)
            put("apk_icon", "")
            put("apk_size", apkSize)
            put("apk_version_code", versionCode)
            put("display_screen", 1)
        }

        return try {
            val updated = context.contentResolver.update(
                BASE_URI, values, "package_name = ?", arrayOf(packageName)
            )
            if (updated > 0) {
                Log.i(TAG, "updated existing record: $packageName")
                return true
            }
            val uri = context.contentResolver.insert(BASE_URI, values)
            Log.i(TAG, "insert result uri=$uri")
            uri != null
        } catch (e: Exception) {
            Log.e(TAG, "registerToDesktop failed: $packageName", e)
            false
        }
    }

    fun unregisterFromDesktop(context: Context, packageName: String): Boolean {
        return try {
            val deleted = context.contentResolver.delete(
                BASE_URI, "package_name = ?", arrayOf(packageName)
            )
            deleted > 0
        } catch (e: Exception) {
            Log.e(TAG, "unregister failed: $packageName", e)
            false
        }
    }

    fun isRegistered(context: Context, packageName: String): Boolean {
        var cursor: Cursor? = null
        return try {
            cursor = context.contentResolver.query(
                BASE_URI, null, "package_name = ?", arrayOf(packageName), null
            )
            cursor != null && cursor.moveToFirst()
        } catch (e: Exception) {
            Log.e(TAG, "isRegistered failed: $packageName", e)
            false
        } finally {
            cursor?.close()
        }
    }

    /** 保养模式：清除本应用白名单 */
    fun enterMaintenance(context: Context, packageName: String): Boolean =
        unregisterFromDesktop(context, packageName)

    /** 退出保养：恢复本应用白名单 */
    fun exitMaintenance(context: Context, packageName: String): Boolean =
        registerToDesktop(context, packageName)

    /** 重启后恢复本应用入口 */
    fun restoreSelfAfterReboot(context: Context, packageName: String): Boolean =
        registerToDesktop(context, packageName)

    fun restartLauncher(context: Context): Boolean {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolveInfo = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        val launcherPkg = resolveInfo?.activityInfo?.packageName
        Log.i(TAG, "launcherPkg=$launcherPkg")

        var killed = false
        if (!launcherPkg.isNullOrEmpty()) {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            am.killBackgroundProcesses(launcherPkg)
            try {
                val method = ActivityManager::class.java
                    .getMethod("forceStopPackage", String::class.java)
                method.invoke(am, launcherPkg)
                killed = true
            } catch (e: Exception) {
                Log.e(TAG, "forceStopPackage failed", e)
            }
        }

        try {
            val home = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(home)
        } catch (e: Exception) {
            Log.e(TAG, "start home failed", e)
        }
        return killed
    }
}