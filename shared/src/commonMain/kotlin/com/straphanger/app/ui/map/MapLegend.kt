package com.straphanger.app.ui.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.straphanger.app.ui.MapColorMode
import com.straphanger.app.ui.theme.MapPalette
import com.straphanger.app.ui.theme.MtaColors
import com.straphanger.app.ui.theme.Spacing
import org.jetbrains.compose.resources.painterResource
import straphanger.shared.generated.resources.Res
import straphanger.shared.generated.resources.ic_close

/**
 * What the map's marks mean, drawn in the current [palette]: stations, transfers, visited stations,
 * ridden and not yet ridden lines, and in heatmap mode the ride counts. Closes with its button or a
 * tap outside the card.
 */
@Composable
internal fun BoxScope.MapLegend(palette: MapPalette, mode: MapColorMode, onClose: () -> Unit) {
  Box(
    modifier =
      Modifier.matchParentSize()
        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
        .pointerInput(Unit) { detectTapGestures { onClose() } }
        .testTag("map_legend_scrim"),
    contentAlignment = Alignment.Center,
  ) {
    Card(
      modifier =
        Modifier.widthIn(max = 320.dp)
          .padding(Spacing.lg)
          // Taps on the card itself do not close it.
          .pointerInput(Unit) { detectTapGestures {} }
          .testTag("map_legend"),
    ) {
      Column(modifier = Modifier.padding(Spacing.md)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            "Legend",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = onClose, modifier = Modifier.testTag("map_legend_close")) {
            Icon(painterResource(Res.drawable.ic_close), contentDescription = "Close legend")
          }
        }
        LegendRows(palette, mode)
      }
    }
  }
}

@Composable
private fun LegendRows(palette: MapPalette, mode: MapColorMode) {
  val sampleLines = listOf(MtaColors.routeColor("A"), MtaColors.routeColor("N"))
  Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
    LegendRow(palette, "Station") { sampleStation(StationVisit.Plain, it) }
    LegendRow(palette, "Transfer between stops") {
      val w = strandWidthPx(density, SWATCH_ZOOM)
      val a = Offset(size.width * 0.3f, size.height / 2)
      val b = Offset(size.width * 0.7f, size.height / 2)
      drawTransferBar(a, b, BAR_HALF_WIDTH * w, BAR_OUTLINE * w, it)
      StationVisit.Plain.draw(this, true, a, w, it)
      StationVisit.Plain.draw(this, true, b, w, it)
    }
    LegendRow(palette, "Station you've been through") { sampleStation(StationVisit.Visited, it) }
    LegendRow(palette, "Station you boarded or left at") {
      sampleStation(StationVisit.BoardedOrExited, it)
    }
    when (mode) {
      MapColorMode.OFFICIAL_MTA_COLORS -> {
        LegendRow(palette, "Line you've ridden") {
          sampleStrands(sampleLines.map(it::lineColor), ridden = true, it, sampleLines)
        }
        LegendRow(palette, "Not yet ridden") {
          sampleStrands(sampleLines.map(it::faded), ridden = false, it, sampleLines)
        }
      }
      MapColorMode.FREQUENCY_HEATMAP -> {
        HEATMAP_COUNTS.forEach { (count, label) ->
          LegendRow(palette, label) {
            sampleStrands(listOf(it.heatmapColor(count)), ridden = true, it)
          }
        }
        LegendRow(palette, "Not yet ridden") {
          sampleStrands(listOf(it.faded(it.heatmapUnridden)), ridden = false, it)
        }
      }
    }
  }
}

private const val SWATCH_INSET_DP = 4f

/** The legend's swatches are drawn as the map is at this zoom. */
private const val SWATCH_ZOOM = 1.5f

/** A ride count from each heatmap band, with how the legend names the band. */
private val HEATMAP_COUNTS =
  listOf(1 to "Ridden once", 2 to "2-3 rides", 4 to "4-5 rides", 6 to "6 or more rides")

/** A swatch drawn on the palette's land beside its [label]. */
@Composable
private fun LegendRow(palette: MapPalette, label: String, sample: DrawScope.(MapPalette) -> Unit) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
  ) {
    Canvas(
      modifier =
        Modifier.size(width = 44.dp, height = 20.dp)
          .clip(MaterialTheme.shapes.extraSmall)
          .background(palette.land),
    ) {
      sample(palette)
    }
    Text(label, style = MaterialTheme.typography.bodyMedium)
  }
}

private fun DrawScope.sampleStation(visit: StationVisit, palette: MapPalette) {
  val center = Offset(size.width / 2, size.height / 2)
  visit.draw(this, isTransferHub = false, center, strandWidthPx(density, SWATCH_ZOOM), palette)
}

/**
 * Parallel strands across the swatch, drawn as the map draws them: ridden ones full width on their
 * casing, the rest thinner with the pale ones ([official] colours) on the thinner casing.
 */
private fun DrawScope.sampleStrands(
  colors: List<Color>,
  ridden: Boolean,
  palette: MapPalette,
  official: List<Color> = colors,
) {
  val full = strandWidthPx(density, SWATCH_ZOOM)
  val px = full / STRAND_WIDTH
  val pitch = full + STRAND_GAP * px
  val width = if (ridden) full else full * UNRIDDEN_WIDTH
  val inset = SWATCH_INSET_DP * density
  val slots = strandSlots(colors.size)
  for (pass in 0..1) {
    slots.forEachIndexed { i, slot ->
      val y = size.height / 2 + slot * pitch
      val casing =
        if (ridden) palette.lineCasing?.let { it to width + 2 * CASING_WIDTH * px }
        else
          palette.unriddenCasing
            ?.takeIf { palette.isPale(official[i]) }
            ?.let { it to width + 2 * UNRIDDEN_CASING_WIDTH * px }
      val (color, stroke) = if (pass == 0) casing ?: return@forEachIndexed else colors[i] to width
      drawLine(
        color,
        Offset(inset, y),
        Offset(size.width - inset, y),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
      )
    }
  }
}
