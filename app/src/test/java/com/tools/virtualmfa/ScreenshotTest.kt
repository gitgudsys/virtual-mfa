package com.tools.virtualmfa

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import androidx.core.view.updatePadding
import androidx.test.core.app.ApplicationProvider
import com.tools.virtualmfa.data.Account
import com.tools.virtualmfa.data.OtpAlgorithm
import com.tools.virtualmfa.data.OtpType
import com.tools.virtualmfa.databinding.ActivityMainBinding
import com.tools.virtualmfa.databinding.ActivityManualAddBinding
import com.tools.virtualmfa.databinding.ActivitySettingsBinding
import com.tools.virtualmfa.ui.AccountAdapter
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h914dp-420dpi")
class ScreenshotTest {

    private val width = 1080
    private val height = 2400

    private fun themeContext() = android.view.ContextThemeWrapper(
        ApplicationProvider.getApplicationContext(),
        R.style.Theme_VirtualMFA
    )

    private fun dp(v: Int): Int =
        (v * ApplicationProvider.getApplicationContext<android.app.Application>()
            .resources.displayMetrics.density).toInt()

    private fun render(name: String, root: View) {
        root.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, width, height)
        shadowOf(Looper.getMainLooper()).idle()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val tv = android.util.TypedValue()
        root.context.theme.resolveAttribute(android.R.attr.colorBackground, tv, true)
        val bg = if (tv.type >= android.util.TypedValue.TYPE_FIRST_COLOR_INT &&
            tv.type <= android.util.TypedValue.TYPE_LAST_COLOR_INT
        ) tv.data else android.graphics.Color.WHITE
        canvas.drawColor(bg)
        root.draw(canvas)
        val dir = File("build/screenshots").apply { mkdirs() }
        FileOutputStream(File(dir, name)).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun mainList() {
        val b = ActivityMainBinding.inflate(LayoutInflater.from(themeContext()))
        b.toolbar.updatePadding(top = dp(24))
        val adapter = AccountAdapter({}, {}, {})
        adapter.submitList(
            listOf(
                Account(
                    id = "1", issuer = "GitHub", label = "alice@example.com",
                    secret = "JBSWY3DPEHPK3PXP"
                ),
                Account(
                    id = "2", issuer = "Google", label = "bob@gmail.com",
                    secret = "GEZDGNBVGY3TQOJQ", algorithm = OtpAlgorithm.SHA1
                ),
                Account(
                    id = "3", issuer = "鍏徃 VPN", label = "carol",
                    secret = "MFRGGZDFMZTWQ2LK", type = OtpType.HOTP, counter = 3
                )
            )
        )
        b.list.adapter = adapter
        b.emptyState.visibility = View.GONE
        render("01-main.png", b.root)
    }

    @Test
    fun manualAdd() {
        val b = ActivityManualAddBinding.inflate(LayoutInflater.from(themeContext()))
        b.toolbar.updatePadding(top = dp(24))
        b.etIssuer.setText("GitHub")
        b.etLabel.setText("alice@example.com")
        b.etSecret.setText("JBSWY3DPEHPK3PXP")
        render("02-add.png", b.root)
    }

    @Test
    fun settings() {
        val b = ActivitySettingsBinding.inflate(LayoutInflater.from(themeContext()))
        b.toolbar.updatePadding(top = dp(24))
        b.tvThemeSummary.text = "璺熼殢绯荤粺"
        b.switchSecure.isChecked = true
        b.switchClipboard.isChecked = true
        b.tvVersion.text = "鐗堟湰 1.0.0"
        render("03-settings.png", b.root)
    }
}
