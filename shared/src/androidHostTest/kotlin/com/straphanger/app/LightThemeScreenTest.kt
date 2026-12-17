package com.straphanger.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import com.straphanger.app.ui.theme.ExtendedColors
import com.straphanger.app.ui.theme.MapPalette
import com.straphanger.app.ui.theme.MtaColors
import com.straphanger.app.ui.theme.StraphangerColorScheme
import com.straphanger.app.ui.theme.StraphangerLightColorScheme
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

/**
 * In light mode the shell and every screen are drawn in the light scheme: a good part of each
 * screen is the light background, and no pixel is a dark-scheme surface (cards, chips, banners,
 * containers), so dark chrome left on a light screen shows up.
 */
class LightThemeScreenTest : AppScreenTest() {
  private val light = StraphangerLightColorScheme
  private val dark = StraphangerColorScheme

  /** The dark surfaces that must never appear in light mode. */
  private val darkSurfaces =
    mapOf(
      "background" to dark.background,
      "surfaceContainerLow" to dark.surfaceContainerLow,
      "surfaceContainer (CardBg)" to MtaColors.CardBg,
      "surfaceContainerHigh/surfaceVariant" to dark.surfaceVariant,
      "surfaceContainerHighest/secondaryContainer" to dark.secondaryContainer,
      "warningContainer" to ExtendedColors.Dark.warningContainer,
      "successContainer" to ExtendedColors.Dark.successContainer,
      "errorContainer" to dark.errorContainer,
      "map land" to MapPalette.Dark.land,
    )

  /**
   * The dark filled-button blue is also the A/C/E line colour, so route bullets may use a little of
   * it; a dark button or container would cover far more.
   */
  private val darkPrimaryContainerShareAllowed = 0.005f

  /** The share of the screen drawn exactly in each of [colors]. */
  private fun screenShare(colors: List<Color>): List<Float> {
    val pixels = composeRule.onRoot().captureToImage().toPixelMap()
    val counts = IntArray(colors.size)
    val argbs = colors.map { it.toArgb() }
    for (x in 0 until pixels.width) {
      for (y in 0 until pixels.height) {
        val i = argbs.indexOf(pixels[x, y].toArgb())
        if (i >= 0) counts[i]++
      }
    }
    val total = (pixels.width * pixels.height).toFloat()
    return counts.map { it / total }
  }

  /**
   * At least [minBackground] of the screen is the light background, each of [expected] light
   * colours is drawn somewhere, and no dark surface is. Where lines are drawn in their own colours
   * ([routeColoured]: the map, the Stats line bars) the A/C/E blue is exempt from the dark-blue
   * check.
   */
  private fun assertLight(
    screen: String,
    minBackground: Float = 0.2f,
    expected: Map<String, Color> = emptyMap(),
    routeColoured: Boolean = false,
  ) {
    val colors =
      listOf(light.background) +
        darkSurfaces.values +
        dark.primaryContainer +
        expected.values
    val shares = screenShare(colors)
    assertTrue(shares[0] >= minBackground, "$screen: light background on ${shares[0]}")
    val darkShares = shares.subList(1, 1 + darkSurfaces.size)
    darkSurfaces.keys.zip(darkShares).forEach { (name, share) ->
      assertEquals(0f, share, "$screen: dark $name on $share of the screen")
    }
    val blue = shares[1 + darkSurfaces.size]
    if (!routeColoured) {
      assertTrue(blue < darkPrimaryContainerShareAllowed, "$screen: dark primaryContainer on $blue")
    }
    expected.keys.zip(shares.takeLast(expected.size)).forEach { (name, share) ->
      assertTrue(share > 0f, "$screen: light $name not drawn")
    }
  }

  @Test
  fun theShellStatusRidesAndSettingsAreLight() {
    launchApp(darkTheme = false)
    composeRule.onNodeWithTag("status_screen").assertIsDisplayed()
    assertLight("Status", expected = mapOf("card" to light.surfaceContainer))

    openTab("RIDES")
    composeRule.onNodeWithTag("rides_history_screen").assertIsDisplayed()
    assertLight("Rides")

    openSettings()
    composeRule.onNodeWithTag("sources_sync_screen").assertIsDisplayed()
    assertLight("Settings", expected = mapOf("card" to light.surfaceContainer))
  }

  @Test
  fun theReviewBannerIsLight() {
    val vm = launchApp(darkTheme = false)
    openTab("RIDES")
    composeRule.runOnUiThread { vm.simulateAmbiguousPassiveRide() }
    composeRule.onNodeWithTag("needs_review_banner").performScrollTo().assertIsDisplayed()
    assertLight(
      "Rides with a ride to review",
      expected = mapOf("warningContainer" to ExtendedColors.Light.warningContainer),
    )
  }

  @Test
  fun statsAndItsUnlockedAchievementsAreLight() {
    val vm = launchApp(darkTheme = false)
    composeRule.runOnUiThread { vm.loadDemoRides() }
    openTab("STATS")
    composeRule.onNodeWithTag("stats_dashboard_screen").assertIsDisplayed()
    // Stats is mostly cards, with the background between them.
    assertLight(
      "Stats",
      minBackground = 0.1f,
      expected = mapOf("card" to light.surfaceContainer),
      routeColoured = true,
    )

    val unlocked = vm.uiState.value.stats.achievements.first { it.isUnlocked }
    composeRule.onNodeWithTag("achievement_${unlocked.id}").performScrollTo()
    assertLight(
      "Stats achievements",
      minBackground = 0f,
      expected = mapOf("successContainer" to ExtendedColors.Light.successContainer),
      routeColoured = true,
    )
  }

  @Test
  fun theMapAndItsControlsAreLight() {
    val vm = launchApp(darkTheme = false)
    openTab("MAP")
    composeRule.waitUntil(timeoutMillis = 5_000) { vm.uiState.value.basemap != null }
    assertLight(
      "Map",
      minBackground = 0f,
      expected = mapOf("paper land" to MapPalette.Light.land),
      routeColoured = true,
    )
  }

  @Test
  fun inDarkModeTheShellIsDark() {
    launchApp(darkTheme = true)
    composeRule.onNodeWithTag("status_screen").assertIsDisplayed()
    val (lightShare, darkShare) = screenShare(listOf(light.background, dark.background))
    assertTrue(darkShare > 0.2f, "dark background on $darkShare of the screen")
    assertEquals(0f, lightShare, "light background on $lightShare of the screen")
  }
}
