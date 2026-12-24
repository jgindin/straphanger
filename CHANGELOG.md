# Changelog

Newest first. The version matches `version.properties`. The Play release notes for each version go
in `androidApp/src/main/play/release-notes/en-US/default.txt` (500 characters at most).

## 0.48 (not yet released)

- No visible changes. Updated Kotlin to 2.5.0, Compose Multiplatform to 1.13.0 (the app now compiles against Android API 37.1), androidx Compose to 1.13.0, kotlinx-datetime to 0.9.0, ktor to 3.6.3 and ktfmt to 0.29.0.

## 0.42 (not yet released)

- The app follows your phone's light or dark setting. In light mode every screen is light, calm like the paper map: warm off-white backgrounds, white cards and near-black text, with MTA blue for buttons, links and selections. The map's controls, chips, legend and station sheet are light on the light map, and the status and navigation bar icons turn dark to match. Dark mode looks as before.

## 0.41 (not yet released)

- The map takes after the MTA map: a light paper map in light mode, a matching dark one in dark mode, parallel lines where they share track, station names, and a legend. Lines keep their official colours; the ones you have ridden are in full colour and the rest are lighter and thinner (the glow is gone). Where lines of different colours share track, each colour is its own strand, side by side, and the strands keep their order from one station to the next along a shared corridor. Stations are small white dots with an outline, the stops of one station are joined by a transfer bar (or drawn as one pill when they are close together), and the stations you passed through, boarded or left at are a little larger. Zoomed out, only transfer stations and the ones you have visited are shown. Zooming in names the big and visited stations first, then all of them (never on top of each other or of a more important station), with route bullets at the end of each line. The map is no longer stretched tall on a phone. The heatmap now runs from light to strong in one colour scale and draws one line per track. The new "i" button beside the zoom buttons opens a legend, including the heatmap's ride counts in heatmap mode; Back closes it. The app's controls stay dark.

## 0.40 (not yet released)

- Status shows the stations near you and opens the nearest one. When the app already has location permission (from station geofences), a "Near you" card at the top of Status lists up to two stations within 400 m with their lines and distance ("150 m"); tap one to see its trains. The nearest opens by itself when you haven't picked a station yet, and never replaces one you picked. The location is looked up when Status opens and when you refresh it. Without permission, with location off or with no station nearby, Status looks as before. The app does not ask for permission for this.

## 0.37 (not yet released)

- Fix: a ride with a change no longer guesses the local for its first leg. Each leg's express or local guess now uses that leg's own share of the ride's time, not the whole ride's, so 14 St to 242 St by the A and then the 1 is stored on the A, not the C.
- Express or local is asked on every leg of a ride, not only on rides with one leg. In the review banner and the ride's row, each leg that asks has its own choices under where it starts ("From 14 St:"), such as "A Express · 22 min" and "C Local · 40 min". Tap one per leg; the ride is saved when every leg has a choice, so a ride with one such leg still takes one tap. "Looks right" keeps the app's guesses.
- Edit stations offers "Which train?" for each leg that has an express and a local, headed by the station the leg starts from.

## 0.32 (not yet released)

- Status: pull the list down to refresh the arrivals; the Refresh button is still there.
- Map: the two colour modes are now a segmented button ("Line colors" and "Heatmap"), the line filter is a row of chips with each line's bullet, the + and - buttons are icons with tooltips, and tapping a station shows a sheet with a drag handle and a Close button instead of a bare panel. The sheet is not modal, so the map can still be panned behind it.
- Stats: the "NYC Subway System Analytics" title is gone, the cards are titled "Counting stations", "Lines", "Boroughs", "Top stations", "Monthly miles" and "Achievements" (with "x of y" beside it), the station counting choices are segmented buttons, and unlocked achievements show a check icon.
- The station search on Status and in the Log ride sheet has a search icon and a Clear button. The Settings gear shows a tooltip.

## 0.31 (not yet released)

- The Rides tab is now just your rides, grouped by day under "Today", "Yesterday" and the date, with the count of rides at the top. With no rides yet it says how to add one.
- A "Log ride" button at the bottom right opens a sheet to log a ride, starting empty: tap From, Change at (optional) or To and search for the station. "Log ride" is available once From and To are two different stations. "Your trips" offers the trips you take most, and most recently, in one tap; the made-up sample trips and the preset starting stations are gone.
- "Log Ride From Here" and "Log Ride To Here" on the map open that sheet with just that station filled in.
- Swipe a ride to the left to delete it, then tap Undo to bring it back. The Delete button also deletes at once with Undo, and no longer asks first. Only the most recent deletion can be undone: deleting another ride makes the one before final. If the deletion cannot be saved, the ride stays and the storage warning says why.

## 0.30 (not yet released)

- Settings is now a proper page with four sections: Ride capture (the three switches; tap anywhere on a row to flip it), Commute alerts, Your data (import a Google Maps Timeline, export a backup, restore from a backup) and About.
- Commute alerts shows whether notifications and exact alarms are allowed. When one is blocked it shows a warning, and tapping the row opens the system setting that fixes it.
- The numbered cards and the separate "Import & Backup" heading are gone; the top bar already says "Settings".

## 0.29 (not yet released)

- Four tabs with icons along the bottom: Status, Map, Rides and Stats. The app now opens on Status. The Rides tab shows a badge with the number of rides that need review.
- A bar at the top names the screen you are on. Import & Backup has moved to Settings, opened with the gear at the top right.
- The header with your ride, mile and unique-mile totals is gone; the same totals are at the top of the Stats tab.
- Back (the arrow at the top left, or the phone's Back) works through Settings and About: Back from About returns to Settings, and Back from Settings returns to the tab you were on, with the map's zoom and the lists' scroll positions as you left them. A tapped ride notification closes Settings and opens the Rides tab.

## 0.28 (not yet released)

- Larger, consistent text across the app: one type scale, with nothing smaller than 13 sp for body text.
- Text buttons and links are a readable light blue, and tappable text is now a proper button with a larger touch target.
- Icons for favourite (a star), back and clearing the line filter, in place of text symbols.
- Gold is kept for highlights (header totals, the favourite star, direction headings); warnings such as a failed refresh or a ride that needs review are amber.

## 0.27 (not yet released)

- Status tab: tapping a favorite station opens its arrivals in that favorite's place in the list, instead of moving it below the other favorites.

## 0.26 (not yet released)

- Commute widget: a home-screen widget that shows the next live departures for the commutes you pick, and refreshes itself during the commute's window. Place as many as you like; each opens a "Choose commutes" screen (and can be reconfigured from the launcher's widget settings). The default size is 3×2; two commutes are shown when the widget is at least 200 dp tall and two windows overlap. Each commute shows the line's coloured bullet, the station, the direction, and its next departures, the next one large.
- Commutes have an optional "Show on widget until" time. The window runs from the alert time to that time on the commute's days (an end at or before the start runs past midnight), and the Commutes list shows it, such as "Weekdays 7:45–8:30". A commute with no end time is not shown on the widget.
- During a window the widget refreshes every 2 minutes while the screen is on. With the screen off it does not wake the phone, so a refresh comes within seconds of waking it. With "Alarms & reminders" allowed refreshes are on time; without it a refresh, and the start of a window, may be up to about 10 minutes late.
- Times stay on the widget for 15 minutes. When it has no times from the last 15 minutes it says "Tap to refresh", and outside a window it fetches only when tapped. If the last fetch failed it says "Couldn't get train times" for up to 15 minutes after the failure. The station line has a refresh icon, and the direction line shows "Updated 7:52". Tapping a row opens that station filtered to the line and direction.
- The commute editor's time and "Show on widget until" are now buttons that open Material's clock-face time picker (OK, Cancel, and Clear for the end time), instead of typed hour and minute fields.
- Commute times follow the phone's 12/24-hour setting: the Commutes list ("Weekdays 7:45 AM–8:30 AM"), the editor, the time picker, the widget's "Choose commutes" screen and the widget's "Updated 7:52 AM". iOS shows 12-hour times for now.
- The departures in the commute alert notification now read "3 min · 9 min · 14 min" (they were "3, 9, 14 min"), the same as on the widget.

## 0.25 (not yet released)

- Commute alerts: on a station's arrivals card on the Status tab, "Add commute alert" sets one line, one direction, the days (Monday to Friday by default) and a time (8:00 by default). At that time on those days the phone shows one notification with the next live departures, such as "A Southbound · 168 St" and "3, 9, 14 min", with the first service alert for that line if there is one. "See trains", or tapping the notification, opens the Status tab on that station showing only that line and direction; "Show all" clears it. A Commutes section at the top of the Status tab lists every commute with an on/off switch; tap one to edit or delete it. Alerts are posted on the new "Commute alerts" channel, even with the app closed, and are set again after a reboot, an app update or a clock or time zone change.
- Saving the first commute asks for notifications (Android 13 and later), then opens "Alarms & reminders" so alerts come on the minute. Without it they may be a few minutes late, and the Commutes section says so. An alert more than 15 minutes late (phone off) is skipped.

## 0.24 (not yet released)

- Notifications: turn on "Notify me when a ride is recorded" on the Data sources screen (off by default; Android 13 and later asks for permission, and when notifications are blocked the switch opens the system settings). When passive capture or Google Maps navigation records a ride, a notification on the "Rides recorded" channel shows it, such as "A · 14 St → 168 St" and "32 min", even with the app closed. A ride that needs review says "Express or local? Tap to confirm". A passive capture ride is notified about 6 to 15 minutes after it ends, because that is how long it takes to detect that the ride has ended; a Google Maps navigation ride is notified when navigation ends. Tapping it opens the Rides tab with that ride highlighted. If notifications are blocked in system settings while the switch is on, allowing them there later brings ride notifications back.
- An idle ride now closes on a system alarm when the app is not running.

## 0.23 (not yet released)

- Rides to review: "Looks right" (was "Keep as is") marks a ride as correct, and the review buttons also appear on the ride in the list.
- The review box shows each ride's date and time.
- "Combine with next ride" joins two rides that are really one trip, such as 168 St → 103 St and 103 St → 14 St, into a single ride.
- Edit stations: after choosing the stations, choose which train it was (for example A Express or C Local), or let the app decide.

## 0.22 (not yet released)

- Map: every line is drawn in its MTA colour, ridden or not (ridden ones are thicker with a glow); water is dark blue, land lighter charcoal and parks green; stations and line widths are bigger and scale with the screen.

## 0.21 (not yet released)

- Edit stations: every station is offered, so "14" finds the 14 St on the A/C/E as well as the 1/2/3 and F/M ones. Stations nearest the one being replaced come first, with their lines and distance, and the dialog uses the app's dark colours.

## 0.20 (not yet released)

- Status tab: star a station to keep it as a favorite. Favorites are listed above the search box and open with one tap. They are kept on the device in `favorite-stations.json` and are not part of backups.

## 0.19 (not yet released)

- Status tab: pick a station to see the next trains in each direction, with the MTA's current service alerts (delays first, planned work on request).
- Map: pinch to zoom and drag after zooming work; track, stations and dark line colours are easier to see.
- The version is `0.<pull request number>`, shown on the About screen.

- Subway map, ride statistics and a ride list, with the network generated from the MTA GTFS feed.
- Manual ride logging, Google Maps Timeline import, and shared Google Maps route text.
- Optional passive capture with station geofences, and Google Maps navigation notifications.
- Backup and restore as a file you choose.
- Rides are saved to a file with a backup copy; a damaged file is set aside instead of overwritten.
