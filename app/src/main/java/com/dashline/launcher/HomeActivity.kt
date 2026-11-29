// Copyright (C) 2026 Metehan Kaygısız
// SPDX-License-Identifier: GPL-3.0-only

package com.dashline.launcher

import android.content.Intent
import android.os.Bundle

/**
 * E8Launcher: 主页仪表盘已移除。
 * HomeActivity 仍作为系统 HOME 入口（Manifest 不改），但启动后立即跳转到
 * AppDrawerActivity（应用列表），自身不显示任何界面。
 */
class HomeActivity : BaseActivity() {

    private lateinit var prefs: Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)

        // 首次运行仍走 Setup（语言、默认应用、设为默认桌面）
        if (!prefs.setupDone) {
            startActivity(
                Intent(this, SetupActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
            finish()
            return
        }

        // 直接进入应用列表，不留主页
        startActivity(Intent(this, AppDrawerActivity::class.java))
        finish()
    }

    /**
     * 从应用列表按 Home 键回来时，HomeActivity 是 singleTask，onCreate 不会
     * 再跑，需要在这里再次转交到应用列表。
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (prefs.setupDone) {
            startActivity(Intent(this, AppDrawerActivity::class.java))
            finish()
        }
    }

    // 作为 HOME 应用，Back 键不应退出
    override fun onBackPressed() {
        // no-op
    }
}