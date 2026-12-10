package com.straphanger.app.data.commute

import com.straphanger.app.testutil.TestNetwork
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NearbyComplexTest {
  private val network = TestNetwork.data
  private val complexes = stationComplexes(network)

  private fun near(lat: Double, lng: Double, maxMeters: Double = 400.0, limit: Int = 2) =
    nearbyComplexes(complexes, network, lat, lng, maxMeters, limit)

  @Test
  fun aCornerOutside14StAnd8AvFindsThatComplexFirst() {
    // The northwest corner of 14 St and 8 Av, about 60 m from the A/C platform.
    val found = near(40.7413, -74.0021)

    assertEquals("618", found.first().complex.complexId)
    assertEquals("14 St / 8 Av", found.first().complex.name)
    assertTrue(found.first().meters < 100.0, "${found.first().meters}")
  }

  @Test
  fun stationsFurtherAwayComeAfterTheNearestAndOnlyUpToTheLimit() {
    val found = near(40.7413, -74.0021, maxMeters = 1_000.0)

    assertEquals(listOf("618", "165"), found.map { it.complex.complexId })
    assertTrue(found[0].meters < found[1].meters)
    assertEquals(1, near(40.7413, -74.0021, maxMeters = 1_000.0, limit = 1).size)
  }

  @Test
  fun aComplexIsAsNearAsItsNearestPlatform() {
    // 14 St-Union Sq is the L platform (L03) and the Lexington platform (635); stand on the latter.
    val found = near(40.734673, -73.989951)

    assertEquals("602", found.first().complex.complexId)
    assertTrue(found.first().meters < 1.0, "${found.first().meters}")
  }

  @Test
  fun theAtlanticAndNewJerseyHaveNoStationsNearby() {
    assertEquals(emptyList(), near(40.5, -73.5))
    // Hoboken Terminal, across the Hudson.
    assertEquals(emptyList(), near(40.7350, -74.0275))
  }
}
