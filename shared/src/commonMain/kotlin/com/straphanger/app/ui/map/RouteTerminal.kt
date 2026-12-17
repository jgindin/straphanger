package com.straphanger.app.ui.map

import com.straphanger.app.data.gtfs.SubwayNetworkData
import com.straphanger.app.data.gtfs.SubwayStation
import com.straphanger.app.ui.theme.MtaColors

/** A station where [routes] end, marked with their bullets when the map is zoomed in. */
internal data class RouteTerminal(val station: ProjectedStation, val routes: List<String>)

/**
 * The terminals of each route: the stations at the end of only one of the route's segments. Express
 * variants (6X, 7X, FX) share their line's bullet and are left out.
 */
internal fun routeTerminals(
  network: SubwayNetworkData,
  stations: Map<String, ProjectedStation>,
): List<RouteTerminal> {
  val degree = HashMap<Pair<String, String>, Int>()
  for (seg in network.segments) {
    for (route in seg.routes) {
      if (route.endsWith("X")) continue
      for (end in listOf(seg.fromStationId, seg.toStationId)) {
        val key = route to end
        degree[key] = (degree[key] ?: 0) + 1
      }
    }
  }
  return degree.entries
    .filter { it.value == 1 }
    .groupBy({ it.key.second }, { it.key.first })
    .mapNotNull { (stationId, routes) ->
      stations[stationId]?.let { RouteTerminal(it, routes.sorted()) }
    }
}

/**
 * The stops of each station complex that has more than one, as indices into [stations] ordered
 * along the complex's longer side, so a transfer bar can join them in turn.
 */
internal fun transferGroups(stations: List<ProjectedStation>): List<IntArray> =
  stations
    .groupBy { it.station.complexId }
    .values
    .filter { it.size > 1 }
    .map { group ->
      val spanX = group.maxOf { it.normX } - group.minOf { it.normX }
      val spanY = group.maxOf { it.normY } - group.minOf { it.normY }
      val ordered = if (spanX >= spanY) group.sortedBy { it.normX } else group.sortedBy { it.normY }
      ordered.map { it.index }.toIntArray()
    }

/**
 * Whether each station is a real transfer: a complex with more than one stop, or a junction (track
 * to three or more neighbouring stations) where lines of two or more trunk colours meet. A stop
 * shared by lines of different colours running on the same track (the 2 and 5 in the Bronx) is not.
 */
internal fun transferHubs(
  stations: List<SubwayStation>,
  segments: List<ProjectedSegment>,
): BooleanArray {
  val neighbours = HashMap<String, MutableSet<String>>()
  for (seg in segments) {
    neighbours.getOrPut(seg.fromStationId) { HashSet() } += seg.toStationId
    neighbours.getOrPut(seg.toStationId) { HashSet() } += seg.fromStationId
  }
  val stopsPerComplex = stations.groupingBy { it.complexId }.eachCount()
  return BooleanArray(stations.size) { i ->
    val st = stations[i]
    val colours = st.daytimeRoutes.map { MtaColors.routeColor(it) }.toSet()
    (stopsPerComplex[st.complexId] ?: 1) > 1 ||
      (colours.size >= 2 && (neighbours[st.id]?.size ?: 0) >= JUNCTION_NEIGHBOURS)
  }
}

private const val JUNCTION_NEIGHBOURS = 3
