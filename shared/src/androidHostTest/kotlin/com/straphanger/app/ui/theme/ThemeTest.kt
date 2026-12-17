package com.straphanger.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.straphanger.app.testutil.contrast
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The theme's colours are readable in light and dark, and its type never gets too small. */
@RunWith(AndroidJUnit4::class)
class ThemeTest {
  @get:Rule val rule = createComposeRule()

  private class Themed(
    val scheme: ColorScheme,
    val type: Typography,
    val extended: ExtendedColors,
    val dark: Boolean,
  )

  private fun themed(darkTheme: Boolean): Themed {
    var result: Themed? = null
    rule.setContent {
      StraphangerTheme(darkTheme) {
        result =
          Themed(
            MaterialTheme.colorScheme,
            MaterialTheme.typography,
            extendedColors,
            LocalStraphangerDark.current,
          )
      }
    }
    rule.waitForIdle()
    return result!!
  }

  /** A text colour on its background, and the contrast it needs: 4.5 for body text, 3 for large. */
  private class ContrastPair(val name: String, val text: Color, val bg: Color, val min: Float)

  /** The pairs the screens draw text and icons with, in either scheme. */
  private fun textPairs(scheme: ColorScheme, extended: ExtendedColors): List<ContrastPair> =
    listOf(
      ContrastPair("primary on background", scheme.primary, scheme.background, 4.5f),
      ContrastPair("primary on surface", scheme.primary, scheme.surface, 4.5f),
      ContrastPair("onBackground on background", scheme.onBackground, scheme.background, 4.5f),
      ContrastPair("onSurface on surfaceContainer", scheme.onSurface, scheme.surfaceContainer, 4.5f),
      ContrastPair(
        "onSurfaceVariant on surfaceContainer",
        scheme.onSurfaceVariant,
        scheme.surfaceContainer,
        4.5f,
      ),
      ContrastPair("onSurfaceVariant on background", scheme.onSurfaceVariant, scheme.background, 4.5f),
      ContrastPair(
        "onSurfaceVariant on surfaceVariant",
        scheme.onSurfaceVariant,
        scheme.surfaceVariant,
        4.5f,
      ),
      ContrastPair("onPrimary on primary", scheme.onPrimary, scheme.primary, 4.5f),
      ContrastPair("onTertiary on tertiary", scheme.onTertiary, scheme.tertiary, 4.5f),
      ContrastPair(
        "onPrimaryContainer on primaryContainer",
        scheme.onPrimaryContainer,
        scheme.primaryContainer,
        4.5f,
      ),
      ContrastPair(
        "onSecondaryContainer on secondaryContainer",
        scheme.onSecondaryContainer,
        scheme.secondaryContainer,
        4.5f,
      ),
      ContrastPair("onErrorContainer on errorContainer", scheme.onErrorContainer, scheme.errorContainer, 4.5f),
      ContrastPair("error on surface", scheme.error, scheme.surface, 4.5f),
      ContrastPair("tertiary highlight on surfaceContainer", scheme.tertiary, scheme.surfaceContainer, 3f),
      ContrastPair("warning on surfaceContainer", extended.warning, scheme.surfaceContainer, 4.5f),
      ContrastPair("warning on warningContainer", extended.warning, extended.warningContainer, 4.5f),
      ContrastPair("success icon on surfaceContainer", extended.success, scheme.surfaceContainer, 3f),
      ContrastPair("success on successContainer", extended.success, extended.successContainer, 4.5f),
    )

  private fun assertReadable(themed: Themed) {
    val failures =
      textPairs(themed.scheme, themed.extended).mapNotNull { pair ->
        val ratio = contrast(pair.text, pair.bg)
        if (ratio >= pair.min) null else "${pair.name}: $ratio < ${pair.min}"
      }
    assertTrue(failures.isEmpty(), failures.joinToString("\n"))
  }

  @Test
  fun darkSchemeTextIsReadable() {
    val themed = themed(darkTheme = true)
    assertTrue(themed.dark)
    assertEquals(StraphangerColorScheme.background, themed.scheme.background)
    assertEquals(ExtendedColors.Dark, themed.extended)
    assertReadable(themed)
  }

  @Test
  fun lightSchemeTextIsReadable() {
    val themed = themed(darkTheme = false)
    assertFalse(themed.dark)
    assertEquals(StraphangerLightColorScheme.background, themed.scheme.background)
    assertEquals(ExtendedColors.Light, themed.extended)
    assertReadable(themed)
    // Outlines (text field borders, unchecked boxes) are large marks: 3:1 on the white cards.
    val outline = contrast(themed.scheme.outline, themed.scheme.surfaceContainer)
    assertTrue(outline >= 3f, "outline on surfaceContainer: $outline")
  }

  @Test
  fun bodyAndLabelTextAreNotTooSmall() {
    val type = themed(darkTheme = false).type
    assertTrue(type.bodySmall.fontSize.value >= 13f, "bodySmall: ${type.bodySmall.fontSize}")
    assertTrue(type.labelSmall.fontSize.value >= 11f, "labelSmall: ${type.labelSmall.fontSize}")
  }

  private val namedColors =
    listOf("Color.White", "Color.Black", "Color.Gray", "Color.LightGray", "Color.DarkGray")

  /** The raw dark colours, which would stay dark in light mode. */
  private val darkOnlyColors =
    listOf("DarkBg", "CardBg", "CardBorder", "TextPrimary", "TextSecondary").map { "MtaColors.$it" }

  /** The lines of the commonMain sources outside ui/theme for which [flag] is true. */
  private fun linesOutsideTheme(fileFilter: (File) -> Boolean, flag: (String) -> Boolean) =
    File("src/commonMain/kotlin/com/straphanger/app")
      .also { assertTrue(it.isDirectory, "run from the shared module: ${it.absolutePath}") }
      .walkTopDown()
      .filter { it.isFile && it.extension == "kt" && !it.path.contains("/ui/theme/") }
      .filter(fileFilter)
      .flatMap { file ->
        file.readLines().mapIndexedNotNull { i, line ->
          if (flag(line)) "${file.name}:${i + 1}: ${line.trim()}" else null
        }
      }
      .toList()

  /** Sizes and colours come from the theme; only route bullets, the map and the theme differ. */
  @Test
  fun screensUseTheThemeNotLiterals() {
    val offenders =
      linesOutsideTheme({ file ->
        (file.path.contains("/ui/") || file.name == "AppChrome.kt") &&
          !file.path.contains("/ui/map/MapDrawing")
      }) { line ->
        line.contains("Color(0x") ||
          namedColors.any { line.contains(it) } ||
          (line.contains("fontSize =") && !line.contains("MtaRouteBullet("))
      }
    assertTrue(offenders.isEmpty(), offenders.joinToString("\n"))
  }

  /** Nothing outside the theme draws with the dark-only raw colours, which ignore light mode. */
  @Test
  fun noScreenUsesTheDarkOnlyColours() {
    val offenders = linesOutsideTheme({ true }) { line -> darkOnlyColors.any { line.contains(it) } }
    assertTrue(offenders.isEmpty(), offenders.joinToString("\n"))
  }
}
