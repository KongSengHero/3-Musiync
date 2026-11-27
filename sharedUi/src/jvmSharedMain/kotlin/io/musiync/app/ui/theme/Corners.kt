package io.musiync.app.ui.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow

/** Appearance → Corners: square (4dp) or round chrome. Set by the app's settings; artwork keeps its own shape. */
object Corners {
    val square = MutableStateFlow(true)
}

/** Provided at the theme root from [Corners.square]. */
val LocalSquareCorners = staticCompositionLocalOf { true }

private val SquareChrome = RoundedCornerShape(4.dp)

/** The chrome's shape: [round] as designed, or 4dp square when the user picked square corners. */
@Composable
fun chrome(round: Shape): Shape = if (LocalSquareCorners.current) SquareChrome else round

/** As [chrome], kept a [CornerBasedShape] for the glass surfaces that need one. */
@Composable
fun chrome(round: CornerBasedShape): CornerBasedShape = if (LocalSquareCorners.current) SquareChrome else round

private val SquareRadius = 4.dp

private fun squared(radius: Dp): Dp = if (Corners.square.value && radius > SquareRadius) SquareRadius else radius

// Drop-in for RoundedCornerShape everywhere in the app: the same corners, capped at 4dp while
// Square is on. Read when the shape is made, so a shape kept in a top-level val only follows a
// change of setting after the app restarts.
fun AppCornerShape(size: Dp): RoundedCornerShape = RoundedCornerShape(squared(size))

fun AppCornerShape(percent: Int): RoundedCornerShape =
    if (Corners.square.value && percent > 0) RoundedCornerShape(SquareRadius) else RoundedCornerShape(percent)

fun AppCornerShape(
    topStart: Dp = 0.dp,
    topEnd: Dp = 0.dp,
    bottomEnd: Dp = 0.dp,
    bottomStart: Dp = 0.dp,
): RoundedCornerShape = RoundedCornerShape(squared(topStart), squared(topEnd), squared(bottomEnd), squared(bottomStart))

/** The app's squircle pill, or a 4dp-cornered box while Square is on. */
fun appPillShape(): CornerBasedShape =
    if (Corners.square.value) RoundedCornerShape(SquareRadius) else io.musiync.app.ui.components.SquirclePillShape()
