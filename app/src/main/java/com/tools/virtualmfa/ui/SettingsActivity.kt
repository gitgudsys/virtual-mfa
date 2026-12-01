package com.tools.virtualmfa.ui

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.tools.virtualmfa.MfaApp
import com.tools.virtualmfa.R
import com.tools.virtualmfa.data.Prefs
import com.tools.virtualmfa.databinding.ActivitySettingsBinding

class SettingsActivity : AppCompatActivity() {

    private lateinit var b: ActivitySettingsBinding
    private lateinit var prefs: Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(b.root)
        enableEdgeToEdge()
        applyInsets()

        prefs = Prefs(this)
        b.toolbar.setNavigationOnClickListener { finish() }

        updateThemeSummary()
        b.rowTheme.setOnClickListener { showThemeDialog() }

        b.switchSecure.isChecked = prefs.secureScreen
        b.switchSecure.setOnCheckedChangeListener { _, checked -> prefs.secureScreen = checked }

        b.switchClipboard.isChecked = prefs.clipboardClear
        b.switchClipboard.setOnCheckedChangeListener { _, checked -> prefs.clipboardClear = checked }

        val version = runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName
        }.getOrNull() ?: "1.0.0"
        b.tvVersion.text = getString(R.string.about_version, version)
    }

    private fun applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(b.root) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            b.toolbar.updatePadding(top = bars.top)
            b.scroll.updatePadding(bottom = bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
    }

    private fun themeLabels(): Array<String> = arrayOf(
        getString(R.string.theme_system),
        getString(R.string.theme_light),
        getString(R.string.theme_dark)
    )

    private fun updateThemeSummary() {
        b.tvThemeSummary.text = themeLabels()[prefs.theme.coerceIn(0, 2)]
    }

    private fun showThemeDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.theme_title)
            .setSingleChoiceItems(themeLabels(), prefs.theme) { dialog, which ->
                prefs.theme = which
                MfaApp.applyTheme(which)
                updateThemeSummary()
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}