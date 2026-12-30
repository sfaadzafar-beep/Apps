package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.IvHistoryPoint
import com.example.model.IvRankState
import com.example.model.OptionsChainState
import com.example.ui.theme.MarketTheme
import com.example.ui.theme.MonoFontFamily
import com.example.util.Formatters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

private val IvLowGreen = Color(0xFF10B981)
private val IvNormalCyan = Color(0xFF22D3EE)
private val IvElevatedAmber = Color(0xFFF59E0B)
private val IvHighRed = Color(0xFFEF4444)

private data class StrikeActivity(
  val strike: Double,
  val callOi: Long,
  val putOi: Long,
  val callVol: Long,
  val putVol: Long,
) {
  val totalOi: Long get() = callOi + putOi
  val totalVol: Long get() = callVol + putVol
  val oiPcr: Double? get() = if (callOi > 0L) putOi.toDouble() / callOi.toDouble() else null
  val volPcr: Double? get() = if (callVol > 0L) putVol.toDouble() / callVol.toDouble() else null
}

private fun buildStrikeWindow(
  chain: OptionsChainState,
  spotPrice: Double,
  maxStrikes: Int = 15,
): List<StrikeActivity> {
  val callByStrike = chain.calls.associateBy { it.strike }
  val putByStrike = chain.puts.associateBy { it.strike }
  val allStrikes = (callByStrike.keys + putByStrike.keys).sorted()
  if (allStrikes.isEmpty()) return emptyList()

  val all = allStrikes.map { strike ->
    val c = callByStrike[strike]
    val p = putByStrike[strike]
    StrikeActivity(
      strike = strike,
      callOi = (c?.openInterest ?: 0L).coerceAtLeast(0L),
      putOi = (p?.openInterest ?: 0L).coerceAtLeast(0L),
      callVol = (c?.volume ?: 0L).coerceAtLeast(0L),
      putVol = (p?.volume ?: 0L).coerceAtLeast(0L),
    )
  }

  if (all.size <= maxStrikes) return all
  return if (spotPrice > 0.0) {
    val atmIdx = all.indices.minByOrNull { abs(all[it].strike - spotPrice) } ?: (all.size / 2)
    val half = maxStrikes / 2
    val start = (atmIdx - half).coerceAtLeast(0)
    val end = (start + maxStrikes).coerceAtMost(all.size)
    val adjStart = (end - maxStrikes).coerceAtLeast(0)
    all.subList(adjStart, end)
  } else {
    all.sortedByDescending { it.totalOi + it.totalVol }.take(maxStrikes).sortedBy { it.strike }
  }
}

private fun estimateMaxPainStrike(chain: OptionsChainState): Double? {
  val callByStrike = chain.calls.associateBy { it.strike }
  val putByStrike = chain.puts.associateBy { it.strike }
  val strikes = (callByStrike.keys + putByStrike.keys).sorted()
  if (strikes.isEmpty()) return null
  val totalOi = chain.calls.sumOf { it.openInterest.coerceAtLeast(0L) } +
    chain.puts.sumOf { it.openInterest.coerceAtLeast(0L) }
  if (totalOi <= 0L) return null

  var bestStrike = strikes.first()
  var minPain = Double.MAX_VALUE
  for (candidate in strikes) {
    var pain = 0.0
    for (k in strikes) {
      val cOi = (callByStrike[k]?.openInterest ?: 0L).coerceAtLeast(0L)
      val pOi = (putByStrike[k]?.openInterest ?: 0L).coerceAtLeast(0L)
      if (candidate > k && cOi > 0L) pain += (candidate - k) * cOi.toDouble()
      if (candidate < k && pOi > 0L) pain += (k - candidate) * pOi.toDouble()
    }
    if (pain < minPain) {
      minPain = pain
      bestStrike = candidate
    }
  }
  return bestStrike
}

private fun computeLiveAtmIvPct(chain: OptionsChainState, spotPrice: Double): Pair<Double?, String> {
  val validCalls = chain.calls.filter { it.impliedVolatility > 0.005 && it.impliedVolatility < 10.0 }
  val validPuts = chain.puts.filter { it.impliedVolatility > 0.005 && it.impliedVolatility < 10.0 }
  if (validCalls.isEmpty() && validPuts.isEmpty()) return null to "HV30 Proxy"

  if (spotPrice > 0.0) {
    val atmCall = validCalls.minByOrNull { abs(it.strike - spotPrice) }
    val atmPut = validPuts.minByOrNull { abs(it.strike - spotPrice) }
    val vals = listOfNotNull(atmCall?.impliedVolatility, atmPut?.impliedVolatility)
    if (vals.isNotEmpty()) {
      return (vals.average() * 100.0) to "ATM IV"
    }
  }
  val allValid = (validCalls + validPuts).map { it.impliedVolatility }.sorted()
  val median = allValid[allValid.size / 2]
  return (median * 100.0) to "Median IV"
}

private fun pcrSentiment(ratio: Double?): Pair<String, Color> = when {
  ratio == null -> "N/A" to Color(0xFF94A3B8)
  ratio < 0.70 -> "BULLISH" to IvLowGreen
  ratio <= 1.00 -> "NEUTRAL" to IvElevatedAmber
  else -> "BEARISH" to IvHighRed
}

private fun formatMonthYear(epochSec: Long): String {
  val fmt = SimpleDateFormat("MMM", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
  return fmt.format(Date(epochSec * 1000L))
}

private fun formatShortDate(epochSec: Long): String {
  val fmt = SimpleDateFormat("MMM d, yy", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
  return fmt.format(Date(epochSec * 1000L))
}

@Composable
private fun SegmentedModeToggle(
  leftLabel: String,
  rightLabel: String,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  leftTag: String,
  rightTag: String,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  Row(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .background(MaterialTheme.colorScheme.surfaceContainerHigh)
      .padding(3.dp),
    horizontalArrangement = Arrangement.spacedBy(3.dp),
  ) {
    listOf(leftLabel to leftTag, rightLabel to rightTag).forEachIndexed { idx, (label, tag) ->
      val selected = idx == selectedIndex
      Box(
        modifier = Modifier
          .weight(1f)
          .height(48.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
          .clickable { onSelect(idx) }
          .testTag(tag),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelMedium.copy(
            color = if (selected) MaterialTheme.colorScheme.secondary else market.textMuted,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
          ),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

// ---------------------------------------------------------------------------
// 1. Put-Call Ratio (PCR) Card
// ---------------------------------------------------------------------------

@Composable
fun PutCallRatioCard(
  chain: OptionsChainState,
  spotPrice: Double,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  var modeIndex by rememberSaveable { mutableIntStateOf(0) } // 0 = OI, 1 = Volume
  var selectedStrikeIdx by remember(chain.selectedExpiration, modeIndex, chain.calls.size, chain.puts.size) {
    mutableStateOf<Int?>(null)
  }

  val totalCallOi = remember(chain.calls) { chain.calls.sumOf { it.openInterest.coerceAtLeast(0L) } }
  val totalPutOi = remember(chain.puts) { chain.puts.sumOf { it.openInterest.coerceAtLeast(0L) } }
  val totalCallVol = remember(chain.calls) { chain.calls.sumOf { it.volume.coerceAtLeast(0L) } }
  val totalPutVol = remember(chain.puts) { chain.puts.sumOf { it.volume.coerceAtLeast(0L) } }

  val oiPcr = if (totalCallOi > 0L) totalPutOi.toDouble() / totalCallOi.toDouble() else null
  val volPcr = if (totalCallVol > 0L) totalPutVol.toDouble() / totalCallVol.toDouble() else null
  val maxPain = remember(chain.calls, chain.puts) { estimateMaxPainStrike(chain) }
  val strikes = remember(chain.calls, chain.puts, spotPrice) { buildStrikeWindow(chain, spotPrice, maxStrikes = 13) }

  val expiryLabel = chain.selectedExpiration?.let { Formatters.optionExpiry(it) } ?: "Selected Expiry"
  val (oiTag, oiColor) = pcrSentiment(oiPcr)
  val (volTag, volColor) = pcrSentiment(volPcr)

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, market.subtleBorder),
    modifier = modifier
      .fillMaxWidth()
      .testTag("options_pcr_card"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Outlined.Analytics,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(19.dp),
          )
          Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
              text = stringResource(R.string.options_pcr_title),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
            Text(
              text = "${chain.symbol.ticker} • $expiryLabel expiry • Live chain skew",
              style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
            )
          }
        }
        if (maxPain != null) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(MaterialTheme.colorScheme.surfaceContainerHigh)
              .padding(horizontal = 8.dp, vertical = 4.dp),
          ) {
            Text(
              text = "MAX PAIN $${Formatters.strike(maxPain)}",
              style = MaterialTheme.typography.labelSmall.copy(
                color = MaterialTheme.colorScheme.secondary,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
              ),
            )
          }
        }
      }

      // Headline OI PCR & Volume PCR tiles
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        PcrSummaryTile(
          label = "OI PCR",
          ratio = oiPcr,
          sentiment = oiTag,
          accent = oiColor,
          puts = totalPutOi,
          calls = totalCallOi,
          modifier = Modifier.weight(1f),
        )
        PcrSummaryTile(
          label = "VOLUME PCR",
          ratio = volPcr,
          sentiment = volTag,
          accent = volColor,
          puts = totalPutVol,
          calls = totalCallVol,
          modifier = Modifier.weight(1f),
        )
      }

      // Toggle for By-Strike PCR chart
      SegmentedModeToggle(
        leftLabel = "OI Ratio / Strike",
        rightLabel = "Vol Ratio / Strike",
        selectedIndex = modeIndex,
        onSelect = { modeIndex = it },
        leftTag = "pcr_mode_oi",
        rightTag = "pcr_mode_vol",
        modifier = Modifier.fillMaxWidth(),
      )

      // Inspected strike banner
      val inspected = selectedStrikeIdx?.let { strikes.getOrNull(it) }
      if (inspected != null) {
        val ratio = if (modeIndex == 0) inspected.oiPcr else inspected.volPcr
        val puts = if (modeIndex == 0) inspected.putOi else inspected.putVol
        val calls = if (modeIndex == 0) inspected.callOi else inspected.callVol
        val (tag, col) = pcrSentiment(ratio)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 10.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Strike $${Formatters.strike(inspected.strike)}",
            style = MaterialTheme.typography.labelMedium.copy(
              fontFamily = MonoFontFamily,
              fontWeight = FontWeight.Bold,
            ),
          )
          Text(
            text = "P ${Formatters.compactVolume(puts)} / C ${Formatters.compactVolume(calls)}",
            style = MaterialTheme.typography.labelSmall.copy(
              color = market.textMuted,
              fontFamily = MonoFontFamily,
            ),
          )
          Text(
            text = "${ratio?.let { String.format(Locale.US, "%.2f", it) } ?: "--"} • $tag",
            style = MaterialTheme.typography.labelSmall.copy(
              color = col,
              fontFamily = MonoFontFamily,
              fontWeight = FontWeight.Bold,
            ),
          )
        }
      }

      // By-Strike PCR Canvas Chart
      val chartRatios = remember(strikes, modeIndex) {
        strikes.map { if (modeIndex == 0) it.oiPcr else it.volPcr }
      }
      val hasAnyRatio = chartRatios.any { it != null && it > 0.0 }
      if (hasAnyRatio) {
        PcrByStrikeChart(
          strikes = strikes,
          ratios = chartRatios,
          spotPrice = spotPrice,
          selectedIdx = selectedStrikeIdx,
          onSelectIdx = { selectedStrikeIdx = it },
        )
      } else {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = if (modeIndex == 0) "Open interest ratio unavailable for this expiry." else "Intraday volume ratio unavailable for this expiry.",
            style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
          )
        }
      }

      // Threshold legend
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        PcrLegendDot(color = IvLowGreen, label = "< 0.70 Bullish")
        PcrLegendDot(color = IvElevatedAmber, label = "0.70–1.00 Neutral")
        PcrLegendDot(color = IvHighRed, label = "> 1.00 Bearish")
      }
    }
  }
}

@Composable
private fun PcrSummaryTile(
  label: String,
  ratio: Double?,
  sentiment: String,
  accent: Color,
  puts: Long,
  calls: Long,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  val total = (puts + calls).coerceAtLeast(1L)
  val callFrac = if (puts + calls > 0L) (calls.toFloat() / total.toFloat()).coerceIn(0.05f, 0.95f) else 0.5f

  Column(
    modifier = modifier
      .clip(RoundedCornerShape(12.dp))
      .background(MaterialTheme.colorScheme.surfaceContainerLow)
      .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted, fontSize = 10.sp),
      )
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(5.dp))
          .background(accent.copy(alpha = 0.16f))
          .padding(horizontal = 6.dp, vertical = 2.dp),
      ) {
        Text(
          text = sentiment,
          style = MaterialTheme.typography.labelSmall.copy(
            color = accent,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
          ),
        )
      }
    }
    Text(
      text = ratio?.let { String.format(Locale.US, "%.2f", it) } ?: "--",
      style = MaterialTheme.typography.headlineSmall.copy(
        fontFamily = MonoFontFamily,
        fontWeight = FontWeight.Bold,
        color = accent,
      ),
    )
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(6.dp)
        .clip(RoundedCornerShape(3.dp)),
    ) {
      Box(
        modifier = Modifier
          .weight(callFrac)
          .height(6.dp)
          .background(market.bullish),
      )
      Box(
        modifier = Modifier
          .weight(1f - callFrac)
          .height(6.dp)
          .background(market.bearish),
      )
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = "C ${Formatters.compactVolume(calls)}",
        style = MaterialTheme.typography.labelSmall.copy(
          color = market.bullish,
          fontFamily = MonoFontFamily,
          fontSize = 9.sp,
        ),
      )
      Text(
        text = "P ${Formatters.compactVolume(puts)}",
        style = MaterialTheme.typography.labelSmall.copy(
          color = market.bearish,
          fontFamily = MonoFontFamily,
          fontSize = 9.sp,
        ),
      )
    }
  }
}

@Composable
private fun PcrLegendDot(color: Color, label: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Box(
      modifier = Modifier
        .size(8.dp)
        .clip(RoundedCornerShape(2.dp))
        .background(color),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(
        color = MarketTheme.colors.textMuted,
        fontSize = 10.sp,
      ),
    )
  }
}

@Composable
private fun PcrByStrikeChart(
  strikes: List<StrikeActivity>,
  ratios: List<Double?>,
  spotPrice: Double,
  selectedIdx: Int?,
  onSelectIdx: (Int?) -> Unit,
) {
  val market = MarketTheme.colors
  val textMeasurer = rememberTextMeasurer()
  val muted = market.textMuted
  val gridColor = market.subtleBorder
  val neutralColor = IvElevatedAmber
  val spotColor = MaterialTheme.colorScheme.secondary

  val rawMax = ratios.filterNotNull().maxOrNull() ?: 2.0
  val maxRatio = rawMax.coerceIn(1.5, 4.0) // cap outliers visually so 0.7 & 1.0 lines remain clear
  val atmIdx = remember(strikes, spotPrice) {
    if (spotPrice <= 0.0 || strikes.isEmpty()) null
    else strikes.indices.minByOrNull { abs(strikes[it].strike - spotPrice) }
  }

  val animProgress by animateFloatAsState(
    targetValue = 1f,
    animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
    label = "pcr_bars_anim",
  )

  val axisStyle = TextStyle(color = muted, fontSize = 9.sp, fontFamily = MonoFontFamily)
  val neutralStyle = TextStyle(color = neutralColor, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = MonoFontFamily)

  Canvas(
    modifier = Modifier
      .fillMaxWidth()
      .height(172.dp)
      .pointerInput(strikes.size) {
        detectTapGestures { offset ->
          val leftPad = 36.dp.toPx()
          val chartW = (size.width - leftPad - 8.dp.toPx()).coerceAtLeast(1f)
          val slotW = chartW / strikes.size.coerceAtLeast(1)
          val idx = ((offset.x - leftPad) / slotW).toInt().coerceIn(0, strikes.lastIndex)
          onSelectIdx(if (selectedIdx == idx) null else idx)
        }
      }
      .pointerInput(strikes.size) {
        detectHorizontalDragGestures { change, _ ->
          change.consume()
          val leftPad = 36.dp.toPx()
          val chartW = (size.width - leftPad - 8.dp.toPx()).coerceAtLeast(1f)
          val slotW = chartW / strikes.size.coerceAtLeast(1)
          val idx = ((change.position.x - leftPad) / slotW).toInt().coerceIn(0, strikes.lastIndex)
          onSelectIdx(idx)
        }
      },
  ) {
    val leftPad = 36.dp.toPx()
    val rightPad = 8.dp.toPx()
    val topPad = 14.dp.toPx()
    val bottomPad = 24.dp.toPx()
    val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
    val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
    val baselineY = topPad + chartH

    // Grid lines
    val gridValues = listOf(0.0, 1.0, maxRatio)
    gridValues.forEach { gv ->
      val y = baselineY - ((gv / maxRatio).toFloat().coerceIn(0f, 1f) * chartH)
      val isOne = abs(gv - 1.0) < 0.01
      drawLine(
        color = if (isOne) neutralColor.copy(alpha = 0.75f) else gridColor,
        start = Offset(leftPad, y),
        end = Offset(leftPad + chartW, y),
        strokeWidth = if (isOne) 1.4.dp.toPx() else 1.dp.toPx(),
        pathEffect = if (isOne) PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f) else null,
      )
      val lbl = String.format(Locale.US, "%.1f", gv)
      val measured = textMeasurer.measure(lbl, if (isOne) neutralStyle else axisStyle)
      drawText(
        measured,
        topLeft = Offset((leftPad - measured.size.width - 5.dp.toPx()).coerceAtLeast(0f), y - measured.size.height / 2f),
      )
    }

    // ATM vertical line
    if (atmIdx != null) {
      val slotW = chartW / strikes.size.coerceAtLeast(1)
      val xAtm = leftPad + slotW * atmIdx + slotW / 2f
      drawLine(
        color = spotColor.copy(alpha = 0.7f),
        start = Offset(xAtm, topPad),
        end = Offset(xAtm, baselineY),
        strokeWidth = 1.2.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
      )
    }

    // Bars
    val slotW = chartW / strikes.size.coerceAtLeast(1)
    val barW = (slotW * 0.56f).coerceIn(4.dp.toPx(), 18.dp.toPx())
    val labelStep = if (strikes.size > 9) 3 else 2

    strikes.forEachIndexed { idx, s ->
      val ratio = ratios[idx]
      val cx = leftPad + slotW * idx + slotW / 2f
      if (ratio != null && ratio > 0.0) {
        val clamped = ratio.coerceAtMost(maxRatio)
        val barH = ((clamped / maxRatio).toFloat() * chartH * animProgress).coerceAtLeast(2.dp.toPx())
        val (_, col) = pcrSentiment(ratio)
        val alpha = if (selectedIdx == null || selectedIdx == idx) 0.92f else 0.35f
        drawRoundRect(
          color = col.copy(alpha = alpha),
          topLeft = Offset(cx - barW / 2f, baselineY - barH),
          size = Size(barW, barH),
          cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
        )
        // Small cap indicator when clipped above chart max
        if (ratio > maxRatio) {
          drawCircle(
            color = col,
            radius = 2.5.dp.toPx(),
            center = Offset(cx, topPad + 2.dp.toPx()),
          )
        }
      }

      if (idx == 0 || idx == strikes.lastIndex || idx % labelStep == 0) {
        val strikeText = Formatters.strike(s.strike)
        val measured = textMeasurer.measure(strikeText, axisStyle)
        drawText(
          measured,
          topLeft = Offset(
            (cx - measured.size.width / 2f).coerceIn(leftPad, size.width - measured.size.width),
            baselineY + 6.dp.toPx(),
          ),
        )
      }
    }
  }
}

// ---------------------------------------------------------------------------
// 2. Open Interest & Volume Card
// ---------------------------------------------------------------------------

@Composable
fun OpenInterestVolumeCard(
  chain: OptionsChainState,
  spotPrice: Double,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  var modeIndex by rememberSaveable { mutableIntStateOf(0) } // 0 = Open Interest, 1 = Volume
  var selectedStrikeIdx by remember(chain.selectedExpiration, modeIndex, chain.calls.size, chain.puts.size) {
    mutableStateOf<Int?>(null)
  }

  val strikes = remember(chain.calls, chain.puts, spotPrice) {
    buildStrikeWindow(chain, spotPrice, maxStrikes = 14)
  }
  val totalCallVal = remember(chain.calls, modeIndex) {
    if (modeIndex == 0) chain.calls.sumOf { it.openInterest.coerceAtLeast(0L) }
    else chain.calls.sumOf { it.volume.coerceAtLeast(0L) }
  }
  val totalPutVal = remember(chain.puts, modeIndex) {
    if (modeIndex == 0) chain.puts.sumOf { it.openInterest.coerceAtLeast(0L) }
    else chain.puts.sumOf { it.volume.coerceAtLeast(0L) }
  }
  val callWall = remember(chain.calls, modeIndex) {
    if (modeIndex == 0) chain.calls.maxByOrNull { it.openInterest }?.takeIf { it.openInterest > 0L }
    else chain.calls.maxByOrNull { it.volume }?.takeIf { it.volume > 0L }
  }
  val putWall = remember(chain.puts, modeIndex) {
    if (modeIndex == 0) chain.puts.maxByOrNull { it.openInterest }?.takeIf { it.openInterest > 0L }
    else chain.puts.maxByOrNull { it.volume }?.takeIf { it.volume > 0L }
  }

  val expiryLabel = chain.selectedExpiration?.let { Formatters.optionExpiry(it) } ?: "Selected Expiry"
  val metricName = if (modeIndex == 0) "Open Interest" else "Volume"

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, market.subtleBorder),
    modifier = modifier
      .fillMaxWidth()
      .testTag("options_oi_volume_card"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.BarChart,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.secondary,
          modifier = Modifier.size(19.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
          Text(
            text = stringResource(R.string.options_oi_vol_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )
          Text(
            text = "${chain.symbol.ticker} • $expiryLabel • Calls vs Puts by strike",
            style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
          )
        }
      }

      SegmentedModeToggle(
        leftLabel = "Open Interest",
        rightLabel = "Volume",
        selectedIndex = modeIndex,
        onSelect = { modeIndex = it },
        leftTag = "oi_vol_toggle_oi",
        rightTag = "oi_vol_toggle_vol",
        modifier = Modifier.fillMaxWidth(),
      )

      // Summary Wall Tiles
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OiWallChip(
          title = "CALLS $metricName".uppercase(Locale.US),
          value = Formatters.compactVolume(totalCallVal),
          subValue = callWall?.let { "Wall $${Formatters.strike(it.strike)}" } ?: "Wall --",
          accent = market.bullish,
          modifier = Modifier.weight(1f),
        )
        OiWallChip(
          title = "PUTS $metricName".uppercase(Locale.US),
          value = Formatters.compactVolume(totalPutVal),
          subValue = putWall?.let { "Wall $${Formatters.strike(it.strike)}" } ?: "Wall --",
          accent = market.bearish,
          modifier = Modifier.weight(1f),
        )
      }

      // Inspected strike banner
      val inspected = selectedStrikeIdx?.let { strikes.getOrNull(it) }
      if (inspected != null) {
        val cVal = if (modeIndex == 0) inspected.callOi else inspected.callVol
        val pVal = if (modeIndex == 0) inspected.putOi else inspected.putVol
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 10.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Strike $${Formatters.strike(inspected.strike)}",
            style = MaterialTheme.typography.labelMedium.copy(
              fontFamily = MonoFontFamily,
              fontWeight = FontWeight.Bold,
            ),
          )
          Text(
            text = "Calls ${Formatters.compactVolume(cVal)}",
            style = MaterialTheme.typography.labelSmall.copy(
              color = market.bullish,
              fontFamily = MonoFontFamily,
              fontWeight = FontWeight.Bold,
            ),
          )
          Text(
            text = "Puts ${Formatters.compactVolume(pVal)}",
            style = MaterialTheme.typography.labelSmall.copy(
              color = market.bearish,
              fontFamily = MonoFontFamily,
              fontWeight = FontWeight.Bold,
            ),
          )
        }
      }

      val maxVal = remember(strikes, modeIndex) {
        strikes.maxOfOrNull {
          if (modeIndex == 0) maxOf(it.callOi, it.putOi) else maxOf(it.callVol, it.putVol)
        } ?: 0L
      }

      if (strikes.isNotEmpty() && maxVal > 0L) {
        OiVolumeGroupedBarChart(
          strikes = strikes,
          showOpenInterest = modeIndex == 0,
          spotPrice = spotPrice,
          maxVal = maxVal,
          selectedIdx = selectedStrikeIdx,
          onSelectIdx = { selectedStrikeIdx = it },
        )
      } else {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(96.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "No live ${metricName.lowercase(Locale.US)} reported for this expiration.",
            style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        PcrLegendDot(color = market.bullish, label = "Calls")
        PcrLegendDot(color = market.bearish, label = "Puts")
        PcrLegendDot(color = MaterialTheme.colorScheme.secondary, label = "Spot ATM")
        Spacer(modifier = Modifier.weight(1f))
        Text(
          text = "Tap bars to inspect",
          style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted, fontSize = 10.sp),
        )
      }
    }
  }
}

@Composable
private fun OiWallChip(
  title: String,
  value: String,
  subValue: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(12.dp))
      .background(accent.copy(alpha = 0.09f))
      .padding(horizontal = 12.dp, vertical = 9.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.labelSmall.copy(
        color = accent.copy(alpha = 0.85f),
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
      ),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.titleLarge.copy(
        fontFamily = MonoFontFamily,
        fontWeight = FontWeight.Bold,
        color = accent,
      ),
    )
    Text(
      text = subValue,
      style = MaterialTheme.typography.labelSmall.copy(
        color = MarketTheme.colors.textMuted,
        fontFamily = MonoFontFamily,
        fontSize = 10.sp,
      ),
    )
  }
}

@Composable
private fun OiVolumeGroupedBarChart(
  strikes: List<StrikeActivity>,
  showOpenInterest: Boolean,
  spotPrice: Double,
  maxVal: Long,
  selectedIdx: Int?,
  onSelectIdx: (Int?) -> Unit,
) {
  val market = MarketTheme.colors
  val textMeasurer = rememberTextMeasurer()
  val muted = market.textMuted
  val gridColor = market.subtleBorder
  val callColor = market.bullish
  val putColor = market.bearish
  val spotColor = MaterialTheme.colorScheme.secondary

  val atmIdx = remember(strikes, spotPrice) {
    if (spotPrice <= 0.0 || strikes.isEmpty()) null
    else strikes.indices.minByOrNull { abs(strikes[it].strike - spotPrice) }
  }
  val animProgress by animateFloatAsState(
    targetValue = 1f,
    animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
    label = "oi_vol_bars_anim",
  )

  val axisStyle = TextStyle(color = muted, fontSize = 9.sp, fontFamily = MonoFontFamily)

  Canvas(
    modifier = Modifier
      .fillMaxWidth()
      .height(192.dp)
      .pointerInput(strikes.size) {
        detectTapGestures { offset ->
          val leftPad = 40.dp.toPx()
          val chartW = (size.width - leftPad - 6.dp.toPx()).coerceAtLeast(1f)
          val slotW = chartW / strikes.size.coerceAtLeast(1)
          val idx = ((offset.x - leftPad) / slotW).toInt().coerceIn(0, strikes.lastIndex)
          onSelectIdx(if (selectedIdx == idx) null else idx)
        }
      }
      .pointerInput(strikes.size) {
        detectHorizontalDragGestures { change, _ ->
          change.consume()
          val leftPad = 40.dp.toPx()
          val chartW = (size.width - leftPad - 6.dp.toPx()).coerceAtLeast(1f)
          val slotW = chartW / strikes.size.coerceAtLeast(1)
          val idx = ((change.position.x - leftPad) / slotW).toInt().coerceIn(0, strikes.lastIndex)
          onSelectIdx(idx)
        }
      },
  ) {
    val leftPad = 40.dp.toPx()
    val rightPad = 6.dp.toPx()
    val topPad = 12.dp.toPx()
    val bottomPad = 24.dp.toPx()
    val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
    val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
    val baselineY = topPad + chartH

    // Horizontal gridlines
    val steps = listOf(0f, 0.5f, 1f)
    steps.forEach { frac ->
      val y = baselineY - frac * chartH
      drawLine(
        color = gridColor,
        start = Offset(leftPad, y),
        end = Offset(leftPad + chartW, y),
        strokeWidth = 1.dp.toPx(),
      )
      val tickVal = (maxVal * frac).roundToInt().toLong()
      val measured = textMeasurer.measure(Formatters.compactVolume(tickVal), axisStyle)
      drawText(
        measured,
        topLeft = Offset((leftPad - measured.size.width - 5.dp.toPx()).coerceAtLeast(0f), y - measured.size.height / 2f),
      )
    }

    val slotW = chartW / strikes.size.coerceAtLeast(1)
    if (atmIdx != null) {
      val xAtm = leftPad + slotW * atmIdx + slotW / 2f
      drawLine(
        color = spotColor.copy(alpha = 0.72f),
        start = Offset(xAtm, topPad),
        end = Offset(xAtm, baselineY),
        strokeWidth = 1.2.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
      )
    }

    val singleBarW = (slotW * 0.34f).coerceIn(2.5.dp.toPx(), 10.dp.toPx())
    val gap = 1.5.dp.toPx()
    val labelStep = if (strikes.size > 9) 3 else 2

    strikes.forEachIndexed { idx, s ->
      val cVal = if (showOpenInterest) s.callOi else s.callVol
      val pVal = if (showOpenInterest) s.putOi else s.putVol
      val cx = leftPad + slotW * idx + slotW / 2f
      val alpha = if (selectedIdx == null || selectedIdx == idx) 0.94f else 0.35f

      if (cVal > 0L) {
        val h = ((cVal.toFloat() / maxVal.toFloat()) * chartH * animProgress).coerceAtLeast(2.dp.toPx())
        drawRoundRect(
          color = callColor.copy(alpha = alpha),
          topLeft = Offset(cx - singleBarW - gap / 2f, baselineY - h),
          size = Size(singleBarW, h),
          cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        )
      }
      if (pVal > 0L) {
        val h = ((pVal.toFloat() / maxVal.toFloat()) * chartH * animProgress).coerceAtLeast(2.dp.toPx())
        drawRoundRect(
          color = putColor.copy(alpha = alpha),
          topLeft = Offset(cx + gap / 2f, baselineY - h),
          size = Size(singleBarW, h),
          cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        )
      }

      if (idx == 0 || idx == strikes.lastIndex || idx % labelStep == 0) {
        val measured = textMeasurer.measure(Formatters.strike(s.strike), axisStyle)
        drawText(
          measured,
          topLeft = Offset(
            (cx - measured.size.width / 2f).coerceIn(leftPad, size.width - measured.size.width),
            baselineY + 6.dp.toPx(),
          ),
        )
      }
    }
  }
}

// ---------------------------------------------------------------------------
// 3. Implied Volatility Rank (IV Rank) Card
// ---------------------------------------------------------------------------

@Composable
fun IvRankCard(
  symbol: String,
  chain: OptionsChainState,
  spotPrice: Double,
  ivState: IvRankState,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  var inspectedIdx by remember(ivState.symbol, ivState.hv30Series.size) { mutableStateOf<Int?>(null) }

  val (liveIvPct, ivSourceLabel) = remember(chain.calls, chain.puts, spotPrice) {
    computeLiveAtmIvPct(chain, spotPrice)
  }

  val effectiveCurrent = liveIvPct ?: ivState.currentHv30Pct
  val low52w = ivState.low52wPct
  val high52w = ivState.high52wPct

  val ivRank = remember(effectiveCurrent, low52w, high52w) {
    if (effectiveCurrent == null || low52w == null || high52w == null) null
    else {
      val span = high52w - low52w
      if (span <= 0.01) 50.0 else (((effectiveCurrent - low52w) / span) * 100.0).coerceIn(0.0, 100.0)
    }
  }

  val ivPercentile = remember(effectiveCurrent, ivState.hv30Series) {
    if (effectiveCurrent == null || ivState.hv30Series.isEmpty()) null
    else {
      val below = ivState.hv30Series.count { it.hv30Pct <= effectiveCurrent }
      (below.toDouble() / ivState.hv30Series.size.toDouble()) * 100.0
    }
  }

  val (regimeLabel, regimeColor) = when {
    ivRank == null -> "LOADING" to market.textMuted
    ivRank < 25.0 -> "LOW IV" to IvLowGreen
    ivRank < 50.0 -> "NORMAL" to IvNormalCyan
    ivRank < 75.0 -> "ELEVATED" to IvElevatedAmber
    else -> "HIGH IV" to IvHighRed
  }

  val animatedRank by animateFloatAsState(
    targetValue = ((ivRank ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f),
    animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
    label = "iv_rank_meter_anim",
  )

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, market.subtleBorder),
    modifier = modifier
      .fillMaxWidth()
      .testTag("options_iv_rank_card"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Outlined.ShowChart,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(19.dp),
          )
          Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
              text = stringResource(R.string.options_iv_rank_title),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
            Text(
              text = "$symbol • 52W volatility rank & 1Y HV30 history",
              style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
            )
          }
        }
        IconButton(
          onClick = onRefresh,
          enabled = !ivState.isLoading,
          modifier = Modifier.testTag("iv_rank_refresh_button"),
        ) {
          if (ivState.isLoading && ivState.hasData) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.secondary,
            )
          } else {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = stringResource(R.string.cd_refresh_iv_rank),
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }

      when {
        !ivState.hasData && ivState.isLoading -> {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp, top = 22.dp, bottom = 22.dp),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              CircularProgressIndicator(
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(24.dp),
                strokeWidth = 2.5.dp,
              )
              Text(
                text = "Loading 1Y volatility history for $symbol…",
                style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
              )
            }
          }
        }

        !ivState.hasData && ivState.errorMessage != null -> {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp, top = 8.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.ErrorOutline,
              contentDescription = null,
              tint = market.bearish,
              modifier = Modifier.size(24.dp),
            )
            Text(
              text = ivState.errorMessage,
              style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
            )
            Button(
              onClick = onRefresh,
              modifier = Modifier.testTag("iv_rank_retry_button"),
            ) {
              Text(text = stringResource(R.string.error_retry))
            }
          }
        }

        ivState.hasData -> {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            // Headline IV Rank + Regime badge
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.Bottom,
            ) {
              Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = ivRank?.let { "${it.roundToInt()}" } ?: "--",
                  style = MaterialTheme.typography.headlineLarge.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = regimeColor,
                  ),
                )
                Text(
                  text = "/ 100",
                  style = MaterialTheme.typography.labelLarge.copy(
                    color = market.textMuted,
                    fontFamily = MonoFontFamily,
                  ),
                  modifier = Modifier.padding(bottom = 5.dp),
                )
              }
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .background(regimeColor.copy(alpha = 0.16f))
                  .padding(horizontal = 10.dp, vertical = 5.dp),
              ) {
                Text(
                  text = regimeLabel,
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = regimeColor,
                    fontWeight = FontWeight.Bold,
                  ),
                )
              }
            }

            // Horizontal 0-100 spectrum bar
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Canvas(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(18.dp),
              ) {
                val trackH = 8.dp.toPx()
                val trackY = (size.height - trackH) / 2f
                drawRoundRect(
                  brush = Brush.horizontalGradient(
                    colors = listOf(IvLowGreen, IvNormalCyan, IvElevatedAmber, IvHighRed),
                  ),
                  topLeft = Offset(0f, trackY),
                  size = Size(size.width, trackH),
                  cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
                )
                val markerX = (animatedRank * size.width).coerceIn(7.dp.toPx(), size.width - 7.dp.toPx())
                drawCircle(
                  color = Color.White,
                  radius = 7.dp.toPx(),
                  center = Offset(markerX, size.height / 2f),
                )
                drawCircle(
                  color = regimeColor,
                  radius = 4.5.dp.toPx(),
                  center = Offset(markerX, size.height / 2f),
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text("0 LOW", style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted, fontSize = 9.sp))
                Text("25", style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted, fontSize = 9.sp))
                Text("50", style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted, fontSize = 9.sp))
                Text("75", style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted, fontSize = 9.sp))
                Text("100 HIGH", style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted, fontSize = 9.sp))
              }
            }

            // 4 Metric Chips
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              IvStatPill(
                label = ivSourceLabel.uppercase(Locale.US),
                value = effectiveCurrent?.let { "${String.format(Locale.US, "%.1f", it)}%" } ?: "--",
                accent = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f),
              )
              IvStatPill(
                label = "52W LOW",
                value = low52w?.let { "${String.format(Locale.US, "%.1f", it)}%" } ?: "--",
                accent = IvLowGreen,
                modifier = Modifier.weight(1f),
              )
              IvStatPill(
                label = "52W HIGH",
                value = high52w?.let { "${String.format(Locale.US, "%.1f", it)}%" } ?: "--",
                accent = IvHighRed,
                modifier = Modifier.weight(1f),
              )
              IvStatPill(
                label = "PCTL",
                value = ivPercentile?.let { "${it.roundToInt()}%" } ?: "--",
                accent = regimeColor,
                modifier = Modifier.weight(1f),
              )
            }

            // Inspected point banner
            val inspected = inspectedIdx?.let { ivState.hv30Series.getOrNull(it) }
            if (inspected != null) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(8.dp))
                  .background(MaterialTheme.colorScheme.surfaceContainerLow)
                  .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = formatShortDate(inspected.timestampSec),
                  style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted, fontFamily = MonoFontFamily),
                )
                Text(
                  text = "30D Realized HV: ${String.format(Locale.US, "%.1f", inspected.hv30Pct)}%",
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = MaterialTheme.colorScheme.secondary,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                  ),
                )
              }
            }

            // 1Y Volatility History Line Chart
            IvHistoryLineChart(
              points = ivState.hv30Series,
              currentVolPct = effectiveCurrent,
              low52w = low52w ?: 0.0,
              high52w = high52w ?: 0.0,
              accent = regimeColor,
              inspectedIdx = inspectedIdx,
              onInspectIdx = { inspectedIdx = it },
            )

            // Honest methodology note
            Text(
              text = "52W range uses rolling 30D realized volatility (HV30) proxy from Yahoo Finance daily closes because public feeds do not expose historical IV series. Current marker compares live $ivSourceLabel against that 1Y range.",
              style = MaterialTheme.typography.labelSmall.copy(
                color = market.textMuted,
                fontSize = 10.sp,
                lineHeight = 14.sp,
              ),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun IvStatPill(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .background(MaterialTheme.colorScheme.surfaceContainerLow)
      .padding(horizontal = 7.dp, vertical = 7.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(
        color = MarketTheme.colors.textMuted,
        fontSize = 8.sp,
        fontWeight = FontWeight.SemiBold,
      ),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.labelMedium.copy(
        color = accent,
        fontFamily = MonoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
      ),
      maxLines = 1,
    )
  }
}

@Composable
private fun IvHistoryLineChart(
  points: List<IvHistoryPoint>,
  currentVolPct: Double?,
  low52w: Double,
  high52w: Double,
  accent: Color,
  inspectedIdx: Int?,
  onInspectIdx: (Int?) -> Unit,
) {
  val market = MarketTheme.colors
  val textMeasurer = rememberTextMeasurer()
  val lineColor = MaterialTheme.colorScheme.secondary
  val muted = market.textMuted
  val gridColor = market.subtleBorder
  val axisStyle = TextStyle(color = muted, fontSize = 9.sp, fontFamily = MonoFontFamily)
  val tagStyle = TextStyle(color = accent, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = MonoFontFamily)

  val rawMin = minOf(low52w, currentVolPct ?: low52w)
  val rawMax = maxOf(high52w, currentVolPct ?: high52w)
  val pad = ((rawMax - rawMin) * 0.14).coerceAtLeast(2.0)
  val minY = (rawMin - pad).coerceAtLeast(0.0)
  val maxY = rawMax + pad
  val spanY = (maxY - minY).coerceAtLeast(1.0)

  Canvas(
    modifier = Modifier
      .fillMaxWidth()
      .height(176.dp)
      .pointerInput(points.size) {
        detectTapGestures { offset ->
          val leftPad = 38.dp.toPx()
          val chartW = (size.width - leftPad - 10.dp.toPx()).coerceAtLeast(1f)
          val ratio = ((offset.x - leftPad) / chartW).coerceIn(0f, 1f)
          val idx = (ratio * points.lastIndex).roundToInt().coerceIn(0, points.lastIndex)
          onInspectIdx(if (inspectedIdx == idx) null else idx)
        }
      }
      .pointerInput(points.size) {
        detectHorizontalDragGestures { change, _ ->
          change.consume()
          val leftPad = 38.dp.toPx()
          val chartW = (size.width - leftPad - 10.dp.toPx()).coerceAtLeast(1f)
          val ratio = ((change.position.x - leftPad) / chartW).coerceIn(0f, 1f)
          val idx = (ratio * points.lastIndex).roundToInt().coerceIn(0, points.lastIndex)
          onInspectIdx(idx)
        }
      },
  ) {
    val leftPad = 38.dp.toPx()
    val rightPad = 10.dp.toPx()
    val topPad = 12.dp.toPx()
    val bottomPad = 24.dp.toPx()
    val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
    val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
    val baselineY = topPad + chartH

    fun yFor(vol: Double): Float = baselineY - (((vol - minY) / spanY).toFloat().coerceIn(0f, 1f) * chartH)
    fun xFor(idx: Int): Float = leftPad + (idx.toFloat() / points.lastIndex.coerceAtLeast(1).toFloat()) * chartW

    // 52W High / Low dashed reference lines
    val yHigh = yFor(high52w)
    val yLow = yFor(low52w)
    drawLine(
      color = IvHighRed.copy(alpha = 0.45f),
      start = Offset(leftPad, yHigh),
      end = Offset(leftPad + chartW, yHigh),
      strokeWidth = 1.dp.toPx(),
      pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
    )
    drawLine(
      color = IvLowGreen.copy(alpha = 0.45f),
      start = Offset(leftPad, yLow),
      end = Offset(leftPad + chartW, yLow),
      strokeWidth = 1.dp.toPx(),
      pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
    )
    drawLine(
      color = gridColor,
      start = Offset(leftPad, baselineY),
      end = Offset(leftPad + chartW, baselineY),
      strokeWidth = 1.dp.toPx(),
    )

    // Y-axis ticks
    listOf(high52w, (high52w + low52w) / 2.0, low52w).forEach { tv ->
      val y = yFor(tv)
      val measured = textMeasurer.measure("${String.format(Locale.US, "%.0f", tv)}%", axisStyle)
      drawText(
        measured,
        topLeft = Offset((leftPad - measured.size.width - 5.dp.toPx()).coerceAtLeast(0f), y - measured.size.height / 2f),
      )
    }

    // Area fill + HV30 line path
    val linePath = Path()
    val areaPath = Path()
    points.forEachIndexed { idx, pt ->
      val x = xFor(idx)
      val y = yFor(pt.hv30Pct)
      if (idx == 0) {
        linePath.moveTo(x, y)
        areaPath.moveTo(x, baselineY)
        areaPath.lineTo(x, y)
      } else {
        linePath.lineTo(x, y)
        areaPath.lineTo(x, y)
      }
    }
    areaPath.lineTo(xFor(points.lastIndex), baselineY)
    areaPath.close()

    drawPath(
      path = areaPath,
      brush = Brush.verticalGradient(
        colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.02f)),
        startY = topPad,
        endY = baselineY,
      ),
    )
    drawPath(
      path = linePath,
      color = lineColor,
      style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    // Current ATM IV dashed line + dot on right edge
    if (currentVolPct != null) {
      val yCur = yFor(currentVolPct)
      drawLine(
        color = accent.copy(alpha = 0.85f),
        start = Offset(leftPad, yCur),
        end = Offset(leftPad + chartW, yCur),
        strokeWidth = 1.4.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 5f), 0f),
      )
      drawCircle(
        color = Color.White,
        radius = 5.dp.toPx(),
        center = Offset(leftPad + chartW, yCur),
      )
      drawCircle(
        color = accent,
        radius = 3.2.dp.toPx(),
        center = Offset(leftPad + chartW, yCur),
      )
      val curTag = textMeasurer.measure("NOW ${String.format(Locale.US, "%.1f", currentVolPct)}%", tagStyle)
      val tagY = (yCur - curTag.size.height - 3.dp.toPx()).coerceAtLeast(topPad)
      drawText(
        curTag,
        topLeft = Offset(leftPad + chartW - curTag.size.width - 6.dp.toPx(), tagY),
      )
    }

    // Crosshair inspection marker
    if (inspectedIdx != null && inspectedIdx in points.indices) {
      val pt = points[inspectedIdx]
      val ix = xFor(inspectedIdx)
      val iy = yFor(pt.hv30Pct)
      drawLine(
        color = muted.copy(alpha = 0.65f),
        start = Offset(ix, topPad),
        end = Offset(ix, baselineY),
        strokeWidth = 1.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f),
      )
      drawCircle(color = Color.White, radius = 4.5.dp.toPx(), center = Offset(ix, iy))
      drawCircle(color = lineColor, radius = 3.dp.toPx(), center = Offset(ix, iy))
    }

    // X-axis month labels (4 evenly spaced)
    val tickIndices = listOf(0, points.size / 3, (points.size * 2) / 3, points.lastIndex).distinct()
    tickIndices.forEach { idx ->
      val x = xFor(idx)
      val lbl = formatMonthYear(points[idx].timestampSec)
      val measured = textMeasurer.measure(lbl, axisStyle)
      drawText(
        measured,
        topLeft = Offset(
          (x - measured.size.width / 2f).coerceIn(leftPad, size.width - measured.size.width),
          baselineY + 6.dp.toPx(),
        ),
      )
    }
  }
}
