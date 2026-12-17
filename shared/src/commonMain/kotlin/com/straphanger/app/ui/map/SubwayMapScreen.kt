package com.straphanger.app.ui.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import com.straphanger.app.data.gtfs.SubwayNetworkData
import com.straphanger.app.ui.MapColorMode
import com.straphanger.app.ui.StraphangerUiState
import com.straphanger.app.ui.theme.LocalStraphangerDark
import com.straphanger.app.ui.theme.MapPalette
import kotlinx.coroutines.delay

private const val MIN_ZOOM = 0.5f
private const val MAX_ZOOM = 5.0f
private const val ZOOM_STEP = 1.25f
private const val TAP_RADIUS_PX = 48f
private const val FIT_EDGE_DP = 8f
private const val FIT_TOP_DP = 112f
private const val LABEL_SETTLE_MS = 150L

/** The fitted opening view, once the canvas has a size. */
@Composable
private fun rememberOpeningView(geometry: PreProjectedMapGeometry, canvasSize: IntSize): MapView? {
  val density = LocalDensity.current.density
  return remember(geometry, canvasSize, density) {
    if (canvasSize.width == 0) null
    else initialMapView(geometry, canvasSize.width.toFloat(), canvasSize.height.toFloat(), density)
  }
}

/**
 * The view the map opens with: all stations fitted to a canvas of [width] by [height] pixels at
 * screen density [density], with the controls along the top left clear.
 */
internal fun initialMapView(
  geometry: PreProjectedMapGeometry,
  width: Float,
  height: Float,
  density: Float,
): MapView? {
  val bounds = geometry.bounds() ?: return null
  val edge = FIT_EDGE_DP * density
  return fitView(bounds, width, height, Insets(edge, FIT_TOP_DP * density, edge, edge))
}

@Composable
fun SubwayMapScreen(
  uiState: StraphangerUiState,
  network: SubwayNetworkData,
  onColorModeChange: (MapColorMode) -> Unit,
  onRouteFilterSelect: (String?) -> Unit,
  onStationSelect: (String?) -> Unit,
  onStartRideFromStation: (String) -> Unit,
  onEndRideAtStation: (String) -> Unit,
  palette: MapPalette = if (LocalStraphangerDark.current) MapPalette.Dark else MapPalette.Light,
) {
  val projectedGeometry = remember(network) { projectGeometry(network) }
  val basemapPaths = remember(uiState.basemap) { uiState.basemap?.let(::BasemapPaths) }
  var canvasSize by remember { mutableStateOf(IntSize.Zero) }
  // Saveable, so the zoom and pan survive Settings being pushed over the map.
  var gestureView by rememberSaveable(stateSaver = MapView.Saver) { mutableStateOf(null) }
  // Until the user moves the map it is fitted to the network; the controls at the top are left
  // clear.
  val fitted = rememberOpeningView(projectedGeometry, canvasSize)
  val view = gestureView ?: fitted ?: MapView(1f, Offset.Zero)
  var legendOpen by rememberSaveable { mutableStateOf(false) }
  LegendBackHandler(legendOpen) { legendOpen = false }
  val layers = rememberMapLayers(uiState, projectedGeometry, palette)
  var pinchStartZoom by rememberPinchStartZoom(view.zoom)
  val labels =
    rememberLabelPlacement(projectedGeometry, layers, pinchStartZoom ?: view.zoom, canvasSize)
  var controlsArea by remember { mutableStateOf(Rect.Zero) }
  var sideArea by remember { mutableStateOf(Rect.Zero) }
  val selectedStation =
    remember(uiState.selectedStationId, network) {
      network.stations.firstOrNull { it.id == uiState.selectedStationId }
    }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .onSizeChanged { canvasSize = it }
        .testTag("subway_map_screen"),
  ) {
    SubwayMapCanvas(
      geometry = projectedGeometry,
      layers = layers,
      basemap = basemapPaths,
      labels = labels,
      controls = listOf(controlsArea, sideArea),
      view = view,
      onTransform = { centroid, pan, gestureZoom ->
        if (gestureZoom != 1f && pinchStartZoom == null) pinchStartZoom = view.zoom
        gestureView = view.zoomedAbout(gestureZoom, centroid, MIN_ZOOM, MAX_ZOOM).pannedBy(pan)
      },
      onStationSelect = onStationSelect,
      onGestureEnd = { pinchStartZoom = null },
    )
    MapControlsOverlay(uiState, onColorModeChange, onRouteFilterSelect) { controlsArea = it }
    val centre = Offset(canvasSize.width / 2f, canvasSize.height / 2f)
    MapSideControls(
      onZoomIn = { gestureView = view.zoomedAbout(ZOOM_STEP, centre, MIN_ZOOM, MAX_ZOOM) },
      onZoomOut = { gestureView = view.zoomedAbout(1 / ZOOM_STEP, centre, MIN_ZOOM, MAX_ZOOM) },
      onLegend = { legendOpen = true },
      onBounds = { sideArea = it },
    )
    if (selectedStation != null) {
      StationDetailSheet(
        station = selectedStation,
        stats = uiState.stats,
        onClose = { onStationSelect(null) },
        onStartRideFromStation = onStartRideFromStation,
        onEndRideAtStation = onEndRideAtStation,
      )
    }
    if (legendOpen) MapLegend(palette, uiState.mapColorMode, onClose = { legendOpen = false })
  }
}

@Composable
private fun SubwayMapCanvas(
  geometry: PreProjectedMapGeometry,
  layers: MapLayers,
  basemap: BasemapPaths?,
  labels: LabelPlacement?,
  controls: List<Rect>,
  view: MapView,
  onTransform: (centroid: Offset, pan: Offset, zoom: Float) -> Unit,
  onStationSelect: (String?) -> Unit,
  onGestureEnd: () -> Unit,
) {
  // The gesture detector outlives recompositions, so it must call the latest callback; the first
  // one holds the view the map opened with and would snap the map back on every gesture.
  val latestOnTransform by rememberUpdatedState(onTransform)
  Canvas(
    modifier =
      // Clipped: the basemap's fills are drawn with the canvas transformed and would otherwise
      // spill over the app header.
      Modifier.fillMaxSize()
        .clipToBounds()
        .testTag("subway_map_canvas")
        .pointerInput(Unit) {
          detectTransformGestures { centroid, pan, gestureZoom, _ ->
            latestOnTransform(centroid, pan, gestureZoom)
          }
        }
        .pointerInput(Unit) { awaitGestureEnds(onGestureEnd) }
        .pointerInput(view) {
          detectTapGestures { tapPos ->
            val viewport = MapViewport(size.width.toFloat(), size.height.toFloat(), view)
            geometry.nearestStation(viewport, tapPos)?.let { (nearest, distance) ->
              onStationSelect(nearest.station.id.takeIf { distance <= TAP_RADIUS_PX })
            }
          }
        },
  ) {
    val viewport = MapViewport(size.width, size.height, view)
    drawSubwayMap(geometry, viewport, layers, basemap, labels, controls)
  }
}

/**
 * The station names and bullets for [zoom], placed again only when it moves a [placementZoom] step.
 */
@Composable
private fun rememberLabelPlacement(
  geometry: PreProjectedMapGeometry,
  layers: MapLayers,
  zoom: Float,
  canvasSize: IntSize,
): LabelPlacement? {
  val density = LocalDensity.current.density
  val measurer = rememberTextMeasurer()
  val cache =
    remember(measurer, geometry) {
      MapLabelCache(geometry.stations.size) { text, style ->
        measurer.measure(text, style, softWrap = false, maxLines = 1)
      }
    }
  val step = placementZoom(zoom)
  val unit = unitPixels(canvasSize.width.toFloat(), canvasSize.height.toFloat())
  return remember(geometry, step, unit, density, layers.selectedRoute, layers.visits, cache) {
    if (unit <= 0f) null else placeMapLabels(geometry, layers, cache, unit, step, density)
  }
}

/** System Back closes the legend while it is open. */
@OptIn(ExperimentalComposeUiApi::class) // ui-backhandler's BackHandler is experimental in CMP 1.12
@Composable
private fun LegendBackHandler(open: Boolean, onClose: () -> Unit) {
  // Registered before the legend's content, like the app's back stack handler.
  BackHandler(enabled = open, onBack = onClose)
}

/** What the map shows, with each station's visit worked out only when the rides change. */
@Composable
private fun rememberMapLayers(
  uiState: StraphangerUiState,
  geometry: PreProjectedMapGeometry,
  palette: MapPalette,
): MapLayers {
  val visits =
    remember(geometry, uiState.stats, uiState.selectedStationId) {
      StationVisit.all(geometry, uiState.stats, uiState.selectedStationId)
    }
  return MapLayers(
    stats = uiState.stats,
    colorMode = uiState.mapColorMode,
    selectedRoute = uiState.selectedRouteFilter,
    selectedStationId = uiState.selectedStationId,
    palette = palette,
    visits = visits,
  )
}

/**
 * The zoom a pinch started at, whose label placement is kept during the pinch: cleared once the
 * zoom has not changed for [LABEL_SETTLE_MS], or when the fingers lift (even a pinch held at the
 * zoom limit, which never changes the zoom). The buttons' steps place labels at once.
 */
@Composable
private fun rememberPinchStartZoom(zoom: Float): MutableState<Float?> {
  val state = remember { mutableStateOf<Float?>(null) }
  LaunchedEffect(zoom) {
    delay(LABEL_SETTLE_MS)
    state.value = null
  }
  return state
}

/** Calls [onEnd] each time the last finger of a gesture lifts, without consuming anything. */
private suspend fun PointerInputScope.awaitGestureEnds(onEnd: () -> Unit) {
  awaitEachGesture {
    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
    do {
      val event = awaitPointerEvent(PointerEventPass.Final)
    } while (event.changes.any { it.pressed })
    onEnd()
  }
}
