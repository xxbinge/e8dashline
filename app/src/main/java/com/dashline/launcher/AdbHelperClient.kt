package com.dashline.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings

object AdbHelperClient {

    private const val HELPER_PACKAGE = "com.E171.adbhelper"
    private const val HELPER_RECEIVER = "com.E171.adbhelper.HelperReceiver"

    private const val ACTION_ENABLE_DEBUG_PAGE =
        "com.E171.adbhelper.ENABLE_DEBUG_PAGE"
    private const val ACTION_DISABLE_DEBUG_PAGE =
        "com.E171.adbhelper.DISABLE_DEBUG_PAGE"
    private const val ACTION_ENABLE_ADB =
        "com.E171.adbhelper.ENABLE_ADB"
    private const val ACTION_DISABLE_ADB =
        "com.E171.adbhelper.DISABLE_ADB"

    fun enableDebugPage(context: Context) =
        send(context, ACTION_ENABLE_DEBUG_PAGE)

    fun disableDebugPage(context: Context) =
        send(context, ACTION_DISABLE_DEBUG_PAGE)

    fun enableAdb(context: Context) =
        send(context, ACTION_ENABLE_ADB)

    fun disableAdb(context: Context) =
        send(context, ACTION_DISABLE_ADB)

    /** 显式 Component 发广播，隐式广播在车机上收不到 */
    private fun send(context: Context, action: String) {
        val intent = Intent(action).apply {
            component = ComponentName(HELPER_PACKAGE, HELPER_RECEIVER)
        }
        context.sendBroadcast(intent)
    }

    fun isInstalled(context: Context): Boolean = try {
        context.packageManager.getPackageInfo(HELPER_PACKAGE, 0)
        true
    } catch (e: Exception) {
        false
    }

    fun isDebugPageOn(context: Context): Boolean = try {
        Settings.Global.getString(
            context.contentResolver, "car_adb_switch_state"
        ) == "ON"
    } catch (t: Throwable) {
        false
    }

    fun isAdbOn(context: Context): Boolean = try {
        Settings.Global.getInt(
            context.contentResolver, Settings.Global.ADB_ENABLED, 0
        ) == 1
    } catch (t: Throwable) {
        false
    }

    /** 点完“开启隐藏调试选项”后拉起工程模式，让页面立刻刷新 */
    fun openEngineerMode(context: Context) {
        try {
            context.startActivity(
                Intent().setClassName(
                    "com.geely.engineermode",
                    "com.geely.engineermode.MainActivity"
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (t: Throwable) {
            // 没装工程模式就忽略
        }
    }
}