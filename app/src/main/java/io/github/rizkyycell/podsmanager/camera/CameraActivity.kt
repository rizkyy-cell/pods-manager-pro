package io.github.rizkyycell.podsmanager.camera

import android.Manifest
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.MediaActionSound
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import io.github.rizkyycell.podsmanager.ui.PodsTheme
import io.github.rizkyycell.podsmanager.ui.openAppSettings
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CameraActivity : ComponentActivity() {
    private lateinit var controller: LifecycleCameraController
    private lateinit var shutter: RemoteShutter
    private val sound = MediaActionSound()
    private var job: Job? = null
    private var granted by mutableStateOf(false)
    private var timer by mutableIntStateOf(0)
    private var countdown by mutableIntStateOf(0)
    private var flash by mutableStateOf(false)
    private var front by mutableStateOf(false)
    private var saving by mutableStateOf(false)
    private var lastPhoto by mutableStateOf<Uri?>(null)

    private val permission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = hasPermission()
        if (granted) bind() else openAppSettings(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        sound.load(MediaActionSound.SHUTTER_CLICK)
        shutter = RemoteShutter(this) { shoot() }
        controller = LifecycleCameraController(this).apply {
            setEnabledUseCases(CameraController.IMAGE_CAPTURE)
        }
        granted = hasPermission()
        if (granted) bind() else permission.launch(needed)
        setContent {
            PodsTheme(dark = true) {
                CameraScreen(
                    controller = controller,
                    granted = granted,
                    timer = timer,
                    countdown = countdown,
                    flash = flash,
                    saving = saving,
                    hasPhoto = lastPhoto != null,
                    onPermission = { permission.launch(needed) },
                    onShoot = { shoot() },
                    onTimer = { timer = if (timer == 0) 3 else if (timer == 3) 10 else 0 },
                    onFlash = { toggleFlash() },
                    onSwitch = { switchCamera() },
                    onOpenPhoto = { openPhoto() },
                    onClose = { finish() },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        shutter.start()
        if (!granted && hasPermission()) {
            granted = true
            bind()
        }
    }

    override fun onStop() {
        job?.cancel()
        countdown = 0
        shutter.stop()
        super.onStop()
    }

    override fun onDestroy() {
        sound.release()
        super.onDestroy()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode !in shutterKeys) return super.onKeyDown(keyCode, event)
        if (event.repeatCount == 0) shoot()
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        if (keyCode in shutterKeys) true else super.onKeyUp(keyCode, event)

    private fun hasPermission(): Boolean = needed.all {
        ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
    }

    private fun bind() {
        runCatching { controller.bindToLifecycle(this) }.onFailure { message("Kamera tidak bisa dibuka") }
    }

    private fun shoot() {
        if (!granted || saving) return
        if (countdown > 0) {
            job?.cancel()
            countdown = 0
            return
        }
        job = lifecycleScope.launch {
            countdown = timer
            while (countdown > 0) {
                delay(1_000)
                countdown--
            }
            capture()
        }
    }

    private fun capture() {
        saving = true
        val name = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "PMP_$name.jpg")
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Pods Manager Pro")
            }
        }
        val options = ImageCapture.OutputFileOptions
            .Builder(contentResolver, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            .build()
        val callback = object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(results: ImageCapture.OutputFileResults) {
                saving = false
                lastPhoto = results.savedUri
                sound.play(MediaActionSound.SHUTTER_CLICK)
            }

            override fun onError(exception: ImageCaptureException) {
                saving = false
                message("Foto gagal disimpan")
            }
        }
        runCatching { controller.takePicture(options, ContextCompat.getMainExecutor(this), callback) }
            .onFailure {
                saving = false
                message("Kamera belum siap")
            }
    }

    private fun toggleFlash() {
        flash = !flash
        controller.imageCaptureFlashMode = if (flash) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
    }

    private fun switchCamera() {
        val next = if (front) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
        runCatching {
            if (controller.hasCamera(next)) {
                controller.cameraSelector = next
                front = !front
            }
        }.onFailure { message("Kamera belum siap") }
    }

    private fun openPhoto() {
        val uri = lastPhoto ?: return
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "image/jpeg")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runCatching { startActivity(intent) }.onFailure { message("Tidak ada aplikasi galeri") }
    }

    private fun message(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

    private companion object {
        val needed: Array<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            arrayOf(Manifest.permission.CAMERA)
        } else {
            arrayOf(Manifest.permission.CAMERA, Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
        val shutterKeys = setOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_CAMERA)
    }
}
