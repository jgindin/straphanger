package com.straphanger.app.ui.map

import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The greedy pass that keeps station names off each other and off the station dots. */
class MapLabelsTest {
  private fun label(rect: Rect, priority: Int, key: Any? = null, vararg more: Rect) =
    LabelCandidate(0f, 0f, listOf(rect) + more, priority, key)

  @Test
  fun ofTwoOverlappingLabelsTheHubWins() {
    val plain = label(Rect(100f, 100f, 200f, 120f), priority = 30)
    val hub = label(Rect(150f, 110f, 260f, 130f), priority = 180)

    assertSame(hub, placeLabels(listOf(plain, hub), emptyList()).single().candidate)
    assertSame(hub, placeLabels(listOf(hub, plain), emptyList()).single().candidate)
  }

  @Test
  fun aBlockedLabelTriesItsOtherSpots() {
    val first = label(Rect(100f, 100f, 200f, 120f), priority = 9)
    val right = Rect(150f, 105f, 250f, 125f)
    val left = Rect(0f, 105f, 95f, 125f)
    val second = label(right, 1, null, left)

    val placed = placeLabels(listOf(first, second), emptyList())

    assertEquals(left, placed.single { it.candidate === second }.spot)
  }

  @Test
  fun onlyDotsThatMatterAsMuchAsTheLabelBlockIt() {
    val dot = Rect(140f, 105f, 150f, 115f)
    val name = Rect(100f, 100f, 200f, 120f)

    val overLesserDot = placeLabels(listOf(label(name, 50)), listOf(LabelObstacle(dot, 10)))
    val overEqualDot = placeLabels(listOf(label(name, 50)), listOf(LabelObstacle(dot, 50)))

    assertEquals(1, overLesserDot.size)
    assertTrue(overEqualDot.isEmpty())
  }

  @Test
  fun aStationsOwnStopsDoNotBlockItsName() {
    val dot = Rect(140f, 105f, 150f, 115f)
    val name = LabelCandidate(0f, 0f, listOf(Rect(100f, 100f, 200f, 120f)), 50, owner = "611")

    assertEquals(1, placeLabels(listOf(name), listOf(LabelObstacle(dot, 90, "611"))).size)
    assertTrue(placeLabels(listOf(name), listOf(LabelObstacle(dot, 90, "602"))).isEmpty())
  }

  @Test
  fun theStopsOfAComplexAreNamedOnceAndABlockedStopLetsTheNextTry() {
    val blocker = label(Rect(100f, 100f, 200f, 120f), priority = 100)
    val firstStop = label(Rect(120f, 105f, 220f, 125f), priority = 60, key = "complex")
    val secondStop = label(Rect(100f, 300f, 200f, 320f), priority = 50, key = "complex")
    val thirdStop = label(Rect(100f, 500f, 200f, 520f), priority = 40, key = "complex")

    val placed = placeLabels(listOf(firstStop, secondStop, thirdStop, blocker), emptyList())

    assertEquals(listOf(blocker, secondStop), placed.map { it.candidate })
  }

  @Test
  fun labelsInDifferentCellsDoNotBlockEachOther() {
    val labels = List(50) { i -> label(Rect(i * 20f, i * 20f, i * 20f + 15f, i * 20f + 10f), 0) }

    assertEquals(50, placeLabels(labels, emptyList()).size)
    val negative = label(Rect(-50f, -5f, 10f, 5f), 0)
    val touching = label(Rect(5f, 0f, 30f, 8f), 0)
    assertEquals(
      listOf(negative),
      placeLabels(listOf(negative, touching), emptyList()).map { it.candidate },
    )
  }

  @Test
  fun labelPlacementIsReusedWithinAFivePercentZoomStep() {
    assertEquals(placementZoom(2f), placementZoom(2.02f))
    assertTrue(placementZoom(2.2f) > placementZoom(2f))
    assertEquals(2f, placementZoom(2f), 0.03f)
  }
}
