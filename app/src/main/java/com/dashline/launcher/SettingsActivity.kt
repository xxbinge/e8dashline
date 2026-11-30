package com.dashline.launcher

import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.dashline.launcher.databinding.ActivitySettingsBinding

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

        // 👇 核心修复：不再用 binding.header.pageTitle，而是直接根据 ID 查找
        findViewById<TextView>(R.id.pageTitle)?.text = getString(R.string.settings_title)

        // 返回按钮同理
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

        // 系统应用开关点击逻辑
        binding.rowShowSystemApps.setOnClickListener {
            val newState = !prefs.showSystemApps
            prefs.showSystemApps = newState
            binding.switchSystemApps.isChecked = newState
        }
        binding.switchSystemApps.isChecked = prefs.showSystemApps

        refresh()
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