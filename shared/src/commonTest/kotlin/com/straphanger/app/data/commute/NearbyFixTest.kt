package com.straphanger.app.data.commute

import com.straphanger.app.data.gtfs.GeoPoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NearbyFixTest {
  private val current = GeoPoint(40.7413, -74.0021)
  private val last = GeoPoint(40.7347, -73.9907)
  private val now = 50_000_000L

  @Test
  fun aCurrentFixWinsOverTheLastOne() {
    assertEquals(current, pickFix(current, last, now, now))
    assertEquals(current, pickFix(current, null, 0, now))
  }

  @Test
  fun theLastFixStandsInUpToTenMinutesOld() {
    assertEquals(last, pickFix(null, last, now - MAX_LAST_FIX_AGE_MS, now))
    assertEquals(last, pickFix(null, last, now - 60_000, now))
  }

  @Test
  fun anOlderLastFixOrNoneGivesNothing() {
    assertNull(pickFix(null, last, now - MAX_LAST_FIX_AGE_MS - 1, now))
    assertNull(pickFix(null, null, now, now))
  }
}
