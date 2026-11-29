// Copyright (C) 2026 Metehan Kaygısız
// SPDX-License-Identifier: GPL-3.0-only

package com.dashline.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import com.dashline.launcher.databinding.ActivityAppDrawerBinding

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

        appAdapter = AppAdapter(emptyList(), onClick = { launch(it) }, onLongClick = { confirmHide(it) })
        binding.appGrid.layoutManager = GridLayoutManager(this, 7)
        binding.appGrid.adapter = appAdapter
        binding.appGrid.setHasFixedSize(true)

        frequentAdapter = AppAdapter(emptyList(), onClick = { launch(it) }, onLongClick = { app ->
            AlertDialog.Builder(this)
                .setTitle(app.label)
                .setItems(arrayOf("从常用中移除")) { _, _ ->
                    prefs.removeUsage(app.target)
                    reload()
                    applyPage()
                }
                .show()
        })
        binding.frequentGrid.layoutManager = GridLayoutManager(this, 7)
        binding.frequentGrid.adapter = frequentAdapter
        binding.frequentGrid.setHasFixedSize(true)

        reload()
        showFrequent()
    }

    private fun reload() {
        // 👇 传入 prefs.showSystemApps，实现动态过滤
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

    private fun confirmHide(app: AppInfo) {
        AlertDialog.Builder(this)
            .setTitle(app.label)
            .setItems(arrayOf(getString(R.string.hide_app))) { _, _ ->
                prefs.hideApp(app.target)
                reload()
                applyPage()
            }
            .show()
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