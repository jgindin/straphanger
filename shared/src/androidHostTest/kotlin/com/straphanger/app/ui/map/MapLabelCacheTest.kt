package com.straphanger.app.ui.map

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.straphanger.app.testutil.BundledNetwork
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Station names are measured once, and big hubs outrank plain stops for label space. */
@RunWith(AndroidJUnit4::class)
class MapLabelCacheTest {
  private val measurer =
    TextMeasurer(
      createFontFamilyResolver(ApplicationProvider.getApplicationContext()),
      Density(1f),
      LayoutDirection.Ltr,
    )
  private var measured = 0
  private val geometry = projectGeometry(BundledNetwork.data)
  private val cache =
    MapLabelCache(geometry.stations.size) { text, style ->
      measured++
      measurer.measure(text, style)
    }

  private fun station(name: String, line: String) =
    geometry.stations.first { it.station.name == name && line in it.station.daytimeRoutes }

  @Test
  fun eachTextIsMeasuredOnlyOnce() {
    val first = cache.name(3, "Times Sq-42 St")
    repeat(5) { assertSame(first, cache.name(3, "Times Sq-42 St")) }
    cache.bullet("A")
    cache.bullet("A")
    assertEquals(2, measured)
    assertSame(cache.halo(2f), cache.halo(2f))
  }

  @Test
  fun aBigHubOutranksAPlainStop() {
    val plain = StationVisit.Plain
    val timesSq = station("Times Sq-42 St", "1")
    val seventySecond = station("72 St", "1")
    fun candidate(ps: ProjectedStation) =
      nameCandidate(
        ps,
        Offset.Zero,
        4f,
        labelPriority(ps.isHub, plain, geometry.complexRouteCounts[ps.index]),
        cache,
        1f,
      )

    val hub = candidate(timesSq)
    val stop = candidate(seventySecond)

    assertTrue(hub.priority > stop.priority, "${hub.priority} vs ${stop.priority}")
    assertEquals(4, hub.spots.size)
    // A station you passed through still beats a hub you never visited.
    val visited = labelPriority(seventySecond.isHub, StationVisit.Visited, 3)
    assertTrue(visited > hub.priority)
  }
}
