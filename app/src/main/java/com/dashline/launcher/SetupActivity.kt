package com.dashline.launcher

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import com.dashline.launcher.databinding.ActivitySetupBinding

class SetupActivity : BaseActivity() {

    private lateinit var binding: ActivitySetupBinding
    private lateinit var prefs: Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySetupBinding.inflate(layoutInflater)
        setContentView(binding.root)
        prefs = Prefs(this)

        binding.chooseLanguageRow.setOnClickListener { showLanguageDialog() }
        binding.choosePhoneRow.setOnClickListener {
            AppPickerActivity.start(this, Prefs.ROLE_PHONE, REQ_PHONE)
        }
        binding.chooseNavRow.setOnClickListener {
            AppPickerActivity.start(this, Prefs.ROLE_NAV, REQ_NAV)
        }

        // 👇 新增：系统应用开关的点击绑定
        binding.chooseSystemAppsRow.setOnClickListener {
            val newState = !prefs.showSystemApps
            prefs.showSystemApps = newState
            binding.switchSystemApps.isChecked = newState
        }
        // 初始化开关状态
        binding.switchSystemApps.isChecked = prefs.showSystemApps

        binding.locationRow.setOnClickListener { grantLocation() }

        binding.doneButton.setOnClickListener {
            prefs.setupDone = true
            if (!DefaultLauncher.isDefault(this)) {
                DefaultLauncher.request(this, REQ_DEFAULT)
            } else {
                goHome()
            }
        }

        if (savedInstanceState == null && !prefs.askedLocation && !Permissions.hasLocation(this)) {
            prefs.askedLocation = true
            Permissions.requestLocation(this, REQ_LOCATION)
        }

        refresh()
    }

    private fun grantLocation() {
        when {
            Permissions.hasLocation(this) -> Unit
            Permissions.locationPermanentlyDenied(this) -> Permissions.openAppSettings(this)
            else -> Permissions.requestLocation(this, REQ_LOCATION)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun showLanguageDialog() {
        val codes = listOf("") + LocaleManager.LANGUAGES.map { it.code }
        val labels = (listOf(getString(R.string.language_system)) +
                LocaleManager.LANGUAGES.map { it.name }).toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.setup_choose_language)
            .setItems(labels) { _, which ->
                prefs.language = codes[which]
                recreate()
            }
            .show()
    }

    private fun refresh() {
        binding.languageValue.text = LocaleManager.displayName(this, prefs.language)
        binding.phoneValue.text =
            AppRepository.labelFor(this, prefs.phoneApp) ?: getString(R.string.not_set)
        binding.navValue.text =
            AppRepository.labelFor(this, prefs.navApp) ?: getString(R.string.not_set)

        binding.locationValue.text = accessLabel(Permissions.hasLocation(this))
        // 确保每次刷新时，开关状态都与 Prefs 同步
        binding.switchSystemApps.isChecked = prefs.showSystemApps
    }

    private fun accessLabel(granted: Boolean): String =
        getString(if (granted) R.string.access_granted else R.string.access_needed)

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_DEFAULT) goHome() else refresh()
    }

    override fun onBackPressed() { /* no-op */ }

    companion object {
        private const val REQ_PHONE = 1
        private const val REQ_NAV = 2
        private const val REQ_DEFAULT = 4
        private const val REQ_LOCATION = 5
    }
}