package net.wastu.cleancopy

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runners.model.Statement
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class CleanUiTest {
    @get:Rule(order = 0) val foreground = TestRule { base, _ ->
        object : Statement() {
            override fun evaluate() {
                val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
                if (Build.VERSION.SDK_INT >= 29) automation.adoptShellPermissionIdentity("android.permission.START_ACTIVITIES_FROM_BACKGROUND")
                try { base.evaluate() } finally { if (Build.VERSION.SDK_INT >= 29) automation.dropShellPermissionIdentity() }
            }
        }
    }
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    @Test fun settingsRowIsOneAccessibleSwitchAndTogglesFromItsLabel() {
        compose.onNodeWithContentDescription("Settings").performClick()
        val row = compose.onNode(isToggleable() and hasText("Sanitize filename"))
        val wasChecked = FilenameRewriteStore.isEnabled(compose.activity)
        row.performClick()
        compose.runOnIdle { assertEquals(!wasChecked, FilenameRewriteStore.isEnabled(compose.activity)) }
        row.performClick()
        compose.runOnIdle { assertEquals(wasChecked, FilenameRewriteStore.isEnabled(compose.activity)) }
    }

    @Test fun clipboardButtonShowsTheCleanedLinkWithoutRecreation() {
        withClipboard(ClipData.newPlainText("test link", "https://example.com/article?utm_source=mail")) {
            compose.onNodeWithText("Clean clipboard").performClick()
            compose.waitUntil(10_000) { compose.onAllNodesWithText("Links cleaned").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
            compose.onNodeWithText("https://example.com/article").assertIsDisplayed()
        }
    }

    @Test fun tileClipboardVideoCanBeCopiedAndReadByAnotherApp() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val activity = compose.activity
        val file = File(context.cacheDir, "fixtures/clipboard-video.mp4").apply { parentFile!!.mkdirs() }
        val latch = CountDownLatch(1)
        var readableVideo = false
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent) {
                readableVideo = intent.getBooleanExtra("readable", false) &&
                    intent.getIntExtra("count", 0) == 1 && intent.getStringExtra("firstMimeType") == "video/mp4"
                latch.countDown()
            }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter("net.wastu.cleancopy.TEST_MEDIA_READ"), ContextCompat.RECEIVER_EXPORTED)
        try {
            instrumentation.context.assets.open("rotated-with-audio.mp4").use { input ->
                file.outputStream().use { input.copyTo(it) }
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            withClipboard(ClipData.newIntent("test video", Intent(Intent.ACTION_VIEW, uri))) {
                compose.runOnUiThread { activity.startActivity(Intent(context, TileSourceActivity::class.java)) }
                compose.waitUntil(10_000) {
                    compose.onAllNodesWithText("Current clipboard")
                        .fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
                }
                compose.onNodeWithText("Current clipboard").assertIsEnabled().performClick()
                compose.waitUntil(15_000) { compose.onAllNodesWithText("Clean copies ready").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
                compose.onNodeWithText("Share").performScrollTo().assertIsDisplayed()
                    .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(112.dp)
                if (!ClipboardHelper.canCopyMedia) {
                    compose.onNodeWithText("Copy").assertDoesNotExist()
                    return@withClipboard
                }
                compose.onNodeWithText("Copy").performScrollTo().assertIsDisplayed()
                    .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(112.dp).performClick()
                val clipboard = context.getSystemService(ClipboardManager::class.java)
                compose.waitUntil(10_000) {
                    compose.runOnUiThread {
                        clipboard.primaryClip?.getItemAt(0)?.uri?.let { MediaExports.owns(context, it) } == true
                    }
                }
                compose.onNodeWithContentDescription("Close result").performClick()
                assertTrue(file.delete())
                context.startActivity(Intent().apply {
                    component = ComponentName(instrumentation.context.packageName, MediaReceiverActivity::class.java.name)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra("replyPackage", context.packageName)
                    putExtra("readClipboard", true)
                })
                assertTrue("The receiving app did not open the clipboard", latch.await(15, TimeUnit.SECONDS))
                assertTrue("The receiving app could not read the cleaned MP4", readableVideo)
            }
        } finally { context.unregisterReceiver(receiver); file.delete() }
    }

    @Test fun aMixedBatchKeepsTheGoodVideoAndRetriesJustTheFailedFile() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val activity = compose.activity
        val fixture = File(context.cacheDir, "fixtures/batch-${System.nanoTime()}").apply { mkdirs() }
        try {
            val good = File(fixture, "ready.mp4")
            val missing = File(fixture, "missing.mp4")
            instrumentation.context.assets.open("rotated-with-audio.mp4").use { input ->
                good.outputStream().use { input.copyTo(it) }
            }
            val uris = arrayListOf(context.mediaUri(good), context.mediaUri(missing))
            compose.runOnUiThread {
                activity.startActivity(Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    setClassName(context.packageName, "net.wastu.cleancopy.ShareMediaActivity")
                    type = "video/mp4"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    clipData = ClipData.newUri(context.contentResolver, "Videos", uris.first()).apply {
                        addItem(ClipData.Item(uris.last()))
                    }
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                })
            }
            compose.waitUntil(20_000) {
                compose.onAllNodesWithText("1 file failed").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
            }
            compose.onNodeWithText("Share").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("1 file failed").performScrollTo().performClick()
            compose.onNodeWithText("missing.mp4").performScrollTo().assertIsDisplayed()
            good.copyTo(missing)
            good.delete()
            compose.onNodeWithText("Retry failed files").performScrollTo().performClick()
            compose.waitUntil(20_000) {
                compose.onAllNodesWithText("2 files ready").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
            }
            compose.onNodeWithText("Share all").performScrollTo().assertIsDisplayed()
            compose.onNodeWithContentDescription("Close result").performScrollTo().performClick()
        } finally { fixture.deleteRecursively() }
    }

    @Test fun incomingVideoShareCanUseTheIntentTypeWhenTheProviderHasNoFileExtension() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val activity = compose.activity
        val file = File(context.cacheDir, "fixtures/opaque-source").apply { parentFile!!.mkdirs() }
        try {
            instrumentation.context.assets.open("rotated-with-audio.mp4").use { input ->
                file.outputStream().use { input.copyTo(it) }
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            compose.runOnUiThread {
                activity.startActivity(Intent(Intent.ACTION_SEND).apply {
                    setClassName(context.packageName, "net.wastu.cleancopy.ShareMediaActivity")
                    val sourceContext = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider",
                        File(file.parentFile, "missing-share-context"))
                    setDataAndType(sourceContext, "video/mp4")
                    putExtra(Intent.EXTRA_STREAM, uri)
                    clipData = ClipData.newRawUri("test video", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                })
            }
            compose.waitUntil(15_000) { compose.onAllNodesWithText("Clean copies ready").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
            compose.onNodeWithText("Share").performScrollTo().assertIsDisplayed()
            compose.onNodeWithContentDescription("Close result").performClick()
        } finally { file.delete() }
    }

    @Test fun emptyClipboardShowsAnErrorAndRetryReadsNewContent() {
        withClipboard(ClipData.newPlainText("empty clipboard", "")) {
            compose.onNodeWithText("Clean clipboard").performClick()
            compose.waitUntil(10_000) {
                compose.onAllNodesWithText("No readable clipboard item").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
            }
            compose.onNodeWithText("Choose files").assertIsDisplayed()
            val cancel = compose.onNodeWithText("Cancel").assertIsDisplayed().getUnclippedBoundsInRoot()
            val retry = compose.onNodeWithText("Try again").assertIsDisplayed().getUnclippedBoundsInRoot()
            assertEquals(cancel.top.value, retry.top.value, 2f)
            compose.runOnUiThread {
                val context = InstrumentationRegistry.getInstrumentation().targetContext
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("new link", "https://example.com/retry?utm_source=mail"))
            }
            compose.onNodeWithText("Try again").performClick()
            compose.waitUntil(10_000) { compose.onAllNodesWithText("Links cleaned").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
            compose.onNodeWithText("https://example.com/retry").assertIsDisplayed()
        }
    }

    @Test fun linkEntryOpensDirectlyFromHome() {
        compose.onNodeWithText("Enter link").performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
        compose.onNode(hasSetTextAction()).performTextInput("https://example.com/article?utm_source=mail")
        compose.onNodeWithText("Clean link").performScrollTo().performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Links cleaned").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
        compose.onNodeWithText("https://example.com/article").assertIsDisplayed()
        compose.onNodeWithContentDescription("Close result").performClick()
    }

    private fun withClipboard(clip: ClipData, block: () -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.waitUntil(10_000) { compose.activity.hasWindowFocus() }
        val clipboard = compose.runOnIdle { context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager }
        val previous = compose.runOnIdle { clipboard.primaryClip }
        compose.runOnIdle { clipboard.setPrimaryClip(clip) }
        try { block() } finally {
            compose.runOnUiThread {
                ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                    .filter { it is CleanClipboardActivity || it is TileSourceActivity }.forEach { it.finish() }
            }
            compose.waitUntil(10_000) { compose.activity.hasWindowFocus() }
            compose.runOnIdle {
                runCatching {
                    if (previous != null) clipboard.setPrimaryClip(previous)
                    else if (Build.VERSION.SDK_INT >= 28) clipboard.clearPrimaryClip()
                    else clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
                }
            }
        }
    }

    @Test fun resultActionsRemainReachableWithLargeFontInLandscape() {
        compose.activityRule.scenario.onActivity {
            it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
        compose.waitUntil(10_000) {
            compose.activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        }
        compose.waitForIdle()
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                    CleanCopyTheme {
                        CleanResultModal(
                            result = CleanResultData(title = "Clean copies ready", kind = MediaKind.IMAGE, sourceName = "photo.jpg"),
                            onDismiss = {}, onCopyToClipboard = {},
                            mediaItems = listOf(CleanResultMediaItem(Uri.parse("content://unavailable/photo.jpg"), "photo.jpg", MediaKind.IMAGE,
                                listOf("Location metadata removed", "Camera details removed", "Original filename replaced"))),
                            onCopyMedia = { _, _ -> }, onShareMedia = { _, _ -> }, onSaveMedia = { _, _ -> }
                        )
                    }
                }
            }
        }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Share").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
        compose.onNodeWithText("Share").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Save").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Copy").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Camera details removed").assertDoesNotExist()
        compose.onNodeWithText("Details").performScrollTo().performClick()
        compose.onNodeWithText("Camera details removed").performScrollTo().assertIsDisplayed()
    }

    @Test fun recreationKeepsTheSameProcessingResultAndViewModel() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = Intent(context, CleanClipboardActivity::class.java)
            .putExtra(CleanClipboardActivity.EXTRA_INPUT_TEXT, "https://example.com/?utm_source=mail")
        ActivityScenario.launch<CleanClipboardActivity>(intent).use { scenario ->
            var model: CleaningViewModel? = null
            scenario.onActivity { model = ViewModelProvider(it)[CleaningViewModel::class.java] }
            compose.waitUntil(15_000) { model?.result != null }
            assertEquals("https://example.com/", model!!.result!!.cleanedText)
            scenario.recreate()
            scenario.onActivity {
                assertSame(model, ViewModelProvider(it)[CleaningViewModel::class.java])
                assertEquals("https://example.com/", model!!.result!!.cleanedText)
            }
        }
    }
}
