@file:OptIn(ExperimentalCamera2Interop::class)

package com.kamera.app

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.DynamicRange
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                CameraScreen()
            }
        }
    }
}

private val REQUIRED_PERMISSIONS = arrayOf(
    Manifest.permission.CAMERA,
    Manifest.permission.RECORD_AUDIO
)

private fun permissionsGranted(context: Context): Boolean =
    REQUIRED_PERMISSIONS.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

private suspend fun Context.getCameraProvider(): ProcessCameraProvider =
    suspendCoroutine { cont ->
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener(
            { cont.resume(future.get()) },
            ContextCompat.getMainExecutor(this)
        )
    }

private fun timestamp(): String =
    SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())

@Composable
fun CameraScreen() {
    val context = LocalContext.current
    var hasPermission by remember { mutableStateOf(permissionsGranted(context)) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { hasPermission = permissionsGranted(context) }

    LaunchedEffect(Unit) {
        if (!hasPermission) launcher.launch(REQUIRED_PERMISSIONS)
    }

    if (hasPermission) {
        CameraContent()
    } else {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Aplikasi butuh izin kamera dan mikrofon.")
            Button(
                onClick = { launcher.launch(REQUIRED_PERMISSIONS) },
                modifier = Modifier.padding(top = 16.dp)
            ) { Text("Beri izin") }
        }
    }
}

@Composable
fun CameraContent() {
    val context = LocalContext.current
    val lifecycleOwner = context as LifecycleOwner
    val mainExecutor = remember { ContextCompat.getMainExecutor(context) }

    var useFront by remember { mutableStateOf(false) }
    var stabilize by remember { mutableStateOf(true) }
    var uhd by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var recording by remember { mutableStateOf<Recording?>(null) }
    var report by remember { mutableStateOf<String?>(null) }

    val previewView = remember { PreviewView(context) }

    // Pasang ulang kamera saat pengaturan berubah
    LaunchedEffect(useFront, stabilize, uhd) {
        try {
            val provider = context.getCameraProvider()

            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }

            val target = if (uhd) Quality.UHD else Quality.FHD
            val recorder = Recorder.Builder()
                .setQualitySelector(
                    QualitySelector.from(target, FallbackStrategy.lowerQualityOrHigherThan(target))
                )
                .build()
            val vc = VideoCapture.Builder(recorder)
                .setVideoStabilizationEnabled(stabilize)
                .build()

            val ic = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .build()

            val selector = if (useFront) CameraSelector.DEFAULT_FRONT_CAMERA
            else CameraSelector.DEFAULT_BACK_CAMERA

            provider.unbindAll()
            camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, ic, vc)
            imageCapture = ic
            videoCapture = vc
        } catch (e: Exception) {
            Toast.makeText(context, "Gagal membuka kamera: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    fun takePhoto() {
        val ic = imageCapture ?: return
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "IMG_${timestamp()}")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Kamera")
        }
        val options = ImageCapture.OutputFileOptions.Builder(
            context.contentResolver,
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            values
        ).build()
        ic.takePicture(options, mainExecutor, object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                Toast.makeText(context, "Foto tersimpan", Toast.LENGTH_SHORT).show()
            }

            override fun onError(exc: ImageCaptureException) {
                Toast.makeText(context, "Foto gagal: ${exc.message}", Toast.LENGTH_LONG).show()
            }
        })
    }

    fun toggleRecording() {
        val current = recording
        if (current != null) {
            current.stop()
            return
        }
        val vc = videoCapture ?: return
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "VID_${timestamp()}")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/Kamera")
        }
        val options = MediaStoreOutputOptions.Builder(
            context.contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        ).setContentValues(values).build()

        recording = vc.output
            .prepareRecording(context, options)
            .withAudioEnabled()
            .start(mainExecutor) { event ->
                if (event is VideoRecordEvent.Finalize) {
                    recording = null
                    val msg = if (event.hasError()) "Rekaman gagal (kode ${event.error})"
                    else "Video tersimpan"
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            }
    }

    val isRecording = recording != null

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

        // Baris atas: pengaturan
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(12.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChipButton(if (stabilize) "EIS: ON" else "EIS: OFF", enabled = !isRecording) {
                stabilize = !stabilize
            }
            ChipButton(if (uhd) "4K" else "1080p", enabled = !isRecording) {
                uhd = !uhd
            }
            ChipButton("Info") {
                camera?.let { report = buildReport(it) }
            }
        }

        // Baris bawah: tombol utama
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(24.dp)
                .align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChipButton("Putar", enabled = !isRecording) { useFront = !useFront }

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable { takePhoto() }
            )

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(if (isRecording) RoundedCornerShape(16.dp) else CircleShape)
                    .background(Color.Red)
                    .clickable { toggleRecording() },
                contentAlignment = Alignment.Center
            ) {
                Text(if (isRecording) "STOP" else "REC", color = Color.White)
            }
        }
    }

    report?.let { text ->
        AlertDialog(
            onDismissRequest = { report = null },
            confirmButton = { TextButton(onClick = { report = null }) { Text("Tutup") } },
            title = { Text("Info kamera") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(text)
                }
            }
        )
    }
}

@Composable
private fun ChipButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (enabled) Color(0x99000000) else Color(0x44000000))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(label, color = Color.White)
    }
}

/** Laporan kemampuan kamera yang sedang aktif (kunci buat tahap berikutnya). */
private fun buildReport(camera: Camera): String {
    val info = camera.cameraInfo
    val c2 = Camera2CameraInfo.from(info)

    val ois = c2.getCameraCharacteristic(
        CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION
    )
    val vs = c2.getCameraCharacteristic(
        CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES
    )
    val level = c2.getCameraCharacteristic(
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL
    )
    val caps = Recorder.getVideoCapabilities(info)
    val qualities = caps.getSupportedQualities(DynamicRange.SDR).map {
        when (it) {
            Quality.UHD -> "4K"
            Quality.FHD -> "1080p"
            Quality.HD -> "720p"
            Quality.SD -> "480p"
            else -> it.toString()
        }
    }
    val zoom = info.zoomState.value

    val levelName = when (level) {
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "EXTERNAL"
        else -> "?"
    }

    return buildString {
        appendLine("ID kamera: ${c2.cameraId}")
        appendLine("Hardware level: $levelName")
        appendLine("OIS (optik): ${if (ois?.contains(1) == true) "ADA" else "tidak terdeteksi"}")
        appendLine(
            "Mode stabilisasi video (Camera2): " +
                (vs?.joinToString { m ->
                    when (m) {
                        0 -> "OFF"
                        1 -> "ON"
                        2 -> "PREVIEW"
                        else -> m.toString()
                    }
                } ?: "-")
        )
        appendLine("Stabilisasi video via CameraX: ${if (caps.isStabilizationSupported) "didukung" else "tidak didukung"}")
        appendLine("Resolusi video: ${qualities.joinToString().ifEmpty { "-" }}")
        appendLine("Zoom: ${zoom?.minZoomRatio ?: "-"}x sampai ${zoom?.maxZoomRatio ?: "-"}x")
    }
}
