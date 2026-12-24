package com.e8dashline.e171

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.e8dashline.e171.databinding.ActivitySetupBinding
import java.util.concurrent.atomic.AtomicBoolean

class SetupActivity : BaseActivity() {

    private lateinit var binding: ActivitySetupBinding
    private lateinit var prefs: Prefs
    private val whitelistBusy = AtomicBoolean(false)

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

        binding.chooseSystemAppsRow.setOnClickListener {
            val newState = !prefs.showSystemApps
            prefs.showSystemApps = newState
            binding.switchSystemApps.isChecked = newState
        }
        binding.switchSystemApps.isChecked = prefs.showSystemApps

        // 欢迎页默认启用登记
        binding.switchWhitelist.isChecked = true

        binding.chooseWhitelistRow.setOnClickListener {
            if (!whitelistBusy.compareAndSet(false, true)) return@setOnClickListener
            val targetChecked = !binding.switchWhitelist.isChecked
            Thread {
                val ok = if (targetChecked) {
                    GeelyWhitelistManager.registerToDesktop(this, packageName)
                } else {
                    GeelyWhitelistManager.unregisterFromDesktop(this, packageName)
                }
                runOnUiThread {
                    whitelistBusy.set(false)
                    if (ok) {
                        binding.switchWhitelist.isChecked = targetChecked
                        Toast.makeText(
                            this,
                            if (targetChecked) "已登记，请重启桌面" else "已从目录移除",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        Toast.makeText(this, "操作失败，查看 logcat", Toast.LENGTH_SHORT).show()
                    }
                }
            }.start()
        }

        binding.locationRow.setOnClickListener { grantLocation() }

        binding.doneButton.setOnClickListener {
            prefs.setupDone = true
            if (!whitelistBusy.compareAndSet(false, true)) {
                proceedAfterDone()
                return@setOnClickListener
            }
            Thread {
                GeelyWhitelistManager.registerToDesktop(this, packageName)
                GeelyWhitelistManager.restartLauncher(this)
                runOnUiThread {
                    whitelistBusy.set(false)
                    proceedAfterDone()
                }
            }.start()
        }

        if (savedInstanceState == null && !prefs.askedLocation && !Permissions.hasLocation(this)) {
            prefs.askedLocation = true
            Permissions.requestLocation(this, REQ_LOCATION)
        }

        autoRegisterWhitelist()
        refreshLight()
    }

    private fun proceedAfterDone() {
        if (!DefaultLauncher.isDefault(this)) {
            DefaultLauncher.request(this, REQ_DEFAULT)
        } else {
            goHome()
        }
    }

    private fun autoRegisterWhitelist() {
        if (!whitelistBusy.compareAndSet(false, true)) return
        Thread {
            try {
                if (!GeelyWhitelistManager.isRegistered(this, packageName)) {
                    GeelyWhitelistManager.registerToDesktop(this, packageName)
                }
                val registered = GeelyWhitelistManager.isRegistered(this, packageName)
                runOnUiThread { binding.switchWhitelist.isChecked = registered }
            } finally {
                whitelistBusy.set(false)
            }
        }.start()
    }

    private fun refreshLight() {
        binding.languageValue.text = LocaleManager.displayName(this, prefs.language)
        binding.phoneValue.text =
            AppRepository.labelFor(this, prefs.phoneApp) ?: getString(R.string.not_set)
        binding.navValue.text =
            AppRepository.labelFor(this, prefs.navApp) ?: getString(R.string.not_set)
        binding.locationValue.text = accessLabel(Permissions.hasLocation(this))
        binding.switchSystemApps.isChecked = prefs.showSystemApps
        binding.switchWhitelist.isChecked = true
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
        refreshLight()
    }

    override fun onResume() {
        super.onResume()
        refreshLight()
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

    private fun accessLabel(granted: Boolean): String =
        getString(if (granted) R.string.access_granted else R.string.access_needed)

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_DEFAULT) goHome() else refreshLight()
    }

    override fun onBackPressed() { /* no-op */ }

    companion object {
        private const val REQ_PHONE = 1
        private const val REQ_NAV = 2
        private const val REQ_DEFAULT = 4
        private const val REQ_LOCATION = 5
    }
}