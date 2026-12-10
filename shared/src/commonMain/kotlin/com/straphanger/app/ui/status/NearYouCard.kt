package com.straphanger.app.ui.status

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.straphanger.app.data.commute.NearbyComplex
import com.straphanger.app.data.commute.StationComplex
import com.straphanger.app.data.commute.nearbyComplexes
import com.straphanger.app.data.gtfs.GeoPoint
import com.straphanger.app.data.gtfs.SubwayNetworkData
import com.straphanger.app.ui.CardTitle
import com.straphanger.app.ui.SectionCard
import com.straphanger.app.ui.theme.Spacing
import com.straphanger.app.ui.theme.tabular
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt

/**
 * The station complexes near the rider, nearest first: empty until [location] knows a place, or
 * when nothing is in range. [location] is asked when this is first shown and each time [requests]
 * changes; a lookup that finds no place (null or a failure) keeps the last list. When a place
 * arrives and [mayOpen] says so, the nearest complex is opened with [open]. The caller lets that
 * happen only while nothing is selected, so later refreshes never move the first auto-open.
 */
@Composable
internal fun rememberNearby(
  network: SubwayNetworkData,
  complexes: List<StationComplex>,
  location: suspend () -> GeoPoint?,
  requests: Long,
  open: (String) -> Unit,
  mayOpen: () -> Boolean,
): List<NearbyComplex> {
  var nearby by remember { mutableStateOf(emptyList<NearbyComplex>()) }
  val latestOpen by rememberUpdatedState(open)
  val latestMayOpen by rememberUpdatedState(mayOpen)
  LaunchedEffect(requests) {
    val here =
      try {
        location()
      } catch (e: CancellationException) {
        throw e
      } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
        null
      }
    if (here != null) {
      nearby = nearbyComplexes(complexes, network, here.lat, here.lng)
      if (latestMayOpen()) nearby.firstOrNull()?.let { latestOpen(it.complex.complexId) }
    }
  }
  return nearby
}

/** The stations near the rider, nearest first; tapping one picks it through [onPick]. */
@Composable
internal fun NearYouCard(nearby: List<NearbyComplex>, onPick: (String) -> Unit) {
  SectionCard(spacing = Spacing.sm, modifier = Modifier.testTag("near_you_card")) {
    CardTitle("Near you")
    nearby.forEach { NearYouRow(it) { onPick(it.complex.complexId) } }
  }
}

@Composable
private fun NearYouRow(nearby: NearbyComplex, onClick: () -> Unit) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = 48.dp)
        .clip(MaterialTheme.shapes.small)
        .clickable(role = Role.Button, onClick = onClick)
        .padding(vertical = Spacing.xs)
        .testTag("near_you_${nearby.complex.complexId}"),
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      nearby.complex.name,
      color = MaterialTheme.colorScheme.onSurface,
      style = MaterialTheme.typography.bodyMedium,
      modifier = Modifier.weight(1f),
    )
    Bullets(nearby.complex.routes)
    Text(
      distanceText(nearby.meters),
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      style = MaterialTheme.typography.bodySmall.tabular(),
    )
  }
}

/** A walking distance to the nearest 10 m, such as "150 m". */
internal fun distanceText(meters: Double): String = "${(meters / 10).roundToInt() * 10} m"
