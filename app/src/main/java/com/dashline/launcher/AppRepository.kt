// Copyright (C) 2026 Metehan Kaygısız
// SPDX-License-Identifier: GPL-3.0-only

package com.dashline.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo

object AppRepository {

    fun loadLaunchableApps(
        context: Context,
        exclude: Set<String> = emptySet(),
        showSystemApps: Boolean = false
    ): List<AppInfo> {
        val pm = context.packageManager
        val ownPackage = context.packageName
        val collator = LocaleManager.collator(context)

        return pm.queryIntentActivities(launcherIntent(), 0)
            .asSequence()
            .mapNotNull { resolveInfo ->
                val activity = resolveInfo.activityInfo ?: return@mapNotNull null
                val pkg = activity.packageName ?: return@mapNotNull null
                if (pkg == ownPackage) return@mapNotNull null
                if (pkg in exclude || targetOf(pkg, activity.name) in exclude) {
                    return@mapNotNull null
                }

                // 👇 根据参数过滤系统应用
                if (!showSystemApps) {
                    val isSystem = try {
                        val appInfo = pm.getApplicationInfo(pkg, 0)
                        (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
                    } catch (e: Exception) { false }
                    if (isSystem) return@mapNotNull null
                }

                AppInfo(
                    label = resolveInfo.loadLabel(pm).toString(),
                    packageName = pkg,
                    className = activity.name,
                    icon = resolveInfo.loadIcon(pm)
                )
            }
            .distinctBy { it.target }
            .sortedWith(compareBy(collator) { it.label })
            .toList()
    }

    fun targetOf(packageName: String, className: String): String = ComponentName(packageName, className).flattenToString()
    fun packageOf(target: String): String = componentOf(target)?.packageName ?: target
    fun resolve(context: Context, target: String): String = launchIntent(context, target)?.component?.let { iconKey(context.packageManager, it) } ?: target

    private fun iconKey(pm: PackageManager, component: ComponentName): String {
        if (launcherEntry(pm, component) != null) return component.flattenToString()
        val first = pm.queryIntentActivities(launcherIntent().setPackage(component.packageName), 0).firstOrNull()?.activityInfo
        return if (first != null) targetOf(first.packageName, first.name) else component.flattenToString()
    }

    fun launchFirstAvailable(context: Context, targets: List<String>): Boolean {
        for (target in targets) {
            if (target.isNotEmpty() && launch(context, target)) return true
        }
        return false
    }

    fun isInstalled(context: Context, target: String): Boolean = launchIntent(context, target) != null

    fun iconFor(context: Context, target: String?): android.graphics.drawable.Drawable? {
        if (target.isNullOrEmpty()) return null
        val pm = context.packageManager
        componentOf(target)?.let { launcherEntry(pm, it) }?.let { return it.loadIcon(pm) }
        return try { pm.getApplicationIcon(packageOf(target)) } catch (e: PackageManager.NameNotFoundException) { null }
    }

    fun labelFor(context: Context, target: String?): String? {
        if (target.isNullOrEmpty()) return null
        val pm = context.packageManager
        componentOf(target)?.let { launcherEntry(pm, it) }?.let { return it.loadLabel(pm).toString() }
        return try { pm.getApplicationLabel(pm.getApplicationInfo(packageOf(target), 0)).toString() } catch (e: PackageManager.NameNotFoundException) { null }
    }

    fun launch(context: Context, target: String): Boolean {
        val pm = context.packageManager
        val intent = launchIntent(context, target) ?: return false
        if (start(context, intent)) return true
        if (componentOf(target) == null) return false
        val fallback = pm.getLaunchIntentForPackage(packageOf(target)) ?: return false
        if (fallback.component == intent.component || !start(context, fallback)) return false
        return true
    }

    private fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: Exception) { false }

    private fun launchIntent(context: Context, target: String): Intent? {
        val pm = context.packageManager
        componentOf(target)?.let { component ->
            if (launcherEntry(pm, component) != null) return launcherIntent().setComponent(component)
        }
        return pm.getLaunchIntentForPackage(packageOf(target))
    }

    private fun componentOf(target: String): ComponentName? = if ('/' in target) ComponentName.unflattenFromString(target) else null

    private fun launcherEntry(pm: PackageManager, component: ComponentName): ResolveInfo? =
        pm.queryIntentActivities(launcherIntent().setPackage(component.packageName), 0).firstOrNull { it.activityInfo?.name == component.className }

    private fun launcherIntent(): Intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
}