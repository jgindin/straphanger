package com.straphanger.app.ui.map

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.straphanger.app.ui.theme.MtaColors

/**
 * One coloured line drawn along a segment. Routes of the same trunk colour (A, C and E) share a
 * strand, as on the MTA map. [slot] is the strand's offset from the track's centre in strand
 * pitches (strand width plus gap): -0.5 and 0.5 for two strands, -1, 0 and 1 for three.
 */
internal data class TrackStrand(val color: Color, val routes: Set<String>, val slot: Float)

/**
 * The trunk colours in a fixed, global order, so the strands of a corridor keep their order from
 * segment to segment: 8 Av blue, 6 Av orange, Crosstown green, 14 St grey, Nassau brown, Broadway
 * yellow, 7 Av red, Lexington green, Flushing purple, then the shuttles.
 */
private val TRUNK_ORDER: List<Int> =
  listOf("A", "B", "G", "L", "J", "N", "1", "4", "7", "GS").map {
    MtaColors.routeColor(it).toArgb()
  }

private fun trunkRank(color: Color): Int =
  TRUNK_ORDER.indexOf(color.toArgb()).let { if (it < 0) TRUNK_ORDER.size else it }

/**
 * The strands of a segment carrying [routes]: one per distinct trunk colour, in the global order,
 * centred on the track.
 */
internal fun trackStrands(routes: List<String>): List<TrackStrand> {
  val byColor =
    routes
      .groupBy { MtaColors.routeColor(it) }
      .entries
      .sortedWith(compareBy({ trunkRank(it.key) }, { it.key.toArgb() }))
  val slots = strandSlots(byColor.size)
  return byColor.mapIndexed { i, (color, rs) -> TrackStrand(color, rs.toSet(), slots[i]) }
}

/** [count] offsets symmetric about 0, one pitch apart. */
internal fun strandSlots(count: Int): List<Float> = List(count) { it - (count - 1) / 2f }
