package com.straphanger.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

private const val PALE_LUMINANCE = 0.35f

/**
 * The colours of the map canvas, in the visual language of the MTA's printed map: a light "paper"
 * map in light mode and the same idea in dark tones in dark mode, following the app theme (and so
 * the phone's light or dark setting) like the controls, chips and sheets drawn over it. Line
 * colours are the official MTA colours in both; [lineColor] only lightens the dark blues on the
 * dark map, and [lineCasing] gives the pale lines (yellow, grey) a thin edge on the paper map.
 */
data class MapPalette(
  val isDark: Boolean,
  val water: Color,
  val land: Color,
  val park: Color,
  val arterial: Color,
  val highway: Color,
  /** The grid drawn when there is no basemap. */
  val gridLine: Color,
  val stationFill: Color,
  val stationOutline: Color,
  /**
   * The outline of stations you have been through, and of transfer bars: on the dark map a light
   * grey, since a dark outline vanishes into the dark land.
   */
  val visitedOutline: Color,
  /** The connector between the stops of one station complex; outlined in [visitedOutline]. */
  val transferBar: Color,
  val labelText: Color,
  val labelHalo: Color,
  /** How far a line not yet ridden is blended toward [land]: 0 is full colour, 1 is gone. */
  val unriddenFade: Float,
  /** Track with no rides in heatmap mode, before [faded] is applied. */
  val heatmapUnridden: Color,
  /**
   * The heatmap colours for 1, 2-3, 4-5 and 6+ rides, getting steadily stronger: darker on the
   * paper map, brighter on the dark one.
   */
  val heatmap: List<Color>,
  /** A thin edge under ridden lines, or null for none. */
  val lineCasing: Color?,
  /** A thinner edge under the pale lines (yellow, grey, light green) not yet ridden, or null. */
  val unriddenCasing: Color?,
  /**
   * A thin dark edge around the selected station's gold ring, or null: the gold alone is about
   * 1.3:1 on the paper land, so the paper map edges it.
   */
  val selectedRingCasing: Color? = null,
) {
  /** True for the pale line colours that need [unriddenCasing]: N Q R W, L and G. */
  fun isPale(line: Color): Boolean = line.luminance() > PALE_LUMINANCE

  /** [line] as drawn on this map: the dark blues lightened on the dark map, otherwise as is. */
  fun lineColor(line: Color): Color = if (isDark) MtaColors.mapLineColor(line) else line

  /** [line] faded toward the land, for track not yet ridden. */
  fun faded(line: Color): Color = lerp(lineColor(line), land, unriddenFade)

  /** The heatmap colour for a segment ridden [rideCount] times. */
  fun heatmapColor(rideCount: Int): Color =
    when {
      rideCount <= 0 -> heatmapUnridden
      rideCount == 1 -> heatmap[0]
      rideCount <= 3 -> heatmap[1]
      rideCount <= 5 -> heatmap[2]
      else -> heatmap[3]
    }

  companion object {
    /** The paper map: warm off-white land, pale blue water, white stations outlined in black. */
    val Light =
      MapPalette(
        isDark = false,
        water = Color(0xFFBFDCEE),
        land = Color(0xFFF4EFE3),
        park = Color(0xFFCFE3BF),
        arterial = Color(0xFFE3DED3),
        highway = Color(0xFFCFCAC0),
        gridLine = Color(0xFFE6E0D2),
        stationFill = Color.White,
        stationOutline = Color(0xFF1A1A1A),
        visitedOutline = Color(0xFF1A1A1A),
        transferBar = Color.White,
        labelText = Color(0xFF111111),
        labelHalo = Color(0xFFFBF8F1),
        unriddenFade = 0.35f,
        heatmapUnridden = Color(0xFF8A8F99),
        heatmap =
          listOf(Color(0xFFE8A33D), Color(0xFFE0602A), Color(0xFFC0262D), Color(0xFF6A1B5A)),
        lineCasing = Color(0x66000000),
        unriddenCasing = Color(0x66000000),
        selectedRingCasing = Color(0xFF1A1A1A),
      )

    /** The dark map: charcoal land, deep navy water, white stations with a dark outline. */
    val Dark =
      MapPalette(
        isDark = true,
        water = Color(0xFF0F2138),
        land = Color(0xFF262A32),
        park = Color(0xFF223A2C),
        arterial = Color(0xFF30353F),
        highway = Color(0xFF3C4250),
        gridLine = Color(0xFF121722),
        stationFill = Color.White,
        stationOutline = Color(0xFF0B0E14),
        visitedOutline = Color(0xFF8A94A6),
        transferBar = Color.White,
        labelText = Color(0xFFE8ECF2),
        labelHalo = Color(0xFF15181E),
        unriddenFade = 0.45f,
        heatmapUnridden = Color(0xFF7A869F),
        heatmap =
          listOf(Color(0xFF7B3FA0), Color(0xFFD6336C), Color(0xFFFF7A3D), Color(0xFFFFE14D)),
        lineCasing = null,
        unriddenCasing = null,
      )
  }
}
