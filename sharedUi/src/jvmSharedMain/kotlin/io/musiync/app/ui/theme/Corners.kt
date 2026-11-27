package io.musiync.app.ui.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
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
