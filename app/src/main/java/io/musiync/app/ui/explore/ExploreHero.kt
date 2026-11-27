// Adapted from Mochy-Music (GPLv3): ui/component/HeroCarousel.kt and ScrollAwayCover.kt @ 7e59080
// The page switch (PageWipe, pageMediaDrift, pageTextDrift) is adapted from ui/component/PageWipe.kt @ 7e59080.

package io.musiync.app.ui.explore

import io.musiync.app.ui.theme.AppCornerShape
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.crossfade
import io.musiync.app.data.settings.AppSettings
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** one card of the hero: a cover with a small line, a title and a pill over it */
data class HeroSlide(
    val key: String,
    val title: String,
    val subtitle: String,
    val imageUrl: String?,
    val actionLabel: String,
)

/** the hero takes this share of the screen height (527 of 874 in the Figma frame) */
private const val HeroHeightFraction = 0.6f

// an upright tablet: each card takes this share of the hero's width, the next one peeking in after a gap
private const val PeekPageShare = 0.8f
private val PeekPageGap = 14.dp
private const val PeekMinWidthDp = 600

// the first section starts inside the hero's faded-out bottom rather than under it
private val HeroSectionTuck = 7.dp

private val HeroSlideEasing = CubicBezierEasing(0.32f, 0f, 0.15f, 1f)
private const val HeroSlideMillis = 1150
private const val HeroAdvanceMillis = 5500L
private val HeroPillContent = Color(0xFF2F2F2F)
private val HeroPillFill = Color.White.copy(alpha = 0.64f)
private val HeroPillHighlight = RoundedHighlight(cornerRadius = 100.dp)
private val HeroLabelColor = Color.White.copy(alpha = 0.69f)

// once the hero starts scrolling away the carousel stops turning, so the scroll's blur only ever sees a still frame
private const val HeroStillFrom = 0.08f

/** the hero's height for this window: Explore's scroll-away and the bones use the same one */
@Composable
@ReadOnlyComposable
fun exploreHeroHeight(): Dp = (LocalConfiguration.current.screenHeightDp * HeroHeightFraction).dp

// a wide card: the hero's width less the gap, of which the card takes its share and the next card the rest
private object PeekPageSize : PageSize {
    override fun Density.calculateMainAxisPageSize(availableSpace: Int, pageSpacing: Int): Int =
        ((availableSpace - pageSpacing) * PeekPageShare).roundToInt()
}

@Composable
fun ExploreHero(
    slides: List<HeroSlide>,
    loading: Boolean,
    onSlideClick: (index: Int) -> Unit,
    onSlideLongClick: (index: Int) -> Unit,
    scrollProgress: () -> Float,
    modifier: Modifier = Modifier,
) {
    val reduceBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val blur = !reduceBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    // scrolling away it rides up, zooms, goes soft and fades; the list already carries it up, so it only adds a little on top
    ScrollAwayCover(
        progress = scrollProgress,
        blur = blur,
        follow = 0.2f,
        softFrom = HeroStillFrom,
        modifier = modifier
            .heroTuck()
            .fillMaxWidth()
            .height(exploreHeroHeight()),
    ) {
        when {
            loading && slides.isEmpty() -> HeroBones()
            slides.isEmpty() -> QuietHero(modifier = Modifier.fillMaxSize())
            // one card and many start the pager differently, so switching between them starts it again
            else -> key(slides.size < 2) {
                HeroPager(
                    slides = slides,
                    edgeBlur = blur,
                    scrollProgress = scrollProgress,
                    onSlideClick = onSlideClick,
                    onSlideLongClick = onSlideLongClick,
                )
            }
        }
    }
}

@Composable
private fun HeroPager(
    slides: List<HeroSlide>,
    edgeBlur: Boolean,
    scrollProgress: () -> Float,
    onSlideClick: (Int) -> Unit,
    onSlideLongClick: (Int) -> Unit,
) {
    val context = LocalContext.current
    val latestScrollProgress by rememberUpdatedState(scrollProgress)
    // the wipe and drifts are drawn left to right, so the pager runs Ltr and the text gets the locale's direction back
    val textDirection = LocalLayoutDirection.current

    // with one card an infinite pager wraps onto itself and auto-advances against nothing, so a single card is just a static hero
    val isSingleItem = slides.size < 2
    val pagerState = rememberPagerState(
        initialPage = if (isSingleItem) 0 else (Int.MAX_VALUE / 2) - ((Int.MAX_VALUE / 2) % slides.size),
        pageCount = { if (isSingleItem) 1 else Int.MAX_VALUE },
    )
    val dragging by pagerState.interactionSource.collectIsDraggedAsState()

    if (!isSingleItem) {
        LaunchedEffect(pagerState, slides.size, dragging) {
            if (dragging) return@LaunchedEffect
            // restarts after every manual swipe, so the next auto-advance never lands right on top of it
            while (true) {
                delay(HeroAdvanceMillis)
                // scrolled away, there's nothing to show the next card to
                if (latestScrollProgress() > HeroStillFrom) continue
                pagerState.animateScrollToPage(
                    pagerState.currentPage + 1,
                    animationSpec = tween(HeroSlideMillis, easing = HeroSlideEasing),
                )
            }
        }

        // warm the next cover so a swipe never fades in from an empty page
        LaunchedEffect(pagerState.currentPage, slides) {
            slides[(pagerState.currentPage + 1).mod(slides.size)].imageUrl?.let { url ->
                context.imageLoader.enqueue(ImageRequest.Builder(context).data(url).build())
            }
        }
    }

    // a swipe bows the wipe's edge round, an auto-advance keeps it straight. it's set as soon as a
    // finger lands and held through the fling until the pager settles
    var userSwipe by remember { mutableStateOf(false) }
    LaunchedEffect(dragging) { if (dragging) userSwipe = true }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.isScrollInProgress }.collect { if (!it) userSwipe = false }
    }
    val wipeCurve by animateFloatAsState(if (userSwipe) 1f else 0f, tween(260), label = "heroWipeCurve")

    // an upright tablet: cards side by side, the next one peeking in on the right
    val configuration = LocalConfiguration.current
    val peek = !isSingleItem &&
        configuration.screenWidthDp >= PeekMinWidthDp &&
        configuration.screenWidthDp <= configuration.screenHeightDp

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !isSingleItem,
            pageSize = if (peek) PeekPageSize else PageSize.Fill,
            pageSpacing = if (peek) PeekPageGap else 0.dp,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val index = page.mod(slides.size)
            HeroPage(
                slide = slides[index],
                pageOffset = { pagerState.offsetOf(page) },
                wipeCurve = { wipeCurve },
                edgeBlur = edgeBlur,
                peek = peek,
                textDirection = textDirection,
                onPillClick = { onSlideClick(index) },
                onLongClick = { onSlideLongClick(index) },
            )
        }
    }
}

/** signed distance of [page] from the settled position: 0 on screen, +1 one page to the right */
private fun PagerState.offsetOf(page: Int): Float =
    (page - currentPage) - currentPageOffsetFraction

@Composable
private fun HeroPage(
    slide: HeroSlide,
    pageOffset: () -> Float,
    wipeCurve: () -> Float,
    edgeBlur: Boolean,
    peek: Boolean,
    textDirection: LayoutDirection,
    onPillClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val latestLongClick by rememberUpdatedState(onLongClick)
    PageWipe(
        pageOffset = pageOffset,
        curve = wipeCurve,
        blur = edgeBlur,
        peek = peek,
        modifier = Modifier
            .pointerInput(Unit) {
                detectTapGestures(onLongPress = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    latestLongClick()
                })
            }
            .semantics { onLongClick { latestLongClick(); true } },
    ) {
        HeroMedia(
            imageUrl = slide.imageUrl,
            modifier = Modifier.pageMediaDrift(pageOffset, peek),
            edgeBlur = edgeBlur,
        )

        // per page and under the text: drawn once over the whole pager it would dim the titles too
        HeroScrims()

        CompositionLocalProvider(LocalLayoutDirection provides textDirection) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .pageTextDrift(pageOffset, peek)
            ) {
                HeroText(
                    label = slide.subtitle,
                    title = slide.title,
                    actionLabel = slide.actionLabel,
                    onPillClick = onPillClick,
                    modifier = Modifier.align(Alignment.BottomStart),
                )
            }
        }
    }
}

@Composable
private fun HeroMedia(
    imageUrl: String?,
    modifier: Modifier = Modifier,
    edgeBlur: Boolean,
) {
    val context = LocalContext.current
    val imageRequest = remember(imageUrl, context) {
        ImageRequest.Builder(context)
            .data(imageUrl)
            .crossfade(300)
            .build()
    }
    val mediaLayer = rememberGraphicsLayer()

    Box(modifier = modifier.fillMaxSize()) {
        // the page's media is recorded once and drawn again, blurred, into the edge bands below.
        // they're siblings of this box, never inside it, so the layer can't end up drawing itself.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(boneColor())
                .then(
                    if (edgeBlur) {
                        Modifier.drawWithContent {
                            mediaLayer.record { this@drawWithContent.drawContent() }
                            drawLayer(mediaLayer)
                        }
                    } else {
                        Modifier
                    }
                )
        ) {
            AsyncImage(
                model = imageRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (edgeBlur) {
            HeroBlurBand(mediaLayer, atTop = true, heightFraction = 0.46f, radius = 22f)
            HeroBlurBand(mediaLayer, atTop = false, heightFraction = 0.5f, radius = 30f)
        }
    }
}

/**
 * progressive blur: the page's media drawn again, blurred, and faded out toward the middle of the
 * hero, so it's strongest right behind the top bar and behind the title and button.
 */
@Composable
private fun BoxScope.HeroBlurBand(
    mediaLayer: GraphicsLayer,
    atTop: Boolean,
    heightFraction: Float,
    radius: Float,
) {
    val mask = remember(atTop) {
        if (atTop) {
            Brush.verticalGradient(0f to Color.Black, 0.35f to Color.Black.copy(alpha = 0.85f), 1f to Color.Transparent)
        } else {
            Brush.verticalGradient(0f to Color.Transparent, 0.55f to Color.Black.copy(alpha = 0.85f), 1f to Color.Black)
        }
    }
    // shortcut: a plain full-size BlurEffect stands in for Mochy's DownscaledBlur; upgrade if the bands cost frames
    Box(
        modifier = Modifier
            .align(if (atTop) Alignment.TopCenter else Alignment.BottomCenter)
            .fillMaxWidth()
            .fillMaxHeight(heightFraction)
            // the mask goes over the blurred copy, in a buffer of its own
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(mask, blendMode = BlendMode.DstIn)
            }
            .graphicsLayer {
                renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
                clip = true
            }
            .drawBehind {
                val dy = if (atTop) 0f else size.height - mediaLayer.size.height.toFloat()
                translate(top = dy) { drawLayer(mediaLayer) }
            },
    )
}

/**
 * the Figma dim (the cover sits at 64% on black) and the top and bottom gradients, as one gradient.
 * black at a over black at b is black at 1 - (1 - a)(1 - b), and that's linear in each, so folding
 * the dim into the gradients' stops gives the same picture in one pass
 */
@Composable
private fun BoxScope.HeroScrims() {
    Box(
        modifier = Modifier
            .matchParentSize()
            .drawWithCache {
                val topEnd = 0.463f
                val bottomStart = 0.533f
                val bottomEnd = 0.989f
                val scrim = Brush.verticalGradient(
                    0f to heroScrimBlack(0.86f),
                    0.475f * topEnd to heroScrimBlack(0.59f),
                    topEnd to heroScrimBlack(0f),
                    bottomStart to heroScrimBlack(0f),
                    bottomStart + 0.457f * (bottomEnd - bottomStart) to heroScrimBlack(0.59f),
                    bottomEnd to heroScrimBlack(1f),
                    1f to heroScrimBlack(1f),
                    startY = 0f,
                    endY = size.height,
                )
                onDrawBehind { drawRect(scrim) }
            }
    )
}

private const val HeroDim = 0.36f

/** black at [gradient], over the 36% dim */
private fun heroScrimBlack(gradient: Float): Color = Color.Black.copy(alpha = 1f - (1f - HeroDim) * (1f - gradient))

/** label, title and pill, sitting on the hero's bottom left like the Figma; white whatever the app theme, it's over a darkened cover */
@Composable
private fun HeroText(
    label: String,
    title: String,
    actionLabel: String,
    onPillClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(start = ExploreContentInset, end = ExploreContentInset, bottom = 64.dp)
    ) {
        if (label.isNotEmpty()) {
            Text(
                text = label,
                style = ExploreLabelStyle,
                color = HeroLabelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        AnimatedContent(
            targetState = title,
            transitionSpec = { heroLabelSwap() },
            label = "heroTitle",
        ) { text ->
            Text(
                text = text,
                style = ExploreTitleStyle,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(11.dp))
        HeroPill(label = actionLabel, onClick = onPillClick)
    }
}

/** the 33dp light pill from the Figma: dark label on white at 64% */
@Composable
private fun HeroPill(label: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(33.dp)
            .clip(AppCornerShape(50))
            .background(HeroPillFill)
            .clickable(interactionSource = null, indication = HeroPillHighlight, role = Role.Button, onClick = onClick)
            .padding(horizontal = 17.dp),
    ) {
        Text(
            text = label,
            style = ExploreLabelStyle,
            color = HeroPillContent,
            maxLines = 1,
        )
    }
}

private fun <S> AnimatedContentTransitionScope<S>.heroLabelSwap(): ContentTransform =
    (slideInVertically(spring(dampingRatio = 0.8f, stiffness = 420f)) { it / 3 } + fadeIn(tween(220)))
        .togetherWith(slideOutVertically(tween(160)) { -it / 3 } + fadeOut(tween(140)))
        .using(SizeTransform(clip = false))

/** drawn full height, but the list only makes room for all but the tuck */
private fun Modifier.heroTuck(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val tuck = HeroSectionTuck.roundToPx()
    layout(placeable.width, (placeable.height - tuck).coerceAtLeast(0)) {
        placeable.place(0, 0)
    }
}

/** the hero's loading look on its own, sized and placed exactly like [ExploreHero] */
@Composable
fun ExploreHeroBones(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .heroTuck()
            .fillMaxWidth()
            .height(exploreHeroHeight()),
    ) {
        HeroBones()
    }
}

/** nothing to put forward at all: a quiet card, never an empty hole */
@Composable
private fun QuietHero(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.06f), Color.Transparent))
        )
    )
}

/** what the hero looks like while the first load is still out */
@Composable
private fun HeroBones() {
    BonesHost(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Brush.verticalGradient(listOf(boneColor().copy(alpha = 0.12f), Color.Transparent)))
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = ExploreContentInset, bottom = 64.dp)
            ) {
                Bone(width = 72.dp, height = 14.dp)
                Spacer(Modifier.height(8.dp))
                Bone(width = 220.dp, height = 22.dp)
                Spacer(Modifier.height(13.dp))
                Bone(width = 93.dp, height = 33.dp, shape = AppCornerShape(50))
            }
        }
    }
}

// ---- the page switch (PageWipe.kt) ------------------------------------------------------------

// how far a page actually travels while it crossfades: a little drift reads as sliding
private const val PageMediaTravel = 0.18f
private const val PageTextTravel = 0.42f
// the wipe: feather width as a share of the page, how far the outgoing fade trails the incoming
// edge (in feathers), and the blur a page has at a full page away
private const val PageWipeFeather = 0.55f
private const val PageWipeTrail = 0.25f
private val PageSwitchBlur = 18.dp
// how far right of the page the wipe's circle is centred, in widths, when fully curved (a swipe),
// and the floor the curve eases down to for a straight edge
private const val PageWipeCurveReach = 0.6f
private const val PageWipeFlat = 0.04f

/** how far from settled a page has to be before the wipe touches it, and where it's hidden outright */
private const val PageWipeSettled = 0.001f
private const val PageWipeHidden = 0.999f

// in the wide layout the card beside the one in front sits back this dark, and its media drifts this far inside it
private const val PeekDim = 0.5f
private const val PeekMediaTravel = 0.12f

// big blurs stall the gpu on android 12-14 (Mochy's BlurEffectCache clamps the same way)
private const val MaxBlurRadius = 54f

// a feathered wipe sweeps across from the side the next page comes in on: the incoming page goes
// 0 -> 100% behind the edge, the outgoing one 100 -> 0% just trailing it. both are blurred by how
// far they are from settling. the edge is the rim of a circle growing in from the right: a straight
// line when the page advances by itself ([curve] 0), bowed round under your finger ([curve] 1).
// pages are pinned to the viewport while this runs ([pageMediaDrift] does the sliding inside them).
@Composable
private fun PageWipe(
    pageOffset: () -> Float,
    curve: () -> Float,
    blur: Boolean,
    modifier: Modifier = Modifier,
    peek: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    if (peek) {
        PeekPage(pageOffset = pageOffset, modifier = modifier, content = content)
        return
    }
    val blurPx = if (blur) with(LocalDensity.current) { PageSwitchBlur.toPx() } else 0f
    val pageLayer = rememberGraphicsLayer()
    val sourceEdge = remember { PageWipeEdge() }
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val d = pageOffset()
                translationX = -d * size.width
                // this close to a whole page away the page is entirely past the edge or under the settled one
                alpha = if (abs(d) >= PageWipeHidden) 0f else 1f
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .drawWithContent {
                    if (sourceEdge.update(pageOffset(), size, curve(), blurPx)) {
                        pageLayer.record { this@drawWithContent.drawContent() }
                    } else {
                        drawContent()
                    }
                },
            content = content,
        )
        // a sibling of the recorded page, never inside it, so the recording can't contain itself
        PageWipeCopy(pageLayer = pageLayer, pageOffset = pageOffset, curve = curve, blurPx = blurPx)
    }
}

// a card of the wide hero: clipped to itself, darker the further it is from the front
@Composable
private fun PeekPage(pageOffset: () -> Float, modifier: Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .drawWithContent {
                drawContent()
                val d = abs(pageOffset()).coerceAtMost(1f)
                if (d > PageWipeSettled) drawRect(Color.Black.copy(alpha = PeekDim * d))
            },
        content = content,
    )
}

/** where the wipe's edge is on one page, worked out again each frame it moves */
private class PageWipeEdge {
    var incoming = false
    var centerX = 0f
    var centerY = 0f
    /** incoming: opaque inside this radius. outgoing: gone inside it */
    var inner = 0f
    /** incoming: gone outside this radius. outgoing: untouched outside it */
    var outer = 0f
    var blur = 0f

    /** the edge for a page [d] pages from settled; true while the wipe changes anything about the page */
    fun update(d: Float, size: Size, curve: Float, blurPx: Float): Boolean {
        val a = abs(d)
        if (a < PageWipeSettled || a >= PageWipeHidden) return false
        val w = size.width
        val feather = w * PageWipeFeather
        // both pages of the pair agree on where the edge is: progress 0 -> 1 as the right-hand page takes over
        val progress = if (d > 0f) 1f - d else -d
        val off = w * PageWipeCurveReach / curve.coerceIn(PageWipeFlat, 1f)
        centerX = w + off
        centerY = size.height / 2f
        val from = off - feather
        val to = hypot(centerX, centerY)
        val r = from + (to - from) * progress
        incoming = d > 0f
        if (incoming) {
            inner = r
            outer = r + feather
        } else {
            inner = r - feather * PageWipeTrail
            outer = inner + feather
        }
        blur = a * blurPx
        val erases = if (incoming) inner < to else outer > off
        return erases || blur > 0.5f
    }
}

/**
 * the wipe's picture of a page: the recording, masked by the edge (DstOut, so it has a buffer of its
 * own), then blurred. columns the mask clears completely are never drawn.
 */
@Composable
private fun PageWipeCopy(
    pageLayer: GraphicsLayer,
    pageOffset: () -> Float,
    curve: () -> Float,
    blurPx: Float,
) {
    val edge = remember { PageWipeEdge() }
    // shortcut: a plain full-size BlurEffect stands in for Mochy's DownscaledBlur; upgrade if the switch drops frames
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val a = abs(pageOffset())
                val wiping = a >= PageWipeSettled && a < PageWipeHidden
                compositingStrategy = if (wiping) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                val r = if (wiping) (a * blurPx).coerceAtMost(MaxBlurRadius) else 0f
                renderEffect = if (r > 0.5f) BlurEffect(r, r, TileMode.Clamp) else null
            }
            .drawBehind {
                if (!edge.update(pageOffset(), size, curve(), blurPx)) return@drawBehind
                val w = size.width
                val h = size.height
                val halfH = h / 2f
                // the first column a circle of radius [radius] covers from top to bottom
                fun fullyInside(radius: Float): Float =
                    if (radius > halfH) min(w, edge.centerX - sqrt(radius * radius - halfH * halfH)) else w
                val left: Float
                val right: Float
                val maskLeft: Float
                val maskRight: Float
                if (edge.incoming) {
                    left = (edge.centerX - edge.outer).coerceAtLeast(0f)
                    right = w
                    maskLeft = left
                    maskRight = fullyInside(edge.inner)
                } else {
                    left = 0f
                    right = fullyInside(edge.inner)
                    maskLeft = (edge.centerX - edge.outer).coerceAtLeast(0f)
                    maskRight = right
                }
                if (right <= left) return@drawBehind
                clipRect(left, 0f, right, h) { drawLayer(pageLayer) }
                if (maskRight > maskLeft) {
                    val center = Offset(edge.centerX, edge.centerY)
                    val stops = if (edge.incoming) {
                        featherStops(edge.inner / edge.outer, inside = Color.Transparent, outside = Color.Black)
                    } else {
                        featherStops(edge.inner / edge.outer, inside = Color.Black, outside = Color.Transparent)
                    }
                    drawRect(
                        brush = Brush.radialGradient(*stops, center = center, radius = edge.outer),
                        topLeft = Offset(maskLeft, 0f),
                        size = Size(maskRight - maskLeft, h),
                        blendMode = BlendMode.DstOut,
                    )
                }
            },
    )
}

// smoothstep across the feather instead of a straight ramp: a linear one has a visible crease
private fun featherStops(start: Float, inside: Color, outside: Color): Array<Pair<Float, Color>> {
    val s = start.coerceIn(0f, 0.999f)
    return Array(FeatherEase.size) { i ->
        val t = i / (FeatherEase.size - 1f)
        (s + (1f - s) * t) to lerp(inside, outside, FeatherEase[i])
    }
}

private val FeatherEase = floatArrayOf(0f, 0.104f, 0.352f, 0.648f, 0.896f, 1f)

// the slide itself, inside a pinned page: the media drifts, zoomed by just enough to keep its edges off screen
private fun Modifier.pageMediaDrift(pageOffset: () -> Float, peek: Boolean): Modifier = if (peek) peekMediaDrift(pageOffset) else graphicsLayer {
    val d = pageOffset().coerceIn(-1f, 1f)
    val scale = 1f + 2f * PageMediaTravel * abs(d)
    scaleX = scale
    scaleY = scale
    translationX = d * size.width * PageMediaTravel
}

// text drifts further than the cover and is gone by half way, so two titles never sit on top of each other
private fun Modifier.pageTextDrift(pageOffset: () -> Float, peek: Boolean): Modifier = graphicsLayer {
    val d = pageOffset()
    if (peek) {
        // the peeking card keeps a faint hint of its title
        alpha = (1f - abs(d) * 0.75f).coerceIn(0f, 1f)
        return@graphicsLayer
    }
    translationX = d * size.width * (PageTextTravel + PageMediaTravel)
    alpha = (1f - abs(d) * 1.9f).coerceIn(0f, 1f)
}

// the wide hero's media lags a little behind its card as it slides
private fun Modifier.peekMediaDrift(pageOffset: () -> Float): Modifier = graphicsLayer {
    val d = pageOffset().coerceIn(-1f, 1f)
    val scale = 1f + 2f * PeekMediaTravel * abs(d)
    scaleX = scale
    scaleY = scale
    translationX = -d * size.width * PeekMediaTravel
}

// ---- scroll-away (ScrollAwayCover.kt) ---------------------------------------------------------

private const val CoverZoom = 0.22f
private const val CoverSoftBy = 0.55f
private const val CoverFadeFrom = 0.2f
private const val CoverFadeTo = 0.85f
private const val CoverDim = 0.22f
private const val CoverSoftRadius = 30f

/** 0 up to [from], 1 from [to] on, an s-curve in between */
private fun smoothstep(from: Float, to: Float, x: Float): Float {
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** what the hero does as the list scrolls it away: rides up, zooms, blurs, dims, dissolves from the bottom and fades */
@Composable
private fun ScrollAwayCover(
    progress: () -> Float,
    blur: Boolean,
    modifier: Modifier = Modifier,
    // extra travel as a share of its height
    follow: Float = 0f,
    // holds the blur back until this much progress, for content that is still moving at rest
    softFrom: Float = 0f,
    content: @Composable BoxScope.() -> Unit,
) {
    val frame = rememberGraphicsLayer()

    Box(
        modifier = modifier
            .graphicsLayer {
                val p = progress()
                translationY = p * size.height * follow
                val zoom = 1f + p * CoverZoom
                scaleX = zoom
                scaleY = zoom
                transformOrigin = TransformOrigin(0.5f, 0.35f)
                alpha = 1f - smoothstep(CoverFadeFrom, CoverFadeTo, p)
                // the bottom dissolve cuts into its own buffer; at rest there's nothing to cut
                compositingStrategy = if (p > 0f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
            }
            .drawWithContent {
                drawContent()
                val p = progress()
                if (p > 0f) {
                    drawRect(Color.Black.copy(alpha = CoverDim * p))
                    // the dissolve only changes its bottom band, so only the band is drawn
                    val clear = 0.1f + 0.45f * smoothstep(0f, 0.8f, p)
                    val top = size.height * (1f - clear)
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.Black,
                            1f to Color.Transparent,
                            startY = top,
                            endY = size.height,
                        ),
                        topLeft = Offset(0f, top),
                        size = Size(size.width, size.height - top),
                        blendMode = BlendMode.DstIn,
                    )
                }
            },
    ) {
        // the sharp frame, on its own layer so scrolling doesn't record it again
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    compositingStrategy = if (progress() > 0f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                }
                .then(
                    if (blur) {
                        Modifier.drawWithContent {
                            frame.record { this@drawWithContent.drawContent() }
                            drawLayer(frame)
                        }
                    } else {
                        Modifier
                    }
                ),
            content = content,
        )
        if (blur) {
            // one fixed blur of the same recording faded in as it scrolls
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val soft = smoothstep(softFrom, CoverSoftBy, progress())
                        alpha = soft
                        // a blur layer re-blurs on every frame change even at alpha 0, so it's only switched on while it shows
                        renderEffect = if (soft > 0f) BlurEffect(CoverSoftRadius, CoverSoftRadius, TileMode.Clamp) else null
                        clip = true
                    }
                    .drawBehind { drawLayer(frame) },
            )
        }
    }
}
