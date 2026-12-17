package com.straphanger.app.ui.map

import com.straphanger.app.testutil.BundledNetwork
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test

/** On the real network, only real transfers count as hubs, not every stop two lines share. */
class TransferHubsBundledTest {
  private val stations = projectGeometry(BundledNetwork.data).stations

  private fun isHub(name: String): Boolean {
    val stops = stations.filter { it.station.name == name }
    assertTrue(stops.isNotEmpty(), "no station named $name")
    return stops.any { it.isHub }
  }

  @Test
  fun realTransfersAreHubsAndSharedStopsAreNot() {
    assertFalse(isHub("Nereid Av"), "the 2 and 5 share the track at Nereid Av")
    assertTrue(isHub("Times Sq-42 St"))
    assertTrue(isHub("Atlantic Av-Barclays Ctr"))
    assertTrue(isHub("14 St-Union Sq"))
    val hubs = stations.count { it.isHub }
    assertTrue(hubs < stations.size / 4, "$hubs of ${stations.size} stations are hubs")
  }
}
