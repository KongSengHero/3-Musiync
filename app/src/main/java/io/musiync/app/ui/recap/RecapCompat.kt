package io.musiync.app.ui.recap

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import io.musiync.app.R
import io.musiync.app.data.model.artworkAt

// What the recap port took from elsewhere in Mochy, answered from this app.

/** Mochy draws the recap in Inter; this app ships SF Pro Display, at the same weights. */
internal val InterFontFamily = FontFamily(
    Font(R.font.sf_pro_display_regular, FontWeight.Normal),
    Font(R.font.sf_pro_display_medium, FontWeight.Medium),
    Font(R.font.sf_pro_display_semibold, FontWeight.SemiBold),
    Font(R.font.sf_pro_display_bold, FontWeight.Bold),
    Font(R.font.sf_pro_display_heavy, FontWeight.ExtraBold),
    Font(R.font.sf_pro_display_heavy, FontWeight.Black),
)

/** A cover at about [width] x [height], as YouTube's image hosts can serve it. */
internal fun String.resize(width: Int, height: Int): String = artworkAt(maxOf(width, height)) ?: this
