package io.musiync.app.ui.components

import io.musiync.app.ui.theme.AppCornerShape
import io.musiync.app.ui.theme.chrome
import android.provider.Settings
import io.musiync.app.ui.player.PlayerBackHandler
import io.musiync.app.ui.player.additiveChrome
import io.musiync.app.ui.utils.containSheetGestures
import io.musiync.app.ui.components.backdrop.Backdrop
import io.musiync.app.ui.components.backdrop.drawBackdrop
import io.musiync.app.ui.components.backdrop.effects.blur
import io.musiync.app.ui.components.backdrop.effects.colorControls
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.musiync.app.data.settings.AppSettings
import io.musiync.app.ui.components.backdrop.backdrops.SnapshotBackdrop
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

/**
 * The colours of an iOS-style menu panel: a charcoal or frost slab with its
 * own label greys, rather than the theme's surface roles — the panel floats
 * over artwork as often as over a page, and the theme's containers were tuned
 * for neither.
 */
@Immutable
data class IosMenuColors(
    val dark: Boolean,
    val fill: Color,
    val rim: Color,
    val label: Color,
    val secondaryLabel: Color,
    val separator: Color,
    /** The rounded fill under the row a finger is on. */
    val pressed: Color,
    /** A row's or tile's own plate on the sheet, as Mochy's grey tiles. */
    val tile: Color = Color.White.copy(alpha = 0.08f),
)

private val DarkMenu = IosMenuColors(
    dark = true,
    // A shade under iOS's 1C1C1E: over a bright page the frost read washed out.
    fill = Color(0xFF141416),
    rim = Color.White.copy(alpha = 0.10f),
    // Below full strength for [additiveChrome], which both panels draw their
    // rows through here: solid white would stay solid white under it.
    label = Color.White.copy(alpha = 0.75f),
    secondaryLabel = Color.White.copy(alpha = 0.60f),
    separator = Color.White.copy(alpha = 0.10f),
    pressed = Color.White.copy(alpha = 0.10f),
)

/** [DarkMenu] with "Disable blend effects" on: the rows laid over the frost at full strength again. */
private val PlainDarkMenu = DarkMenu.copy(
    label = Color.White,
    secondaryLabel = Color.White.copy(alpha = 0.70f),
)

private val LightMenu = IosMenuColors(
    dark = false,
    fill = Color(0xFFEDEDF0),
    rim = Color.Black.copy(alpha = 0.06f),
    label = Color(0xFF1A1A1A),
    secondaryLabel = Color(0xFF1A1A1A).copy(alpha = 0.55f),
    separator = Color.Black.copy(alpha = 0.09f),
    pressed = Color.Black.copy(alpha = 0.07f),
    tile = Color.Black.copy(alpha = 0.05f),
)

/** The panel colours for the theme in force. */
@Composable
fun iosMenuColors(): IosMenuColors {
    val plain by AppSettings.disableBlendEffects.collectAsStateWithLifecycle()
    return when {
        MaterialTheme.colorScheme.background.luminance() >= 0.5f -> LightMenu
        plain -> PlainDarkMenu
        else -> DarkMenu
    }
}

/** The panel's silhouette: a large, continuously curved corner. */
val IosMenuShape: Shape = AppCornerShape(30.dp).continuous()

/** [IosMenuShape]'s plain rounded-rect twin, for a shadow drawn while it scales. */
private val IosMenuShadowShape: Shape = AppCornerShape(30.dp)

/** Wide enough for "Remove from listening history" on one line or two. */
val IosMenuWidth = 256.dp

/**
 * Shadow, slab and rim — the menu's material, without its contents.
 *
 * [translucent] lets what is behind show through the slab, as iOS menus do.
 * Something behind has to be blurred for that to read as frost rather than as
 * a page seen through tinted glass, so it is only translucent when it can blur
 * what is under it, under the slab only and for as long as the panel is up:
 * [backdrop] — the player recorded live, blurred with the page's hue drawn up —
 * or else [hazeState], the page's own haze, which every page is a source of.
 *
 * "Reduce dynamic blur" turns the frost off and the slab opaque: an unblurred
 * page seen through it is exactly what the frost was there to prevent.
 */
@Composable
fun Modifier.iosMenuPanel(
    colors: IosMenuColors = iosMenuColors(),
    translucent: Boolean = false,
    backdrop: Backdrop? = null,
    hazeState: HazeState? = null,
    /** Paints the slab in this instead, as the held-item menu does to match its item's plate. */
    fillOverride: Color? = null,
    rimOverride: Color? = null,
    /** False where the caller casts [iosMenuShadow] itself, apart from the panel. */
    castsShadow: Boolean = true,
    shape: Shape = IosMenuShape,
): Modifier {
    @Suppress("NAME_SHADOWING") val shape = chrome(shape)
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val plain by AppSettings.disableBlendEffects.collectAsStateWithLifecycle()
    val blurs = translucent && !reduceDynamicBlur
    val backdropFrost = blurs && backdrop != null && isGlassSupported()
    val hazeFrost = blurs && !backdropFrost && hazeState != null
    val fill = fillOverride ?: if (backdropFrost || hazeFrost) {
        // Thinner on a dark panel while its rows are blended, which takes them
        // further into the colour behind; plain rows want the denser slab back.
        colors.fill.copy(alpha = if (!colors.dark) 0.78f else if (plain) 0.86f else 0.72f)
    } else {
        colors.fill
    }
    val shadowed = if (castsShadow) iosMenuShadow(shape) else this
    val surface = if (hazeFrost) {
        val style = remember(colors, fill) { menuFrost(colors.fill, alpha = fill.alpha) }
        shadowed.clip(shape).optimizedHazeEffect(state = hazeState, style = style)
    } else if (backdropFrost) {
        shadowed.menuBackdropFrost(backdrop, shape, fill)
    } else {
        shadowed.clip(shape).background(fill)
    }
    return surface
        .clip(shape)
        .border(0.5.dp, rimOverride ?: colors.rim, shape)
}

/** The shadow the menu panel casts. */
fun Modifier.iosMenuShadow(shape: Shape = IosMenuShape): Modifier = shadow(
    elevation = 24.dp,
    shape = shape,
    ambientColor = Color.Black.copy(alpha = 0.30f),
    spotColor = Color.Black.copy(alpha = 0.30f),
)

/**
 * The menu panel's frost drawn from a recorded [backdrop], in [shape] under
 * [fill] — the panel's own, and the player's drawers' and popups', so the two
 * are one material (see [io.musiync.app.ui.player.PlayerFrost]).
 */
fun Modifier.menuBackdropFrost(backdrop: Backdrop, shape: Shape, fill: Color): Modifier = drawBackdrop(
    backdrop = backdrop,
    shape = { shape },
    effects = {
        // iOS menus carry the page's hue through more strongly than the page
        // has it.
        colorControls(saturation = 1.8f)
        blur(MENU_BLUR.toPx() * MENU_BACKDROP_SCALE)
    },
    highlight = null,
    shadow = null,
    onDrawSurface = { drawRect(fill) },
    // Sampled small: the blur hides the upscale, and the effect then runs over
    // a fraction of the pixels.
    backdropScale = MENU_BACKDROP_SCALE,
)

private val MENU_BLUR = 24.dp
private const val MENU_BACKDROP_SCALE = 0.25f

/** The longest a menu waits for its frost's still before growing without it. */
private const val STILL_WAIT_MS = 150L

/** The break between groups: a little air between the sheet's tiles. */
@Suppress("UNUSED_PARAMETER")
@Composable
fun IosMenuSeparator(colors: IosMenuColors = iosMenuColors()) {
    Spacer(Modifier.height(10.dp))
}

/**
 * One line of an iOS-style menu: the glyph leading in a fixed column, so the
 * labels line up whether a row has one or not, then the label with an
 * optional dimmer line under it, and an optional value at the far end.
 *
 * Pressing paints a rounded fill under the row rather than a ripple, the way
 * the panel's own platform does it.
 */
@Composable
fun IosMenuRow(
    label: String,
    icon: ImageVector?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    description: String? = null,
    value: String? = null,
    iconTint: Color? = null,
    labelColor: Color? = null,
    valueColor: Color? = null,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = iosMenuColors()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val alpha = if (enabled) 1f else 0.4f
    val foreground = labelColor ?: colors.label
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(chrome(AppCornerShape(20.dp)))
            .background(if (pressed) colors.pressed else colors.tile)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        enabled = enabled,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .heightIn(min = 56.dp)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = (iconTint ?: foreground).let { it.copy(alpha = it.alpha * alpha) },
                    modifier = Modifier.size(21.dp),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = label,
                color = foreground.copy(alpha = foreground.alpha * alpha),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (description != null) {
                Text(
                    text = description,
                    color = colors.secondaryLabel.copy(alpha = colors.secondaryLabel.alpha * alpha),
                    fontSize = 14.sp,
                    lineHeight = 17.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (value != null) {
            Spacer(Modifier.width(10.dp))
            Text(
                text = value,
                color = (valueColor ?: colors.secondaryLabel).let { it.copy(alpha = it.alpha * alpha) },
                fontSize = 15.sp,
                maxLines = 1,
            )
        }
        trailing?.invoke()
    }
}

/**
 * A menu hung off a button rather than lifted out of a list — every ⋮ and ⋯ in
 * the app opens its menu this way. The iOS panel lines its trailing edge up
 * with [anchor]'s and grows out of the corner nearest the button: for one in
 * the lower half of the screen, as the player's ⋯ is, it settles at the bottom
 * and grows from its bottom corner; for one higher up, a row's ⋮ near the top
 * of a list, it hangs down from the button's top and grows from its top
 * corner. With no anchor it takes the bottom end.
 *
 * Drawn in place, over whatever it is composed on top of — the player puts it
 * inside its own sheet, so [backdrop], the player recorded live, can be
 * blurred under the panel; over a page, [hazeState] is the page's haze and
 * does the same (see [iosMenuPanel]). Both of the app's accessibility
 * switches hold: "Reduce animation" (or the system's animator scale at zero)
 * makes the growth a short fade, and "Reduce dynamic blur" an opaque slab.
 *
 * [item] is non-null while the menu is wanted. The last one is kept so the
 * panel can play its way out after the caller has already let go of it, the
 * same arrangement [HeldContextMenu] uses.
 */
@Composable
fun <T : Any> IosMenuPopover(
    item: T?,
    anchor: Rect?,
    onDismiss: () -> Unit,
    backdrop: Backdrop? = null,
    hazeState: HazeState? = null,
    content: @Composable (T) -> Unit,
) {
    var last by remember { mutableStateOf<Pair<T, Rect?>?>(null) }
    val requested = item?.let { it to anchor }
    if (requested != null && requested.first != last?.first) {
        SideEffect { last = requested }
    }
    val shown = requested ?: last ?: return
    val (menuItem, menuAnchor) = shown
    val open = item != null
    // Sheets opened from this one (Video info, a picker) stack over it.
    val stack = remember { MenuStack() }
    LaunchedEffect(menuItem) { stack.entries.clear() }
    val baseScale by animateFloatAsState(1f - STACK_SHRINK * stack.depth, label = "menuStackScale")

    val context = LocalContext.current
    val appReduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val systemAnimationsOff = remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
    val reduceMotion = appReduceAnimation || systemAnimationsOff

    val progress = remember { Animatable(0f) }
    LaunchedEffect(open) {
        if (open) {
            // The opening frame is the heaviest the menu has: every row
            // composed and measured, the player pausing its canvas, and the
            // still the frost blurs taken and read back. Grown from that frame,
            // the spring — which runs on the clock — jumps across it. So the
            // panel waits, unseen, for that frame and the still to be done;
            // not when it is coming back from part-way out. Only a still
            // the panel will frost with is waited for: with no glass, or the
            // blur reduced, none is taken.
            if (progress.value == 0f) {
                withFrameNanos { }
                withFrameNanos { }
                (backdrop as? SnapshotBackdrop)?.takeIf {
                    isGlassSupported() && !AppSettings.reduceDynamicBlur.value
                }?.let { still ->
                    withTimeoutOrNull(STILL_WAIT_MS) { snapshotFlow { still.hasStill }.first { it } }
                }
            }
            progress.animateTo(
                1f,
                if (reduceMotion) {
                    tween(durationMillis = 120, easing = LinearEasing)
                } else {
                    // Critically damped: it settles without overshooting.
                    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 600f)
                },
            )
        } else {
            progress.animateTo(0f, tween(durationMillis = if (reduceMotion) 100 else 170, easing = FastOutSlowInEasing))
            last = null
            stack.entries.clear()
        }
    }

    // Not a plain BackHandler: inside the player's sheet that loses to the
    // sheet's own dismiss, and back would take the player down under the menu.
    PlayerBackHandler(enabled = open, onBack = { if (stack.depth > 0) stack.pop() else onDismiss() })

    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val plain by AppSettings.disableBlendEffects.collectAsStateWithLifecycle()
    val colors = iosMenuColors()
    val scrim = Color.Black.copy(alpha = if (dark) 0.40f else 0.20f)
    val insets = WindowInsets.safeDrawing
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    // How far a finger has pulled the sheet down; past a quarter of it, or
    // flung, it closes, as Mochy's does.
    var dragPx by remember { mutableFloatStateOf(0f) }
    var sheetHeight by remember { mutableIntStateOf(0) }
    LaunchedEffect(open) { if (open) dragPx = 0f }
    val settle: (Float) -> Unit = { velocity ->
        if (dragPx > sheetHeight * 0.25f || velocity > 1800f) {
            onDismiss()
        } else {
            scope.launch { animate(dragPx, 0f) { value, _ -> dragPx = value } }
        }
    }
    // The rows scroll first; a pull down once they are at the top moves the sheet.
    // A drag that scrolled the rows may not also pull the sheet, and a flick
    // through the rows never closes it: only where the pull ends does.
    val sheetScroll = remember {
        object : NestedScrollConnection {
            var scrolled = false

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && dragPx > 0f && source == NestedScrollSource.UserInput) {
                    val used = maxOf(available.y, -dragPx)
                    dragPx += used
                    return Offset(0f, used)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (consumed.y != 0f) scrolled = true
                if (available.y > 0f && !scrolled) {
                    dragPx += available.y
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                scrolled = false
                if (dragPx > 0f) {
                    settle(0f)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            // Nothing under the menu moves while it is up: a drag the rows
            // did not take would otherwise reach the sheet the player is in
            // and pull the whole player down. Taps still go through.
            .containSheetGestures(),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }
                .background(scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = open,
                    onClick = onDismiss,
                ),
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(top = with(density) { insets.getTop(this).toDp() } + 8.dp)
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .onSizeChanged { sheetHeight = it.height }
                .graphicsLayer {
                    val p = progress.value
                    if (reduceMotion) {
                        alpha = p.coerceIn(0f, 1f)
                        translationY = dragPx
                    } else {
                        translationY = (1f - p) * size.height + dragPx
                    }
                    // Shrinks back under the sheets stacked on it.
                    scaleX = baseScale
                    scaleY = baseScale
                    transformOrigin = TransformOrigin(0.5f, 0f)
                }
                // Taps between rows land on the sheet, not the scrim under it.
                .pointerInput(Unit) {}
                .iosMenuPanel(
                    translucent = true,
                    backdrop = backdrop,
                    hazeState = hazeState,
                    shape = MenuSheetShape,
                )
                .draggable(
                    state = rememberDraggableState { delta -> dragPx = (dragPx + delta).coerceAtLeast(0f) },
                    orientation = Orientation.Vertical,
                    onDragStopped = { velocity -> settle(velocity) },
                )
                .nestedScroll(sheetScroll),
        ) {
            // On a dark sheet the rows are the blend's own layer, added onto
            // the frost; on a light one that would wash the labels out.
            Column(
                Modifier
                    .then(
                        if (dark && !plain) {
                            Modifier.additiveChrome(true)
                        } else {
                            Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        },
                    )
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp),
            ) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 10.dp, bottom = 8.dp)
                        .size(width = 40.dp, height = 4.dp)
                        .clip(AppCornerShape(2.dp))
                        .background(colors.secondaryLabel.copy(alpha = 0.45f)),
                )
                CompositionLocalProvider(LocalMenuStack provides stack) { content(menuItem) }
            }
        }
        stack.entries.forEachIndexed { index, entry ->
            key(entry.id) {
                val above = stack.entries.drop(index + 1).count { !it.leaving }
                StackedMenuSheet(
                    entry = entry,
                    scale = 1f - STACK_SHRINK * above,
                    backdrop = backdrop,
                    hazeState = hazeState,
                    reduceMotion = reduceMotion,
                    scrim = scrim,
                    topInset = with(density) { insets.getTop(this).toDp() } + 8.dp,
                    onPop = { stack.pop(entry) },
                    onGone = { stack.entries.remove(entry) },
                ) {
                    CompositionLocalProvider(LocalMenuStack provides stack) { entry.content { stack.pop(entry) } }
                }
            }
        }
    }
}

/** How much smaller each sheet gets for every sheet stacked over it. */
private const val STACK_SHRINK = 0.1f

/**
 * The sheets opened from inside an [IosMenuPopover], topmost last. A page
 * pushed here rises over the sheet it came from, which shrinks back and
 * darkens under it; back, or a tap outside, takes the top one away.
 * Null outside a popover (a held row's menu), where callers swap in place.
 */
@Stable
class MenuStack {
    internal class Entry(val id: Int, val content: @Composable (pop: () -> Unit) -> Unit) {
        var leaving by mutableStateOf(false)
    }

    internal val entries = mutableStateListOf<Entry>()
    private var nextId = 0

    /** Sheets up over the first one, not counting any on their way out. */
    val depth: Int get() = entries.count { !it.leaving }

    fun push(content: @Composable (pop: () -> Unit) -> Unit) {
        entries += Entry(nextId++, content)
    }

    /** Takes the top sheet away. */
    fun pop() {
        entries.lastOrNull { !it.leaving }?.leaving = true
    }

    internal fun pop(entry: Entry) {
        val at = entries.indexOf(entry)
        if (at >= 0) entries.drop(at).forEach { it.leaving = true }
    }
}

val LocalMenuStack = staticCompositionLocalOf<MenuStack?> { null }

@Composable
private fun StackedMenuSheet(
    entry: MenuStack.Entry,
    scale: Float,
    backdrop: Backdrop?,
    hazeState: HazeState?,
    reduceMotion: Boolean,
    scrim: Color,
    topInset: androidx.compose.ui.unit.Dp,
    onPop: () -> Unit,
    onGone: () -> Unit,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    val shownScale by animateFloatAsState(scale, label = "stackedSheetScale")
    val scope = rememberCoroutineScope()
    // Pulled down past a quarter of its height, or flung, it closes, as the first sheet does.
    var dragPx by remember { mutableFloatStateOf(0f) }
    var sheetHeight by remember { mutableIntStateOf(0) }
    val settle: (Float) -> Unit = { velocity ->
        if (dragPx > sheetHeight * 0.25f || velocity > 1800f) {
            onPop()
        } else {
            scope.launch { animate(dragPx, 0f) { value, _ -> dragPx = value } }
        }
    }
    // Rows that scroll take the drag first; a pull once they are at the top moves the sheet.
    val pull = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && dragPx > 0f && source == NestedScrollSource.UserInput) {
                    val used = maxOf(available.y, -dragPx)
                    dragPx += used
                    return Offset(0f, used)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    dragPx += available.y
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (dragPx > 0f) {
                    settle(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }
    LaunchedEffect(entry.leaving) {
        if (!entry.leaving) {
            progress.animateTo(
                1f,
                if (reduceMotion) tween(120, easing = LinearEasing) else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 600f),
            )
        } else {
            progress.animateTo(0f, tween(if (reduceMotion) 100 else 170, easing = FastOutSlowInEasing))
            onGone()
        }
    }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val plain by AppSettings.disableBlendEffects.collectAsStateWithLifecycle()
    val colors = iosMenuColors()
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }
                .background(scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = !entry.leaving,
                    onClick = onPop,
                ),
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(top = topInset)
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .onSizeChanged { sheetHeight = it.height }
                .graphicsLayer {
                    val p = progress.value
                    if (reduceMotion) {
                        alpha = p.coerceIn(0f, 1f)
                        translationY = dragPx
                    } else {
                        translationY = (1f - p) * size.height + dragPx
                    }
                    scaleX = shownScale
                    scaleY = shownScale
                    transformOrigin = TransformOrigin(0.5f, 0f)
                }
                .pointerInput(Unit) {}
                .iosMenuPanel(translucent = true, backdrop = backdrop, hazeState = hazeState, shape = MenuSheetShape)
                .draggable(
                    state = rememberDraggableState { delta -> dragPx = (dragPx + delta).coerceAtLeast(0f) },
                    orientation = Orientation.Vertical,
                    enabled = !entry.leaving,
                    onDragStopped = { velocity -> settle(velocity) },
                )
                .nestedScroll(pull),
        ) {
            Column(
                Modifier
                    .then(
                        if (dark && !plain) {
                            Modifier.additiveChrome(true)
                        } else {
                            Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        },
                    )
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp),
            ) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 10.dp, bottom = 8.dp)
                        .size(width = 40.dp, height = 4.dp)
                        .clip(AppCornerShape(2.dp))
                        .background(colors.secondaryLabel.copy(alpha = 0.45f)),
                )
                content()
            }
        }
    }
}

/** The sheet's silhouette: rounded across the top, flush with the screen's bottom. */
val MenuSheetShape: Shape = AppCornerShape(topStart = 30.dp, topEnd = 30.dp).continuous()

/**
 * The sheet's head, as Mochy's: the item's picture beside its title and the
 * line under it. Square for a release, 16:9 for a video, round for a channel.
 */
@Composable
fun MenuSheetHeader(
    thumbnailUrl: String?,
    title: String,
    subtitle: String?,
    wide: Boolean = false,
    round: Boolean = false,
) {
    val colors = iosMenuColors()
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val shape = if (round) AppCornerShape(50) else AppCornerShape(12.dp)
        AsyncImage(
            model = thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .height(56.dp)
                .width(if (wide) 100.dp else 56.dp)
                .clip(shape)
                .background(colors.tile),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.label,
                fontSize = 17.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = colors.secondaryLabel,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
