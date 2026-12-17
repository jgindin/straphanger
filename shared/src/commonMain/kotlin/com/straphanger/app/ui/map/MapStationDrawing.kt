package com.straphanger.app.ui.map

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.straphanger.app.ui.theme.MapPalette

/** Below this zoom only transfer hubs and visited stations are drawn. */
internal const val STATION_DETAIL_ZOOM = 2f

private const val STATION_CULL_MARGIN_PX = 20f

/** Transfer bars, as fractions of the strand width: half the bar's width, and its outline. */
internal const val BAR_HALF_WIDTH = 0.55f
internal const val BAR_OUTLINE = 0.25f
private const val PILL_HALF_WIDTH = 0.75f

/** Stops closer than this many hub radii on screen are drawn as one pill instead of dots. */
private const val PILL_SPAN = 2f

/**
 * True when [station] is drawn at [zoom]: on the filtered route if there is a filter, and below
 * [STATION_DETAIL_ZOOM] only when it is a transfer hub or was visited.
 */
internal fun isStationShown(
  ps: ProjectedStation,
  visit: StationVisit,
  zoom: Float,
  selectedRoute: String?,
): Boolean {
  val filtered = selectedRoute != null && selectedRoute !in ps.station.daytimeRoutes
  val notable = ps.isHub || visit.isVisited || visit.isSelected
  return !filtered && (zoom >= STATION_DETAIL_ZOOM || notable)
}

private fun MapViewport.shows(ps: ProjectedStation, layers: MapLayers): Boolean =
  isStationShown(ps, layers.visits[ps.index], zoom, layers.selectedRoute)

/**
 * Transfer bars under the dots, then the dots; a complex whose stops sit close together on screen
 * is drawn as one outlined pill over its dots instead, with only its visited stops shown on it.
 */
internal fun DrawScope.drawStations(
  geometry: PreProjectedMapGeometry,
  viewport: MapViewport,
  layers: MapLayers,
) {
  val width = strandWidthPx(density, viewport.zoom)
  val stations = geometry.stations
  for (group in geometry.transfers) {
    if (!isPill(group, geometry, viewport, layers, width))
      drawBars(group, geometry, viewport, layers, width)
  }
  for (ps in stations) {
    val center = viewport.toScreen(ps.normX, ps.normY)
    if (!viewport.shows(ps, layers) || viewport.isPointOffscreen(center, STATION_CULL_MARGIN_PX)) {
      continue
    }
    layers.visits[ps.index].draw(this, ps.isHub, center, width, layers.palette)
  }
  for (group in geometry.transfers) {
    if (isPill(group, geometry, viewport, layers, width))
      drawPill(group, geometry, viewport, layers, width)
  }
}

/**
 * The first and last stops of [group] that are shown, packed as (first shl 16) or last; -1 if fewer
 * than two.
 */
private fun shownEnds(
  group: IntArray,
  geometry: PreProjectedMapGeometry,
  viewport: MapViewport,
  layers: MapLayers,
): Int {
  var first = -1
  var last = -1
  for (i in group) {
    if (!viewport.shows(geometry.stations[i], layers)) continue
    if (first < 0) first = i
    last = i
  }
  return if (first < 0 || first == last) -1 else (first shl Short.SIZE_BITS) or last
}

private fun isPill(
  group: IntArray,
  geometry: PreProjectedMapGeometry,
  viewport: MapViewport,
  layers: MapLayers,
  width: Float,
): Boolean {
  val ends = shownEnds(group, geometry, viewport, layers)
  if (ends < 0) return false
  val a = geometry.stations[ends ushr Short.SIZE_BITS]
  val b = geometry.stations[ends and SHORT_MASK]
  val span =
    (viewport.toScreen(a.normX, a.normY) - viewport.toScreen(b.normX, b.normY)).getDistance()
  return span < PILL_SPAN * PILL_HALF_WIDTH * width
}

private const val SHORT_MASK = 0xFFFF

/** Rounded bars joining the shown stops of [group] in turn, outline first. */
private fun DrawScope.drawBars(
  group: IntArray,
  geometry: PreProjectedMapGeometry,
  viewport: MapViewport,
  layers: MapLayers,
  width: Float,
) {
  val half = BAR_HALF_WIDTH * width
  val outline = BAR_OUTLINE * width
  for (pass in 0..1) {
    val color = if (pass == 0) layers.palette.visitedOutline else layers.palette.transferBar
    val stroke = if (pass == 0) 2 * (half + outline) else 2 * half
    var previous = Offset.Unspecified
    for (i in group) {
      val ps = geometry.stations[i]
      if (!viewport.shows(ps, layers)) continue
      val point = viewport.toScreen(ps.normX, ps.normY)
      if (previous.isSpecified) {
        drawLine(color, previous, point, strokeWidth = stroke, cap = StrokeCap.Round)
      }
      previous = point
    }
  }
}

/** One outlined pill around the shown stops of [group], then its visited stops on top. */
private fun DrawScope.drawPill(
  group: IntArray,
  geometry: PreProjectedMapGeometry,
  viewport: MapViewport,
  layers: MapLayers,
  width: Float,
) {
  val ends = shownEnds(group, geometry, viewport, layers)
  val a = geometry.stations[ends ushr Short.SIZE_BITS]
  val b = geometry.stations[ends and SHORT_MASK]
  drawTransferBar(
    viewport.toScreen(a.normX, a.normY),
    viewport.toScreen(b.normX, b.normY),
    PILL_HALF_WIDTH * width,
    BAR_OUTLINE * width,
    layers.palette,
  )
  for (i in group) {
    val ps = geometry.stations[i]
    val visit = layers.visits[i]
    if (viewport.shows(ps, layers) && (visit.isVisited || visit.isSelected)) {
      visit.draw(this, true, viewport.toScreen(ps.normX, ps.normY), width, layers.palette)
    }
  }
}

/**
 * The MTA's transfer connector: a rounded bar from [a] to [b], [half] wide each side of its centre
 * line, outlined [outline] wide.
 */
internal fun DrawScope.drawTransferBar(
  a: Offset,
  b: Offset,
  half: Float,
  outline: Float,
  palette: MapPalette,
) {
  drawLine(palette.visitedOutline, a, b, strokeWidth = 2 * (half + outline), cap = StrokeCap.Round)
  drawLine(palette.transferBar, a, b, strokeWidth = 2 * half, cap = StrokeCap.Round)
}
