package com.tools.virtualmfa.ui

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.addTextChangedListener
import com.google.android.material.snackbar.Snackbar
import com.tools.virtualmfa.MfaApp
import com.tools.virtualmfa.R
import com.tools.virtualmfa.data.Account
import com.tools.virtualmfa.data.OtpAlgorithm
import com.tools.virtualmfa.data.OtpType
import com.tools.virtualmfa.databinding.ActivityManualAddBinding
import com.tools.virtualmfa.otp.Base32
import com.tools.virtualmfa.otp.OtpAuthUri
import java.util.UUID

class ManualAddActivity : AppCompatActivity() {

    private lateinit var b: ActivityManualAddBinding
    private var parsingUri = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityManualAddBinding.inflate(layoutInflater)
        setContentView(b.root)
        enableEdgeToEdge()
        applyInsets()

        b.toolbar.setNavigationOnClickListener { finish() }

        setupSpinner(b.spType, listOf("TOTP", "HOTP"))
        setupSpinner(b.spAlgorithm, listOf("SHA1", "SHA256", "SHA512"))
        setupSpinner(b.spDigits, listOf("6", "8"))

        b.spType.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val hotp = position == 1
                b.periodLayout.isVisible = !hotp
                b.counterLayout.isVisible = hotp
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        b.btnAdvanced.setOnClickListener {
            b.advancedGroup.isVisible = !b.advancedGroup.isVisible
        }

        b.etSecret.addTextChangedListener { text ->
            if (parsingUri) return@addTextChangedListener
            val s = text?.toString()?.trim().orEmpty()
            if (s.startsWith("otpauth://", ignoreCase = true)) {
                val account = runCatching { OtpAuthUri.parse(s) }.getOrNull()
                if (account != null) {
                    parsingUri = true
                    fillFromAccount(account)
                    parsingUri = false
                    snack(getString(R.string.uri_recognized))
                }
            }
        }

        b.btnSave.setOnClickListener { save() }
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

    private fun setupSpinner(spinner: android.widget.Spinner, items: List<String>) {
        spinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            items
        ).also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
    }

    private fun fillFromAccount(a: Account) {
        b.etIssuer.setText(a.issuer)
        b.etLabel.setText(a.label)
        b.etSecret.setText(a.secret)
        b.spType.setSelection(if (a.type == OtpType.HOTP) 1 else 0)
        b.spAlgorithm.setSelection(a.algorithm.ordinal)
        b.spDigits.setSelection(if (a.digits == 8) 1 else 0)
        b.etPeriod.setText(a.period.toString())
        b.etCounter.setText(a.counter.toString())
        if (a.type == OtpType.HOTP || a.algorithm != OtpAlgorithm.SHA1 || a.digits != 6 || a.period != 30) {
            b.advancedGroup.isVisible = true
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

        val type = if (b.spType.selectedItemPosition == 1) OtpType.HOTP else OtpType.TOTP
        val algorithm = OtpAlgorithm.entries[b.spAlgorithm.selectedItemPosition]
        val digits = if (b.spDigits.selectedItemPosition == 1) 8 else 6
        val period = b.etPeriod.text?.toString()?.toIntOrNull() ?: 30
        if (period !in 1..300) {
            b.periodLayout.error = getString(R.string.error_period_invalid)
            return
        }
        b.periodLayout.error = null
        val counter = b.etCounter.text?.toString()?.toLongOrNull() ?: 0L
        if (counter < 0) {
            b.counterLayout.error = getString(R.string.error_counter_invalid)
            return
        }
        b.counterLayout.error = null

        val account = Account(
            id = UUID.randomUUID().toString(),
            issuer = issuer,
            label = label.ifEmpty { issuer },
            secret = secret,
            type = type,
            algorithm = algorithm,
            digits = digits,
            period = period,
            counter = counter
        )
        (application as MfaApp).repository.add(account)
        setResult(RESULT_OK)
        finish()
    }

    private fun snack(msg: String) {
        Snackbar.make(b.root, msg, Snackbar.LENGTH_SHORT).show()
    }
}