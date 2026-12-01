package com.tools.virtualmfa.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.tools.virtualmfa.MfaApp
import com.tools.virtualmfa.R
import com.tools.virtualmfa.data.Account
import com.tools.virtualmfa.data.OtpType
import com.tools.virtualmfa.databinding.ActivityEditBinding
import com.tools.virtualmfa.otp.Base32

class EditActivity : AppCompatActivity() {

    private lateinit var b: ActivityEditBinding
    private lateinit var account: Account

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityEditBinding.inflate(layoutInflater)
        setContentView(b.root)
        enableEdgeToEdge()
        applyInsets()

        val repo = (application as MfaApp).repository
        val id = intent.getStringExtra("account_id")
        val loaded = id?.let { repo.get(it) }
        if (loaded == null) {
            finish()
            return
        }
        account = loaded

        b.toolbar.setNavigationOnClickListener { finish() }
        b.etIssuer.setText(account.issuer)
        b.etLabel.setText(account.label)
        b.etSecret.setText(account.secret)
        if (account.type == OtpType.HOTP) {
            b.tvCounter.isVisible = true
            b.tvCounter.text = getString(R.string.counter_label, account.counter)
        }

        b.btnSave.setOnClickListener { save() }
        b.btnDelete.setOnClickListener { confirmDelete() }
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

    private fun save() {
        val issuer = b.etIssuer.text?.toString()?.trim().orEmpty()
        val label = b.etLabel.text?.toString()?.trim().orEmpty()
        val secretRaw = b.etSecret.text?.toString()?.trim().orEmpty()
        if (issuer.isEmpty() && label.isEmpty()) {
            snack(getString(R.string.error_label_required))
            return
        }
        val secret = try {
            Base32.normalize(secretRaw)
        } catch (e: Exception) {
            b.secretLayout.error = getString(R.string.error_secret_invalid)
            return
        }
        if (secret.isEmpty()) {
            b.secretLayout.error = getString(R.string.error_secret_invalid)
            return
        }
        b.secretLayout.error = null
        val updated = account.copy(
            issuer = issuer,
            label = label.ifEmpty { issuer },
            secret = secret
        )
        (application as MfaApp).repository.update(updated)
        setResult(RESULT_OK)
        finish()
    }

    private fun confirmDelete() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_confirm_title)
            .setMessage(getString(R.string.delete_confirm_msg, account.displayName))
            .setPositiveButton(R.string.delete) { _, _ ->
                (application as MfaApp).repository.delete(account.id)
                setResult(RESULT_OK)
                finish()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun snack(msg: String) {
        Snackbar.make(b.root, msg, Snackbar.LENGTH_SHORT).show()
    }
}