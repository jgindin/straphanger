package com.straphanger.app.ui.map

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.straphanger.app.data.gtfs.SubwayStation
import com.straphanger.app.domain.stats.SubwayStatsSnapshot
import com.straphanger.app.ui.theme.MapPalette
import com.straphanger.app.ui.theme.MtaColors

/** Station sizes as fractions of the strand width, so stations and lines scale together. */
private const val STOP_RADIUS = 0.6f
private const val HUB_RADIUS = 0.75f
private const val VISITED_RADIUS = 0.8f
private const val BOARDED_OR_EXITED_RADIUS = 1f
private const val THIN_OUTLINE = 0.18f
private const val THICK_OUTLINE = 0.25f
private const val SELECTED_RING = 0.5f
private const val SELECTED_RING_CASING = 0.15f

/**
 * How a station was visited. The dot grows with the visit: a plain stop, a transfer hub, a station
 * passed through, one boarded at or left at; the selected one adds a gold ring, edged in
 * [MapPalette.selectedRingCasing] where the map has one.
 */
internal data class StationVisit(
  val isVisited: Boolean,
  val isBoardedOrExited: Boolean,
  val isSelected: Boolean,
) {
  /** The dot's outer radius (outline included) for a strand [width] wide. */
  fun radius(isTransferHub: Boolean, width: Float): Float =
    width *
      when {
        isSelected || isBoardedOrExited -> BOARDED_OR_EXITED_RADIUS
        isVisited -> VISITED_RADIUS
        isTransferHub -> HUB_RADIUS
        else -> STOP_RADIUS
      }

  /** Draws the dot at [center] for a strand [width] wide. */
  fun draw(
    scope: DrawScope,
    isTransferHub: Boolean,
    center: Offset,
    width: Float,
    palette: MapPalette,
  ) {
    val outer = radius(isTransferHub, width)
    val emphasised = isVisited || isBoardedOrExited || isSelected
    val outline = width * if (emphasised) THICK_OUTLINE else THIN_OUTLINE
    if (isSelected) {
      palette.selectedRingCasing?.let { casing ->
        val ringOuter = outer + (SELECTED_RING + SELECTED_RING_CASING) * width
        scope.drawCircle(casing, radius = ringOuter, center = center)
      }
      scope.drawCircle(
        MtaColors.AccentGold,
        radius = outer + SELECTED_RING * width,
        center = center,
      )
    }
    val outlineColor = if (emphasised) palette.visitedOutline else palette.stationOutline
    scope.drawCircle(outlineColor, radius = outer, center = center)
    scope.drawCircle(palette.stationFill, radius = outer - outline, center = center)
  }

  companion object {
    /** Sample visits for the legend, from a plain stop to a station boarded at. */
    val Plain = StationVisit(isVisited = false, isBoardedOrExited = false, isSelected = false)
    val Visited = StationVisit(isVisited = true, isBoardedOrExited = false, isSelected = false)
    val BoardedOrExited =
      StationVisit(isVisited = true, isBoardedOrExited = true, isSelected = false)

    fun of(st: SubwayStation, stats: SubwayStatsSnapshot, selectedStationId: String?) =
      StationVisit(
        isVisited = st.id in stats.visitedStationIdsStoppedAt,
        isBoardedOrExited = st.id in stats.visitedStationIdsBoardedExited,
        isSelected = st.id == selectedStationId,
      )

    /** One visit per station of [geometry], in its order, worked out when the rides change. */
    fun all(
      geometry: PreProjectedMapGeometry,
      stats: SubwayStatsSnapshot,
      selectedStationId: String?,
    ): List<StationVisit> = geometry.stations.map { of(it.station, stats, selectedStationId) }
  }
}
