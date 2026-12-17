package com.straphanger.app.ui.map

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.straphanger.app.domain.stats.SubwayStatsCalculator
import com.straphanger.app.testutil.TestNetwork
import com.straphanger.app.ui.MapColorMode
import com.straphanger.app.ui.theme.MapPalette
import com.straphanger.app.ui.theme.MtaColors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Lines stay readable on both map palettes, and lines not yet ridden are faded, not hidden. */
class MapColorsTest {

  private fun contrast(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
  }

  private val palettes = listOf(MapPalette.Light, MapPalette.Dark)
  private val routes = listOf("1", "4", "7", "A", "B", "G", "J", "L", "N", "SI", "GS")

  /**
   * True when [line] stands out on [ground] by at least [ratio], on its own or by its casing. Lines
   * run mostly over land; over water and parks only briefly, so those need a little less.
   */
  private fun readable(
    line: Color,
    ground: Color,
    palette: MapPalette,
    ratio: Float = 1.8f,
    casingColor: Color? = palette.lineCasing,
  ): Boolean {
    val casing = casingColor?.compositeOver(ground)
    return contrast(line, ground) >= ratio || (casing != null && contrast(line, casing) >= ratio)
  }

  @Test
  fun everyLineIsReadableOnLandWaterAndParksOfBothMaps() {
    for (palette in palettes) {
      for (route in routes) {
        val line = palette.lineColor(MtaColors.routeColor(route))
        assertTrue(readable(line, palette.land, palette), "$route on land (dark=${palette.isDark})")
        for (ground in listOf(palette.water, palette.park)) {
          assertTrue(readable(line, ground, palette, 1.5f), "$route on $ground")
        }
      }
    }
  }

  @Test
  fun theHeatmapScaleReadsOnBothMaps() {
    for (palette in palettes) {
      val colors = listOf(1, 2, 4, 6).map { palette.heatmapColor(it) }
      assertEquals(4, colors.toSet().size)
      for (color in colors) assertTrue(readable(color, palette.land, palette), "$color")
      assertEquals(palette.heatmapUnridden, palette.heatmapColor(0))
      // Track not yet ridden is faded but still visible on the land.
      val unridden = contrast(palette.faded(palette.heatmapUnridden), palette.land)
      assertTrue(unridden >= 1.6f, "heatmap unridden on dark=${palette.isDark}: $unridden")
      assertEquals(palette.heatmap[1], palette.heatmapColor(3))
      assertEquals(palette.heatmap[2], palette.heatmapColor(5))
      assertEquals(palette.heatmap[3], palette.heatmapColor(40))
    }
  }

  @Test
  fun theHeatmapGetsSteadilyStrongerWithMoreRides() {
    val paper = listOf(1, 2, 4, 6).map { MapPalette.Light.heatmapColor(it).luminance() }
    val dark = listOf(1, 2, 4, 6).map { MapPalette.Dark.heatmapColor(it).luminance() }
    // Darker on paper, brighter on the dark map.
    paper.zipWithNext { a, b -> assertTrue(b < a, "paper $paper") }
    dark.zipWithNext { a, b -> assertTrue(b > a, "dark $dark") }
  }

  @Test
  fun lineColoursAreTheOfficialOnesExceptTheDarkBluesOnTheDarkMap() {
    for (route in routes) {
      assertEquals(
        MtaColors.routeColor(route),
        MapPalette.Light.lineColor(MtaColors.routeColor(route)),
      )
    }
    val blue = MtaColors.routeColor("A")
    assertTrue(MapPalette.Dark.lineColor(blue).luminance() > blue.luminance())
    assertEquals(MtaColors.routeColor("1"), MapPalette.Dark.lineColor(MtaColors.routeColor("1")))
  }

  @Test
  fun aLineNotYetRiddenIsFadedTowardTheLandButStillVisible() {
    val layers = { palette: MapPalette, mode: MapColorMode ->
      MapLayers(
        SubwayStatsCalculator(TestNetwork.engine()).computeStats(emptyList()),
        mode,
        null,
        null,
        palette,
        emptyList(),
      )
    }
    for (palette in palettes) {
      for (strand in trackStrands(routes)) {
        val full = palette.lineColor(strand.color)
        val faded = unriddenColor(strand, layers(palette, MapColorMode.OFFICIAL_MTA_COLORS))
        assertEquals(palette.faded(strand.color), faded)
        assertTrue(
          contrast(faded, palette.land) < contrast(full, palette.land) || full == palette.land,
        )
        val casing = palette.unriddenCasing.takeIf { palette.isPale(strand.color) }
        assertTrue(
          readable(faded, palette.land, palette, 1.6f, casing),
          "${strand.routes} unridden on dark=${palette.isDark}: ${contrast(faded, palette.land)}",
        )
      }
      val heat =
        unriddenColor(
          trackStrands(listOf("1")).single(),
          layers(palette, MapColorMode.FREQUENCY_HEATMAP),
        )
      assertEquals(palette.faded(palette.heatmapUnridden), heat)
    }
  }

  @Test
  fun landWaterParksAndRoadsAreDistinctButRoadsStaySubtle() {
    for (palette in palettes) {
      assertTrue(contrast(palette.land, palette.water) >= 1.05f)
      // Parks are greener than the land around them.
      assertTrue(palette.park.green - palette.park.red > palette.land.green - palette.land.red)
      assertTrue(palette.water.blue > palette.water.red)
      assertTrue(contrast(palette.land, palette.arterial) < contrast(palette.land, palette.highway))
      assertTrue(contrast(palette.land, palette.highway) < 1.5f)
    }
    assertTrue(MapPalette.Light.land.luminance() > MapPalette.Light.water.luminance())
    assertTrue(MapPalette.Dark.land.luminance() < 0.05f)
  }

  /** The selected station's gold ring reaches 3:1 against the land, by itself or by its edge. */
  @Test
  fun theSelectedRingStandsOutOnBothMaps() {
    for (palette in palettes) {
      val gold = MtaColors.AccentGold
      val casing = palette.selectedRingCasing
      val onLand =
        if (casing == null) contrast(gold, palette.land)
        else minOf(contrast(casing, palette.land), contrast(casing, gold))
      assertTrue(onLand >= 3f, "selected ring on dark=${palette.isDark}: $onLand")
    }
  }
}
