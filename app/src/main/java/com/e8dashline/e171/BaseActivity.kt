// Copyright (C) 2026 Metehan Kaygısız
// SPDX-License-Identifier: GPL-3.0-only

package com.e8dashline.e171

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

abstract class BaseActivity : AppCompatActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleManager.applyTo(newBase))
    }

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 1. 设置透明壁纸
        window.setBackgroundDrawableResource(android.R.color.transparent)
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)

        // 2. 让状态栏和导航栏透明
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT

        setupSystemBars()
    }

    override fun onResume() {
        super.onResume()
        setupSystemBars()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) setupSystemBars()
    }

    private fun setupSystemBars() {
        // 👇 让系统自动推挤安全区（白名单生效时，系统会给出正确的 Insets）
        WindowCompat.setDecorFitsSystemWindows(window, true)

        WindowCompat.getInsetsController(window, window.decorView).apply {
            show(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_BARS_BY_SWIPE
        }
    }

    override fun setContentView(view: View) {
        super.setContentView(view)
        view.background = null
        applyFallbackInsets(view)
    }

    override fun setContentView(layoutResID: Int) {
        super.setContentView(layoutResID)
        val root = findViewById<View>(android.R.id.content)
        root.background = null
        applyFallbackInsets(root)
    }

    /**
     * 👇 核心逻辑：
     * 如果系统上报了安全区（>0），就什么都不做，完全信任系统（防止双重 Padding）。
     * 如果系统上报为 0（未进白名单或系统没给），手动补齐 72 和 96。
     */
    private fun applyFallbackInsets(view: View) {
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())

            // 只要系统给了数值（哪怕只有几像素），就说明系统已经接管了，绝不手动推挤
            if (systemBars.top > 0 || systemBars.bottom > 0) {
                // 重置 Padding，防止系统已经推过、这里又加
                v.setPadding(0, 0, 0, 0)
            } else {
                // 系统完全没给，手动兜底（适配 2348x936 屏幕）
                val topInset = 72
                val bottomInset = 96
                v.setPadding(0, topInset, 0, bottomInset)
            }
            insets
        }
    }

    protected fun bindPageNav(backButton: View) {
        backButton.setOnClickListener { onBackPressed() }
    }

    protected fun goHome() {
        startActivity(
            Intent(this, HomeActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        )
        finish()
    }
}