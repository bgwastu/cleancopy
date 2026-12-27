@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package net.wastu.cleancopy

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** One drawing on the picture, in the picture's own pixels. */
internal sealed interface Mark {
    data class Line(val points: List<Offset>, val color: Int, val width: Float) : Mark
    data class Cover(val area: Rect) : Mark
}

internal data class EditStep(val marks: List<Mark>, val crop: Rect)

/** An image open in the editor. The view model holds it, so rotating the phone keeps the work. */
internal class ImageEditSession(val item: PreparedMedia, val bitmap: Bitmap) {
    val steps = mutableStateListOf(EditStep(emptyList(), Rect(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat())))
    val current get() = steps.last()
    val changed get() = steps.size > 1

    fun undo() {
        if (changed) steps.removeAt(steps.lastIndex)
    }

    /** Writes the edited picture in the file's own format. A re-encoded bitmap carries no metadata. */
    fun writeTo(file: File, mimeType: String) {
        val format = when {
            mimeType == "image/png" -> Bitmap.CompressFormat.PNG
            mimeType != "image/webp" -> Bitmap.CompressFormat.JPEG
            Build.VERSION.SDK_INT >= 30 -> Bitmap.CompressFormat.WEBP_LOSSLESS
            else -> @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
        }
        val (marks, crop) = current
        val left = crop.left.roundToInt().coerceIn(0, bitmap.width - 1)
        val top = crop.top.roundToInt().coerceIn(0, bitmap.height - 1)
        val result = Bitmap.createBitmap(
            (crop.right.roundToInt() - left).coerceIn(1, bitmap.width - left),
            (crop.bottom.roundToInt() - top).coerceIn(1, bitmap.height - top),
            Bitmap.Config.ARGB_8888
        )
        val temporary = File(file.parentFile, "edit.part")
        try {
            android.graphics.Canvas(result).apply {
                translate(-left.toFloat(), -top.toFloat())
                drawBitmap(bitmap, 0f, 0f, null)
                drawMarks(marks)
            }
            temporary.outputStream().use { check(result.compress(format, 95, it)) { "Couldn’t encode the image" } }
            temporary.publishAs(file)
        } finally {
            temporary.delete()
            result.recycle()
        }
    }
}

/** The screen and the saved file draw marks with this same code. */
private fun android.graphics.Canvas.drawMarks(marks: List<Mark>) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    for (mark in marks) when (mark) {
        is Mark.Line -> {
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            paint.strokeWidth = mark.width
            paint.color = mark.color
            val path = android.graphics.Path()
            path.moveTo(mark.points.first().x, mark.points.first().y)
            mark.points.forEach { path.lineTo(it.x, it.y) }
            drawPath(path, paint)
        }
        is Mark.Cover -> {
            paint.style = Paint.Style.FILL
            paint.color = android.graphics.Color.BLACK
            drawRect(RectF(mark.area.left, mark.area.top, mark.area.right, mark.area.bottom), paint)
        }
    }
}

private enum class Tool(val label: String, val icon: ImageVector) {
    Crop("Crop", Icons.Outlined.Crop),
    Draw("Draw", Icons.Outlined.Draw),
    Highlight("Highlight", Icons.Outlined.FormatColorFill),
    Redact("Redact", Icons.Outlined.VisibilityOff)
}

private val PenColors = listOf(
    "Red" to Color(0xFFE53935), "Yellow" to Color(0xFFFDD835), "Green" to Color(0xFF43A047),
    "Blue" to Color(0xFF1E88E5), "Black" to Color.Black, "White" to Color.White
)

/** A full-screen editor in the manner of a screenshot tool: crop, draw, highlight and black out. */
@Composable
internal fun ImageEditor(session: ImageEditSession, saving: Boolean, onDone: () -> Unit, onCancel: () -> Unit) {
    var tool by rememberSaveable { mutableStateOf(Tool.Draw) }
    var color by rememberSaveable { mutableIntStateOf(PenColors.first().second.toArgb()) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    // A back swipe is easy to make while dragging near an edge, so changes are never dropped silently.
    val leave = { if (session.changed) confirmDiscard = true else onCancel() }
    BackHandler(onBack = leave)
    if (confirmDiscard) AlertDialog(
        onDismissRequest = { confirmDiscard = false },
        title = { Text("Discard this edit?") },
        confirmButton = { TextButton(onClick = onCancel, shapes = ButtonDefaults.shapes()) { Text("Discard") } },
        dismissButton = {
            TextButton(onClick = { confirmDiscard = false }, shapes = ButtonDefaults.shapes()) { Text("Keep editing") }
        }
    )
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = leave, shapes = IconButtonDefaults.shapes(), enabled = !saving) {
                    Icon(Icons.Outlined.Close, contentDescription = "Discard edit")
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = session::undo, shapes = IconButtonDefaults.shapes(), enabled = session.changed && !saving) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo")
                }
                ActionButton("Done", onDone, Modifier.padding(start = 8.dp), Icons.Outlined.Check, primary = true,
                    enabled = !saving)
            }
            EditCanvas(session, tool, color, Modifier.weight(1f).fillMaxWidth().padding(horizontal = 36.dp, vertical = 16.dp))
            if (saving) MediaProgress(null)
            Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
                if (tool == Tool.Draw) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for ((name, swatch) in PenColors) {
                        val selected = swatch.toArgb() == color
                        IconButton(onClick = { color = swatch.toArgb() }, shapes = IconButtonDefaults.shapes(),
                            modifier = Modifier.semantics { contentDescription = if (selected) "$name, selected" else name }) {
                            Surface(Modifier.size(if (selected) 30.dp else 22.dp), shape = CircleShape, color = swatch,
                                border = BorderStroke(if (selected) 3.dp else 1.dp, MaterialTheme.colorScheme.outline)) {}
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp)) {
                for (option in Tool.entries) {
                    Column(
                        Modifier.weight(1f).selectable(selected = tool == option, role = Role.RadioButton) { tool = option },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        FilledIconToggleButton(checked = tool == option, onCheckedChange = { tool = option },
                            shapes = IconButtonDefaults.toggleableShapes()) {
                            Icon(option.icon, contentDescription = option.label)
                        }
                        Text(option.label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun EditCanvas(session: ImageEditSession, tool: Tool, color: Int, modifier: Modifier) {
    val bitmap = session.bitmap
    var drawing by remember { mutableStateOf<Mark?>(null) }
    var cropping by remember { mutableStateOf<Rect?>(null) }
    val handleColor = MaterialTheme.colorScheme.primary
    BoxWithConstraints(modifier) {
        val scale = min(constraints.maxWidth.toFloat() / bitmap.width, constraints.maxHeight.toFloat() / bitmap.height)
        val origin = Offset((constraints.maxWidth - bitmap.width * scale) / 2, (constraints.maxHeight - bitmap.height * scale) / 2)
        val longSide = max(bitmap.width, bitmap.height).toFloat()
        val gesture = Modifier.pointerInput(session, tool, color, scale, origin) {
            fun toPicture(point: Offset) = Offset(
                ((point.x - origin.x) / scale).coerceIn(0f, bitmap.width.toFloat()),
                ((point.y - origin.y) / scale).coerceIn(0f, bitmap.height.toFloat())
            )
            val reach = 32.dp.toPx() / scale
            awaitEachGesture {
                val down = awaitFirstDown()
                val start = toPicture(down.position)
                val before = session.current
                if (tool == Tool.Crop) {
                    // Grab whichever edges are under the finger, or move the whole frame from inside it.
                    val frame = before.crop
                    val left = abs(start.x - frame.left) < reach
                    val right = !left && abs(start.x - frame.right) < reach
                    val top = abs(start.y - frame.top) < reach
                    val bottom = !top && abs(start.y - frame.bottom) < reach
                    val smallest = min(min(bitmap.width, bitmap.height).toFloat(), reach)
                    drag(down.id) { change ->
                        val move = toPicture(change.position) - start
                        cropping = if (left || right || top || bottom) Rect(
                            if (left) (frame.left + move.x).coerceIn(0f, frame.right - smallest) else frame.left,
                            if (top) (frame.top + move.y).coerceIn(0f, frame.bottom - smallest) else frame.top,
                            if (right) (frame.right + move.x).coerceIn(frame.left + smallest, bitmap.width.toFloat()) else frame.right,
                            if (bottom) (frame.bottom + move.y).coerceIn(frame.top + smallest, bitmap.height.toFloat()) else frame.bottom
                        ) else frame.translate(
                            move.x.coerceIn(-frame.left, bitmap.width - frame.right),
                            move.y.coerceIn(-frame.top, bitmap.height - frame.bottom)
                        )
                        change.consume()
                    }
                    cropping?.let { if (it != frame) session.steps.add(before.copy(crop = it)) }
                    cropping = null
                } else {
                    val points = mutableListOf(start)
                    fun mark(): Mark = when (tool) {
                        Tool.Redact -> points.last().let { end ->
                            Mark.Cover(Rect(min(start.x, end.x), min(start.y, end.y), max(start.x, end.x), max(start.y, end.y)))
                        }
                        Tool.Highlight -> Mark.Line(points.toList(), 0x80FDD835.toInt(), longSide / 30)
                        else -> Mark.Line(points.toList(), color, longSide / 120)
                    }
                    drag(down.id) { change ->
                        points += toPicture(change.position)
                        drawing = mark()
                        change.consume()
                    }
                    drawing?.let { session.steps.add(before.copy(marks = before.marks + it)) }
                    drawing = null
                }
            }
        }
        val smoothing = remember { Paint(Paint.FILTER_BITMAP_FLAG) }
        Canvas(Modifier.fillMaxSize().systemGestureExclusion().then(gesture)
            .semantics { contentDescription = "Image being edited" }) {
            val step = session.current
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.apply {
                    save()
                    translate(origin.x, origin.y)
                    scale(scale, scale)
                    drawBitmap(bitmap, 0f, 0f, smoothing)
                    drawMarks(step.marks + listOfNotNull(drawing))
                    restore()
                }
            }
            val crop = cropping ?: step.crop
            val picture = Rect(origin, Size(bitmap.width * scale, bitmap.height * scale))
            val frame = Rect(origin + crop.topLeft * scale, crop.size * scale)
            // Shade what the crop will remove.
            val shade = Color.Black.copy(alpha = 0.6f)
            drawRect(shade, picture.topLeft, Size(picture.width, frame.top - picture.top))
            drawRect(shade, Offset(picture.left, frame.bottom), Size(picture.width, picture.bottom - frame.bottom))
            drawRect(shade, Offset(picture.left, frame.top), Size(frame.left - picture.left, frame.height))
            drawRect(shade, Offset(frame.right, frame.top), Size(picture.right - frame.right, frame.height))
            if (tool == Tool.Crop) {
                drawRect(handleColor, frame.topLeft, frame.size, style = Stroke(2.dp.toPx()))
                for (corner in listOf(frame.topLeft, frame.topRight, frame.bottomLeft, frame.bottomRight)) {
                    drawCircle(handleColor, 8.dp.toPx(), corner)
                }
            }
        }
    }
}
