package com.straphanger.app

import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.assertTextContains
import com.straphanger.app.data.commute.CommuteTap
import com.straphanger.app.data.commute.nearbyComplexes
import com.straphanger.app.data.commute.stationComplexes
import com.straphanger.app.data.realtime.Direction
import com.straphanger.app.ui.CommuteTapInbox
import com.straphanger.app.ui.status.distanceText
import com.straphanger.app.data.gtfs.GeoPoint
import com.straphanger.app.data.realtime.ArrivalBoard
import com.straphanger.app.data.realtime.RealtimeSnapshot
import com.straphanger.app.testutil.BundledNetwork
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import org.junit.Test

class NearYouScreenTest : AppScreenTest() {
  private val complexes = stationComplexes(BundledNetwork.data)
  private val eighthAv = complexes.first { "A31" in it.stationIds }
  private val unionSq = complexes.first { it.name.contains("14 St-Union Sq") }
  // The northwest corner of 14 St and 8 Av, about 60 m from the A/C/E platform.
  private val cornerOf14And8 = GeoPoint(40.7413, -74.0021)
  private val fetchedRoutes = mutableListOf<Set<String>>()

  /** Records each fetch's lines; also drops a commute tap an earlier test may have left. */
  private fun recordFetches() {
    CommuteTapInbox.consume()
    realtime = { routes ->
      fetchedRoutes += routes.toSet()
      RealtimeSnapshot(ArrivalBoard(emptyList()), emptyList(), realtimeNow, false)
    }
  }

  private fun arrivalsCardShows(name: String): Boolean =
    composeRule
      .onAllNodesWithTag("status_arrivals")
      .fetchSemanticsNodes()
      .isNotEmpty() &&
      runCatching {
          composeRule
            .onNode(hasTestTag("status_arrivals") and hasAnyDescendant(hasText(name)))
            .assertExists()
        }
        .isSuccess

  @Test
  fun aLocationNearAStationShowsItAndOpensIt() {
    recordFetches()
    nearbyLocation = { cornerOf14And8 }
    launchApp()
    openTab("STATUS")

    composeRule.waitUntil(5_000) {
      composeRule.onAllNodesWithTag("near_you_card").fetchSemanticsNodes().isNotEmpty()
    }
    val meters =
      nearbyComplexes(complexes, BundledNetwork.data, cornerOf14And8.lat, cornerOf14And8.lng)
        .first()
        .meters
    composeRule
      .onNode(
        hasTestTag("near_you_${eighthAv.complexId}") and hasText(distanceText(meters))
      )
      .assertExists()
    composeRule.waitUntil(5_000) { arrivalsCardShows(eighthAv.name) }
    composeRule.waitUntil(5_000) { eighthAv.routes.toSet() in fetchedRoutes }
  }

  @Test
  fun aStationTheRiderPickedIsNotReplacedWhenTheLocationArrives() {
    recordFetches()
    val located = CompletableDeferred<GeoPoint?>()
    nearbyLocation = { located.await() }
    launchApp()
    openTab("STATUS")
    composeRule.onNodeWithTag("status_search").performTextInput("Union Sq")
    composeRule.onNodeWithTag("status_station_${unionSq.complexId}").performClick()
    composeRule.waitUntil(5_000) { arrivalsCardShows(unionSq.name) }

    located.complete(cornerOf14And8)
    composeRule.waitUntil(5_000) {
      composeRule.onAllNodesWithTag("near_you_card").fetchSemanticsNodes().isNotEmpty()
    }
    composeRule.waitForIdle()
    assertTrue(arrivalsCardShows(unionSq.name))
    assertTrue(eighthAv.routes.toSet() !in fetchedRoutes)

    // Tapping the row picks it, as picking it from the list does.
    composeRule.onNodeWithTag("near_you_${eighthAv.complexId}").performClick()
    composeRule.waitUntil(5_000) { arrivalsCardShows(eighthAv.name) }
  }

  @Test
  fun noLocationShowsNoCardAndOpensNothing() {
    recordFetches()
    var asked = 0
    nearbyLocation = {
      asked++
      null
    }
    launchApp()
    openTab("STATUS")
    composeRule.waitUntil(5_000) { asked >= 1 && fetchedRoutes.isNotEmpty() }
    composeRule.waitForIdle()

    assertTrue(composeRule.onAllNodesWithTag("near_you_card").fetchSemanticsNodes().isEmpty())
    assertTrue(composeRule.onAllNodesWithTag("status_arrivals").fetchSemanticsNodes().isEmpty())
  }

  @Test
  fun aSearchInProgressIsKeptAndNothingOpensWhenTheLocationArrives() {
    recordFetches()
    val located = CompletableDeferred<GeoPoint?>()
    nearbyLocation = { located.await() }
    launchApp()
    openTab("STATUS")
    composeRule.onNodeWithTag("status_search").performTextInput("Union")

    located.complete(cornerOf14And8)
    composeRule.waitUntil(5_000) {
      composeRule.onAllNodesWithTag("near_you_card").fetchSemanticsNodes().isNotEmpty()
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("status_search").assertTextContains("Union")
    assertTrue(composeRule.onAllNodesWithTag("status_arrivals").fetchSemanticsNodes().isEmpty())
  }

  @Test
  fun aLocationFarFromEveryStationShowsNoCard() {
    recordFetches()
    var asked = 0
    nearbyLocation = {
      asked++
      GeoPoint(40.6892, -74.0445) // Liberty Island
    }
    launchApp()
    openTab("STATUS")
    composeRule.waitUntil(5_000) { asked >= 1 && fetchedRoutes.isNotEmpty() }
    composeRule.waitForIdle()

    assertTrue(composeRule.onAllNodesWithTag("near_you_card").fetchSemanticsNodes().isEmpty())
    assertTrue(composeRule.onAllNodesWithTag("status_arrivals").fetchSemanticsNodes().isEmpty())
  }

  @Test
  fun aPendingCommuteTapWinsOverOpeningTheNearestStation() {
    recordFetches()
    nearbyLocation = { cornerOf14And8 }
    CommuteTapInbox.open(CommuteTap(unionSq.complexId, "N", Direction.SOUTH))
    launchApp()

    composeRule.waitUntil(5_000) {
      composeRule.onAllNodesWithTag("near_you_card").fetchSemanticsNodes().isNotEmpty()
    }
    composeRule.waitUntil(5_000) { arrivalsCardShows(unionSq.name) }
    composeRule.waitForIdle()
    assertTrue(arrivalsCardShows(unionSq.name))
    composeRule.onNodeWithTag("status_filter_clear").assertExists()
  }

  @Test
  fun pullingToRefreshLooksTheLocationUpAgain() {
    recordFetches()
    var asked = 0
    nearbyLocation = {
      asked++
      cornerOf14And8
    }
    launchApp()
    openTab("STATUS")
    composeRule.waitUntil(5_000) { asked >= 1 }
    composeRule.waitForIdle()
    val before = asked

    composeRule.onNodeWithTag("status_pull_refresh").performTouchInput {
      swipeDown(startY = top + 10f, endY = bottom - 10f)
    }

    composeRule.waitUntil(5_000) { asked == before + 1 }
  }
}
