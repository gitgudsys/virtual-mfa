package com.tools.virtualmfa.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.ViewGroup
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.tools.virtualmfa.MfaApp
import com.tools.virtualmfa.R
import com.tools.virtualmfa.data.Account
import com.tools.virtualmfa.data.OtpType
import com.tools.virtualmfa.databinding.ActivityScanBinding
import com.tools.virtualmfa.otp.OtpAuthUri
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class ScanActivity : AppCompatActivity() {

    private lateinit var b: ActivityScanBinding
    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var torchOn = false
    private val active = AtomicBoolean(true)
    private var lastDecode = 0L
    private lateinit var analysisExecutor: ExecutorService

    private val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                DecodeHintType.TRY_HARDER to true
            )
        )
    }

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startCamera() else handlePermissionDenied()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityScanBinding.inflate(layoutInflater)
        setContentView(b.root)
        enableEdgeToEdge()
        applyInsets()

        analysisExecutor = Executors.newSingleThreadExecutor()

        b.btnClose.setOnClickListener { finish() }
        b.btnTorch.setOnClickListener { toggleTorch() }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED
        ) {
            startCamera()
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(b.root) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            b.topBar.updatePadding(top = bars.top + (8 * resources.displayMetrics.density).toInt())
            val lp = b.tvHint.layoutParams as ViewGroup.MarginLayoutParams
            lp.bottomMargin = (64 * resources.displayMetrics.density).toInt() + bars.bottom
            b.tvHint.layoutParams = lp
            WindowInsetsCompat.CONSUMED
        }
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            try {
                cameraProvider = future.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(b.preview.surfaceProvider)
                }
                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(
                        ResolutionSelector.Builder()
                            .setResolutionStrategy(
                                ResolutionStrategy(
                                    android.util.Size(1280, 720),
                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                )
                            )
                            .build()
                    )
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(analysisExecutor) { proxy -> analyze(proxy) }
                cameraProvider?.unbindAll()
                camera = cameraProvider?.bindToLifecycle(
                    this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis
                )
                b.btnTorch.visibility =
                    if (camera?.cameraInfo?.hasFlashUnit() == true) android.view.View.VISIBLE
                    else android.view.View.GONE
            } catch (e: Exception) {
                snack(getString(R.string.error_generic))
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun analyze(proxy: ImageProxy) {
        try {
            if (!active.get()) return
            val now = SystemClock.elapsedRealtime()
            if (now - lastDecode < 200) return
            lastDecode = now
            val bitmap = proxy.toBitmap()
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            val source = RGBLuminanceSource(bitmap.width, bitmap.height, pixels)
            val result = reader.decodeWithState(BinaryBitmap(HybridBinarizer(source)))
            val text = result.text
            runOnUiThread { onScanned(text) }
        } catch (e: NotFoundException) {
        } catch (e: Exception) {
        } finally {
            reader.reset()
            proxy.close()
        }
    }

    private fun onScanned(text: String) {
        if (!active.get()) return
        val account = try {
            OtpAuthUri.parse(text)
        } catch (e: Exception) {
            snack(getString(R.string.scan_invalid))
            return
        }
        active.set(false)
        b.root.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        val typeInfo = if (account.type == OtpType.TOTP) {
            getString(R.string.totp_info, account.algorithm.name, account.period)
        } else {
            getString(R.string.hotp_counter, account.counter)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.scan_found_title)
            .setMessage("${account.displayName}\n${account.label}\n$typeInfo")
            .setPositiveButton(R.string.save) { _, _ ->
                (application as MfaApp).repository.add(account)
                setResult(RESULT_OK)
                finish()
            }
            .setNegativeButton(R.string.cancel) { _, _ -> active.set(true) }
            .setOnCancelListener { active.set(true) }
            .show()
    }

    private fun toggleTorch() {
        torchOn = !torchOn
        camera?.cameraControl?.enableTorch(torchOn)
        b.btnTorch.setImageResource(if (torchOn) R.drawable.ic_flash_on else R.drawable.ic_flash_off)
    }

    private fun handlePermissionDenied() {
        if (shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.scan_camera_denied)
                .setMessage(R.string.scan_camera_denied_msg)
                .setPositiveButton(R.string.retry) { _, _ ->
                    permissionLauncher.launch(Manifest.permission.CAMERA)
                }
                .setNegativeButton(R.string.cancel) { _, _ -> finish() }
                .show()
        } else {
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.scan_camera_denied)
                .setMessage(R.string.scan_camera_denied_msg)
                .setPositiveButton(R.string.go_settings) { _, _ ->
                    startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", packageName, null)
                        )
                    )
                    finish()
                }
                .setNegativeButton(R.string.cancel) { _, _ -> finish() }
                .show()
        }
    }

    private fun snack(msg: String) {
        Snackbar.make(b.root, msg, Snackbar.LENGTH_SHORT).show()
    }

    override fun onDestroy() {
        analysisExecutor.shutdown()
        cameraProvider?.unbindAll()
        super.onDestroy()
    }
}