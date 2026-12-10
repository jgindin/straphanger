package com.straphanger.app.location

import android.content.Context
import android.location.Location
import android.os.SystemClock
import android.util.Log
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.gms.tasks.Task
import com.straphanger.app.data.commute.pickFix
import com.straphanger.app.data.gtfs.GeoPoint
import com.straphanger.app.permissions.CapturePermissions
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Roughly where the rider is, for the Status tab's "Near you". Asks for nothing: with no location
 * permission (coarse or fine), location off or no fix, it is null.
 */
object NearbyLocation {
  private const val TAG = "StraphangerNearby"
  private const val CURRENT_DURATION_MS = 5_000L
  // A little longer than the request's own duration, so the request's timeout normally wins.
  private const val CURRENT_TIMEOUT_MS = 6_000L
  private const val LAST_TIMEOUT_MS = 2_000L
  private const val NANOS_PER_MS = 1_000_000L

  /**
   * A fresh balanced-power fix within about 5 s, else the last known one if under 10 minutes old.
   */
  suspend fun read(context: Context): GeoPoint? {
    if (!CapturePermissions.anyLocationGranted(context)) return null
    val client = LocationServices.getFusedLocationProviderClient(context)
    return try {
      val request =
        CurrentLocationRequest.Builder()
          .setPriority(Priority.PRIORITY_BALANCED_POWER_ACCURACY)
          .setDurationMillis(CURRENT_DURATION_MS)
          .build()
      val current =
        withTimeoutOrNull(CURRENT_TIMEOUT_MS) {
          val cancel = CancellationTokenSource()
          client.getCurrentLocation(request, cancel.token).awaitOrNull(cancel)
        }
      val last =
        if (current != null) null
        else withTimeoutOrNull(LAST_TIMEOUT_MS) { client.lastLocation.awaitOrNull() }
      pickFix(
        current?.toGeoPoint(),
        last?.toGeoPoint(),
        lastAtMs = (last?.elapsedRealtimeNanos ?: 0L) / NANOS_PER_MS,
        nowMs = SystemClock.elapsedRealtime(),
      )
    } catch (e: SecurityException) {
      Log.w(TAG, "Location refused", e)
      null
    }
  }

  private fun Location.toGeoPoint() = GeoPoint(latitude, longitude)
}

/**
 * The task's result, or null when it fails or is cancelled. Cancelling the coroutine cancels
 * [cancel] (the token the task was started with), and [cancel] is also cancelled once the task is
 * done, so nothing is left running.
 */
private suspend fun <T> Task<T>.awaitOrNull(cancel: CancellationTokenSource? = null): T? =
  try {
    suspendCancellableCoroutine { cont ->
      cont.invokeOnCancellation { cancel?.cancel() }
      addOnCompleteListener { task -> cont.resume(if (task.isSuccessful) task.result else null) }
    }
  } finally {
    cancel?.cancel()
  }
