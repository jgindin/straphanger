package com.straphanger.app.ui.map

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import com.straphanger.app.ui.theme.MapBulletStyle
import com.straphanger.app.ui.theme.MapPalette
import com.straphanger.app.ui.theme.MapStationNameStyle
import com.straphanger.app.ui.theme.MtaColors
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/** From this zoom transfer hubs and visited stations are named; from [ALL_NAMES_ZOOM], all. */
internal const val NOTABLE_NAMES_ZOOM = 1.5f
internal const val ALL_NAMES_ZOOM = 2.5f

/** Terminal bullets need more room than names, so they appear only zoomed in further. */
internal const val TERMINAL_BULLET_ZOOM = 2f

/** Labels are placed again only when the zoom moves by this factor, and once it settles. */
private const val PLACEMENT_STEP = 1.05f

private const val LABEL_GAP_DP = 3f
private const val HALO_DP = 2.5f
private const val BULLET_RADIUS_DP = 6.5f
private const val BULLET_GAP_DP = 1.5f
private const val GRID_CELL_PX = 64f
private const val CELL_MASK = 0xFFFFFFFFL

/**
 * Label priorities: the selected station, then bullets, then by visit and by the lines it serves.
 */
private const val SELECTED_PRIORITY = 10_000
private const val BULLET_PRIORITY = 5_000
private const val VISITED_PRIORITY = 200
private const val BOARDED_PRIORITY = 100
private const val HUB_PRIORITY = 50
private const val PER_LINE_PRIORITY = 10

/** [zoom] rounded to a step of [PLACEMENT_STEP], so small zoom changes reuse the placement. */
internal fun placementZoom(zoom: Float): Float {
  val steps = (ln(zoom) / ln(PLACEMENT_STEP)).roundToInt()
  return PLACEMENT_STEP.pow(steps)
}

/**
 * Measures each text once and keeps it: station names in an array by station index, bullets by
 * label. The halo stroke is made once per density.
 */
internal class MapLabelCache(
  stationCount: Int,
  private val measure: (String, TextStyle) -> TextLayoutResult,
) {
  private val names = arrayOfNulls<TextLayoutResult>(stationCount)
  private val bullets = HashMap<String, TextLayoutResult>()
  private var halo = Stroke(0f)

  fun name(index: Int, text: String): TextLayoutResult =
    names[index] ?: measure(text, MapStationNameStyle).also { names[index] = it }

  fun bullet(label: String): TextLayoutResult =
    bullets.getOrPut(label) { measure(label, MapBulletStyle) }

  fun halo(density: Float): Stroke {
    val width = HALO_DP * density
    if (halo.width != width) halo = Stroke(width = width, join = StrokeJoin.Round)
    return halo
  }
}

/**
 * Something drawn over the map that must not overlap another: a name or a row of bullets, anchored
 * at ([normX], [normY]). [spots] are where it may go, in placement pixels, best first. Of the
 * candidates sharing a [key] (the stops of one complex with one name) only the first placed is
 * kept.
 */
internal class LabelCandidate(
  val normX: Float,
  val normY: Float,
  val spots: List<Rect>,
  val priority: Int,
  val key: Any? = null,
  /** The station complex the label belongs to: its own stops' dots do not block it. */
  val owner: Any? = null,
  val draw: DrawScope.(topLeft: Offset, palette: MapPalette) -> Unit = { _, _ -> },
)

/**
 * A station dot labels must keep off, unless the label matters more than the station or names the
 * dot's own complex ([owner]).
 */
internal class LabelObstacle(val bounds: Rect, val priority: Int, val owner: Any? = null)

/** A placed label: [candidate] in [spot]. */
internal class PlacedLabel(val candidate: LabelCandidate, val spot: Rect)

/**
 * The labels of one zoom, worked out once: each is drawn at its anchor's screen position plus
 * [offsets] (in pixels), so panning only moves them and a pinch only spreads them.
 */
internal class LabelPlacement(val labels: List<LabelCandidate>, val offsets: List<Rect>)

/**
 * The greedy pass: candidates by priority (ties keep their order). Each takes the first of its
 * spots that overlaps no label already placed and no station dot of equal or higher priority, and
 * is skipped when its [LabelCandidate.key] is already placed.
 */
internal fun placeLabels(
  candidates: List<LabelCandidate>,
  dots: List<LabelObstacle>,
): List<PlacedLabel> {
  val taken = RectGrid()
  val sortedDots = dots.sortedByDescending { it.priority }
  var nextDot = 0
  val keys = HashSet<Any?>()
  val placed = ArrayList<PlacedLabel>()
  for (c in candidates.sortedByDescending { it.priority }) {
    while (nextDot < sortedDots.size && sortedDots[nextDot].priority >= c.priority) {
      val dot = sortedDots[nextDot++]
      taken.add(dot.bounds, dot.owner)
    }
    val spot = if (c.key in keys) null else c.spots.firstOrNull { !taken.overlapsAny(it, c.owner) }
    if (spot != null) {
      taken.add(spot)
      c.key?.let(keys::add)
      placed += PlacedLabel(c, spot)
    }
  }
  return placed
}

/**
 * Rectangles bucketed by cell, so an overlap test only looks at its neighbours; each may have an
 * owner whose own labels it does not block.
 */
private class RectGrid {
  private class Entry(val rect: Rect, val owner: Any?)

  private val cells = HashMap<Long, MutableList<Entry>>()

  private inline fun forEachCell(rect: Rect, action: (Long) -> Unit) {
    val left = floor(rect.left / GRID_CELL_PX).toInt()
    val right = floor(rect.right / GRID_CELL_PX).toInt()
    val top = floor(rect.top / GRID_CELL_PX).toInt()
    val bottom = floor(rect.bottom / GRID_CELL_PX).toInt()
    for (x in left..right) {
      for (y in top..bottom) action((x.toLong() shl Int.SIZE_BITS) or (y.toLong() and CELL_MASK))
    }
  }

  fun add(rect: Rect, owner: Any? = null) {
    val entry = Entry(rect, owner)
    forEachCell(rect) { cells.getOrPut(it) { ArrayList() } += entry }
  }

  fun overlapsAny(rect: Rect, owner: Any?): Boolean {
    forEachCell(rect) { key ->
      val hit = cells[key]?.any { it.rect.overlaps(rect) && (owner == null || it.owner != owner) }
      if (hit == true) return true
    }
    return false
  }
}

/**
 * How much a station's name matters: the selected station most, then stations you have been
 * through, then by how many lines stop in its complex, so Times Sq beats 72 St.
 */
internal fun labelPriority(isHub: Boolean, visit: StationVisit, complexLines: Int): Int =
  if (visit.isSelected) SELECTED_PRIORITY
  else
    (if (visit.isVisited) VISITED_PRIORITY else 0) +
      (if (visit.isBoardedOrExited) BOARDED_PRIORITY else 0) +
      (if (isHub) HUB_PRIORITY else 0) +
      complexLines * PER_LINE_PRIORITY

/**
 * Places the names and bullets for [zoom] (a [placementZoom]) on a canvas whose unit square spans
 * [unit] pixels at zoom 1. Positions are in placement pixels: the projection at [zoom] with no pan.
 */
internal fun placeMapLabels(
  geometry: PreProjectedMapGeometry,
  layers: MapLayers,
  cache: MapLabelCache,
  unit: Float,
  zoom: Float,
  density: Float,
): LabelPlacement {
  val scale = unit * zoom
  val width = strandWidthPx(density, zoom)
  val gap = LABEL_GAP_DP * density
  val dots = ArrayList<LabelObstacle>()
  val candidates = ArrayList<LabelCandidate>()
  for (ps in geometry.stations) {
    val visit = layers.visits[ps.index]
    if (!isStationShown(ps, visit, zoom, layers.selectedRoute)) continue
    val center = Offset(ps.normX * scale, ps.normY * scale)
    val radius = visit.radius(ps.isHub, width)
    val priority = labelPriority(ps.isHub, visit, geometry.complexRouteCounts[ps.index])
    dots += LabelObstacle(Rect(center, radius + gap / 2), priority, ps.station.complexId)
    val notable = ps.isHub || visit.isVisited || visit.isSelected
    if (zoom >= ALL_NAMES_ZOOM || (zoom >= NOTABLE_NAMES_ZOOM && notable)) {
      candidates += nameCandidate(ps, center, radius + gap, priority, cache, density)
    }
  }
  if (zoom >= TERMINAL_BULLET_ZOOM) {
    geometry.terminals.mapNotNullTo(candidates) {
      bulletCandidate(it, layers, scale, width, density, cache)
    }
  }
  val placed = placeLabels(candidates, dots)
  return LabelPlacement(
    labels = placed.map { it.candidate },
    offsets =
      placed.map { it.spot.translate(-it.candidate.normX * scale, -it.candidate.normY * scale) },
  )
}

/**
 * The name of [ps] in four spots around its dot ([offset] from [center]): right, left, above and
 * below.
 */
internal fun nameCandidate(
  ps: ProjectedStation,
  center: Offset,
  offset: Float,
  priority: Int,
  cache: MapLabelCache,
  density: Float,
): LabelCandidate {
  val layout = cache.name(ps.index, ps.station.name)
  val w = layout.size.width.toFloat()
  val h = layout.size.height.toFloat()
  val spots =
    listOf(
      Rect(center.x + offset, center.y - h / 2, center.x + offset + w, center.y + h / 2),
      Rect(center.x - offset - w, center.y - h / 2, center.x - offset, center.y + h / 2),
      Rect(center.x - w / 2, center.y - offset - h, center.x + w / 2, center.y - offset),
      Rect(center.x - w / 2, center.y + offset, center.x + w / 2, center.y + offset + h),
    )
  val halo = cache.halo(density)
  return LabelCandidate(
    ps.normX,
    ps.normY,
    spots,
    priority,
    ps.station.complexId to ps.station.name,
    ps.station.complexId,
  ) { topLeft, palette ->
    drawText(layout, color = palette.labelHalo, topLeft = topLeft, drawStyle = halo)
    // Fill is given explicitly: the layout keeps the last style it was drawn with.
    drawText(layout, color = palette.labelText, topLeft = topLeft, drawStyle = Fill)
  }
}

/** A row of route bullets above (or else below) a terminal; with a filter, only that route's. */
private fun bulletCandidate(
  terminal: RouteTerminal,
  layers: MapLayers,
  scale: Float,
  width: Float,
  density: Float,
  cache: MapLabelCache,
): LabelCandidate? {
  val ps = terminal.station
  val visit = layers.visits[ps.index]
  val routes = terminal.routes.filter { layers.selectedRoute == null || it == layers.selectedRoute }
  if (routes.isEmpty() || !isStationShown(ps, visit, TERMINAL_BULLET_ZOOM, layers.selectedRoute)) {
    return null
  }
  val radius = BULLET_RADIUS_DP * density
  val gap = BULLET_GAP_DP * density
  val rowWidth = routes.size * 2 * radius + (routes.size - 1) * gap
  val cx = ps.normX * scale
  val cy = ps.normY * scale
  val clear = visit.radius(ps.isHub, width) + gap
  val above = Rect(cx - rowWidth / 2, cy - clear - 2 * radius, cx + rowWidth / 2, cy - clear)
  val below = Rect(cx - rowWidth / 2, cy + clear, cx + rowWidth / 2, cy + clear + 2 * radius)
  return LabelCandidate(
    ps.normX,
    ps.normY,
    listOf(above, below),
    BULLET_PRIORITY,
    "bullets" to ps.index,
    ps.station.complexId,
  ) { topLeft, _ ->
    drawBulletRow(routes, topLeft, radius, gap, cache)
  }
}

/** Route bullets in the look of [com.straphanger.app.ui.theme.MtaRouteBullet], on the canvas. */
private fun DrawScope.drawBulletRow(
  routes: List<String>,
  topLeft: Offset,
  radius: Float,
  gap: Float,
  cache: MapLabelCache,
) {
  routes.forEachIndexed { i, route ->
    val center = Offset(topLeft.x + radius + i * (2 * radius + gap), topLeft.y + radius)
    drawCircle(MtaColors.routeColor(route), radius = radius, center = center)
    val text = cache.bullet(MtaColors.routeLabel(route))
    drawText(
      text,
      color = MtaColors.routeTextColor(route),
      topLeft = center - Offset(text.size.width / 2f, text.size.height / 2f),
      drawStyle = Fill,
    )
  }
}

/**
 * Draws the placed labels at the current pan and zoom; only culls, leaving out those not wholly on
 * the canvas (rather than clipping them at its edge) or under one of the [controls].
 */
internal fun DrawScope.drawLabels(
  placement: LabelPlacement,
  viewport: MapViewport,
  palette: MapPalette,
  controls: List<Rect>,
) {
  for (i in placement.labels.indices) {
    val label = placement.labels[i]
    val offset = placement.offsets[i]
    val anchor = viewport.toScreen(label.normX, label.normY)
    val left = anchor.x + offset.left
    val top = anchor.y + offset.top
    val right = anchor.x + offset.right
    val bottom = anchor.y + offset.bottom
    val offCanvas = left < 0 || top < 0 || right > size.width || bottom > size.height
    val covered = controls.any {
      left < it.right && right > it.left && top < it.bottom && bottom > it.top
    }
    if (!offCanvas && !covered) label.draw(this, Offset(left, top), palette)
  }
}
