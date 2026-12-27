@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package net.wastu.cleancopy

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon

/** Rows of one group sit on a lighter surface than the page or sheet behind them. */
@Composable
internal fun groupColors() = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright)

/** Large outer corners on the first and last row of a group, small ones between rows. */
@Composable
internal fun groupShapes(index: Int, count: Int) = ListItemDefaults.segmentedShapes(index, count)

@Composable
internal fun SectionHeader(title: String) {
    Text(title, Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleSmallEmphasized, color = MaterialTheme.colorScheme.primary)
}

/** A read-only row of a group. Tappable rows use SegmentedListItem with the same shapes. */
@Composable
internal fun GroupRow(
    index: Int,
    count: Int,
    headline: String,
    overline: String? = null,
    supporting: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Surface(Modifier.fillMaxWidth(), shape = groupShapes(index, count).shape, color = MaterialTheme.colorScheme.surfaceBright) {
        ListItem(
            headlineContent = { Text(headline) },
            overlineContent = overline?.let { { Text(it) } },
            supportingContent = supporting?.let { { Text(it) } },
            leadingContent = leading,
            trailingContent = trailing,
            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
        )
    }
}

@Composable
internal fun ShapeIcon(
    painter: Painter,
    polygon: RoundedPolygon = MaterialShapes.Circle,
    container: Color = MaterialTheme.colorScheme.secondaryContainer,
    content: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    size: Dp = 40.dp
) {
    Box(Modifier.size(size).background(container, polygon.toShape()), contentAlignment = Alignment.Center) {
        Icon(painter, contentDescription = null, modifier = Modifier.size(size * 0.55f), tint = content)
    }
}

@Composable
internal fun ShapeIcon(
    icon: ImageVector,
    polygon: RoundedPolygon = MaterialShapes.Circle,
    container: Color = MaterialTheme.colorScheme.secondaryContainer,
    content: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    size: Dp = 40.dp
) = ShapeIcon(rememberVectorPainter(icon), polygon, container, content, size)

/** The app's action button: Expressive medium size by default, with a shape that squeezes when pressed. */
@Composable
internal fun ActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = false,
    enabled: Boolean = true,
    height: Dp = ButtonDefaults.MediumContainerHeight
) {
    val shapes = ButtonDefaults.shapesFor(height)
    // Buttons here fill their row and centre their content, so the large default side padding only
    // makes labels wrap on narrow screens.
    val padding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
    val sized = modifier.heightIn(min = height)
    val content: @Composable RowScope.() -> Unit = {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(ButtonDefaults.iconSizeFor(height)))
            Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(height)))
        }
        Text(label, style = ButtonDefaults.textStyleFor(height), textAlign = TextAlign.Center)
    }
    if (primary) Button(onClick = onClick, shapes = shapes, modifier = sized, enabled = enabled,
        contentPadding = padding, content = content)
    else FilledTonalButton(onClick = onClick, shapes = shapes, modifier = sized, enabled = enabled,
        contentPadding = padding, content = content)
}
