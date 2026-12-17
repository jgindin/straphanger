package com.straphanger.app.ui.map

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.straphanger.app.ui.MapColorMode

private const val SEGMENT_CULL_MARGIN_PX = 50f

/** Strand width, the gap between strands and the casings, in dp. */
internal const val STRAND_WIDTH = 2.6f
internal const val STRAND_GAP = 0.6f
internal const val CASING_WIDTH = 0.6f
internal const val UNRIDDEN_CASING_WIDTH = 0.4f

/** Strands not yet ridden are a little thinner than ridden ones. */
internal const val UNRIDDEN_WIDTH = 0.8f

/** The strand width in pixels at [zoom]; station sizes are fractions of it. */
internal fun strandWidthPx(density: Float, zoom: Float): Float =
  STRAND_WIDTH * density * zoom.coerceIn(TRACK_ZOOM_SCALE)

/**
 * Draws every segment as parallel strands, one per trunk colour (one centred strand in heatmap
 * mode): the casings of the pale strands not yet ridden (paper map only), those strands faded and
 * thinner, then the casings of the ridden strands (paper map only), then the ridden strands in full
 * colour or their heatmap colour.
 */
internal fun DrawScope.drawTrack(
  geometry: PreProjectedMapGeometry,
  viewport: MapViewport,
  layers: MapLayers,
) {
  val width = strandWidthPx(density, viewport.zoom)
  val px = width / STRAND_WIDTH
  val pitch = width + STRAND_GAP * px
  val route = layers.selectedRoute
  val segments =
    if (route == null) geometry.segments else geometry.segments.filter { route in it.routes }
  val palette = layers.palette
  val unriddenWidth = width * UNRIDDEN_WIDTH
  val lineColours = layers.colorMode == MapColorMode.OFFICIAL_MTA_COLORS
  palette.unriddenCasing?.let { casing ->
    val casingWidth = unriddenWidth + 2 * UNRIDDEN_CASING_WIDTH * px
    forEachStrand(segments, viewport, layers, pitch) { strand, _, start, end, ridden ->
      if (!ridden && lineColours && palette.isPale(strand.color)) {
        drawStrand(start, end, casing, casingWidth)
      }
    }
  }
  forEachStrand(segments, viewport, layers, pitch) { strand, _, start, end, ridden ->
    if (!ridden) drawStrand(start, end, unriddenColor(strand, layers), unriddenWidth)
  }
  palette.lineCasing?.let { casing ->
    val casingWidth = width + 2 * CASING_WIDTH * px
    forEachStrand(segments, viewport, layers, pitch) { _, _, start, end, ridden ->
      if (ridden) drawStrand(start, end, casing, casingWidth)
    }
  }
  forEachStrand(segments, viewport, layers, pitch) { strand, seg, start, end, ridden ->
    if (ridden) drawStrand(start, end, riddenColor(strand, seg, layers), width)
  }
}

private fun DrawScope.drawStrand(start: Offset, end: Offset, color: Color, width: Float) {
  drawLine(color, start, end, strokeWidth = width, cap = StrokeCap.Round)
}

/**
 * Calls [draw] for each on-screen strand with its ends offset along the segment's ordered normal.
 * With a route filter only that route's strand is drawn, and in heatmap mode one strand per
 * segment; both are centred on the track.
 */
private inline fun forEachStrand(
  segments: List<ProjectedSegment>,
  viewport: MapViewport,
  layers: MapLayers,
  pitch: Float,
  draw: (TrackStrand, ProjectedSegment, Offset, Offset, Boolean) -> Unit,
) {
  val route = layers.selectedRoute
  val heatmap = layers.colorMode == MapColorMode.FREQUENCY_HEATMAP
  for (seg in segments) {
    val start = viewport.toScreen(seg.startX, seg.startY)
    val end = viewport.toScreen(seg.endX, seg.endY)
    if (viewport.isSegmentOffscreen(start, end, SEGMENT_CULL_MARGIN_PX)) continue
    val ridden = layers.stats.segmentRoutesRidden[seg.segmentId].orEmpty()
    when {
      route != null ->
        seg.strands
          .firstOrNull { route in it.routes }
          ?.let { draw(it, seg, start, end, route in ridden) }
      heatmap -> draw(seg.centreStrand, seg, start, end, seg.routes.any { it in ridden })
      else ->
        for (strand in seg.strands) {
          val shift = Offset(seg.normalX, seg.normalY) * (strand.slot * pitch)
          draw(strand, seg, start + shift, end + shift, strand.routes.any { it in ridden })
        }
    }
  }
}

private fun riddenColor(strand: TrackStrand, seg: ProjectedSegment, layers: MapLayers): Color =
  when (layers.colorMode) {
    MapColorMode.OFFICIAL_MTA_COLORS -> layers.palette.lineColor(strand.color)
    MapColorMode.FREQUENCY_HEATMAP ->
      layers.palette.heatmapColor(layers.stats.segmentRideCounts[seg.segmentId] ?: 1)
  }

/**
 * A strand nobody has ridden: its own colour faded toward the land, so the whole network stays
 * readable. The heatmap fades a neutral grey instead, because there colour means ride count.
 */
internal fun unriddenColor(strand: TrackStrand, layers: MapLayers): Color =
  when (layers.colorMode) {
    MapColorMode.OFFICIAL_MTA_COLORS -> layers.palette.faded(strand.color)
    MapColorMode.FREQUENCY_HEATMAP -> layers.palette.faded(layers.palette.heatmapUnridden)
  }
