package com.straphanger.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private fun style(size: Int, lineHeight: Int, weight: FontWeight): TextStyle =
  TextStyle(fontSize = size.sp, lineHeight = lineHeight.sp, fontWeight = weight)

/** The app's type scale (default font family); body text never goes below 13 sp. */
internal val StraphangerTypography =
  Typography(
    headlineSmall = style(22, 28, FontWeight.Bold),
    titleLarge = style(20, 26, FontWeight.Bold),
    titleMedium = style(16, 22, FontWeight.Bold),
    titleSmall = style(14, 20, FontWeight.SemiBold),
    bodyLarge = style(16, 22, FontWeight.Normal),
    bodyMedium = style(14, 20, FontWeight.Normal),
    bodySmall = style(13, 18, FontWeight.Normal),
    labelLarge = style(14, 20, FontWeight.SemiBold),
    labelMedium = style(12, 16, FontWeight.SemiBold),
    labelSmall = style(11, 14, FontWeight.Medium),
  )

/** Tabular (fixed-width) digits, so live minutes, ages and stats don't jiggle as they change. */
internal fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

/**
 * Station names drawn on the map canvas, small like the MTA map's. They sit under a halo and are
 * not body text, so they may be smaller than the type scale.
 */
internal val MapStationNameStyle =
  TextStyle(fontSize = 10.sp, fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium)

/** The letter on a route bullet drawn on the map canvas at a terminal. */
internal val MapBulletStyle =
  TextStyle(fontSize = 7.sp, fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.ExtraBold)
