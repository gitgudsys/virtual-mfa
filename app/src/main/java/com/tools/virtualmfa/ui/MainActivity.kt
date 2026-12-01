package com.tools.virtualmfa.ui

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.PopupMenu
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.addTextChangedListener
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.snackbar.Snackbar
import com.tools.virtualmfa.MfaApp
import com.tools.virtualmfa.R
import com.tools.virtualmfa.crypto.BackupCrypto
import com.tools.virtualmfa.data.Account
import com.tools.virtualmfa.data.AccountJson
import com.tools.virtualmfa.data.AccountRepository
import com.tools.virtualmfa.data.Prefs
import com.tools.virtualmfa.databinding.ActivityMainBinding
import com.tools.virtualmfa.databinding.DialogBackupPasswordBinding
import com.tools.virtualmfa.databinding.SheetAddBinding
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding
    private lateinit var repo: AccountRepository
    private lateinit var prefs: Prefs
    private lateinit var adapter: AccountAdapter
    private var query = ""

    private val clipboardHandler = Handler(Looper.getMainLooper())
    private var lastCopied: String? = null
    private var pendingExportPassword: CharArray? = null
    private var pendingImportBytes: ByteArray? = null

    private val addLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) refresh()
    }

    private val exportLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
            val pwd = pendingExportPassword
            pendingExportPassword = null
            if (uri != null && pwd != null) writeBackup(uri, pwd)
        }

    private val importLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@registerForActivityResult
            val bytes = runCatching {
                contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            if (bytes == null) {
                snack(getString(R.string.error_backup_read))
            } else {
                pendingImportBytes = bytes
                showImportPasswordDialog()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)
        enableEdgeToEdge()
        applyInsets()

        repo = (application as MfaApp).repository
        prefs = Prefs(this)
        applySecureFlag()

        adapter = AccountAdapter(
            onClick = ::copyCode,
            onLongClick = ::showAccountMenu,
            onNext = ::nextHotp
        )
        b.list.adapter = adapter

        b.toolbar.inflateMenu(R.menu.menu_main)
        b.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_search -> { toggleSearch(); true }
                R.id.action_sort -> { showSortMenu(); true }
                R.id.action_export -> { showExportDialog(); true }
                R.id.action_import -> { importLauncher.launch(arrayOf("*/*")); true }
                R.id.action_settings -> {
                    startActivity(Intent(this, SettingsActivity::class.java)); true
                }
                else -> false
            }
        }

        b.searchInput.addTextChangedListener {
            query = it?.toString()?.trim().orEmpty()
            refresh()
        }

        b.fabAdd.setOnClickListener { showAddSheet() }
        b.emptyAdd.setOnClickListener { showAddSheet() }

        onBackPressedDispatcher.addCallback(this) {
            if (b.searchLayout.isVisible) hideSearch() else finish()
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (isActive) {
                    adapter.refreshCodes()
                    delay(250)
                }
            }
        }
        refresh()
    }

    override fun onResume() {
        super.onResume()
        applySecureFlag()
        refresh()
    }

    override fun onDestroy() {
        clipboardHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun applyInsets() {
        val density = resources.displayMetrics.density
        ViewCompat.setOnApplyWindowInsetsListener(b.root) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            b.toolbar.updatePadding(top = bars.top)
            b.list.updatePadding(bottom = bars.bottom + (88 * density).toInt())
            val lp = b.fabAdd.layoutParams as ViewGroup.MarginLayoutParams
            lp.bottomMargin = (16 * density).toInt() + bars.bottom
            b.fabAdd.layoutParams = lp
            WindowInsetsCompat.CONSUMED
        }
    }

    private fun applySecureFlag() {
        if (prefs.secureScreen) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun refresh() {
        var list = repo.all()
        if (query.isNotBlank()) {
            list = list.filter {
                it.issuer.contains(query, ignoreCase = true) ||
                    it.label.contains(query, ignoreCase = true)
            }
        }
        list = when (prefs.sortMode) {
            1 -> list.sortedBy { it.displayName.lowercase() }
            2 -> list.sortedByDescending { it.createdAt }
            else -> list.sortedBy { it.sortIndex }
        }
        adapter.submitList(list)
        val empty = list.isEmpty()
        b.emptyState.isVisible = empty
        b.list.isVisible = !empty
        if (empty) {
            b.emptyTitle.setText(if (query.isBlank()) R.string.empty_title else R.string.empty_no_match)
            b.emptySubtitle.isVisible = query.isBlank()
            b.emptyAdd.isVisible = query.isBlank()
        }
    }

    private fun toggleSearch() {
        if (b.searchLayout.isVisible) {
            hideSearch()
        } else {
            b.searchLayout.isVisible = true
            b.searchInput.requestFocus()
            val imm = getSystemService(InputMethodManager::class.java)
            imm.showSoftInput(b.searchInput, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun hideSearch() {
        b.searchLayout.isVisible = false
        b.searchInput.setText("")
        val imm = getSystemService(InputMethodManager::class.java)
        imm.hideSoftInputFromWindow(b.searchInput.windowToken, 0)
    }

    private fun showSortMenu() {
        val popup = PopupMenu(this, b.toolbar)
        popup.menu.add(0, 0, 0, R.string.sort_default)
        popup.menu.add(0, 1, 1, R.string.sort_name)
        popup.menu.add(0, 2, 2, R.string.sort_recent)
        popup.menu.setGroupCheckable(0, true, true)
        popup.menu.findItem(prefs.sortMode)?.isChecked = true
        popup.setOnMenuItemClickListener { item ->
            prefs.sortMode = item.itemId
            refresh()
            true
        }
        popup.show()
    }

    private fun showAddSheet() {
        val sheet = BottomSheetDialog(this)
        val sb = SheetAddBinding.inflate(layoutInflater)
        sb.rowScan.setOnClickListener {
            sheet.dismiss()
            addLauncher.launch(Intent(this, ScanActivity::class.java))
        }
        sb.rowManual.setOnClickListener {
            sheet.dismiss()
            addLauncher.launch(Intent(this, ManualAddActivity::class.java))
        }
        sheet.setContentView(sb.root)
        sheet.show()
    }

    private fun copyCode(a: Account) {
        val code = adapter.currentCode(a)
        val cm = getSystemService(ClipboardManager::class.java)
        val clip = ClipData.newPlainText("otp", code)
        if (Build.VERSION.SDK_INT >= 33) {
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        cm.setPrimaryClip(clip)
        b.root.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        snack(getString(R.string.copied))
        if (prefs.clipboardClear) {
            lastCopied = code
            clipboardHandler.removeCallbacksAndMessages(null)
            clipboardHandler.postDelayed({
                val current = cm.primaryClip?.getItemAt(0)?.text?.toString()
                if (current == lastCopied) {
                    if (Build.VERSION.SDK_INT >= 28) cm.clearPrimaryClip()
                    else cm.setPrimaryClip(ClipData.newPlainText("", ""))
                }
            }, 60_000)
        }
    }

    private fun showAccountMenu(a: Account) {
        MaterialAlertDialogBuilder(this)
            .setTitle(a.displayName)
            .setItems(arrayOf(getString(R.string.edit), getString(R.string.delete))) { _, which ->
                when (which) {
                    0 -> addLauncher.launch(
                        Intent(this, EditActivity::class.java).putExtra("account_id", a.id)
                    )
                    1 -> confirmDelete(a)
                }
            }
            .show()
    }

    private fun confirmDelete(a: Account) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_confirm_title)
            .setMessage(getString(R.string.delete_confirm_msg, a.displayName))
            .setPositiveButton(R.string.delete) { _, _ ->
                repo.delete(a.id)
                refresh()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun nextHotp(a: Account) {
        repo.incrementCounter(a.id)
        refresh()
        adapter.refreshCodes()
    }

    private fun showExportDialog() {
        val db = DialogBackupPasswordBinding.inflate(layoutInflater)
        db.passwordLayout.hint = getString(R.string.export_password_hint)
        db.confirmLayout.hint = getString(R.string.export_password_confirm)
        db.confirmLayout.isVisible = true
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.export_title)
            .setView(db.root)
            .setPositiveButton(R.string.ok) { _, _ ->
                val pwd = db.etPassword.text?.toString().orEmpty()
                val confirm = db.etConfirm.text?.toString().orEmpty()
                when {
                    pwd.length < 6 -> snack(getString(R.string.error_password_short))
                    pwd != confirm -> snack(getString(R.string.error_password_mismatch))
                    else -> {
                        pendingExportPassword = pwd.toCharArray()
                        val date = SimpleDateFormat("yyyyMMdd-HHmm", Locale.getDefault()).format(Date())
                        exportLauncher.launch("virtual-mfa-backup-$date.mfabak")
                    }
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun writeBackup(uri: android.net.Uri, password: CharArray) {
        val result = runCatching {
            val json = AccountJson.serialize(repo.all())
            val encrypted = BackupCrypto.encrypt(json.toByteArray(Charsets.UTF_8), password)
            contentResolver.openOutputStream(uri)?.use { it.write(encrypted) }
                ?: throw IllegalStateException("no output stream")
        }
        if (result.isSuccess) snack(getString(R.string.export_success))
        else snack(getString(R.string.error_backup_write))
    }

    private fun showImportPasswordDialog() {
        val db = DialogBackupPasswordBinding.inflate(layoutInflater)
        db.passwordLayout.hint = getString(R.string.import_password_hint)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.import_title)
            .setView(db.root)
            .setPositiveButton(R.string.ok) { _, _ ->
                val pwd = db.etPassword.text?.toString().orEmpty()
                if (pwd.isEmpty()) {
                    snack(getString(R.string.error_password_empty))
                    pendingImportBytes = null
                    return@setPositiveButton
                }
                val bytes = pendingImportBytes ?: return@setPositiveButton
                val accounts = runCatching {
                    val json = String(BackupCrypto.decrypt(bytes, pwd.toCharArray()), Charsets.UTF_8)
                    AccountJson.deserialize(json)
                }.getOrNull()
                if (accounts == null) {
                    snack(getString(R.string.error_backup_invalid))
                } else {
                    showImportModeDialog(accounts)
                }
            }
            .setNegativeButton(R.string.cancel) { _, _ -> pendingImportBytes = null }
            .show()
    }

    private fun showImportModeDialog(accounts: List<Account>) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.import_mode_title)
            .setItems(
                arrayOf(getString(R.string.import_merge), getString(R.string.import_replace))
            ) { _, which ->
                val count = if (which == 0) repo.merge(accounts)
                else {
                    repo.replaceAll(accounts)
                    accounts.size
                }
                pendingImportBytes = null
                refresh()
                snack(getString(R.string.import_success, count))
            }
            .setOnCancelListener { pendingImportBytes = null }
            .show()
    }

    private fun snack(msg: String) {
        Snackbar.make(b.root, msg, Snackbar.LENGTH_SHORT).show()
    }
}