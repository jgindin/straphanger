package com.straphanger.app.ui.map

import com.straphanger.app.testutil.BundledNetwork
import kotlin.test.assertTrue
import org.junit.Test

/** On the real network, no corridor's strands swap sides from one segment to the next. */
class StrandOrderBundledTest {
  @Test
  fun noSegmentOfTheBundledNetworkFlipsWhereItsCorridorContinues() {
    val checked = assertNoFlips(projectGeometry(BundledNetwork.data).segments)
    // Shared corridors (8 Av and 6 Av, Queens Blvd, Eastern Pkwy...) give many pairs to check.
    assertTrue(checked > 50, "only $checked pairs")
  }
}
