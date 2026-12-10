package com.straphanger.app.data.commute

import com.straphanger.app.data.gtfs.GeoPoint

/** How old a last known location may be and still stand in for a fresh one: 10 minutes. */
const val MAX_LAST_FIX_AGE_MS = 10 * 60 * 1_000L

/**
 * Which fix "Near you" uses: the [current] one when there is one, else the [last] known one if it
 * was taken at [lastAtMs] no more than [maxLastAgeMs] before [nowMs] (both on the same clock), else
 * none.
 */
fun pickFix(
  current: GeoPoint?,
  last: GeoPoint?,
  lastAtMs: Long,
  nowMs: Long,
  maxLastAgeMs: Long = MAX_LAST_FIX_AGE_MS,
): GeoPoint? = current ?: last?.takeIf { nowMs - lastAtMs <= maxLastAgeMs }
