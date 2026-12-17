package com.straphanger.app.ui.map

import kotlin.math.hypot

private const val MIN_SEGMENT = 1e-6f

/** Segments that share at least this many trunk colours must keep their strands in one order. */
private const val SHARED_COLOURS = 2

/**
 * The reference axis for a segment with no neighbour to follow: roughly up Manhattan
 * (north-north-east on screen, y down).
 */
private const val SEED_AXIS_X = 1f
private const val SEED_AXIS_Y = -2f

/**
 * The unit left normal of [seg] as stored (start to end), in projected units; zero if too short.
 */
internal fun baseNormal(seg: ProjectedSegment): Pair<Float, Float> {
  val dx = seg.endX - seg.startX
  val dy = seg.endY - seg.startY
  val length = hypot(dx, dy)
  return if (length < MIN_SEGMENT) 0f to 0f else -dy / length to dx / length
}

/** +1 when [stationId] is where [seg] ends, -1 when it starts there: the way a rider passes it. */
internal fun travelSign(seg: ProjectedSegment, stationId: String): Int =
  if (seg.toStationId == stationId) 1 else -1

/**
 * True when a rider can go from [a] through [stationId] on into [b] without turning back, which is
 * when the two directions of travel point the same way.
 */
internal fun continuesThrough(
  a: ProjectedSegment,
  b: ProjectedSegment,
  stationId: String,
): Boolean {
  val inSign = travelSign(a, stationId)
  val outSign = -travelSign(b, stationId)
  val dot =
    (a.endX - a.startX) * inSign * (b.endX - b.startX) * outSign +
      (a.endY - a.startY) * inSign * (b.endY - b.startY) * outSign
  return dot > 0f
}

/** True when [a] and [b] share enough trunk colours for their strand order to matter. */
internal fun sharesTrunks(a: ProjectedSegment, b: ProjectedSegment): Boolean =
  a.strands.count { sa -> b.strands.any { it.color == sa.color } } >= SHARED_COLOURS

/**
 * For each segment, +1 or -1: which way its [baseNormal] is turned so strand order stays
 * continuous. Seeds (the segments with the most strands first) face the reference axis; from each
 * seed the sign spreads through stations to the segments that continue it and share two or more
 * trunk colours, so that the side a strand is on, seen by a rider travelling through, never
 * changes. A loop that disagrees with itself keeps the sign it reached first.
 */
internal fun orderSigns(segments: List<ProjectedSegment>): IntArray {
  val signs = IntArray(segments.size)
  val atStation = segmentsAtStations(segments)
  for (seed in segments.indices.sortedByDescending { segments[it].strands.size }) {
    if (signs[seed] != 0) continue
    signs[seed] = seedSign(segments[seed])
    val queue = ArrayDeque(listOf(seed))
    while (queue.isNotEmpty()) {
      val i = queue.removeFirst()
      for ((j, flip) in continuations(segments, atStation, i)) {
        if (signs[j] == 0) {
          signs[j] = signs[i] * flip
          queue.addLast(j)
        }
      }
    }
  }
  return signs
}

/** The indices of the segments that start or end at each station. */
internal fun segmentsAtStations(segments: List<ProjectedSegment>): Map<String, List<Int>> {
  val atStation = HashMap<String, MutableList<Int>>()
  segments.forEachIndexed { i, seg ->
    atStation.getOrPut(seg.fromStationId) { ArrayList() } += i
    atStation.getOrPut(seg.toStationId) { ArrayList() } += i
  }
  return atStation
}

/**
 * The segments that continue segment [i] through either of its stations and share two or more trunk
 * colours with it, each with the factor its sign must have relative to [i]'s: the strands' side, as
 * seen by a rider travelling through, has to match.
 */
internal fun continuations(
  segments: List<ProjectedSegment>,
  atStation: Map<String, List<Int>>,
  i: Int,
): List<Pair<Int, Int>> {
  val a = segments[i]
  return listOf(a.fromStationId, a.toStationId).flatMap { station ->
    atStation[station]
      .orEmpty()
      .filter { j ->
        j != i && sharesTrunks(a, segments[j]) && continuesThrough(a, segments[j], station)
      }
      .map { j -> j to travelSign(a, station) * -travelSign(segments[j], station) }
  }
}

private fun seedSign(seg: ProjectedSegment): Int {
  val dx = seg.endX - seg.startX
  val dy = seg.endY - seg.startY
  return if (dx * SEED_AXIS_X + dy * SEED_AXIS_Y >= 0) 1 else -1
}
