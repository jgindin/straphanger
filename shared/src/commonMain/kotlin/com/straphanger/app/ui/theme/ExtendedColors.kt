package com.straphanger.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The colours Material's scheme has no role for, in a light and a dark set that follow the theme.
 * Read them with [extendedColors].
 */
internal data class ExtendedColors(
  /** Warnings: a failed refresh, service-alert markers, rides that need review. Not gold. */
  val warning: Color,
  /** The background behind a warning card (the needs-review banner). */
  val warningContainer: Color,
  /** Confirmations (a train is stopped, a ride was logged). */
  val success: Color,
  /** The background behind an unlocked achievement. */
  val successContainer: Color,
) {
  companion object {
    val Dark =
      ExtendedColors(
        warning = Color(0xFFFFB74D),
        warningContainer = Color(0xFF281F12),
        success = Color(0xFF00E676),
        successContainer = Color(0xFF192822),
      )

    val Light =
      ExtendedColors(
        warning = Color(0xFF9A5B00),
        warningContainer = Color(0xFFFFF1DC),
        success = Color(0xFF1B7A3E),
        successContainer = Color(0xFFE3F4E8),
      )
  }
}

internal val LocalExtendedColors = staticCompositionLocalOf { ExtendedColors.Dark }

/** The current theme's [ExtendedColors]. */
internal val extendedColors: ExtendedColors
  @Composable @ReadOnlyComposable get() = LocalExtendedColors.current
