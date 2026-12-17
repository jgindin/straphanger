package com.straphanger.app.ui.map

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.straphanger.app.domain.stats.SubwayStatsSnapshot
import com.straphanger.app.ui.MapColorMode
import com.straphanger.app.ui.theme.MapPalette

private const val GRID_STEP_PX = 120f
private const val HIGHWAY_WIDTH = 1.3f
private const val ARTERIAL_WIDTH = 0.7f

/** Road widths, track widths and station radii grow with zoom within this range. */
internal val TRACK_ZOOM_SCALE = 0.9f..1.8f

/**
 * What the map shows: the ride statistics, the route filter, the selected station, the palette
 * (light or dark) and, per station in the geometry's order, how it was visited.
 */
internal class MapLayers(
  val stats: SubwayStatsSnapshot,
  val colorMode: MapColorMode,
  val selectedRoute: String?,
  val selectedStationId: String?,
  val palette: MapPalette,
  val visits: List<StationVisit>,
)

/**
 * Draws the map: the basemap when there is one (otherwise a grid), the track (faded where not yet
 * ridden), transfer bars and stations, then the station names and terminal bullets of [labels]
 * (placed beforehand), leaving out any that would fall under the [controls].
 */
internal fun DrawScope.drawSubwayMap(
  geometry: PreProjectedMapGeometry,
  viewport: MapViewport,
  layers: MapLayers,
  basemap: BasemapPaths?,
  labels: LabelPlacement? = null,
  controls: List<Rect> = emptyList(),
) {
  val palette = layers.palette
  if (basemap != null) drawBasemap(basemap, viewport, palette) else drawGrid(viewport.pan, palette)
  drawTrack(geometry, viewport, layers)
  drawStations(geometry, viewport, layers)
  if (labels != null) drawLabels(labels, viewport, palette, controls)
}

/** Water, then land, parks and roads; fills scale with the canvas, road widths are pixels. */
private fun DrawScope.drawBasemap(
  basemap: BasemapPaths,
  viewport: MapViewport,
  palette: MapPalette,
) {
  drawRect(palette.water)
  withTransform(
    {
      translate(viewport.pan.x, viewport.pan.y)
      scale(viewport.scale, viewport.scale, pivot = Offset.Zero)
    },
  ) {
    drawPath(basemap.land, palette.land)
    drawPath(basemap.parks, palette.park)
  }
  val scale = viewport.zoom.coerceIn(TRACK_ZOOM_SCALE)
  drawRoads(
    basemap,
    basemap.arterials,
    viewport,
    palette.arterial,
    ARTERIAL_WIDTH * density * scale,
  )
  drawRoads(
    basemap,
    basemap.highways,
    viewport,
    palette.highway,
    HIGHWAY_WIDTH * density * scale,
  )
}

private fun DrawScope.drawRoads(
  basemap: BasemapPaths,
  roads: Path,
  viewport: MapViewport,
  color: Color,
  width: Float,
) {
  drawPath(
    basemap.roadsOnScreen(roads, viewport),
    color,
    style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round),
  )
}

/** Land with subtle grid lines that move with the pan, for when there is no basemap. */
private fun DrawScope.drawGrid(pan: Offset, palette: MapPalette) {
  drawRect(palette.land)
  val gridColor = palette.gridLine
  var gx = (pan.x % GRID_STEP_PX)
  while (gx < size.width) {
    drawLine(gridColor, start = Offset(gx, 0f), end = Offset(gx, size.height), strokeWidth = 1f)
    gx += GRID_STEP_PX
  }
  var gy = (pan.y % GRID_STEP_PX)
  while (gy < size.height) {
    drawLine(gridColor, start = Offset(0f, gy), end = Offset(size.width, gy), strokeWidth = 1f)
    gy += GRID_STEP_PX
  }
}
