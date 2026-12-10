package com.straphanger.app.data.commute

import com.straphanger.app.data.gtfs.NycSubwayNetworkCatalog
import com.straphanger.app.data.gtfs.SubwayNetworkData

private const val METERS_PER_MILE = 1609.344

/** How far a rider is from walking into a station complex, in [meters]. */
data class NearbyComplex(val complex: StationComplex, val meters: Double)

/**
 * The [complexes] within [maxMeters] of ([lat], [lng]), nearest first, at most [limit] of them. A
 * complex's distance is the straight-line (haversine) distance to the nearest of its stations in
 * [network].
 */
fun nearbyComplexes(
  complexes: List<StationComplex>,
  network: SubwayNetworkData,
  lat: Double,
  lng: Double,
  maxMeters: Double = 400.0,
  limit: Int = 2,
): List<NearbyComplex> {
  val stations = network.stations.associateBy { it.id }
  return complexes
    .mapNotNull { complex ->
      complex.stationIds
        .mapNotNull { stations[it] }
        .minOfOrNull {
          NycSubwayNetworkCatalog.haversineMiles(lat, lng, it.lat, it.lng) * METERS_PER_MILE
        }
        ?.let { NearbyComplex(complex, it) }
    }
    .filter { it.meters <= maxMeters }
    .sortedBy { it.meters }
    .take(limit)
}
