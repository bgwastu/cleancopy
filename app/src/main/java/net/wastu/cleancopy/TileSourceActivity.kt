package net.wastu.cleancopy

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File

/** Foreground source chooser opened by the Quick Settings tile. */
class TileSourceActivity : ComponentActivity() {
    private var pendingCameraUri: Uri? = null
    private var pendingCameraFile: File? = null
    /** Set when the home screen's Camera shortcut wants the camera straight away, with no chooser. */
    private val cameraOnly get() = intent.getBooleanExtra(EXTRA_CAMERA, false)

    private val camera = registerForActivityResult(ActivityResultContracts.TakePicture()) { captured ->
        val uri = pendingCameraUri
        if (captured && uri != null) {
            openCleaner(listOf(uri), cameraCapture = true)
        } else {
            pendingCameraFile?.delete()
            if (cameraOnly) finish()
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
        enableEdgeToEdge()
        pendingCameraUri = savedInstanceState?.getString(STATE_CAMERA_URI)?.let(Uri::parse)
        pendingCameraFile = savedInstanceState?.getString(STATE_CAMERA_FILE)?.let(::File)
        if (cameraOnly) {
            if (savedInstanceState == null) openCamera()
            return
        }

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
                if (cameraOnly) finish()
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
        const val EXTRA_CAMERA = "net.wastu.cleancopy.extra.OPEN_CAMERA"
        private const val STATE_CAMERA_URI = "camera_uri"
        private const val STATE_CAMERA_FILE = "camera_file"
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TileSourceChooser(
    onDismiss: () -> Unit,
    onCamera: () -> Unit,
    onChoose: () -> Unit,
    onCurrentClipboard: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            Text("Choose a source", Modifier.padding(start = 8.dp, bottom = 8.dp),
                style = MaterialTheme.typography.titleLarge)
            SourceOption(0, Icons.Outlined.PhotoCamera, "Camera", onCamera)
            SourceOption(1, Icons.Outlined.FolderOpen, "Photos & videos", onChoose)
            SourceOption(2, Icons.Outlined.ContentPaste, "Current clipboard", onCurrentClipboard)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SourceOption(index: Int, icon: ImageVector, title: String, onClick: () -> Unit) {
    SegmentedListItem(onClick = onClick, shapes = groupShapes(index, 3), colors = groupColors(),
        leadingContent = { ShapeIcon(icon) }) {
        Text(title)
    }
}
