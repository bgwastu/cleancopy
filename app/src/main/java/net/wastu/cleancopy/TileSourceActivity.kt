package net.wastu.cleancopy

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File

/** Foreground source chooser opened by the Quick Settings tile. */
class TileSourceActivity : ComponentActivity() {
    private var pendingCameraUri: Uri? = null
    private var pendingCameraFile: File? = null

    private val camera = registerForActivityResult(ActivityResultContracts.TakePicture()) { captured ->
        val uri = pendingCameraUri
        if (captured && uri != null) {
            openCleaner(listOf(uri), cameraCapture = true)
        } else {
            pendingCameraFile?.delete()
        }
        pendingCameraUri = null
        pendingCameraFile = null
    }

    private val chooser = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            openCleaner(uris)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingCameraUri = savedInstanceState?.getString(STATE_CAMERA_URI)?.let(Uri::parse)
        pendingCameraFile = savedInstanceState?.getString(STATE_CAMERA_FILE)?.let(::File)

        setContent {
            CleanCopyTheme {
                TileSourceChooser(
                    onDismiss = { finish() },
                    onCamera = ::openCamera,
                    onChoose = ::openPicker,
                    onCurrentClipboard = {
                        startActivity(Intent(this, CleanClipboardActivity::class.java))
                        finish()
                    }
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(STATE_CAMERA_URI, pendingCameraUri?.toString())
        outState.putString(STATE_CAMERA_FILE, pendingCameraFile?.absolutePath)
        super.onSaveInstanceState(outState)
    }

    private fun openCamera() {
        val file = File(cacheDir, "clipboard/tile-camera/${System.currentTimeMillis()}.jpg").apply {
            parentFile?.mkdirs()
        }
        val uri = FileProvider.getUriForFile(this, "${BuildConfig.APPLICATION_ID}.fileprovider", file)
        pendingCameraFile = file
        pendingCameraUri = uri
        runCatching { camera.launch(uri) }
            .onFailure {
                pendingCameraFile?.delete()
                pendingCameraFile = null
                pendingCameraUri = null
                Toast.makeText(this, "No camera app is available", Toast.LENGTH_SHORT).show()
            }
    }

    private fun openPicker() {
        runCatching { chooser.launch(arrayOf("image/*", "video/*")) }.onFailure {
            Toast.makeText(this, "File picker unavailable in this profile", Toast.LENGTH_LONG).show()
        }
    }

    private fun openCleaner(uris: List<Uri>, cameraCapture: Boolean = false) {
        if (uris.isEmpty()) return
        startActivity(
            Intent(this, CleanMediaActivity::class.java).apply {
                putExtra(CleanMediaActivity.EXTRA_CAMERA_CAPTURE, cameraCapture)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                clipData = ClipData.newRawUri("CleanCopy selected media", uris.first()).also { clip ->
                    uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
                }
            }
        )
        finish()
    }

    companion object {
        private const val STATE_CAMERA_URI = "camera_uri"
        private const val STATE_CAMERA_FILE = "camera_file"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TileSourceChooser(
    onDismiss: () -> Unit,
    onCamera: () -> Unit,
    onChoose: () -> Unit,
    onCurrentClipboard: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Choose a source", Modifier.padding(bottom = 2.dp), style = MaterialTheme.typography.titleLarge)
            SourceOption(icon = { Icon(Icons.Outlined.PhotoCamera, null) }, title = "Camera", onClick = onCamera)
            SourceOption(icon = { Icon(Icons.Outlined.FolderOpen, null) }, title = "Photos & videos", onClick = onChoose)
            SourceOption(icon = { Icon(Icons.Outlined.ContentPaste, null) }, title = "Current clipboard", onClick = onCurrentClipboard)
        }
    }
}

@Composable
private fun SourceOption(icon: @Composable () -> Unit, title: String, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            icon()
            Spacer(Modifier.width(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
    }
}
