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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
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
import com.example.domain.BlackScholesCalculator
import com.example.model.OptionsChainState
import com.example.ui.theme.MarketTheme
import com.example.ui.theme.MonoFontFamily
import com.example.util.Formatters
import java.util.Locale
import kotlin.math.abs

private val GexPositiveGreen = Color(0xFF10B981)
private val GexNegativeRed = Color(0xFFEF4444)
private val GexFlipAmber = Color(0xFFF59E0B)

private data class StrikeGex(
  val strike: Double,
  val callGexUsd: Double,
  val putGexUsd: Double, // negative value (dealer short gamma convention)
  val netGexUsd: Double,
  val callGamma: Double?,
  val putGamma: Double?,
  val callOi: Long,
  val putOi: Long,
)

private data class GexSnapshot(
  val allStrikes: List<StrikeGex>,
  val windowStrikes: List<StrikeGex>,
  val totalCallGex: Double,
  val totalPutGex: Double,
  val totalNetGex: Double,
  val callWallStrike: Double?,
  val putWallStrike: Double?,
  val zeroGammaFlipStrike: Double?,
)

private fun formatGexCompact(value: Double, showSign: Boolean = true): String {
  val sign = when {
    !showSign -> ""
    value > 0.0 -> "+"
    value < 0.0 -> "-"
    else -> ""
  }
  val mag = abs(value)
  return when {
    mag >= 1_000_000_000.0 -> "$sign$${String.format(Locale.US, "%.2fB", mag / 1_000_000_000.0)}"
    mag >= 1_000_000.0 -> "$sign$${String.format(Locale.US, "%.1fM", mag / 1_000_000.0)}"
    mag >= 1_000.0 -> "$sign$${String.format(Locale.US, "%.0fK", mag / 1_000.0)}"
    else -> "$sign$${String.format(Locale.US, "%.0f", mag)}"
  }
}

private fun computeGexSnapshot(
  chain: OptionsChainState,
  spotPrice: Double,
  maxWindowStrikes: Int = 15,
): GexSnapshot {
  if (spotPrice <= 0.0) {
    return GexSnapshot(emptyList(), emptyList(), 0.0, 0.0, 0.0, null, null, null)
  }
  val callByStrike = chain.calls.associateBy { it.strike }
  val putByStrike = chain.puts.associateBy { it.strike }
  val sortedStrikes = (callByStrike.keys + putByStrike.keys).sorted()
  val nowSec = System.currentTimeMillis() / 1000L
  val notionalPerGamma = 100.0 * spotPrice * spotPrice * 0.01 // USD per 1% spot move

  val all = sortedStrikes.map { strike ->
    val call = callByStrike[strike]
    val put = putByStrike[strike]
    val cGamma = call?.let {
      BlackScholesCalculator.gamma(
        spotPrice = spotPrice,
        strike = it.strike,
        expirationSec = it.expirationSec,
        impliedVolatility = it.impliedVolatility,
        nowSec = nowSec,
      )
    }
    val pGamma = put?.let {
      BlackScholesCalculator.gamma(
        spotPrice = spotPrice,
        strike = it.strike,
        expirationSec = it.expirationSec,
        impliedVolatility = it.impliedVolatility,
        nowSec = nowSec,
      )
    }
    val cOi = (call?.openInterest ?: 0L).coerceAtLeast(0L)
    val pOi = (put?.openInterest ?: 0L).coerceAtLeast(0L)
    val cGex = if (cGamma != null && cOi > 0L) cGamma * cOi.toDouble() * notionalPerGamma else 0.0
    val pGex = if (pGamma != null && pOi > 0L) -pGamma * pOi.toDouble() * notionalPerGamma else 0.0
    StrikeGex(
      strike = strike,
      callGexUsd = cGex,
      putGexUsd = pGex,
      netGexUsd = cGex + pGex,
      callGamma = cGamma,
      putGamma = pGamma,
      callOi = cOi,
      putOi = pOi,
    )
  }

  val totalCall = all.sumOf { it.callGexUsd }
  val totalPut = all.sumOf { it.putGexUsd }
  val totalNet = totalCall + totalPut

  val callWall = all.maxByOrNull { it.callGexUsd }?.takeIf { it.callGexUsd > 0.0 }?.strike
  val putWall = all.minByOrNull { it.putGexUsd }?.takeIf { it.putGexUsd < 0.0 }?.strike

  // Estimate Zero Gamma (Flip) level where cumulative Net GEX crosses zero (closest to spot)
  var cum = 0.0
  var prevCum = 0.0
  var prevStrike = 0.0
  val flipCandidates = mutableListOf<Double>()
  for (i in all.indices) {
    val item = all[i]
    prevCum = cum
    cum += item.netGexUsd
    if (i > 0 && ((prevCum < 0.0 && cum >= 0.0) || (prevCum > 0.0 && cum <= 0.0))) {
      val span = cum - prevCum
      val frac = if (abs(span) > 1e-6) (-prevCum / span).coerceIn(0.0, 1.0) else 0.5
      flipCandidates.add(prevStrike + frac * (item.strike - prevStrike))
    }
    prevStrike = item.strike
  }
  val zeroFlip = flipCandidates.minByOrNull { abs(it - spotPrice) }

  val window = if (all.size <= maxWindowStrikes) {
    all
  } else {
    val atmIdx = all.indices.minByOrNull { abs(all[it].strike - spotPrice) } ?: (all.size / 2)
    val start = (atmIdx - maxWindowStrikes / 2).coerceAtLeast(0)
    val end = (start + maxWindowStrikes).coerceAtMost(all.size)
    val adjStart = (end - maxWindowStrikes).coerceAtLeast(0)
    all.subList(adjStart, end)
  }

  return GexSnapshot(
    allStrikes = all,
    windowStrikes = window,
    totalCallGex = totalCall,
    totalPutGex = totalPut,
    totalNetGex = totalNet,
    callWallStrike = callWall,
    putWallStrike = putWall,
    zeroGammaFlipStrike = zeroFlip,
  )
}

@Composable
fun GammaExposureCard(
  chain: OptionsChainState,
  spotPrice: Double,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  var modeIndex by rememberSaveable { mutableIntStateOf(0) } // 0 = Net GEX, 1 = Call vs Put
  var selectedIdx by remember(chain.selectedExpiration, modeIndex, chain.calls.size, chain.puts.size) {
    mutableStateOf<Int?>(null)
  }

  val gex = remember(chain.calls, chain.puts, spotPrice, chain.selectedExpiration) {
    computeGexSnapshot(chain, spotPrice, maxWindowStrikes = 15)
  }
  val expiryLabel = chain.selectedExpiration?.let { Formatters.optionExpiry(it) } ?: "Selected Expiry"
  val isLongGamma = gex.totalNetGex >= 0.0
  val netColor = if (isLongGamma) GexPositiveGreen else GexNegativeRed
  val regimeText = if (isLongGamma) "LONG GAMMA • PINNING" else "SHORT GAMMA • VOLATILE"

  val hasAnyGex = gex.windowStrikes.any { abs(it.callGexUsd) > 0.0 || abs(it.putGexUsd) > 0.0 }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, market.subtleBorder),
    modifier = modifier
      .fillMaxWidth()
      .testTag("options_gex_card"),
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
            imageVector = Icons.Outlined.Bolt,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(19.dp),
          )
          Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
              text = stringResource(R.string.options_gex_title),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
            Text(
              text = "${chain.symbol.ticker} • $expiryLabel • $ per 1% spot move",
              style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
            )
          }
        }
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(netColor.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
          Text(
            text = if (hasAnyGex) regimeText else "NO GEX",
            style = MaterialTheme.typography.labelSmall.copy(
              color = if (hasAnyGex) netColor else market.textMuted,
              fontSize = 9.sp,
              fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
          )
        }
      }

      // Headline Net GEX & Key Gamma Levels
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        GexStatBox(
          label = "NET GEX",
          value = if (hasAnyGex) formatGexCompact(gex.totalNetGex, showSign = true) else "--",
          subValue = if (hasAnyGex) "C ${formatGexCompact(gex.totalCallGex, false)} / P ${formatGexCompact(gex.totalPutGex, true)}" else "Need live OI & IV",
          accent = if (hasAnyGex) netColor else market.textMuted,
          modifier = Modifier.weight(1.3f),
        )
        GexStatBox(
          label = "GAMMA FLIP",
          value = gex.zeroGammaFlipStrike?.let { "$${Formatters.strike(it)}" } ?: "--",
          subValue = gex.callWallStrike?.let { "+Wall $${Formatters.strike(it)}" } ?: "No Flip",
          accent = GexFlipAmber,
          modifier = Modifier.weight(1f),
        )
      }

      // Call Wall & Put Wall mini row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        GexWallBadge(
          label = "CALL GAMMA WALL",
          strikeText = gex.callWallStrike?.let { "$${Formatters.strike(it)}" } ?: "--",
          accent = GexPositiveGreen,
          modifier = Modifier.weight(1f),
        )
        GexWallBadge(
          label = "PUT GAMMA WALL",
          strikeText = gex.putWallStrike?.let { "$${Formatters.strike(it)}" } ?: "--",
          accent = GexNegativeRed,
          modifier = Modifier.weight(1f),
        )
      }

      // Mode Toggle
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .background(MaterialTheme.colorScheme.surfaceContainerHigh)
          .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        listOf("Net GEX" to "gex_mode_net", "Call vs Put" to "gex_mode_split").forEachIndexed { idx, (label, tag) ->
          val selected = idx == modeIndex
          Box(
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
              .clickable { modeIndex = idx }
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
            )
          }
        }
      }

      // Inspected strike banner
      val inspected = selectedIdx?.let { gex.windowStrikes.getOrNull(it) }
      if (inspected != null) {
        val avgGamma = listOfNotNull(inspected.callGamma, inspected.putGamma).takeIf { it.isNotEmpty() }?.average()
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
            text = "$${Formatters.strike(inspected.strike)}",
            style = MaterialTheme.typography.labelMedium.copy(
              fontFamily = MonoFontFamily,
              fontWeight = FontWeight.Bold,
            ),
          )
          Text(
            text = "Net ${formatGexCompact(inspected.netGexUsd)}",
            style = MaterialTheme.typography.labelSmall.copy(
              color = if (inspected.netGexUsd >= 0.0) GexPositiveGreen else GexNegativeRed,
              fontFamily = MonoFontFamily,
              fontWeight = FontWeight.Bold,
            ),
          )
          Text(
            text = "C ${formatGexCompact(inspected.callGexUsd, false)} / P ${formatGexCompact(inspected.putGexUsd, true)}",
            style = MaterialTheme.typography.labelSmall.copy(
              color = market.textMuted,
              fontFamily = MonoFontFamily,
              fontSize = 10.sp,
            ),
          )
          if (avgGamma != null) {
            Text(
              text = "Γ ${String.format(Locale.US, "%.4f", avgGamma)}",
              style = MaterialTheme.typography.labelSmall.copy(
                color = MaterialTheme.colorScheme.secondary,
                fontFamily = MonoFontFamily,
                fontSize = 9.sp,
              ),
            )
          }
        }
      }

      // Diverging GEX Bar Chart
      if (hasAnyGex) {
        GexDivergingBarChart(
          strikes = gex.windowStrikes,
          spotPrice = spotPrice,
          flipStrike = gex.zeroGammaFlipStrike,
          showSplit = modeIndex == 1,
          selectedIdx = selectedIdx,
          onSelectIdx = { selectedIdx = it },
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
            text = "Gamma exposure requires live open interest and implied volatility for this expiry.",
            style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
          )
        }
      }

      // Legend
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        GexLegendItem(color = GexPositiveGreen, label = "+Call GEX")
        GexLegendItem(color = GexNegativeRed, label = "−Put GEX")
        GexLegendItem(color = MaterialTheme.colorScheme.secondary, label = "Spot")
        if (gex.zeroGammaFlipStrike != null) {
          GexLegendItem(color = GexFlipAmber, label = "Flip")
        }
        Spacer(modifier = Modifier.weight(1f))
      }

      Text(
        text = "Estimated via Black-Scholes Gamma (Γ) × OI × 100 × S² × 1% using dealer convention (long calls, short puts).",
        style = MaterialTheme.typography.labelSmall.copy(
          color = market.textMuted,
          fontSize = 10.sp,
          lineHeight = 14.sp,
        ),
      )
    }
  }
}

@Composable
private fun GexStatBox(
  label: String,
  value: String,
  subValue: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(12.dp))
      .background(MaterialTheme.colorScheme.surfaceContainerLow)
      .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(
        color = MarketTheme.colors.textMuted,
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
      ),
    )
    Text(
      text = value,
      style = MaterialTheme.typography.titleLarge.copy(
        fontFamily = MonoFontFamily,
        fontWeight = FontWeight.Bold,
        color = accent,
      ),
      maxLines = 1,
    )
    Text(
      text = subValue,
      style = MaterialTheme.typography.labelSmall.copy(
        color = MarketTheme.colors.textMuted,
        fontFamily = MonoFontFamily,
        fontSize = 9.sp,
      ),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun GexWallBadge(
  label: String,
  strikeText: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .clip(RoundedCornerShape(9.dp))
      .background(accent.copy(alpha = 0.09f))
      .padding(horizontal = 10.dp, vertical = 6.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(
        color = accent.copy(alpha = 0.85f),
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
      ),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = strikeText,
      style = MaterialTheme.typography.labelMedium.copy(
        color = accent,
        fontFamily = MonoFontFamily,
        fontWeight = FontWeight.Bold,
      ),
    )
  }
}

@Composable
private fun GexLegendItem(color: Color, label: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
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
private fun GexDivergingBarChart(
  strikes: List<StrikeGex>,
  spotPrice: Double,
  flipStrike: Double?,
  showSplit: Boolean,
  selectedIdx: Int?,
  onSelectIdx: (Int?) -> Unit,
) {
  val market = MarketTheme.colors
  val textMeasurer = rememberTextMeasurer()
  val muted = market.textMuted
  val gridColor = market.subtleBorder
  val spotColor = MaterialTheme.colorScheme.secondary
  val axisStyle = TextStyle(color = muted, fontSize = 9.sp, fontFamily = MonoFontFamily)

  val maxMag = remember(strikes, showSplit) {
    strikes.maxOfOrNull {
      if (showSplit) maxOf(abs(it.callGexUsd), abs(it.putGexUsd))
      else abs(it.netGexUsd)
    }?.coerceAtLeast(1.0) ?: 1.0
  }

  val atmIdx = remember(strikes, spotPrice) {
    if (spotPrice <= 0.0 || strikes.isEmpty()) null
    else strikes.indices.minByOrNull { abs(strikes[it].strike - spotPrice) }
  }
  val flipIdx = remember(strikes, flipStrike) {
    if (flipStrike == null || strikes.size < 2) null
    else {
      val minS = strikes.first().strike
      val maxS = strikes.last().strike
      if (flipStrike in minS..maxS) {
        strikes.indices.minByOrNull { abs(strikes[it].strike - flipStrike) }
      } else null
    }
  }

  val animProgress by animateFloatAsState(
    targetValue = 1f,
    animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
    label = "gex_bars_anim",
  )

  Canvas(
    modifier = Modifier
      .fillMaxWidth()
      .height(210.dp)
      .pointerInput(strikes.size) {
        detectTapGestures { offset ->
          val leftPad = 46.dp.toPx()
          val chartW = (size.width - leftPad - 6.dp.toPx()).coerceAtLeast(1f)
          val slotW = chartW / strikes.size.coerceAtLeast(1)
          val idx = ((offset.x - leftPad) / slotW).toInt().coerceIn(0, strikes.lastIndex)
          onSelectIdx(if (selectedIdx == idx) null else idx)
        }
      }
      .pointerInput(strikes.size) {
        detectHorizontalDragGestures { change, _ ->
          change.consume()
          val leftPad = 46.dp.toPx()
          val chartW = (size.width - leftPad - 6.dp.toPx()).coerceAtLeast(1f)
          val slotW = chartW / strikes.size.coerceAtLeast(1)
          val idx = ((change.position.x - leftPad) / slotW).toInt().coerceIn(0, strikes.lastIndex)
          onSelectIdx(idx)
        }
      },
  ) {
    val leftPad = 46.dp.toPx()
    val rightPad = 6.dp.toPx()
    val topPad = 12.dp.toPx()
    val bottomPad = 24.dp.toPx()
    val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
    val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
    val zeroY = topPad + chartH / 2f
    val halfH = chartH / 2f

    // Horizontal gridlines (+max, 0, -max)
    listOf(maxMag, 0.0, -maxMag).forEach { tv ->
      val y = zeroY - ((tv / maxMag).toFloat() * halfH)
      val isZero = abs(tv) < 0.5
      drawLine(
        color = if (isZero) muted.copy(alpha = 0.55f) else gridColor,
        start = Offset(leftPad, y),
        end = Offset(leftPad + chartW, y),
        strokeWidth = if (isZero) 1.2.dp.toPx() else 1.dp.toPx(),
      )
      val lbl = if (isZero) "$0" else formatGexCompact(tv, showSign = true)
      val measured = textMeasurer.measure(lbl, axisStyle)
      drawText(
        measured,
        topLeft = Offset((leftPad - measured.size.width - 5.dp.toPx()).coerceAtLeast(0f), y - measured.size.height / 2f),
      )
    }

    val slotW = chartW / strikes.size.coerceAtLeast(1)

    // Gamma Flip vertical dashed line
    if (flipIdx != null) {
      val xFlip = leftPad + slotW * flipIdx + slotW / 2f
      drawLine(
        color = GexFlipAmber.copy(alpha = 0.78f),
        start = Offset(xFlip, topPad),
        end = Offset(xFlip, topPad + chartH),
        strokeWidth = 1.2.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f),
      )
    }

    // Spot ATM vertical dashed line
    if (atmIdx != null) {
      val xSpot = leftPad + slotW * atmIdx + slotW / 2f
      drawLine(
        color = spotColor.copy(alpha = 0.8f),
        start = Offset(xSpot, topPad),
        end = Offset(xSpot, topPad + chartH),
        strokeWidth = 1.3.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 5f), 0f),
      )
    }

    val barW = (slotW * 0.56f).coerceIn(4.dp.toPx(), 16.dp.toPx())
    val labelStep = if (strikes.size > 10) 3 else 2

    strikes.forEachIndexed { idx, s ->
      val cx = leftPad + slotW * idx + slotW / 2f
      val alpha = if (selectedIdx == null || selectedIdx == idx) 0.94f else 0.34f

      if (showSplit) {
        if (s.callGexUsd > 0.0) {
          val h = ((s.callGexUsd / maxMag).toFloat() * halfH * animProgress).coerceAtLeast(2.dp.toPx())
          drawRoundRect(
            color = GexPositiveGreen.copy(alpha = alpha),
            topLeft = Offset(cx - barW / 2f, zeroY - h),
            size = Size(barW, h),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
          )
        }
        if (s.putGexUsd < 0.0) {
          val h = ((abs(s.putGexUsd) / maxMag).toFloat() * halfH * animProgress).coerceAtLeast(2.dp.toPx())
          drawRoundRect(
            color = GexNegativeRed.copy(alpha = alpha),
            topLeft = Offset(cx - barW / 2f, zeroY),
            size = Size(barW, h),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
          )
        }
      } else {
        if (abs(s.netGexUsd) > 0.0) {
          val isPos = s.netGexUsd >= 0.0
          val h = ((abs(s.netGexUsd) / maxMag).toFloat() * halfH * animProgress).coerceAtLeast(2.dp.toPx())
          drawRoundRect(
            color = (if (isPos) GexPositiveGreen else GexNegativeRed).copy(alpha = alpha),
            topLeft = Offset(cx - barW / 2f, if (isPos) zeroY - h else zeroY),
            size = Size(barW, h),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
          )
        }
      }

      if (idx == 0 || idx == strikes.lastIndex || idx % labelStep == 0) {
        val measured = textMeasurer.measure(Formatters.strike(s.strike), axisStyle)
        drawText(
          measured,
          topLeft = Offset(
            (cx - measured.size.width / 2f).coerceIn(leftPad, size.width - measured.size.width),
            topPad + chartH + 6.dp.toPx(),
          ),
        )
      }
    }
  }
}
