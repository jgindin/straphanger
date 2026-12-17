# Code tour

A walk through the Straphanger code, in the order you would meet it if you followed one ride from the phone to the screen. Paths are relative to the repository root and link to the files.

## 1. The shape of the project

```
straphanger/
├── shared/            Kotlin Multiplatform library: all UI, data and logic (Android + iOS)
├── androidApp/        The Android application: manifest, MainActivity, receivers, signing, Play
├── iosApp/            iOS shell (Info.plist, xcconfig). Not built yet; needs a Mac
├── tools/gtfs-import/ JVM command-line tool that generates the subway network from MTA data
├── tools/basemap-import/ JVM command-line tool that generates the map of NYC under the lines
├── docs/              Privacy policy, Play Console drafts, releasing, device testing, this tour
├── scripts/           check-listing.sh (Play listing text checks)
├── config/detekt/     Static analysis settings
└── version.properties The one place the version lives
```

Four Gradle modules are included in [settings.gradle.kts](../settings.gradle.kts):

| Module | What it is |
|---|---|
| `:shared` | A KMP library (`com.android.kotlin.multiplatform.library`). Almost all of the app. |
| `:androidApp` | The thing you install. Thin: it wires platform services into `:shared`'s `App()`. |
| `:tools:gtfs-import` | Offline generator. Its output is checked in as data. |
| `:tools:basemap-import` | Offline generator for the basemap. Its output is checked in as data too. |

Android Gradle Plugin 9 does not let one module be both a library and an application, which is why the app is split from `:shared`. (The old name for the app module was `composeApp`; it no longer exists.)

The main idea: **`:shared` knows nothing about Android.** Where it needs the platform (geofences, notification access, location permission), it declares a small interface and `androidApp` implements it.

## 2. The data: a subway network as JSON

[nyc_subway_network.json](../shared/src/commonMain/composeResources/files/nyc_subway_network.json) is the whole subway: 496 stations grouped into 445 complexes, the segments between them, and route metadata (colors, names). It is generated, not hand-written.

**The generator** is in [tools/gtfs-import](../tools/gtfs-import/README.md):

- [GtfsReader.kt](../tools/gtfs-import/src/main/kotlin/com/straphanger/tools/gtfs/GtfsReader.kt) reads the MTA's GTFS zip (one small reader per table).
- [NetworkBuilder.kt](../tools/gtfs-import/src/main/kotlin/com/straphanger/tools/gtfs/NetworkBuilder.kt) builds the graph: station complexes, segments with real track distance from shape data, which routes stop where in each service period, and express expansion.
- [OutputModels.kt](../tools/gtfs-import/src/main/kotlin/com/straphanger/tools/gtfs/OutputModels.kt) is the JSON shape; [Main.kt](../tools/gtfs-import/src/main/kotlin/com/straphanger/tools/gtfs/Main.kt) is the command line.

Regenerating from the same input gives a byte-identical file, which is a good check after touching the tool.

**The loader** is [NycSubwayNetworkCatalog.kt](../shared/src/commonMain/kotlin/com/straphanger/app/data/gtfs/NycSubwayNetworkCatalog.kt), which parses the JSON into the types in [SubwayModels.kt](../shared/src/commonMain/kotlin/com/straphanger/app/data/gtfs/SubwayModels.kt): `SubwayStation`, `SubwaySegment`, `SubwayRouteInfo`, `SubwayNetworkData`, and the trip types (`TripLegRequest`, `ResolvedLegPath`, `ResolvedTripResult`, `AmbiguousRouteCandidate`).

### The basemap

[nyc_basemap.json](../shared/src/commonMain/composeResources/files/nyc_basemap.json) is the map of New York drawn under the lines: each borough's land, every park, highways and major streets. It comes from three NYC Open Data datasets through [tools/basemap-import](../tools/basemap-import/README.md):

- [GeoJson.kt](../tools/basemap-import/src/main/kotlin/com/straphanger/tools/basemap/GeoJson.kt) reads the GeoJSON exports and rounds every coordinate to 1e-5 degree.
- [Geometry.kt](../tools/basemap-import/src/main/kotlin/com/straphanger/tools/basemap/Geometry.kt) is Douglas-Peucker simplification (2 m, under half a pixel at the map's largest zoom), ring orientation and the delta encoding that keeps the file small.
- [RoadChains.kt](../tools/basemap-import/src/main/kotlin/com/straphanger/tools/basemap/RoadChains.kt) joins street centerline pieces into long lines; [BasemapBuilder.kt](../tools/basemap-import/src/main/kotlin/com/straphanger/tools/basemap/BasemapBuilder.kt) holds the rules (which roads, which parks) and the output shape.

Like the network, regenerating from the same input gives a byte-identical file.

In the app, [NycBasemapCatalog.kt](../shared/src/commonMain/kotlin/com/straphanger/app/data/basemap/NycBasemapCatalog.kt) parses it into `NycBasemap`. The view model loads it beside the network and projects it on the compute dispatcher ([BasemapGeometry.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/map/BasemapGeometry.kt)); the result is `basemap` in the UI state. A basemap that fails to load is logged and the map is drawn without it; the app does not depend on it.

## 3. Routing: from "A to B" to a ride

Everything starts with the [SubwayGraphEngine](../shared/src/commonMain/kotlin/com/straphanger/app/data/gtfs/SubwayGraphEngine.kt), a facade over the network. It looks things up and hands the hard work to two helpers:

- [RoutePathFinder.kt](../shared/src/commonMain/kotlin/com/straphanger/app/data/gtfs/RoutePathFinder.kt) is a route-aware Dijkstra search. The state is *(station, route you are riding)*, so changing trains costs `ROUTE_CHANGE_COST_MILES` (one mile-equivalent). That is why a one-seat ride beats an invented transfer.
- [TripResolver.kt](../shared/src/commonMain/kotlin/com/straphanger/app/data/gtfs/TripResolver.kt) turns a path into legs: it splits the path wherever the train changes (`legRequestsAlong`), then for each leg picks the route that served it, which stations it actually stopped at (express vs local), and a set of alternatives when the choice is genuinely ambiguous. Every leg with both an express and a local and no chosen route gets its own pair of `AmbiguousRouteCandidate`s, tagged with the leg's `legIndex` (legs no track joins are dropped and the rest numbered from 0) and `fromStationId` (both default, so rides stored before 0.37 still load as first-leg candidates). Which one the app guesses comes from the leg's share of the ride's time: on a ride with a change, the actual duration less the other legs' estimates (each leg's pinned train if it has one, else its express, else its only route) and `TRANSFER_ALLOWANCE_MINUTES` per change; with no duration, or no time left over, it guesses the express. Those alternatives become the "Confirm 4 Express / 6 Local" choices a user sees.
- [ServicePeriodInference.kt](../shared/src/commonMain/kotlin/com/straphanger/app/data/gtfs/ServicePeriodInference.kt) decides whether a timestamp is late night, weekend, rush hour or daytime, in New York time. The network stores which routes stop where *per period*.

## 4. Storing rides

A ride is a [RideEntity](../shared/src/commonMain/kotlin/com/straphanger/app/data/local/Entities.kt) with legs, segments and station stops (`CompleteRideRecord` bundles them). Despite the names, nothing is a database: rides are one JSON file.

- [SubwayDao.kt](../shared/src/commonMain/kotlin/com/straphanger/app/data/local/SubwayDao.kt) is the only way to read or change rides. Confirming express or local takes the choices per leg, a `Map<Int, RouteChoice>` keyed by leg index (`confirmAmbiguousRide`, and `changeRideStations` in [RideStationEdit.kt](../shared/src/commonMain/kotlin/com/straphanger/app/data/local/RideStationEdit.kt)); `confirmedOn` resolves the ride again with each chosen leg on its train and every other leg on its current one, and the ride stays in review only while a leg without a choice still has candidates. A rebuilt ride keeps its review policy (`keptReviewPolicy`): one that did not need review, such as a manual ride, never starts to because the new resolution has candidates. It exposes flows for the UI and `RidePersistenceBackend` for storage. The rule it enforces: **save first, then publish**. If a write fails, memory is not changed and the user is told. While saves are blocked (see below), writes throw.
- [FileRidePersistenceBackend.kt](../shared/src/commonMain/kotlin/com/straphanger/app/data/local/FileRidePersistenceBackend.kt) writes `rides.json` safely: write `rides.json.tmp`, flush, fsync, rename the old file to `rides.json.bak`, move the new one into place.
- [RideSnapshotLoader.kt](../shared/src/commonMain/kotlin/com/straphanger/app/data/local/RideSnapshotLoader.kt) reads at startup. A missing, blank or corrupt file falls back to `.bak`. A corrupt file is renamed aside (`rides.corrupt-<ms>.json`) so it is never overwritten; if that rename fails, saves are blocked and the user sees a banner.
- [RideIds.kt](../shared/src/commonMain/kotlin/com/straphanger/app/data/local/RideIds.kt) makes collision-free ids.

[BackupExportManager.kt](../shared/src/commonMain/kotlin/com/straphanger/app/data/sync/BackupExportManager.kt) exports and restores rides as a file the user picks. There is no cloud service.

## 5. Three ways rides get created

All three end in the DAO, and all three can produce a "needs review" ride when the data is ambiguous.

### 5a. By hand and from sample data

[RideLogging.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/RideLogging.kt) holds `RideLogController` and the quick-ride form: pick stations, resolve the trip through the engine (via a transfer if needed), save. [StarterRides.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/StarterRides.kt) builds the three sample rides debug builds can load.

### 5b. Google Maps: Timeline files, shared routes, notifications

All in [data/capture](../shared/src/commonMain/kotlin/com/straphanger/app/data/capture/):

- [TimelineJsonImporter.kt](../shared/src/commonMain/kotlin/com/straphanger/app/data/capture/TimelineJsonImporter.kt) and [TimelineSegmentParser.kt](../shared/src/commonMain/kotlin/com/straphanger/app/data/capture/TimelineSegmentParser.kt) handle three file formats (Android on-device Timeline, iOS, and Takeout). Segments are snapped to stations, merged into trips across transfers, and de-duplicated against existing rides.
- [GoogleMapsShareParser.kt](../shared/src/commonMain/kotlin/com/straphanger/app/data/capture/GoogleMapsShareParser.kt) parses shared text ("From 14 St to 86 St via 4 train"), shortened `maps.app.goo.gl` links (it follows one redirect, the app's only network call), and `straphanger://` deep links. A station name that matches more than one complex ("86 St") is resolved with the named line when there is one, otherwise the ride is flagged for review.
- [NotificationSessions.kt](../shared/src/commonMain/kotlin/com/straphanger/app/data/capture/NotificationSessions.kt): Google Maps updates one ongoing notification many times per trip. `NotificationSessionTracker` keeps **one session per navigation notification**, from first post to removal, in a small file so a killed process doesn't lose it. A finished session becomes one ride (`CapturedRideRecorder` in [ui](../shared/src/commonMain/kotlin/com/straphanger/app/ui/CapturedRideRecorder.kt) does that). Not yet verified against real Google Maps notifications; see [DEVICE-TESTING.md](DEVICE-TESTING.md).

### 5c. Passive capture with geofences

The most involved feature. Idea: register geofences around nearby stations, and when you pass through two of them at train speed, record a ride.

- [DynamicGeofenceWindowManager.kt](../shared/src/commonMain/kotlin/com/straphanger/app/data/capture/DynamicGeofenceWindowManager.kt) has two classes.
  - `DynamicGeofenceWindowManager` picks the geofences to register: the 18 nearest station complexes plus one larger "anchor" geofence (19 total, under iOS's 20 limit). When you leave the anchor, it recomputes the window around you.
  - `PassiveRideReconstructor` turns station entries into rides with the **chain rule**. Entering a new complex extends the chain if the hop was at least 6 mph within 30 minutes. A chain closes after 15 idle minutes. A closed chain becomes a ride only if origin and end are different complexes, the trip took 2 to 120 minutes, and the distance, less two geofence radii (a walker is detected at the facing edges), is at least 0.3 mile at 6 mph or more. That last rule is what stops walks being recorded as rides.
- [PassiveCaptureCoordinator.kt](../shared/src/commonMain/kotlin/com/straphanger/app/data/capture/PassiveCaptureCoordinator.kt) runs it: registers the window, feeds entries to the reconstructor, closes idle chains on a timer, and saves rides. If a save fails, it keeps that chain's entries so the ride is retried on the next start.
- [PendingGeofenceEventStore.kt](../shared/src/commonMain/kotlin/com/straphanger/app/data/capture/PendingGeofenceEventStore.kt) is a file where the Android receiver appends station entries even when the app is not running. [JsonStateFile.kt](../shared/src/commonMain/kotlin/com/straphanger/app/data/capture/JsonStateFile.kt) is the shared safe-write helper behind it and the notification sessions; an unreadable file is renamed aside and logged, never silently reset.
- [GeofenceRegistrar.kt](../shared/src/commonMain/kotlin/com/straphanger/app/data/capture/GeofenceRegistrar.kt) is the interface the platform implements, plus `GeofenceEvent` and `GeofenceEventBus`.
- [BackgroundWindowRefresh.kt](../shared/src/commonMain/kotlin/com/straphanger/app/data/capture/BackgroundWindowRefresh.kt) is the pure "compute the next window" function the Android receiver uses when no coordinator is alive.

```mermaid
flowchart LR
  A[Android geofence event] --> B[GeofenceBroadcastReceiver]
  B --> C[(pending events file)]
  B -->|no app running, left the anchor| D[BackgroundGeofenceRefresher<br/>re-registers the window]
  B --> E[GeofenceEventBus]
  C --> F[PassiveCaptureCoordinator]
  E --> F
  F --> G[PassiveRideReconstructor<br/>chain rule]
  G -->|ride| H[SubwayDao]
  B -->|goAsync| I[CaptureRuntimeHolder<br/>catchUpInBackground]
  I -->|runtime.catchUp| F
```

### 5d. One runtime, and the notification

- [RideCaptureRuntime.kt](../shared/src/commonMain/kotlin/com/straphanger/app/data/capture/RideCaptureRuntime.kt) is the single owner, per process, of the rides DAO, passive capture and the Google Maps sessions. Whatever ends a ride (the app, a receiver or the listener) goes through it, and it tells a `RideNotifier` about each recorded ride. `catchUp()` processes pending geofence entries and closes idle rides.
- On Android, `CaptureRuntimeHolder` holds the runtime. The geofence, boot and idle-close receivers call `catchUp()` through `CaptureRuntimeHolder.catchUpInBackground` (held with `goAsync()`, bounded by a timeout; an unexpected failure is logged, not thrown). The notification listener calls `start()`, which loads the network and starts recording ended navigation sessions. When no process is running, `AlarmIdleCloseScheduler` sets a platform alarm and `IdleCloseReceiver` closes the idle ride when it fires; this is why a passive capture notification comes 6 to 15 minutes after the ride. A Google Maps navigation ride is notified when the navigation ends.
- `AndroidRideNotifier` ([notify/](../shared/src/androidMain/kotlin/com/straphanger/app/notify/AndroidRideNotifier.kt)) posts on the "Rides recorded" channel. The title is the line and stations (such as "A · 14 St → 168 St") and the text the duration, with "Express or local? Tap to confirm" added for a ride that needs review. Tapping it opens the Rides tab with the ride highlighted. The switch is in Settings and is off by default.

### 5e. Live train times

[data/realtime/](../shared/src/commonMain/kotlin/com/straphanger/app/data/realtime/) reads the MTA's GTFS-Realtime feeds. `GtfsRealtime.kt` holds the few protobuf fields the app reads (decoded with `kotlinx-serialization-protobuf`), `RealtimeFeed.kt` maps lines to the feed that carries them, `RealtimeFeedClient` fetches the needed feeds and the alerts together (one feed failing marks the snapshot `partial`; all failing throws), `ArrivalBoard` turns trip updates into per-station arrivals (stop ids are station ids plus `N` or `S`), and `ServiceAlerts.kt` keeps the alerts in effect now. The Status tab is `ui/status/StatusScreen.kt`, with its refresh and search logic in `StatusState.kt`. Its "Near you" card (`ui/status/NearYouCard.kt`) asks the platform's `nearbyLocation` (an `App` parameter; on Android `NearbyLocation` in `androidApp/.../location/`, a balanced-power fused fix with a 5 s timeout or a last location under 10 minutes old, only when location is already granted; null on iOS) when Status opens and on a refresh (pull or button), lists the complexes within 400 m from `nearbyComplexes` (`data/commute/NearbyComplex.kt`, haversine to each complex's nearest station), and selects the nearest when the rider has not picked a station and no commute tap is pending. Starred stations are saved by a `FavoriteStationsStore` (`data/local/FavoriteStations.kt`), a JSON list of station complex ids in `favorite-stations.json` that the platform passes to `App`. Tests use real feed bytes saved under `androidHostTest/resources/realtime`. The design is in [REALTIME-DESIGN.md](REALTIME-DESIGN.md) on the `realtime-design` branch and the spec in `docs/superpowers/specs/`.

### 5f. Commute alerts

- [data/commute/](../shared/src/commonMain/kotlin/com/straphanger/app/data/commute/) is the shared part. A `Commute` is one line, station complex, `Direction`, set of days and local time, with an on/off switch; `CommuteSchedule.kt` finds its next occurrence in the phone's time zone (a time skipped by a DST change fires at the next valid minute). `FileCommuteStore` keeps the list in `commutes.json` through `JsonStateFile`. `CommuteAlertText.kt` builds the notification: the title ("A Southbound · 168 St"), up to three departures at any of the complex's stations, the first alert for that line, or "Couldn't get train times". `CommuteAlerts` ties them together: `fire(id)` sets the next alarm first, then fetches (8 s timeout) and posts, skipping an occurrence more than 15 minutes late; `rescheduleAll()` sets every enabled commute's alarm and cancels the rest, including a commute whose station is no longer listed.
- The UI is the Commutes section and editor dialog on the Status tab (`ui/status/CommuteUi.kt`). It writes the store itself and then calls the platform's `onCommutesChanged`. A tapped notification goes through `CommuteTapInbox` to `StatusScreen`, which selects the station and sets a line-and-direction `StatusFilter`.
- On Android, [commute/](../androidApp/src/main/kotlin/com/straphanger/app/commute/) holds the wiring. `CommuteAlertsHolder` owns the process's one `CommuteAlerts` and its one `commutes.json` store, shared with `MainActivity`; it loads the station complexes from `CaptureRuntimeHolder`'s network. `CommuteAlarmReceiver` handles a commute's alarm and `CommuteRescheduleReceiver` sets every alarm again after boot, an app update, a clock or time zone change, and the exact-alarm permission being granted; both run through `runInBackground` (`goAsync()`, 9.5 s timeout, failures logged). `MainActivity` cancels the alarms of removed commutes and reschedules the rest on every change, asks for notifications and then "Alarms & reminders" when the first commute is saved, and opens the Status tab for a tapped notification.
- Alarm strategy: `AlarmCommuteScheduler` ([notify/](../shared/src/androidMain/kotlin/com/straphanger/app/notify/AlarmCommuteScheduler.kt)) sets one alarm per commute, with `setExactAndAllowWhileIdle` when `SCHEDULE_EXACT_ALARM` is allowed and `setAndAllowWhileIdle` (possibly a few minutes late) otherwise; request codes are kept per commute id so two never collide. Departures are fetched when the alarm fires, never in advance. `AndroidCommuteNotifier` posts on the "Commute alerts" channel, one notification id per commute. `USE_EXACT_ALARM` is not used, since Play reserves it for alarm-clock and calendar apps.

### 5g. The commute widget

- A commute gains an optional end time (`endHour`, `endMinute`; both or neither). `Commute.windowAt` and `nextWindowStartMs` (`data/commute/`) give the window as the occurrence at the alert time to the end time, on the next date when the end is at or before the start. The editor's start time and "Show on widget until" are buttons that open Material's `TimePicker` in `TimePickerDialog` (`ui/status/CommuteTimeDialog.kt`), and the list shows "Weekdays 7:45–8:30". `commuteTimeText(hour, minute, use24Hour)` formats every commute time, "17:30" or "5:30 PM", following the phone's setting (`DateFormat.is24HourFormat`, read by `MainActivity` into `App(use24HourTime = …)` and by `CommuteWidgetsHolder` for the widget; iOS passes 12-hour). `commuteAlertText` joins departures as "3 min · 9 min · 14 min", on the notification and the widget alike.
- [data/widget/](../shared/src/commonMain/kotlin/com/straphanger/app/data/widget/) is the shared part. `CommuteWidgetStore` keeps which commutes each widget id shows in `commute_widgets.json`. `CommuteTimesFetcher` fetches a commute's departures. `commuteWidgetContent` turns commutes, fetched times and the clock into what to draw: the station, each departure (stored separately from the notification text), "Updated 7:52", or "Tap to refresh" when it has no times from the last 15 minutes (`WIDGET_STALE_MS`). `CommuteWidgets` ties them together: a refresh fetches the commutes in a window (skipping one fetched in the last minute, unless it was a tap), renders every widget and schedules the next refresh. The next refresh is set before the fetch: the alarm has already fired, and the holder caps each call (lock wait included) at 9.5 s, so a call cancelled mid-fetch must not end the chain. The picker is `ui/widget/WidgetCommutePicker.kt`.
- Refresh chain: `WidgetRefreshScheduler` sets one platform alarm. All refresh alarms are non-waking (`AlarmManager.RTC`). With the screen on the next refresh is 2 minutes after a fetch; with it off the alarm only re-arms 1 minute ahead, so the phone is not woken and a refresh comes within seconds of waking it. Only a separate inexact "stale redraw" alarm (`RTC_WAKEUP`, `setAndAllowWhileIdle`) wakes the phone; it is set for the first moment a shown row's times or failure turn 15 minutes old, turns them into "Tap to refresh", and sets itself again for any row still fresh. Rescheduling sets it too, so times from a tap survive a reboot no longer than 15 minutes. Times are shown whenever they are at most 15 minutes old, in or out of a window; with none, the row says "Tap to refresh", or "Couldn't get train times" within 15 minutes of a failed fetch. Alarms are exact when "Alarms & reminders" is allowed and a 30 second `setWindow` otherwise; Android 12 and later stretch a window under 10 minutes to 10 minutes for this app, so without the permission a refresh, and the start of a window, may be up to about 10 minutes late. Revoking "Alarms & reminders" kills the process and cancels its exact alarms, and the state-changed broadcast is sent only on a grant, so widget chains (like alerts) stay stopped until the next app open, boot or widget update. Everything is rescheduled on boot, a time or zone change, an app update, the exact-alarm permission changing, app open, commute edits and widget placement.
- Android: [widget/](../androidApp/src/main/kotlin/com/straphanger/app/widget/) in `androidApp` holds the Glance widget (`CommuteGlanceWidget`), its receiver, the "Choose commutes" configuration activity (also the launcher's reconfigure screen), the tap action and `WidgetRefreshReceiver`. `AlarmWidgetRefreshScheduler`, `CommuteWidgetLayout` and `GlanceWidgetRenderer` are in [widget/](../shared/src/androidMain/kotlin/com/straphanger/app/widget/) in `shared`. The default size is 3×2, and two commutes show when the widget is at least 200 dp tall and two windows overlap. Each row shows the line bullet (a tinted circle drawable, `ic_widget_bullet`), the station and ⟳, the direction and "Updated", then the departures. Tapping a row opens the Status tab like a tapped notification. The dependency is Jetpack Glance (`glance-appwidget`); it appears on the licences screen through aboutlibraries with no manual step. iOS gets `WidgetRefreshScheduler.None` and `WidgetRenderer.None`.

## 6. Statistics

[SubwayStatsCalculator.kt](../shared/src/commonMain/kotlin/com/straphanger/app/domain/stats/SubwayStatsCalculator.kt) is a pure function from rides plus the network to a `SubwayStatsSnapshot`: miles ridden and unique miles, line completion, boroughs, favourite stations, monthly trend, route pairs. The Stats cards are "Counting stations" (two segmented button rows), "Lines", "Boroughs", "Top stations", "Monthly miles" and "Achievements". Achievements are a table of `AchievementDefinition`s evaluated by `AchievementEngine` at the bottom of the file.

## 7. The UI

Compose Multiplatform, in `:shared`.

**Entry point.** [App.kt](../shared/src/commonMain/kotlin/com/straphanger/app/App.kt) is the one composable the platform calls. Its parameters are everything the platform supplies (see the KDoc): the geofence registrar, permission state, pending events, callbacks to open settings, and the version name. [AppScaffold.kt](../shared/src/commonMain/kotlin/com/straphanger/app/AppScaffold.kt) is the Material 3 `Scaffold` around every screen: a `TopAppBar` with the screen's name (a gear to Settings on the tabs, Back on a pushed screen), the `NavigationBar` with the four tabs (`AppTab`: Status, Map, Rides, Stats; the app opens on Status, and Rides carries a pending-review `Badge`), the snackbar host and the storage-error banner. Insets come from the scaffold and its bars. [AppDestinations.kt](../shared/src/commonMain/kotlin/com/straphanger/app/AppDestinations.kt) is the small back stack of screens pushed over the tabs (Settings, About, the licence list and the two disclosures), saved across recreation; system Back and the top bar's Back pop one, and a tab tap or a tapped notification clears it. There is no navigation library. Each tab's saved state (map zoom and pan, scroll positions) is kept in a `SaveableStateHolder` while a screen is pushed over it, and dropped when another tab is chosen. The gear is hidden until the network has loaded, and the content area takes `imePadding()` so the keyboard does not cover the Status search results.

**Theme.** Screens take their colours, text sizes and corner shapes from `MaterialTheme`, never from literals (`ThemeTest` scans for `Color(0x` and `fontSize =`):
- [StraphangerTheme.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/theme/StraphangerTheme.kt) is the dark colour scheme and the shared button colours: `primaryButtonColors()` (MTA blue `primaryContainer`, white text), `quietButtonColors()` (tonal) and `confirmButtonColors()` (`MtaColors.ActionGreen`). `primary` is a light blue for text buttons, links and selected states; gold `tertiary` is for highlights only (the favourite star, direction headings).
- [Type.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/theme/Type.kt) is the type scale (body text at least 13 sp, labels at least 11 sp) and `TextStyle.tabular()` for numbers that change in place.
- [Dimens.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/theme/Dimens.kt) has the corner `Shapes` (4/8/12/16/28 dp) and `Spacing`.
- [MtaColors.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/theme/MtaColors.kt) holds what is not a scheme role: route colours, `Warning` (amber, not gold), `Success`, and the raw palette values that the Glance widget and the map's Canvas use outside a composition.
- Icons are Material Symbols vector drawables in `composeResources/drawable` (`ic_*`), used through `Res.drawable` and `painterResource`.

**State.** [StraphangerViewModel.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/StraphangerViewModel.kt) is a thin front. Its actions live in controllers that share one [StraphangerSession](../shared/src/commonMain/kotlin/com/straphanger/app/ui/StraphangerSession.kt) (the scope DAO writes run in, the DAO, the state flow and, once loaded, the network services):

| Controller | File |
|---|---|
| Tabs, map and stats choices | [ScreenNavigation.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/ScreenNavigation.kt) |
| Logging, reviewing and deleting rides | [RideLogging.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/RideLogging.kt) |
| Timeline import | [TimelineFileImport.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/TimelineFileImport.kt) |
| Backup and restore | [BackupActions.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/BackupActions.kt) |
| Passive capture | [PassiveCapture.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/PassiveCapture.kt) |
| Shared routes and notification rides | [CapturedRideRecorder.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/CapturedRideRecorder.kt) |

The UI state itself is [StraphangerUiState.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/StraphangerUiState.kt). One rule worth knowing: every DAO write runs on the view model's dispatcher; only Timeline parsing runs on the compute dispatcher. [FileFailures.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/FileFailures.kt) is where file and save failures become messages.

**Screens** (under [ui/](../shared/src/commonMain/kotlin/com/straphanger/app/ui/)):

- Map: [SubwayMapScreen.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/map/SubwayMapScreen.kt), with [MapControls.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/map/MapControls.kt) (the "Line colors" / "Heatmap" segmented buttons, the route `FilterChip`s and the zoom icon buttons) and [StationDetailSheet.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/map/StationDetailSheet.kt) (a non-modal bottom sheet, so a scrim never blocks panning; its Close button clears the selection), and [MapGeometry.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/map/MapGeometry.kt) (projection, pan and zoom, nearest-station hit test). The map borrows the MTA map's look without its artwork: everything is drawn from the GTFS network and the basemap. The projection has one scale for x and y (`unitPixels`, the canvas's shorter side), so the geography is not stretched; `MapViewport.scale` is pixels per projected unit, and `fitView`, taps and the basemap use it. [MapPalette.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/theme/MapPalette.kt) holds the canvas colours in two palettes, `Light` (the paper map) and `Dark`; `SubwayMapScreen` picks one with `isSystemInDarkTheme()` (a `palette` parameter lets tests force either), while the controls, chips and sheets stay in the dark app theme. Drawing is split by layer: [MapDrawing.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/map/MapDrawing.kt) (`drawSubwayMap`, basemap or grid), [MapTrackDrawing.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/map/MapTrackDrawing.kt), [MapStationDrawing.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/map/MapStationDrawing.kt) with [StationVisit.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/map/StationVisit.kt), and [MapLabels.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/map/MapLabels.kt). Drawing order is water, land, parks, roads, track, transfer bars, stations, pills, then names and bullets. **Track:** each segment carries `strands` ([TrackStrand.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/map/TrackStrand.kt)), one per trunk colour in a fixed global order and centred on the track, and a unit normal, both worked out once in `projectGeometry`. [StrandOrder.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/map/StrandOrder.kt) turns each normal (`orderSigns`): seeds face a fixed axis, and the sign spreads through stations to every segment that continues a corridor and shares two or more trunk colours, so the strands never swap sides from one segment to the next (`StrandOrderBundledTest` checks the whole network). A strand is ridden when any of its routes is in `segmentRoutesRidden`: ridden strands are full colour on a thin casing (paper map), the rest are blended toward the land (`unriddenFade`) and 0.8x as wide, the pale ones (N Q R W, L, G) on a thinner casing. Heatmap mode draws one centred strand per segment in the palette's ramp; a route filter draws only that route's strand, centred. **Stations** are sized as fractions of the strand width, growing with the visit (`StationVisit.all` works them out per station when the rides change); below `STATION_DETAIL_ZOOM` only hubs and visited stations are shown. A hub (`ProjectedStation.isHub`, from `transferHubs`) is a real transfer: a complex with several stops, or a junction where lines of two or more trunk colours meet, but not a stop that lines of two colours share on one track (the 2 and 5 in the Bronx); `TransferHubsBundledTest` checks this. The stops of a multi-stop complex (`transferGroups` in [RouteTerminal.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/map/RouteTerminal.kt), as station indices) are joined by bars, or drawn as one pill when they sit close together on screen. **Labels** are placed once per 5% zoom step (`placementZoom`), route filter and visit set, not per frame: `placeMapLabels` works in "placement pixels" (the projection at that zoom, no pan), measures names once (`MapLabelCache`, an array by station index), and `placeLabels` greedily keeps, by priority (selected, bullets, visited, then the number of lines at the complex, so Times Sq beats 72 St), the first of four spots (right, left, above, below) that overlaps no kept label and no station dot of equal or higher priority; the stops of one complex with one name keep only the first placed. Each frame `drawLabels` only moves the placed labels with the pan and drops those not wholly on the canvas or under the controls (whose bounds the overlay reports). A pinch keeps the placement of the zoom it started at until the zoom settles or the fingers lift; the buttons place at once. Hubs and visited stations are named from 1.5, all stations from 2.5, and terminal bullets (`routeTerminals`) appear from 2. The "i" button opens [MapLegend.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/map/MapLegend.kt) (`map_legend`), whose swatches use the map's own drawing in the current palette; it closes with its button, a tap outside or Back. The basemap's `BasemapPaths` are built once per basemap in unit-square coordinates: fills are drawn with the canvas scaled to the viewport, and roads are transformed into one reused path in screen pixels so their width does not change with zoom. The canvas is clipped to its bounds so the transformed fills cannot spill over the top app bar. The basemap is always drawn when it loads (the old grid is the fallback if it cannot). `MapView` holds zoom and pan: `zoomedAbout` keeps a chosen point fixed, so the +/− buttons zoom about the canvas centre and a pinch about where it began, and `fitView` opens the map fitted to the stations. The basemap colours are in `MapPalette`, and `MapColorsTest` checks that the lines and the heatmap keep their contrast on both palettes; `TrackStrandTest`, `StrandOrderBundledTest`, `MapLabelsTest` and `MapLabelCacheTest` cover strands, their order and label placement, and `MapStyleScreenTest` renders both palettes (counting land, ridden line, station fill and label halo pixels) and the legend.
- Stats: [StatsDashboardScreen.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/stats/StatsDashboardScreen.kt).
- Rides: [RidesAndCaptureScreen.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/rides/RidesAndCaptureScreen.kt) puts the tab together. The list is a `LazyColumn` ([RideList.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/rides/RideList.kt)) whose rows [RideListRow.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/rides/RideListRow.kt) builds: the needs-review banner, the line filter, a count, then the rides under a sticky heading per local day ([RideDay.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/rides/RideDay.kt): "Today", "Yesterday", "Mon, Nov 18", "Nov 18, 2025"). Rows are keyed by ride id, and a ride opened from a notification is scrolled to by its index. Swiping a ride away (`SwipeToDismissBox`), its Delete button or the screen reader's "Delete ride" action deletes it at once. `deleteRide` returns whether the deletion was saved: if not, the swiped row slides back and the storage banner explains; if so, `App` shows "Ride deleted" with Undo in the scaffold's snackbar, and Undo calls `restoreRide` with the deleted record, so the ride comes back with the same id and legs. The swipe state is deliberately not saved, since the list would otherwise restore a put-back ride swiped away. The "Log ride" floating button ([LogRideFab.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/rides/LogRideFab.kt)) is passed to the scaffold's `floatingActionButton` slot while the Rides tab shows, and opens [LogRideSheet.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/rides/LogRideSheet.kt) (a `ModalBottomSheet` shown while `isLogRideSheetOpen`): From, Change at and To (all null in `StraphangerUiState` until chosen; `openLogRideSheet` starts a new form), each picked in [StationPickerDialog.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/rides/StationPickerDialog.kt), and "Your trips" from [TripSuggestion.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/rides/TripSuggestion.kt), the rider's own trips ranked by how often and then how recently they were taken (rides still to review, and rides with two or more changes, are left out). The Map's "Log Ride From Here" and "Log Ride To Here" open the Rides tab with the sheet and that station filled in. [RideReview.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/rides/RideReview.kt) builds the needs-review choices from a ride's real candidates. On a ride with a change they are grouped by leg under "From <station>:" ([RideLegChoices.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/rides/RideLegChoices.kt), tags `confirm_candidate_<rideId>_leg<L>_<n>`): a tap selects a train for its leg, and the ride is stored once every leg that asks has one, so with one such leg one tap confirms. The choices made so far live in one `LegChoiceSelections` ([LegChoiceSelections.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/rides/LegChoiceSelections.kt)), remembered in `App` above the tabs, so the banner and the ride's row agree and switching tabs keeps them. A one-leg ride keeps its single row of buttons (`confirm_candidate_<rideId>_<n>`). Edit stations shows a "Which train?" group per leg that asks, headed "From <station>" on a trip with a change ([TripRouteOptions.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/rides/TripRouteOptions.kt)).
- Settings (ride capture, commute-alert permissions, import and backup, About; opened with the gear): [SettingsScreen.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/settings/SettingsScreen.kt), with one file per section beside it in `ui/settings/` and [BackupFiles.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/settings/BackupFiles.kt).
- About and licenses (pushed from Settings): [AboutScreen.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/about/AboutScreen.kt).
- Disclosures shown before any permission prompt: [DisclosureScreens.kt](../shared/src/commonMain/kotlin/com/straphanger/app/ui/permissions/DisclosureScreens.kt).

Every interactive element has a `testTag`; the instrumented tests find things by tag, so don't rename them casually.

**Diagnostics.** [DiagnosticsLog.kt](../shared/src/commonMain/kotlin/com/straphanger/app/diagnostics/DiagnosticsLog.kt) is a tiny logger for failures that were handled but shouldn't go unnoticed. The sink defaults to `println`; on Android it is pointed at `Log.w`. Nothing in the code catches an exception and discards it.

## 8. The Android app

Everything here is in [androidApp/src/main/kotlin/com/straphanger/app](../androidApp/src/main/kotlin/com/straphanger/app/).

- [StraphangerApplication.kt](../androidApp/src/main/kotlin/com/straphanger/app/StraphangerApplication.kt): sets the diagnostics sink at process start, so it covers receivers and the listener too.
- [MainActivity.kt](../androidApp/src/main/kotlin/com/straphanger/app/MainActivity.kt): takes the process's runtime from `CaptureRuntimeHolder` (which owns the registrar and the file-backed stores), reads the permission state on resume and passes both to `App()`. It also receives text shared from Google Maps and hands it to `SharedRouteInbox`, and opens the ride or commute a tapped notification names; none of these is repeated when the activity is recreated or reopened from recents.
- [capture/](../androidApp/src/main/kotlin/com/straphanger/app/capture/):
  - `AndroidGeofenceRegistrar`: registers the geofence window with Play services.
  - `GeofenceBroadcastReceiver`: appends station entries to the pending file, forwards events, and (if the app isn't running and you left the anchor) asks `BackgroundGeofenceRefresher` to register a new window using `goAsync()` and a 20-second timeout.
  - `BootCompletedReceiver`: re-registers geofences after a reboot if capture is on and the permissions are still granted, and calls `catchUp()`.
  - `CaptureRuntimeHolder`, `AlarmIdleCloseScheduler` and `IdleCloseReceiver`: the per-process runtime, and the alarm that closes an idle ride after the process has died (section 5d).
  - Commute alerts live in [commute/](../androidApp/src/main/kotlin/com/straphanger/app/commute/) (section 5f).
  - `GoogleMapsTransitNotificationListener`: reads only Google Maps navigation notifications and feeds the session tracker.
  - `NotificationAccess`, `PassiveCaptureStorage`, and [permissions/CapturePermissions.kt](../androidApp/src/main/kotlin/com/straphanger/app/permissions/CapturePermissions.kt): access checks and the persisted on/off choice (off by default).
- [AndroidManifest.xml](../androidApp/src/main/AndroidManifest.xml) declares the components. Auto Backup rules are in `res/xml`.

[androidApp/build.gradle.kts](../androidApp/build.gradle.kts) is where release engineering lives:

- **Versions.** `version.properties` gives `versionName`, `<major>.<PR number>` (major is 0 while in beta); the build derives `versionCode = major*1_000_000 + pr*1_000`. `./gradlew syncIosVersion` writes the same numbers for iOS.
- **Build types.** `debug` (suffix `.debug`), `releaseTest` (suffix `.releasetest`, a minified build used to run the device tests against R8 output) and `release` (`com.straphanger.app`, developer tools off).
- **Signing.** From `keystore.properties` or `STRAPHANGER_UPLOAD_*` environment variables. `checkReleaseSigning` fails the build when neither is present, unless you pass `-Pstraphanger.allowDebugSignedRelease=true`.
- **Shrinking.** R8 minify; keep rules in `proguard-rules.pro` (release) and `proguard-test-*.pro` (test-only, never in release).
- **Play.** Gradle Play Publisher reads the listing and release notes from `src/main/play`.

[.github/workflows](../.github/workflows) has CI (`ci.yml`: the `verify` job runs ktfmt, detekt, all host tests, the coverage minimum, the debug APK and lint; `emulator-tests` and `ios-tests` are separate jobs) and `release.yml` (runs on a `v*` tag, builds the signed bundle, publishes to Play internal testing). [RELEASING.md](RELEASING.md) is the step-by-step.

## 9. Tests

| Where | What | Run with |
|---|---|---|
| `shared/src/commonTest` | Unit tests on small fake networks: routing, stats, DAO, capture, view model. Use [FixedClock](../shared/src/commonTest/kotlin/com/straphanger/app/testutil/FixedClock.kt) and [TestNetwork](../shared/src/commonTest/kotlin/com/straphanger/app/testutil/TestNetwork.kt). | `./gradlew :shared:testAndroidHostTest` |
| `shared/src/androidHostTest` | Tests against the real bundled network: routing on real stations (for example 120 to 235 is one leg on the 2 or 3), passive rides, share text. | same |
| `shared/src/androidHostTest/.../*ScreenTest.kt`, `DisclosureScreensTest.kt` | Robolectric Compose tests of the real screens: [AppScreenTest](../shared/src/androidHostTest/kotlin/com/straphanger/app/AppScreenTest.kt) renders `App()` around a view model with an in-memory backend, a fixed clock and the bundled network, and the subclasses cover the app shell (top bar, tabs, Settings and Back), the Map, Stats, Rides, Settings, About, the disclosures, the storage and network error states, and system Back. They run on the JVM in seconds; the emulator tests below keep what only a device can show (real activity recreation, permissions, the licenses library). | same |
| `tools/gtfs-import/src/test` | The generator on a tiny GTFS feed. | `./gradlew :tools:gtfs-import:test` |
| `tools/basemap-import/src/test` | Simplification, road chaining and the basemap generator on tiny GeoJSON files, including a byte-identical second run. | `./gradlew :tools:basemap-import:test` |
| `androidApp/src/androidTest` | Compose UI tests on a device or emulator: [SubwayTrackerEmulatorTest](../androidApp/src/androidTest/kotlin/com/straphanger/app/SubwayTrackerEmulatorTest.kt) and [RidePersistenceEmulatorTest](../androidApp/src/androidTest/kotlin/com/straphanger/app/RidePersistenceEmulatorTest.kt). They run under the AndroidX Test Orchestrator, so every test starts with empty app data. | `./gradlew :androidApp:connectedDebugAndroidTest` |

Coverage: [Kover](https://github.com/Kotlin/kotlinx-kover) measures the host tests of `:shared` (`./gradlew :shared:koverHtmlReport`, then open `shared/build/reports/kover/html/index.html`; the XML is `shared/build/reports/kover/report.xml`). Line coverage was 95.4% when the minimum was set (95.5% with the basemap); `./gradlew koverVerify` fails below 92%. Raise the minimum when coverage rises for good.

Quality gates, all run in CI: `./gradlew ktfmtCheck detekt checkIosVersion`, then `./gradlew :shared:testAndroidHostTest :tools:gtfs-import:test :tools:basemap-import:test koverVerify :androidApp:assembleDebug :androidApp:lintDebug`. These two steps are the `verify` job in [ci.yml](../.github/workflows/ci.yml); the emulator tests and the iOS build are the separate `emulator-tests` and `ios-tests` jobs. Formatting is ktfmt (Google style, 100 columns). Detekt runs with no baseline and no suppressions; the few settings that differ from the defaults are in [detekt.yml](../config/detekt/detekt.yml), each with a reason.

## 10. Where to start reading

- **To understand the app:** `App.kt`, then `StraphangerViewModel.kt` and one controller (`RideLogging.kt` is the clearest).
- **To understand why a ride looks the way it does:** `TripResolver.kt`, then `RoutePathFinder.kt`.
- **To understand passive capture:** `DynamicGeofenceWindowManager.kt` (read the `PassiveRideReconstructor` comment first), then `PassiveCaptureCoordinator.kt`, then `GeofenceBroadcastReceiver.kt`.
- **To understand what can go wrong with saved data:** `SubwayDao.kt` and `RideSnapshotLoader.kt`.
- **To change the subway data:** `tools/gtfs-import/README.md`.
- **To change the basemap:** `tools/basemap-import/README.md`.

## Known gaps

- iOS has never been built; the `iosMain` code and `iosApp` are unverified (see the README status table).
- The notification listener and geofence capture are tested only with simulated input; [DEVICE-TESTING.md](DEVICE-TESTING.md) says how to check them on a phone.
- Route search does not filter by time of day, so a late-night trip can be routed on a line that isn't running.
