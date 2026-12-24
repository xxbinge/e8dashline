package com.e8dashline.e171

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.e8dashline.e171.databinding.ActivitySettingsBinding

class SettingsActivity : BaseActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var prefs: Prefs

    private companion object {
        const val REQ_DEFAULT_LAUNCHER = 10
        const val REQ_LOCATION = 11
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        prefs = Prefs(this)

        findViewById<TextView>(R.id.pageTitle)?.text = getString(R.string.settings_title)
        findViewById<android.view.View>(R.id.navBack)?.setOnClickListener { onBackPressed() }

        binding.rowLanguage.setOnClickListener { showLanguageDialog() }
        binding.rowPhone.setOnClickListener { AppPickerActivity.start(this, Prefs.ROLE_PHONE, 1) }
        binding.rowNav.setOnClickListener { AppPickerActivity.start(this, Prefs.ROLE_NAV, 2) }
        binding.rowRadio.setOnClickListener { AppPickerActivity.start(this, Prefs.ROLE_RADIO, 3) }
        binding.rowMedia.setOnClickListener { AppPickerActivity.start(this, Prefs.ROLE_MEDIA, 5) }
        binding.rowCarPlay.setOnClickListener { AppPickerActivity.start(this, Prefs.ROLE_CARPLAY, 7) }

        binding.rowLocationAccess.setOnClickListener {
            when {
                Permissions.hasLocation(this) -> Unit
                Permissions.locationPermanentlyDenied(this) -> Permissions.openAppSettings(this)
                else -> Permissions.requestLocation(this, REQ_LOCATION)
            }
        }

        binding.rowKeepOn.setOnClickListener {
            prefs.keepScreenOn = !prefs.keepScreenOn
            refresh()
        }

        binding.rowDefaultLauncher.setOnClickListener { DefaultLauncher.request(this, REQ_DEFAULT_LAUNCHER) }

        binding.rowResetHidden.setOnClickListener {
            prefs.clearHiddenApps()
            refresh()
        }

        binding.rowShowSystemApps.setOnClickListener {
            val newState = !prefs.showSystemApps
            prefs.showSystemApps = newState
            binding.switchSystemApps.isChecked = newState
        }
        binding.switchSystemApps.isChecked = prefs.showSystemApps

        // ===== ADB =====
        binding.rowEnableDebugPage.setOnClickListener {
            if (!AdbHelperClient.isInstalled(this)) {
                Toast.makeText(this, "未安装 ADB Helper", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val on = AdbHelperClient.isDebugPageOn(this)
            if (on) {
                AdbHelperClient.disableDebugPage(this)
                Toast.makeText(this, "已关闭隐藏调试选项", Toast.LENGTH_SHORT).show()
            } else {
                AdbHelperClient.enableDebugPage(this)
                Toast.makeText(this, "已开启隐藏调试选项", Toast.LENGTH_SHORT).show()
                AdbHelperClient.openEngineerMode(this)
            }
            binding.root.postDelayed({ refresh() }, 300)
        }

        binding.rowEnableAdb.setOnClickListener {
            if (!AdbHelperClient.isInstalled(this)) {
                Toast.makeText(this, "未安装 ADB Helper", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val on = AdbHelperClient.isAdbOn(this)
            if (on) {
                AlertDialog.Builder(this)
                    .setTitle("关闭 ADB")
                    .setMessage("关闭后会断开 USB ADB 连接，且没有无线 ADB 可恢复。确定要关闭吗？")
                    .setPositiveButton("关闭") { _, _ ->
                        AdbHelperClient.disableAdb(this)
                        Toast.makeText(this, "已关闭 ADB", Toast.LENGTH_SHORT).show()
                        binding.root.postDelayed({ refresh() }, 300)
                    }
                    .setNegativeButton("取消", null)
                    .show()
            } else {
                AdbHelperClient.enableAdb(this)
                Toast.makeText(this, "已开启 ADB，请插 USB 线", Toast.LENGTH_SHORT).show()
                binding.root.postDelayed({ refresh() }, 300)
            }
        }

        // ===== 原厂桌面白名单 =====
        binding.rowDesktopWhitelist.setOnClickListener {
            Thread {
                val ok = GeelyWhitelistManager.registerToDesktop(this, packageName)
                runOnUiThread {
                    Toast.makeText(
                        this,
                        if (ok) "已登记，请重启原厂桌面" else "写入失败，查看 logcat",
                        Toast.LENGTH_SHORT
                    ).show()
                    refresh()
                }
            }.start()
        }

        binding.rowRestartLauncher.setOnClickListener {
            Thread {
                GeelyWhitelistManager.restartLauncher(this)
                runOnUiThread {
                    Toast.makeText(this, "已发送重启原厂桌面指令", Toast.LENGTH_SHORT).show()
                }
            }.start()
        }

        // ===== 保养模式 =====
        binding.rowMaintenanceMode.setOnClickListener {
            if (prefs.maintenanceMode) {
                Thread {
                    GeelyWhitelistManager.exitMaintenance(this, packageName)
                    GeelyWhitelistManager.restartLauncher(this)
                    runOnUiThread {
                        prefs.maintenanceMode = false
                        prefs.maintenanceBootId = ""
                        refresh()
                        Toast.makeText(this, "保养模式已关闭，已恢复桌面入口", Toast.LENGTH_SHORT).show()
                    }
                }.start()
                return@setOnClickListener
            }

            // 开启前先弹确认窗（加大 UI）
            showMaintenanceConfirmDialog()
        }

        refresh()
    }

    private fun showMaintenanceConfirmDialog() {
        val dialog = AlertDialog.Builder(this)
            .setTitle("开启保养模式")
            .setMessage("打开保养模式本应用图标将从车机原厂桌面隐藏，长按语音+OK按键重启两次可自动恢复。")
            .setPositiveButton("开启") { _, _ ->
                Thread {
                    GeelyWhitelistManager.enterMaintenance(this, packageName)
                    GeelyWhitelistManager.restartLauncher(this)
                    runOnUiThread {
                        prefs.maintenanceMode = true
                        prefs.maintenanceBootId = prefs.currentBootId()
                        refresh()
                        Toast.makeText(this, "保养模式已开启", Toast.LENGTH_SHORT).show()
                    }
                }.start()
            }
            .setNegativeButton("取消", null)
            .create()

        dialog.show()

        // 放大标题、正文、按钮文字
        dialog.findViewById<TextView>(android.R.id.message)?.let {
            it.textSize = 22f
            it.setLineSpacing(0f, 1.25f)
        }
        dialog.findViewById<TextView>(androidx.appcompat.R.id.alertTitle)?.let {
            it.textSize = 26f
        }
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.textSize = 22f
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.textSize = 22f
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun showLanguageDialog() {
        val codes = listOf("") + LocaleManager.LANGUAGES.map { it.code }
        val labels = (listOf(getString(R.string.language_system)) + LocaleManager.LANGUAGES.map { it.name }).toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.settings_language)
            .setItems(labels) { _, which ->
                prefs.language = codes[which]
                val intent = Intent(this, HomeActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                startActivity(intent)
                finish()
            }
            .show()
    }

    private fun refresh() {
        binding.languageValue.text = LocaleManager.displayName(this, prefs.language)
        binding.phoneValue.text = label(prefs.phoneApp)
        binding.navValue.text = label(prefs.navApp)
        binding.radioValue.text = label(prefs.radioApp)
        binding.mediaValue.text = label(prefs.mediaApp)
        binding.carPlayValue.text = label(prefs.carPlayApp)
        binding.locationAccessValue.text = getString(if (Permissions.hasLocation(this)) R.string.access_granted else R.string.access_needed)
        binding.keepOnValue.text = getString(if (prefs.keepScreenOn) R.string.on else R.string.off)
        binding.defaultLauncherValue.text = getString(if (DefaultLauncher.isDefault(this)) R.string.yes else R.string.set_now)
        val hidden = prefs.hiddenApps.size
        binding.resetHiddenValue.text = resources.getQuantityString(R.plurals.hidden_count, hidden, hidden)
        binding.versionValue.text = getString(R.string.settings_version_value, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
        binding.switchSystemApps.isChecked = prefs.showSystemApps

        binding.switchDebugPage.isChecked = AdbHelperClient.isDebugPageOn(this)
        binding.switchAdb.isChecked = AdbHelperClient.isAdbOn(this)

        binding.switchMaintenanceMode.isChecked = prefs.maintenanceMode

        val registered = GeelyWhitelistManager.isRegistered(this, packageName)
        binding.desktopWhitelistValue.text = when {
            prefs.maintenanceMode -> "保养模式已清除"
            registered -> "已登记"
            else -> "未登记"
        }
    }

    private fun label(pkg: String?): String = AppRepository.labelFor(this, pkg) ?: getString(R.string.not_set)

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        refresh()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refresh()
    }
}