package com.straphanger.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.straphanger.app.ui.theme.MapPalette
import com.straphanger.app.ui.theme.MtaColors
import kotlin.test.assertTrue
import org.junit.Test

/** The map's light and dark palettes, chosen by the app theme and drawn in full, and its legend. */
class MapStyleScreenTest : AppScreenTest() {
  /** How many pixels of the drawn map canvas are exactly each of [colors]. */
  private fun canvasPixels(colors: List<Color>): List<Int> {
    val pixels = composeRule.onNodeWithTag("subway_map_canvas").captureToImage().toPixelMap()
    val counts = IntArray(colors.size)
    val argbs = colors.map { it.toArgb() }
    for (x in 0 until pixels.width) {
      for (y in 0 until pixels.height) {
        val i = argbs.indexOf(pixels[x, y].toArgb())
        if (i >= 0) counts[i]++
      }
    }
    return counts.toList()
  }

  /**
   * Opens the map with the app theme dark or light as [palette] is, and checks it is drawn in
   * [palette]: its land and water (and not [other]'s land), a ridden line in its colour, and,
   * zoomed in, station dots in the palette's fill and names on its halo.
   */
  private fun assertMapDrawnIn(palette: MapPalette, other: MapPalette) {
    val vm = launchApp(darkTheme = palette.isDark)
    openTab("MAP")
    composeRule.waitUntil(timeoutMillis = 5_000) { vm.uiState.value.basemap != null }
    val (land, water, otherLand) = canvasPixels(listOf(palette.land, palette.water, other.land))
    assertTrue(land > 10_000 && water > 10_000, "land $land, water $water")
    // Only a stray antialiased pixel may match the other palette's land.
    assertTrue(otherLand < land / 100, "other land $otherLand")

    composeRule.runOnUiThread { vm.loadDemoRides() }
    composeRule.waitForIdle()
    val route =
      vm.uiState.value.stats.segmentRoutesRidden.values
        .flatten()
        .groupingBy { it }
        .eachCount()
        .maxBy { it.value }
        .key
    val ridden = canvasPixels(listOf(palette.lineColor(MtaColors.routeColor(route)))).single()
    assertTrue(ridden > 50, "ridden $route line: $ridden pixels")

    repeat(5) { composeRule.onNodeWithTag("map_zoom_in").performClick() }
    // Labels are placed once the zoom has settled.
    composeRule.mainClock.advanceTimeBy(1_000)
    val (halo, fill) = canvasPixels(listOf(palette.labelHalo, palette.stationFill))
    assertTrue(halo > 300, "label halo: $halo pixels")
    assertTrue(fill > 300, "station fill: $fill pixels")
  }

  @Test
  fun inLightModeTheMapIsThePaperMap() {
    assertMapDrawnIn(MapPalette.Light, MapPalette.Dark)
  }

  @Test
  fun inDarkModeTheMapIsTheDarkMap() {
    assertMapDrawnIn(MapPalette.Dark, MapPalette.Light)
  }

  @Test
  fun systemBackClosesTheLegend() {
    launchApp()
    openTab("MAP")
    composeRule.onNodeWithTag("map_legend_button").performClick()
    composeRule.onNodeWithTag("map_legend").assertIsDisplayed()

    pressBack()

    composeRule.onNodeWithTag("map_legend").assertDoesNotExist()
    composeRule.onNodeWithTag("subway_map_screen").assertIsDisplayed()
  }

  @Test
  fun theLegendOpensAndClosesWithItsButtonOrATapOutside() {
    launchApp()
    openTab("MAP")
    composeRule.onNodeWithTag("map_legend").assertDoesNotExist()

    composeRule.onNodeWithTag("map_legend_button").performClick()
    composeRule.onNodeWithTag("map_legend").assertIsDisplayed()
    composeRule.onNodeWithText("Transfer between stops").assertIsDisplayed()
    composeRule.onNodeWithText("Not yet ridden").assertIsDisplayed()
    // A tap on the card leaves it open.
    composeRule.onNodeWithTag("map_legend").performClick()
    composeRule.onNodeWithTag("map_legend").assertIsDisplayed()
    composeRule.onNodeWithTag("map_legend_close").performClick()
    composeRule.onNodeWithTag("map_legend").assertDoesNotExist()

    composeRule.onNodeWithTag("map_mode_FREQUENCY_HEATMAP").performClick()
    composeRule.onNodeWithTag("map_legend_button").performClick()
    composeRule.onNodeWithText("6 or more rides").assertIsDisplayed()
    composeRule.onNodeWithTag("map_legend_scrim").performTouchInput { click(topLeft) }
    composeRule.onNodeWithTag("map_legend").assertDoesNotExist()
  }
}
