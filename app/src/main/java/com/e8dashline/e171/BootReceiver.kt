package com.e8dashline.e171

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

class BootReceiver : BroadcastReceiver() {

    private val tag = "BootReceiver"

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        Log.i(tag, "onReceive: $action")

        val isBoot = action == Intent.ACTION_BOOT_COMPLETED ||
                action == Intent.ACTION_LOCKED_BOOT_COMPLETED
        val isReplaced = action == Intent.ACTION_MY_PACKAGE_REPLACED

        if (!isBoot && !isReplaced) return

        val appContext = context.applicationContext
        val pendingResult = goAsync()

        Thread({
            try {
                val prefs = Prefs(appContext)

                // 保养模式：重启后恢复本应用桌面入口并退出保养
                if (prefs.maintenanceMode) {
                    val currentBoot = prefs.currentBootId()
                    val changed = currentBoot.isEmpty() || currentBoot != prefs.maintenanceBootId
                    if (changed || isBoot) {
                        Log.i(tag, "boot detected -> restore self whitelist")
                        GeelyWhitelistManager.restoreSelfAfterReboot(appContext, appContext.packageName)
                        prefs.maintenanceMode = false
                        prefs.maintenanceBootId = ""
                    }
                }

                // 开机后后台拉起本应用
                try {
                    val svc = Intent(appContext, KeepAliveService::class.java)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        appContext.startForegroundService(svc)
                    } else {
                        appContext.startService(svc)
                    }
                } catch (t: Throwable) {
                    Log.e(tag, "start KeepAliveService failed", t)
                }

            } catch (t: Throwable) {
                Log.e(tag, "boot handling failed", t)
            } finally {
                pendingResult.finish()
            }
        }, "maintenance-boot").start()
    }
}