package com.straphanger.app.ui.map

import androidx.compose.ui.geometry.Offset
import com.straphanger.app.testutil.TestNetwork
import com.straphanger.app.ui.theme.MtaColors
import kotlin.math.abs
import kotlin.math.sign
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Parallel strands on shared track, and the terminals and transfers worked out with them. */
class TrackStrandTest {
  @Test
  fun eighthAndSixthAvenueTrackGivesTwoStrandsInTheGlobalOrder() {
    val strands = trackStrands(listOf("B", "E", "D", "A", "F", "C", "M"))

    assertEquals(2, strands.size)
    assertEquals(MtaColors.routeColor("A"), strands[0].color)
    assertEquals(setOf("A", "C", "E"), strands[0].routes)
    assertEquals(MtaColors.routeColor("B"), strands[1].color)
    assertEquals(setOf("B", "D", "F", "M"), strands[1].routes)
    assertEquals(listOf(-0.5f, 0.5f), strands.map { it.slot })
    // The order does not depend on the order the routes are listed in.
    assertEquals(strands, trackStrands(listOf("M", "F", "D", "B", "C", "A", "E")))
  }

  @Test
  fun aSegmentOfOnlyTheOneGivesOneCentredStrand() {
    val strands = trackStrands(listOf("1"))

    assertEquals(1, strands.size)
    assertEquals(0f, strands.single().slot)
    assertEquals(MtaColors.routeColor("1"), strands.single().color)
  }

  @Test
  fun strandOffsetsAreSymmetricAboutTheTrack() {
    for (count in 1..5) {
      val slots = strandSlots(count)
      assertEquals(0f, slots.sum(), 1e-6f)
      for (i in slots.indices) assertEquals(-slots[i], slots[count - 1 - i], 1e-6f)
      slots.zipWithNext { a, b -> assertEquals(1f, b - a, 1e-6f) }
    }
  }

  private fun segment(from: String, to: String, x0: Float, y0: Float, x1: Float, y1: Float) =
    ProjectedSegment(
      segmentId = "$from-$to",
      trunkId = "t",
      routes = listOf("A", "B"),
      startX = x0,
      startY = y0,
      endX = x1,
      endY = y1,
      fromStationId = from,
      toStationId = to,
    )

  @Test
  fun theBaseNormalIsAUnitPerpendicular() {
    val seg = segment("a", "b", 0.1f, 0.4f, 0.16f, 0.1f)
    val (nx, ny) = baseNormal(seg)

    assertEquals(1f, kotlin.math.hypot(nx, ny), 1e-4f)
    assertTrue(abs(nx * 0.06f + ny * -0.3f) < 1e-4f)
    assertEquals(0f to 0f, baseNormal(segment("a", "b", 0.2f, 0.2f, 0.2f, 0.2f)))
  }

  @Test
  fun aCorridorStoredBothWaysKeepsItsStrandsOnTheSameSide() {
    // a -> b, then c -> b (stored backwards), then c -> d: one corridor heading north.
    val segments =
      listOf(
        segment("a", "b", 0.5f, 0.9f, 0.5f, 0.7f),
        segment("c", "b", 0.52f, 0.5f, 0.5f, 0.7f),
        segment("c", "d", 0.52f, 0.5f, 0.55f, 0.3f),
      )
    val signs = orderSigns(segments)
    val normals = segments.mapIndexed { i, seg ->
      baseNormal(seg).let { (x, y) -> Offset(x, y) * signs[i].toFloat() }
    }

    // The normals of consecutive segments point the same way (to the same side of the corridor).
    normals.zipWithNext { n1, n2 -> assertTrue(n1.x * n2.x + n1.y * n2.y > 0.9f, "$n1 vs $n2") }
  }

  @Test
  fun noSegmentOfTheTestNetworkFlipsWhereItsCorridorContinues() {
    val segments = projectGeometry(TestNetwork.data).segments
    assertNoFlips(segments)
  }

  @Test
  fun terminalsAndTransfersComeFromTheNetwork() {
    val geometry = projectGeometry(TestNetwork.data)
    val terminals = geometry.terminals.associate { it.station.station.id to it.routes }

    assertTrue("L" in terminals.getValue("L08"))
    assertTrue("L" in terminals.getValue("L03"))
    assertTrue("6" in terminals.getValue("626"))
    assertTrue(terminals.values.none { routes -> routes.any { it.endsWith("X") } })
    val ids = geometry.stations.map { it.station.id }
    val unionSquare = geometry.transfers.single { group -> group.any { ids[it] == "L03" } }
    assertEquals(setOf("L03", "635"), unionSquare.map { ids[it] }.toSet())
  }
}

/**
 * Asserts that every segment pair continuing through a station keeps its strands on one side;
 * returns how many pairs were checked.
 */
internal fun assertNoFlips(segments: List<ProjectedSegment>): Int {
  val atStation = segmentsAtStations(segments)
  val sides = segments.map { seg ->
    baseNormal(seg).let { (x, y) -> x * seg.normalX + y * seg.normalY }
  }
  val flips =
    segments.indices.flatMap { i ->
      continuations(segments, atStation, i)
        .filter { (j, flip) ->
          sides[j] != 0f && sides[i] != 0f && sign(sides[j]) != sign(sides[i]) * flip
        }
        .map { (j, _) -> "${segments[i].segmentId} -> ${segments[j].segmentId}" }
    }
  assertTrue(flips.isEmpty(), "strand order flips: $flips")
  return segments.indices.sumOf { continuations(segments, atStation, it).size }
}
