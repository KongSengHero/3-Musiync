// Ported from Mochy Music (GPLv3): ui/screens/profile/ProfileMorph.kt.
//
// The profile page opening out of the ID card at the top of Library. The Library page zooms
// towards you and fades while the profile page's dotted black comes up behind it, and copies of
// the card's photo, name and card number fly to the spots the profile page keeps for them. When
// they land the page's own ones take over and the rest of the page rises in, row after row. Back
// plays it the other way, into the card again.
//
// Unlike Mochy, the overlay is mounted at the app's root rather than inside the page, so every
// position on the page is moved by where the page sits in the overlay ([pageOffset]).

package io.musiync.app.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.pow
import kotlin.math.roundToInt

internal enum class ProfilePhase { Closed, Preparing, Opening, Open, Closing }

/** Material's emphasized easing, which Mochy's morph and reveals run on. */
internal val Emphasized: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

internal fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t

/** How much the Library page grows as it fades away behind the profile page. */
private const val PageZoom = 0.14f

/** The longest the page may take to lay out before the flight starts anyway. */
private const val PrepareTimeoutMs = 450L

// the rows rise in one after another; cards inside a row ripple in a touch after their row
private const val RevealRowStep = 0.08f
private const val RevealCardStep = 0.03f
private const val RevealLength = 0.5f

private val ProfileDots = Color(0xFF181818)

@Stable
internal class ProfileMorphState(private val scope: CoroutineScope) {
    var phase by mutableStateOf(ProfilePhase.Closed)
        private set

    /** The Library page zooming and fading out: 0 = untouched, 1 = gone. */
    val pageOut = Animatable(0f)

    /** The profile page's black and dots coming up behind everything. */
    val backdrop = Animatable(0f)

    /** Each flying part's trip: 0 = on the card, 1 = on the profile page. */
    val photo = Animatable(0f)
    val name = Animatable(0f)
    val number = Animatable(0f)

    /** The rest of the profile page rising in, row by row; see [revealOf]. */
    val content = Animatable(0f)

    /** 1 = the card leans with the finger and the phone, 0 = it holds the lean it had when the page took over. */
    val cardFollow = Animatable(1f)

    /** The card's lean right now. The card's own layer writes it whenever it changes. */
    var cardTiltX = 0f
    var cardTiltY = 0f

    /** The lean the card keeps while the profile page covers it. */
    var heldTiltX = 0f
        private set
    var heldTiltY = 0f
        private set

    /** The card's photo, name and number: where the copies take off from. */
    val card = IdCardAnchors()

    /** The card's slot on the Library page, outside its tilt. */
    var cardSlot: LayoutCoordinates? = null

    /** The Library page's own space, inside its zoom. */
    var pageRoot: LayoutCoordinates? = null

    /** The Library page, outside its zoom: where it sits in the overlay. */
    var pageOuter: LayoutCoordinates? = null

    /** The profile page's photo, name and number: where the copies land. Its root is the overlay. */
    val target = IdCardAnchors()

    var flyingNameLayout: TextLayoutResult? = null
    var flyingNumberLayout: TextLayoutResult? = null
    var flyingPhotoReady by mutableStateOf(false)

    val isActive: Boolean get() = phase != ProfilePhase.Closed
    val isOpen: Boolean get() = phase == ProfilePhase.Open
    val isFlying: Boolean get() = phase == ProfilePhase.Opening || phase == ProfilePhase.Closing

    /** The card's own photo, name and number are hidden, because the copies or the profile page show them. */
    val coversCard: Boolean get() = phase == ProfilePhase.Opening || phase == ProfilePhase.Open || phase == ProfilePhase.Closing

    /** The Library page is leaving or out of sight, so it can stop animating. */
    val holdsPage: Boolean get() = phase == ProfilePhase.Opening || phase == ProfilePhase.Open

    private var job: Job? = null

    fun open() {
        if (phase != ProfilePhase.Closed) return
        target.nameLayout = null
        target.numberLayout = null
        flyingNameLayout = null
        flyingNumberLayout = null
        flyingPhotoReady = false
        phase = ProfilePhase.Preparing
        job = scope.launch {
            // prepare, then animate: the page composes and lays out unseen first
            withTimeoutOrNull(PrepareTimeoutMs) { while (!partsReady()) withFrameNanos { } }
            withFrameNanos { }
            heldTiltX = cardTiltX
            heldTiltY = cardTiltY
            cardFollow.snapTo(0f)
            phase = ProfilePhase.Opening
            launch { content.animateTo(1f, tween(900, delayMillis = 320, easing = LinearEasing)) }
            coroutineScope {
                launch { pageOut.animateTo(1f, tween(600, easing = FastOutSlowInEasing)) }
                launch { backdrop.animateTo(1f, tween(460, easing = LinearOutSlowInEasing)) }
                launch { photo.animateTo(1f, tween(720, easing = Emphasized)) }
                launch { name.animateTo(1f, tween(780, delayMillis = 40, easing = Emphasized)) }
                launch { number.animateTo(1f, tween(760, delayMillis = 110, easing = Emphasized)) }
            }
            phase = ProfilePhase.Open
        }
    }

    fun close() {
        when (phase) {
            ProfilePhase.Closed, ProfilePhase.Closing -> return
            ProfilePhase.Preparing -> {
                job?.cancel()
                phase = ProfilePhase.Closed
                return
            }
            else -> Unit
        }
        job?.cancel()
        phase = ProfilePhase.Closing
        job = scope.launch {
            launch { cardFollow.animateTo(1f, tween(600, easing = FastOutSlowInEasing)) }
            coroutineScope {
                launch { content.animateTo(0f, tween(240, easing = FastOutLinearInEasing)) }
                launch { number.animateTo(0f, tween(600, delayMillis = 40, easing = Emphasized)) }
                launch { name.animateTo(0f, tween(640, delayMillis = 70, easing = Emphasized)) }
                launch { photo.animateTo(0f, tween(640, delayMillis = 90, easing = Emphasized)) }
                launch { pageOut.animateTo(0f, tween(640, delayMillis = 110, easing = Emphasized)) }
                launch { backdrop.animateTo(0f, tween(480, delayMillis = 170, easing = FastOutSlowInEasing)) }
            }
            phase = ProfilePhase.Closed
        }
    }

    /** Gone at once, no flight: something the page opened (an artist, a playlist) is taking the screen. */
    fun dismiss() {
        job?.cancel()
        job = scope.launch {
            listOf(pageOut, backdrop, photo, name, number, content).forEach { it.snapTo(0f) }
            cardFollow.snapTo(1f)
            phase = ProfilePhase.Closed
        }
    }

    private fun partsReady(): Boolean =
        card.isReady && target.isReady && cardSlot?.isAttached == true && pageRoot?.isAttached == true &&
            flyingNameLayout != null && flyingNumberLayout != null && flyingPhotoReady

    // ---- where things are ----

    val pageScale: Float get() = 1f + PageZoom * pageOut.value

    /** The card's middle in the page's own space, which is what the page zooms around. */
    fun zoomPivot(): Offset? {
        val slot = cardSlot?.takeIf { it.isAttached } ?: return null
        val page = pageRoot?.takeIf { it.isAttached } ?: return null
        return page.localPositionOf(slot, Offset.Zero) + Offset(slot.size.width / 2f, slot.size.height / 2f)
    }

    /** Where the page's top left sits in the overlay. */
    private fun pageOffset(): Offset? {
        val overlay = target.root?.takeIf { it.isAttached } ?: return null
        val outer = pageOuter?.takeIf { it.isAttached } ?: return null
        return overlay.localPositionOf(outer, Offset.Zero)
    }

    /** The card's middle in the overlay's space. */
    fun overlayPivot(): Offset? {
        val pivot = zoomPivot() ?: return null
        return (pageOffset() ?: return null) + pivot
    }

    /** [local] inside a part of the card, in the overlay: the card's tilt left out, the page's zoom put in. */
    fun onCard(part: LayoutCoordinates?, local: Offset = Offset.Zero): Offset? {
        val cardRoot = card.root?.takeIf { it.isAttached } ?: return null
        val inside = part?.takeIf { it.isAttached } ?: return null
        val slot = cardSlot?.takeIf { it.isAttached } ?: return null
        val page = pageRoot?.takeIf { it.isAttached } ?: return null
        val offset = pageOffset() ?: return null
        val slotTopLeft = page.localPositionOf(slot, Offset.Zero)
        val inPage = slotTopLeft + cardRoot.localPositionOf(inside, local)
        val pivot = slotTopLeft + Offset(slot.size.width / 2f, slot.size.height / 2f)
        return offset + pivot + (inPage - pivot) * pageScale
    }

    /** [local] inside a part of the profile page. */
    fun onPage(part: LayoutCoordinates?, local: Offset = Offset.Zero): Offset? {
        val overlay = target.root?.takeIf { it.isAttached } ?: return null
        val inside = part?.takeIf { it.isAttached } ?: return null
        return overlay.localPositionOf(inside, local)
    }

    /** How far row [row] (and card [order] in it) has risen in, 0..1. */
    fun revealOf(row: Int, order: Int = 0): Float {
        val begin = row * RevealRowStep + order.coerceIn(0, 3) * RevealCardStep
        return Emphasized.transform(((content.value - begin) / RevealLength).coerceIn(0f, 1f))
    }
}

/**
 * The Library page's half of the morph: it grows around the card and fades as the profile page
 * comes up. Goes on the page's root, outside everything it should carry along.
 */
internal fun Modifier.zoomsAwayFor(state: ProfileMorphState): Modifier = onPlaced { state.pageOuter = it }
    .graphicsLayer {
        val out = state.pageOut.value
        if (out <= 0f) return@graphicsLayer
        val scale = state.pageScale
        scaleX = scale
        scaleY = scale
        state.zoomPivot()?.let { transformOrigin = TransformOrigin(it.x / size.width, it.y / size.height) }
        alpha = (1f - out * 1.15f).coerceIn(0f, 1f)
        compositingStrategy = CompositingStrategy.Offscreen
    }
    .onPlaced { state.pageRoot = it }

/** Fades a row of the profile page in and lifts it into place as [ProfileMorphState.content] runs. */
internal fun Modifier.reveal(state: ProfileMorphState, row: Int, order: Int = 0): Modifier = graphicsLayer {
    val shown = state.revealOf(row, order)
    alpha = shown
    translationY = (1f - shown) * 44f * density
    compositingStrategy = CompositingStrategy.ModulateAlpha
}

/**
 * The profile page and its flight, drawn over the whole app. Nothing at all while it's closed.
 * [page] is the profile page itself, given the name style the flying name lands in.
 */
@Composable
internal fun ProfileMorphHost(
    state: ProfileMorphState,
    username: String,
    photo: Any?,
    cardNumber: String,
    page: @Composable (nameStyle: TextStyle) -> Unit,
) {
    val active by remember(state) { derivedStateOf { state.isActive } }
    if (!active) return

    ProfileBackHandler(state)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onPlaced { state.target.root = it }
            // the overlay takes every touch, so nothing reaches the app underneath
            .pointerInput(Unit) {},
    ) {
        val name = idCardName(username)
        val nameMaxWidth = maxWidth - ProfileInset * 2
        val nameStyle = rememberProfileNameStyle(name, nameMaxWidth)
        ProfileBackdrop(state)
        page(nameStyle)
        FlyingParts(state, name, photo, cardNumber, nameStyle, nameMaxWidth)
    }
}

@Composable
private fun ProfileBackHandler(state: ProfileMorphState) {
    BackHandler(enabled = state.phase == ProfilePhase.Opening || state.phase == ProfilePhase.Open) { state.close() }
}

/** Black, then the dots a beat behind it. */
@Composable
private fun ProfileBackdrop(state: ProfileMorphState) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind { drawRect(Color.Black, alpha = state.backdrop.value) }
            .profileDots(color = { ProfileDots }, alpha = { state.backdrop.value * state.backdrop.value }),
    )
}

/** The big name: 60sp, smaller when it wouldn't fit on one line, never below 34sp (then it ends in "…"). */
@Composable
private fun rememberProfileNameStyle(name: String, maxWidth: Dp): TextStyle {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(name, maxWidth, density) {
        val maxPx = with(density) { maxWidth.roundToPx() }
        val width = measurer.measure(name, ProfileNameStyle, maxLines = 1, softWrap = false).size.width
        if (width <= maxPx) {
            ProfileNameStyle
        } else {
            val fitted = ProfileNameStyle.fontSize.value * maxPx / width * 0.98f
            ProfileNameStyle.copy(fontSize = fitted.coerceAtLeast(MinNameSp).sp)
        }
    }
}

private const val MinNameSp = 34f

/** The copies that fly between the card and the page, leaning the way the card does as they leave it. */
@Composable
private fun FlyingParts(
    state: ProfileMorphState,
    name: String,
    photo: Any?,
    cardNumber: String,
    nameStyle: TextStyle,
    nameMaxWidth: Dp,
) {
    LaunchedEffect(photo) { if (photo == null) state.flyingPhotoReady = true }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = if (state.isFlying) 1f else 0f
                val pivot = state.overlayPivot() ?: return@graphicsLayer
                val lean = 1f - state.photo.value
                rotationX = state.cardTiltX * lean
                rotationY = state.cardTiltY * lean
                transformOrigin = TransformOrigin(pivot.x / size.width, pivot.y / size.height)
                cameraDistance = 14f * density
            },
    ) {
        Box(
            modifier = Modifier
                .size(ProfilePhotoSize)
                .graphicsLayer { flyPhoto(state) }
                .background(ProfilePhotoGrey),
        ) {
            if (photo != null) {
                AsyncImage(
                    model = photo,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    onSuccess = { state.flyingPhotoReady = true },
                    onError = { state.flyingPhotoReady = true },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Text(
            text = name,
            style = nameStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { state.flyingNameLayout = it },
            modifier = Modifier
                .widthIn(max = nameMaxWidth)
                .graphicsLayer {
                    flyText(state, state.name.value, state.card.name, state.card.nameLayout, state.target.name, state.target.nameLayout, state.flyingNameLayout, leadX = true)
                },
        )
        Text(
            text = profileTag(cardNumber),
            style = ProfileTagStyle,
            maxLines = 1,
            softWrap = false,
            onTextLayout = { state.flyingNumberLayout = it },
            modifier = Modifier.graphicsLayer {
                flyText(state, state.number.value, state.card.number, state.card.numberLayout, state.target.number, state.target.numberLayout, state.flyingNumberLayout, leadX = false)
            },
        )
    }
}

/** Bends a straight line into a soft curve: one axis gets most of the way there before the other. */
private fun lead(t: Float): Float = 1f - (1f - t).pow(1.35f)

/** The photo copy: from the card's circle to the page's, rising first, then settling to the left. */
private fun GraphicsLayerScope.flyPhoto(state: ProfileMorphState) {
    val fromPart = state.card.photo
    val toPart = state.target.photo
    val from = state.onCard(fromPart)
    val to = state.onPage(toPart)
    if (from == null || to == null || fromPart == null || toPart == null || size.width <= 0f) {
        alpha = 0f
        return
    }
    val t = state.photo.value
    val width = lerpF(fromPart.size.width * state.pageScale, toPart.size.width.toFloat(), t)
    val scale = width / size.width
    translationX = lerpF(from.x, to.x, t)
    translationY = lerpF(from.y, to.y, lead(t))
    scaleX = scale
    scaleY = scale
    transformOrigin = TransformOrigin(0f, 0f)
    shape = CircleShape
    clip = true
}

/** A text copy, pinned by its baseline's left end, growing from the card's size to the page's. */
private fun GraphicsLayerScope.flyText(
    state: ProfileMorphState,
    t: Float,
    fromPart: LayoutCoordinates?,
    fromLayout: TextLayoutResult?,
    toPart: LayoutCoordinates?,
    toLayout: TextLayoutResult?,
    ownLayout: TextLayoutResult?,
    leadX: Boolean,
) {
    if (fromLayout == null || toLayout == null || ownLayout == null) {
        alpha = 0f
        return
    }
    val from = state.onCard(fromPart, Offset(0f, fromLayout.firstBaseline))
    val to = state.onPage(toPart, Offset(0f, toLayout.firstBaseline))
    val fromSize = fromLayout.layoutInput.style.fontSize
    val toSize = toLayout.layoutInput.style.fontSize
    if (from == null || to == null || !fromSize.isSp || !toSize.isSp) {
        alpha = 0f
        return
    }
    val startScale = fromSize.toPx() * state.pageScale / toSize.toPx()
    val scale = lerpF(startScale, 1f, t)
    translationX = lerpF(from.x, to.x, if (leadX) lead(t) else t)
    translationY = lerpF(from.y, to.y, t) - ownLayout.firstBaseline * scale
    scaleX = scale
    scaleY = scale
    transformOrigin = TransformOrigin(0f, 0f)
}

/** Mochy's square dot pattern (recapDots): one tiled shader, one draw. */
internal fun Modifier.profileDots(
    color: () -> Color,
    alpha: () -> Float = { 1f },
    spacing: Dp = 17.dp,
    radius: Dp = 1.3.dp,
): Modifier = drawWithCache {
    val step = spacing.toPx().roundToInt().coerceAtLeast(4)
    val tile = ImageBitmap(step, step)
    androidx.compose.ui.graphics.Canvas(tile).drawCircle(
        Offset(step / 2f, step / 2f),
        radius.toPx(),
        Paint().apply {
            this.color = Color.White
            isAntiAlias = true
        },
    )
    val brush = ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
    var lastColor = Color.Unspecified
    var filter: ColorFilter? = null
    onDrawBehind {
        val a = alpha()
        if (a <= 0.004f) return@onDrawBehind
        val c = color()
        if (c != lastColor) {
            lastColor = c
            filter = ColorFilter.tint(c, BlendMode.SrcIn)
        }
        drawRect(brush, alpha = a, colorFilter = filter)
    }
}
