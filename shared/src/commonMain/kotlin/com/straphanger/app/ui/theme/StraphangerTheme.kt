package com.straphanger.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The app's dark Material colour scheme. Every role a screen uses is set: blue-greys for the
 * surfaces, light blue `primary` for text buttons, links and selections, MTA blue
 * `primaryContainer` for filled buttons, and gold `tertiary` for highlights only.
 */
internal val StraphangerColorScheme =
  darkColorScheme(
    background = MtaColors.DarkBg,
    onBackground = MtaColors.TextPrimary,
    surface = MtaColors.DarkBg,
    onSurface = MtaColors.TextPrimary,
    surfaceVariant = Color(0xFF1E2636),
    onSurfaceVariant = MtaColors.TextSecondary,
    surfaceContainerLowest = MtaColors.DarkBg,
    surfaceContainerLow = Color(0xFF10151F),
    surfaceContainer = MtaColors.CardBg,
    surfaceContainerHigh = Color(0xFF1E2636),
    surfaceContainerHighest = Color(0xFF2B3548),
    outline = Color(0xFF33435E),
    outlineVariant = MtaColors.CardBorder,
    primary = Color(0xFF8AB4F8),
    onPrimary = Color(0xFF002A78),
    primaryContainer = Color(0xFF0039A6),
    onPrimaryContainer = Color.White,
    secondary = MtaColors.TextSecondary,
    onSecondary = Color(0xFF0B0E14),
    secondaryContainer = Color(0xFF2B3548),
    onSecondaryContainer = MtaColors.TextPrimary,
    tertiary = MtaColors.AccentGold,
    onTertiary = Color.Black,
    error = Color(0xFFFF8A80),
    onError = Color.Black,
    errorContainer = Color(0xFF2A1416),
    onErrorContainer = Color(0xFFFFDAD6),
  )

/**
 * The app's light Material colour scheme, calm like the paper map: warm off-white backgrounds,
 * white cards, grey-blue outlines and near-black text. MTA blue `primary` for text buttons, links
 * and selections, a light blue `primaryContainer` with dark blue text, and a darkened gold
 * `tertiary` for highlights only.
 */
internal val StraphangerLightColorScheme =
  lightColorScheme(
    background = Color(0xFFF7F4ED),
    onBackground = Color(0xFF15181E),
    surface = Color(0xFFF7F4ED),
    onSurface = Color(0xFF15181E),
    surfaceVariant = Color(0xFFE4E7EE),
    onSurfaceVariant = Color(0xFF4A5568),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBF9F4),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFEEF0F4),
    surfaceContainerHighest = Color(0xFFE4E7EE),
    outline = Color(0xFF7A8699),
    outlineVariant = Color(0xFFD3D9E3),
    primary = Color(0xFF0039A6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FA),
    onPrimaryContainer = Color(0xFF00205E),
    secondary = Color(0xFF4A5568),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4E7EE),
    onSecondaryContainer = Color(0xFF15181E),
    tertiary = Color(0xFF8A6A00),
    onTertiary = Color.White,
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
  )

/** True while the dark scheme is in use; the map picks its palette from it. */
internal val LocalStraphangerDark = staticCompositionLocalOf { true }

/** The app's theme: dark or light as the phone is set, unless [darkTheme] says otherwise. */
@Composable
internal fun StraphangerTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = if (darkTheme) StraphangerColorScheme else StraphangerLightColorScheme,
    typography = StraphangerTypography,
    shapes = StraphangerShapes,
  ) {
    CompositionLocalProvider(
      LocalContentColor provides MaterialTheme.colorScheme.onSurface,
      LocalStraphangerDark provides darkTheme,
      LocalExtendedColors provides if (darkTheme) ExtendedColors.Dark else ExtendedColors.Light,
      content = content,
    )
  }
}

/** A main action: MTA blue with white text on dark, light blue with dark blue text on light. */
@Composable
internal fun primaryButtonColors(): ButtonColors =
  ButtonDefaults.buttonColors(
    containerColor = MaterialTheme.colorScheme.primaryContainer,
    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
  )

/** A quiet action: the tonal blue-grey. */
@Composable
internal fun quietButtonColors(): ButtonColors =
  ButtonDefaults.filledTonalButtonColors(
    containerColor = MaterialTheme.colorScheme.secondaryContainer,
    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
  )

/** A confirming action (log a ride, confirm a line): the action green with white text. */
@Composable
internal fun confirmButtonColors(): ButtonColors =
  ButtonDefaults.buttonColors(
    containerColor = MtaColors.ActionGreen,
    contentColor = Color.White,
  )
