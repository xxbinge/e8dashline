// Copyright (C) 2026 Metehan Kaygısız
// SPDX-License-Identifier: GPL-3.0-only

package com.dashline.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import com.dashline.launcher.databinding.ActivityAppDrawerBinding

/** 顶部三个文字按钮：常用列表 / 所有应用 / 设置。 */
class AppDrawerActivity : BaseActivity() {

    private lateinit var binding: ActivityAppDrawerBinding
    private lateinit var prefs: Prefs
    private lateinit var appAdapter: AppAdapter
    private lateinit var frequentAdapter: AppAdapter

    private var allApps: List<AppInfo> = emptyList()
    private var showingFrequent = true

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = reload()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAppDrawerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        prefs = Prefs(this)

        binding.btnFrequent.setOnClickListener { showFrequent() }
        binding.btnAllApps.setOnClickListener { showAll() }
        binding.btnSettings.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }

        appAdapter = AppAdapter(emptyList(), onClick = { launch(it) }, onLongClick = { showAppMenu(it) })
        binding.appGrid.layoutManager = GridLayoutManager(this, 7)
        binding.appGrid.adapter = appAdapter
        binding.appGrid.setHasFixedSize(true)

        frequentAdapter = AppAdapter(emptyList(), onClick = { launch(it) }, onLongClick = { showAppMenu(it) })
        binding.frequentGrid.layoutManager = GridLayoutManager(this, 7)
        binding.frequentGrid.adapter = frequentAdapter
        binding.frequentGrid.setHasFixedSize(true)

        reload()
        showFrequent()
    }

    private fun reload() {
        allApps = AppRepository.loadLaunchableApps(
            this,
            prefs.hiddenApps,
            showSystemApps = prefs.showSystemApps
        )
        appAdapter.update(allApps)

        val usageTargets = prefs.getUsageList()
        val frequentApps = usageTargets.mapNotNull { target -> allApps.find { it.target == target } }
        frequentAdapter.update(frequentApps)
        updateEmptyState()
    }

    private fun showFrequent() { showingFrequent = true; applyPage() }
    private fun showAll() { showingFrequent = false; applyPage() }

    private fun applyPage() {
        binding.frequentGrid.visibility = if (showingFrequent) View.VISIBLE else View.GONE
        binding.appGrid.visibility = if (showingFrequent) View.GONE else View.VISIBLE

        val active = ContextCompat.getColor(this, R.color.text_primary)
        val inactive = ContextCompat.getColor(this, R.color.text_secondary)

        binding.btnFrequent.setTextColor(if (showingFrequent) active else inactive)
        binding.btnAllApps.setTextColor(if (showingFrequent) inactive else active)
        binding.btnSettings.setTextColor(inactive)

        binding.btnFrequent.setTypeface(null, if (showingFrequent) Typeface.BOLD else Typeface.NORMAL)
        binding.btnAllApps.setTypeface(null, if (showingFrequent) Typeface.NORMAL else Typeface.BOLD)
        binding.btnSettings.setTypeface(null, Typeface.NORMAL)

        updateEmptyState()
    }

    private fun updateEmptyState() {
        val empty = if (showingFrequent) frequentAdapter.itemCount == 0 else allApps.isEmpty()
        binding.emptyState.visibility = if (empty) View.VISIBLE else View.GONE
        binding.emptyState.setText(R.string.no_apps)
    }

    private fun launch(app: AppInfo) {
        prefs.recordUsage(app.target)
        if (!AppRepository.launch(this, app.target)) {
            Toast.makeText(this, getString(R.string.couldnt_launch, app.label), Toast.LENGTH_SHORT).show()
        } else { reload() }
    }

    /** 👇 超大自定义弹窗，不透明背景 */
    private fun showAppMenu(app: AppInfo) {
        val options = mutableListOf<String>()

        if (prefs.getUsageList().contains(app.target)) {
            options.add("从常用中移除")
        }

        val isSystem = try {
            val info = packageManager.getApplicationInfo(app.packageName, 0)
            (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        } catch (e: Exception) { true }

        if (!isSystem) {
            options.add("卸载应用")
        }

        if (options.isEmpty()) return

        // 创建一个自适应的 Dialog
        val dialog = AlertDialog.Builder(this).create()

        // 用代码动态构建一个超大号的布局
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(80, 80, 80, 80) // 四周留白
            // 整个弹窗的背景改成深灰黑色，不透明度 90%
            setBackgroundColor(Color.parseColor("#E6222222"))
        }

        // 大标题
        val titleView = TextView(this).apply {
            text = app.label
            textSize = 34f // 标题字号
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, 60)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        layout.addView(titleView)

        // 循环添加超大选项按钮
        for (option in options) {
            val button = TextView(this).apply {
                text = option
                textSize = 30f // 选项字体加大
                setTextColor(Color.WHITE)
                setPadding(40, 50, 40, 50) // 按钮上下内边距加大
                // 按钮背景改为更深的深蓝灰，不透明
                setBackgroundColor(Color.parseColor("#FF333B44"))
                setOnClickListener {
                    dialog.dismiss()
                    if (option == "从常用中移除") {
                        prefs.removeUsage(app.target)
                        reload()
                        applyPage()
                    } else if (option == "卸载应用") {
                        uninstallApp(app)
                    }
                }
            }

            // 给按钮加外边距，隔开一点
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 15, 0, 15) }

            layout.addView(button, params)
        }

        dialog.setView(layout)

        // 强制弹窗宽度占屏幕的 80%
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.8f).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        // 去掉系统自带的小背景，让弹窗卡片呈现圆角
        dialog.window?.setBackgroundDrawableResource(R.drawable.card_dark)

        dialog.show()
    }

    private fun uninstallApp(app: AppInfo) {
        try {
            val intent = Intent(Intent.ACTION_DELETE,
                Uri.fromParts("package", app.packageName, null))
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "无法调起卸载界面", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        registerReceiver(packageReceiver, filter)
        reload()
        applyPage()
    }

    override fun onPause() {
        super.onPause()
        try { unregisterReceiver(packageReceiver) } catch (e: IllegalArgumentException) {}
    }
}