package net.wastu.cleancopy.clipboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.wastu.cleancopy.ClipboardHelper
import net.wastu.cleancopy.DownloadsSaver

/** Debug-only helper for seeding a real content URI into the system clipboard. */
class DebugSeedClipboardActivity : ComponentActivity() {
    private val share = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { finish() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent.getStringExtra(EXTRA_URI)?.let(Uri::parse)
        val text = intent.getStringExtra(EXTRA_TEXT)
        if (uri != null && intent.hasExtra("profile_test_action")) {
            val action = intent.getStringExtra("profile_test_action")
            lifecycleScope.launch {
                try {
                    if (action == "share") {
                        val outgoing = withContext(Dispatchers.IO) {
                            ClipboardHelper.shareMediaIntent(this@DebugSeedClipboardActivity, listOf(uri), listOf("video/mp4"))
                        }
                        share.launch(Intent.createChooser(outgoing, null))
                        return@launch
                    } else if (action == "download") {
                        val name = requireNotNull(intent.getStringExtra("profile_test_name"))
                        val saved = withContext(Dispatchers.IO) {
                            DownloadsSaver.saveToDownloads(this@DebugSeedClipboardActivity, uri, name, "video/mp4").getOrThrow()
                        }
                        Log.i("CleanCopyProfileFixture", "Download ready $name $saved")
                    }
                } catch (failure: Exception) {
                    Log.e("CleanCopyProfileFixture", "Couldn’t open fixture", failure)
                }
                finish()
            }
            return
        }
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        if (uri != null) clipboard.setPrimaryClip(ClipData.newUri(contentResolver, "debug media", uri))
        if (text != null) clipboard.setPrimaryClip(ClipData.newPlainText("debug text", text))
        finish()
    }

    companion object {
        const val EXTRA_URI = "net.wastu.cleancopy.extra.DEBUG_CLIPBOARD_URI"
        const val EXTRA_TEXT = "net.wastu.cleancopy.extra.DEBUG_CLIPBOARD_TEXT"
    }
}
