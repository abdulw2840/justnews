package com.justnews.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.RoundedPolygon
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlin.math.absoluteValue

/** Expressive shapes that give every source its own recognisable badge. */
private val badgeShapes: List<RoundedPolygon> = listOf(
    MaterialShapes.Cookie9Sided,
    MaterialShapes.Sunny,
    MaterialShapes.Clover4Leaf,
    MaterialShapes.Flower,
    MaterialShapes.SoftBurst,
    MaterialShapes.Pentagon,
    MaterialShapes.Gem,
    MaterialShapes.Puffy,
    MaterialShapes.Cookie6Sided,
    MaterialShapes.Clover8Leaf,
)

fun hashOf(text: String): Int = text.lowercase().hashCode().absoluteValue

/** Container and content colour picked from the theme by a stable hash, so a source always looks the same. */
@Composable
fun toneFor(hash: Int): Pair<Color, Color> {
    val c = MaterialTheme.colorScheme
    // Only container tones: the plain accent colours turn almost white in dark themes.
    return when (hash % 4) {
        0 -> c.primaryContainer to c.onPrimaryContainer
        1 -> c.secondaryContainer to c.onSecondaryContainer
        2 -> c.tertiaryContainer to c.onTertiaryContainer
        else -> c.surfaceContainerHighest to c.onSurface
    }
}

/** A source's badge: its initial inside a Material expressive shape. No favicon is downloaded. */
@Composable
fun SourceAvatar(name: String, modifier: Modifier = Modifier, size: Dp = 28.dp) {
    val h = hashOf(name)
    val shape = badgeShapes[h % badgeShapes.size].toShape()
    val (container, content) = toneFor(h / 7)
    Box(modifier.size(size).clip(shape).background(container), contentAlignment = Alignment.Center) {
        Text(
            text = name.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?",
            color = content,
            style = MaterialTheme.typography.labelLargeEmphasized,
            fontSize = (size.value * 0.44f).sp,
        )
    }
}

/** A shape from the expressive set for decoration, chosen by hash. */
@Composable
fun decorShape(hash: Int) = badgeShapes[hash % badgeShapes.size].toShape()

@Composable
fun NewsImage(
    url: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    onFailed: () -> Unit = {},
) {
    val context = LocalContext.current
    val request = remember(url) { ImageRequest.Builder(context).data(url).crossfade(true).build() }
    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = contentScale,
        onError = { onFailed() },
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest),
    )
}

@Composable
fun CategoryTag(text: String, modifier: Modifier = Modifier, container: Color = MaterialTheme.colorScheme.secondaryContainer, content: Color = MaterialTheme.colorScheme.onSecondaryContainer) {
    Surface(modifier, shape = CircleShape, color = container, contentColor = content) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMediumEmphasized,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            maxLines = 1,
        )
    }
}

fun categoryIcon(category: String?): ImageVector = when (category) {
    null -> Icons.Rounded.Newspaper
    "World" -> Icons.Rounded.Public
    "Geopolitics" -> Icons.Rounded.TravelExplore
    "India", "Pakistan", "United States", "United Kingdom", "Canada", "Australia" -> Icons.Rounded.Flag
    "Tech" -> Icons.Rounded.Memory
    "Science" -> Icons.Rounded.Science
    "Business" -> Icons.Rounded.TrendingUp
    "Sports" -> Icons.Rounded.SportsSoccer
    "Entertainment" -> Icons.Rounded.Movie
    "Health" -> Icons.Rounded.HealthAndSafety
    "Gaming" -> Icons.Rounded.SportsEsports
    "Security" -> Icons.Rounded.Shield
    "Culture" -> Icons.Rounded.Palette
    "Dev" -> Icons.Rounded.Code
    else -> Icons.Rounded.Category
}

/** Friendly empty state: a big expressive shape with an icon, a headline, a sentence and an optional action. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(112.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Text(title, style = MaterialTheme.typography.headlineSmallEmphasized, textAlign = TextAlign.Center)
        Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (action != null) {
            Box(Modifier.padding(top = 8.dp)) { action() }
        }
    }
}

/** Expressive connected button group: a row of toggle buttons where exactly one option is selected. */
@Composable
fun <T> ConnectedChoice(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    onSelect: (T) -> Unit,
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        options.forEachIndexed { i, option ->
            val shapes = when (i) {
                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            ToggleButton(
                checked = option == selected,
                onCheckedChange = { onSelect(option) },
                modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                shapes = shapes,
                contentPadding = PaddingValues(horizontal = 4.dp),
            ) {
                Text(label(option), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.padding(horizontal = 4.dp),
        style = MaterialTheme.typography.labelLargeEmphasized,
        color = MaterialTheme.colorScheme.primary,
    )
}

/** One container colour for every segmented list, so rows read as tonal tiles on the page background. */
@Composable
fun listColors(): ListItemColors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)

/**
 * The source's own logo (from its website) on a white tile; its letter badge when there is no logo, pictures are
 * off, or the logo is too small to look sharp.
 */
@Composable
fun SourceLogo(name: String, logo: String?, enabled: Boolean, modifier: Modifier = Modifier, size: Dp = 28.dp) {
    var usable by remember(logo) { mutableStateOf(true) }
    var loaded by remember(logo) { mutableStateOf(false) }
    if (logo == null || !enabled || !usable) {
        SourceAvatar(name, modifier, size)
        return
    }
    val context = LocalContext.current
    val request = remember(logo) { ImageRequest.Builder(context).data(logo).build() }
    // The letter badge shows until the logo is really drawn, so a slow or broken logo never leaves an empty tile.
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        if (!loaded) SourceAvatar(name, Modifier, size)
        Box(
            Modifier.fillMaxSize().alpha(if (loaded) 1f else 0f).clip(RoundedCornerShape(size * 0.3f)).background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = request,
                contentDescription = name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(size * 0.1f),
                onSuccess = { st -> if (st.painter.intrinsicSize.width in 1f..31f) usable = false else loaded = true },
                onError = { usable = false },
            )
        }
    }
}
