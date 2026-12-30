package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.domain.BlackScholesCalculator
import com.example.model.OptionChartRange
import com.example.model.OptionContract
import com.example.model.OptionContractChartState
import com.example.model.OptionPriceBar
import com.example.model.OptionSide
import com.example.ui.theme.MarketTheme
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PulseDeskTheme
import com.example.util.Formatters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

private fun formatOptAxisTime(epochSec: Long, isIntraday: Boolean): String {
  val fmt = SimpleDateFormat(if (isIntraday) "HH:mm" else "MMM d", Locale.US).apply {
    timeZone = TimeZone.getTimeZone("America/New_York")
  }
  return fmt.format(Date(epochSec * 1000L))
}

private fun formatOptTooltipTime(epochSec: Long, isIntraday: Boolean): String {
  val fmt = SimpleDateFormat(if (isIntraday) "MMM d • h:mm a" else "MMM d, yyyy", Locale.US).apply {
    timeZone = TimeZone.getTimeZone("America/New_York")
  }
  return "${fmt.format(Date(epochSec * 1000L))} ET"
}

@Composable
fun OptionContractChartDialog(
  underlyingTicker: String,
  spotPrice: Double,
  contract: OptionContract,
  chartState: OptionContractChartState,
  isChartDarkTheme: Boolean = true,
  onToggleChartTheme: () -> Unit = {},
  onSelectRange: (OptionChartRange) -> Unit,
  onRefresh: () -> Unit,
  onDismiss: () -> Unit,
) {
  BackHandler(onBack = onDismiss)

  PulseDeskTheme(darkTheme = isChartDarkTheme) {
  val market = MarketTheme.colors
  var isCandleStyle by rememberSaveable { mutableStateOf(false) }
  var inspectedIdx by remember(contract.contractSymbol, chartState.range, chartState.bars.size) {
    mutableStateOf<Int?>(null)
  }
  var showRangeHintIdx by remember { mutableIntStateOf(0) } // keeps Compose state minimal
  val totalBars = chartState.bars.size
  val minVisibleBars = 8f
  var visibleCount by remember(contract.contractSymbol, chartState.range, totalBars) {
    mutableFloatStateOf(totalBars.toFloat().coerceAtLeast(1f))
  }
  var endIndex by remember(contract.contractSymbol, chartState.range, totalBars) {
    mutableFloatStateOf(totalBars.toFloat().coerceAtLeast(1f))
  }

  val clampedVisible = if (totalBars > 0) {
    visibleCount.coerceIn(minVisibleBars.coerceAtMost(totalBars.toFloat()), totalBars.toFloat())
  } else 1f
  val clampedEnd = if (totalBars > 0) {
    endIndex.coerceIn(clampedVisible, totalBars.toFloat())
  } else 0f
  val startIdx = floor((clampedEnd - clampedVisible).toDouble()).toInt().coerceIn(0, (totalBars - 1).coerceAtLeast(0))
  val endIdxExclusive = ceil(clampedEnd.toDouble()).toInt().coerceIn(startIdx, totalBars)
  val zoomRatio = if (totalBars > 0 && clampedVisible > 0f) totalBars.toFloat() / clampedVisible else 1f

  fun zoomBy(factor: Float) {
    if (totalBars <= 1) return
    val minB = minVisibleBars.coerceAtMost(totalBars.toFloat())
    val maxB = totalBars.toFloat()
    val oldVis = clampedVisible
    val newVis = (oldVis / factor).coerceIn(minB, maxB)
    val isPinned = clampedEnd >= totalBars - 1.5f
    val center = clampedEnd - oldVis / 2f
    visibleCount = newVis
    endIndex = if (isPinned) maxB else (center + newVis / 2f).coerceIn(newVis, maxB)
  }

  fun resetFit() {
    if (totalBars <= 0) return
    visibleCount = totalBars.toFloat()
    endIndex = totalBars.toFloat()
    inspectedIdx = null
  }

  val isCall = contract.side == OptionSide.CALL
  val sideColor = if (isCall) market.bullish else market.bearish
  val sideLabel = if (isCall) "CALL" else "PUT"

  val isItm = if (spotPrice > 0.0) {
    if (isCall) spotPrice > contract.strike else spotPrice < contract.strike
  } else contract.inTheMoney

  val bars = chartState.bars
  val inspectedBar = inspectedIdx?.let { bars.getOrNull(it) }

  val refPrice = remember(bars, chartState.previousClose, chartState.range) {
    if (chartState.range == OptionChartRange.DAY_1) {
      chartState.previousClose ?: bars.firstOrNull()?.open
    } else {
      bars.firstOrNull()?.open ?: chartState.previousClose
    }
  }
  val displayPrice = inspectedBar?.close
    ?: bars.lastOrNull()?.close
    ?: contract.lastPrice
  val deltaUsd = if (inspectedBar != null && refPrice != null && refPrice > 0.0) {
    inspectedBar.close - refPrice
  } else if (bars.isNotEmpty() && refPrice != null && refPrice > 0.0) {
    bars.last().close - refPrice
  } else {
    contract.change
  }
  val deltaPct = if (refPrice != null && refPrice > 0.0 && bars.isNotEmpty()) {
    (deltaUsd / refPrice) * 100.0
  } else {
    contract.percentChange
  }
  val trendColor = if (deltaUsd >= 0.0) market.bullish else market.bearish

  val periodHigh = remember(bars) { bars.maxOfOrNull { it.high } }
  val periodLow = remember(bars) { bars.minOfOrNull { it.low } }
  val gamma = remember(contract, spotPrice) {
    if (spotPrice > 0.0) {
      BlackScholesCalculator.gamma(
        spotPrice = spotPrice,
        strike = contract.strike,
        expirationSec = contract.expirationSec,
        impliedVolatility = contract.impliedVolatility,
      )
    } else null
  }
  val breakeven = remember(contract) {
    val cost = if (contract.ask > 0.0) contract.ask else contract.lastPrice
    if (cost <= 0.0) null else if (isCall) contract.strike + cost else (contract.strike - cost).coerceAtLeast(0.0)
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(
      usePlatformDefaultWidth = false,
      dismissOnBackPress = true,
      dismissOnClickOutside = true,
    ),
  ) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, market.subtleBorder),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 24.dp)
        .widthIn(max = 600.dp)
        .testTag("option_contract_chart_dialog"),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Header row
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = "$underlyingTicker $${Formatters.strike(contract.strike)} $sideLabel",
                style = MaterialTheme.typography.titleMedium.copy(
                  fontWeight = FontWeight.Bold,
                  fontFamily = MonoFontFamily,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(5.dp))
                  .background(sideColor.copy(alpha = 0.16f))
                  .padding(horizontal = 6.dp, vertical = 2.dp),
              ) {
                Text(
                  text = if (isItm) "ITM" else "OTM",
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = sideColor,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                  ),
                )
              }
            }
            Text(
              text = "${Formatters.optionExpiry(contract.expirationSec)} exp • ${contract.contractSymbol.ifBlank { "Option Contract" }}",
              style = MaterialTheme.typography.labelSmall.copy(
                color = market.textMuted,
                fontFamily = MonoFontFamily,
                fontSize = 10.sp,
              ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = onRefresh,
              enabled = !chartState.isLoading,
              modifier = Modifier.testTag("option_chart_refresh_button"),
            ) {
              if (chartState.isLoading && chartState.hasBars) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.secondary,
                )
              } else {
                Icon(
                  imageVector = Icons.Filled.Refresh,
                  contentDescription = stringResource(R.string.cd_refresh_option_chart),
                  tint = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
            IconButton(
              onClick = onDismiss,
              modifier = Modifier.testTag("option_chart_close_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.cd_close_option_chart),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
              )
            }
          }
        }

        // Price headline & inspected timestamp
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.Bottom,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = if (displayPrice > 0.0) Formatters.price(displayPrice) else "$--.--",
              style = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
              ),
            )
            Text(
              text = if (inspectedBar != null) {
                formatOptTooltipTime(inspectedBar.timestampSec, chartState.range.isIntraday)
              } else {
                "${chartState.range.label} movement • x100 = ${Formatters.price(displayPrice * 100.0)}/contract"
              },
              style = MaterialTheme.typography.labelSmall.copy(
                color = market.textMuted,
                fontSize = 10.sp,
              ),
            )
          }
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(trendColor.copy(alpha = 0.14f))
              .padding(horizontal = 9.dp, vertical = 5.dp),
          ) {
            Text(
              text = "${Formatters.signedChange(deltaUsd)} (${Formatters.signedPercent(deltaPct)})",
              style = MaterialTheme.typography.labelMedium.copy(
                color = trendColor,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
              ),
            )
          }
        }

        // Timeframe pills + Line/Candle toggle
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .background(MaterialTheme.colorScheme.surfaceContainerHigh)
              .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            OptionChartRange.entries.forEach { range ->
              val selected = chartState.range == range
              Box(
                modifier = Modifier
                  .height(48.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                  .clickable {
                    showRangeHintIdx += 1
                    onSelectRange(range)
                  }
                  .padding(horizontal = 13.dp)
                  .testTag("option_chart_range_${range.label}"),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = range.label,
                  style = MaterialTheme.typography.labelMedium.copy(
                    color = if (selected) MaterialTheme.colorScheme.secondary else market.textMuted,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                  ),
                )
              }
            }
          }

          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = onToggleChartTheme,
              modifier = Modifier.testTag("option_chart_theme_toggle"),
            ) {
              Icon(
                imageVector = if (isChartDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                contentDescription = stringResource(R.string.cd_chart_theme_toggle),
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(20.dp),
              )
            }
            IconButton(
              onClick = { isCandleStyle = !isCandleStyle },
              modifier = Modifier.testTag("option_chart_style_toggle"),
            ) {
              Icon(
                imageVector = if (isCandleStyle) Icons.Outlined.ShowChart else Icons.Outlined.CandlestickChart,
                contentDescription = stringResource(R.string.cd_chart_style),
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(22.dp),
              )
            }
          }
        }

        // Inspected OHLCV strip when scrubbing
        if (inspectedBar != null) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(8.dp))
              .background(MaterialTheme.colorScheme.surfaceContainerLow)
              .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            MiniOhlcLabel("O", Formatters.pricePlain(inspectedBar.open))
            MiniOhlcLabel("H", Formatters.pricePlain(inspectedBar.high), market.bullish)
            MiniOhlcLabel("L", Formatters.pricePlain(inspectedBar.low), market.bearish)
            MiniOhlcLabel("C", Formatters.pricePlain(inspectedBar.close))
            MiniOhlcLabel("V", Formatters.compactVolume(inspectedBar.volume), MaterialTheme.colorScheme.secondary)
          }
        }

        // Main Chart Body
        when {
          chartState.isLoading && !chartState.hasBars -> {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow),
              contentAlignment = Alignment.Center,
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                CircularProgressIndicator(
                  color = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(26.dp),
                  strokeWidth = 2.5.dp,
                )
                Text(
                  text = "Loading ${chartState.range.label} history for ${contract.contractSymbol.ifBlank { "contract" }}…",
                  style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
                )
              }
            }
          }

          chartState.errorMessage != null && !chartState.hasBars -> {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(market.bearishContainer.copy(alpha = 0.6f))
                .padding(20.dp),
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
                text = chartState.errorMessage,
                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                textAlign = TextAlign.Center,
              )
              Button(
                onClick = onRefresh,
                modifier = Modifier.testTag("option_chart_retry_button"),
              ) {
                Text(text = stringResource(R.string.error_retry))
              }
            }
          }

          chartState.hasLoaded && !chartState.hasBars -> {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              Text(
                text = "No ${chartState.range.label} trades recorded",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              )
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = "This contract may be illiquid or outside market hours. Try 5D, 1M, or 3M above.",
                style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
                textAlign = TextAlign.Center,
              )
            }
          }

          chartState.hasBars -> {
            OptionMovementCanvas(
              bars = bars,
              startIdx = startIdx,
              endIdxExclusive = endIdxExclusive,
              minVisibleBars = minVisibleBars,
              visibleCount = clampedVisible,
              endIndex = clampedEnd,
              isIntraday = chartState.range.isIntraday,
              isCandleStyle = isCandleStyle,
              accent = trendColor,
              referencePrice = refPrice,
              inspectedIdx = inspectedIdx,
              onInspectIdx = { inspectedIdx = it },
              onZoomPanChange = { newVis, newEnd ->
                visibleCount = newVis
                endIndex = newEnd
              },
            )
            val canZoomOut = totalBars > 1 && clampedVisible < totalBars - 0.5f
            val canZoomIn = totalBars > 1 && clampedVisible > minVisibleBars.coerceAtMost(totalBars.toFloat()) + 0.5f
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Tap to inspect • Pinch zoom • Drag pan",
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = market.textMuted,
                    fontSize = 10.sp,
                  ),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${endIdxExclusive - startIdx} / $totalBars bars • ${String.format(Locale.US, "%.1f", zoomRatio)}x",
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = MaterialTheme.colorScheme.secondary,
                    fontSize = 10.sp,
                  ),
                )
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                  onClick = { zoomBy(0.68f) },
                  enabled = canZoomOut,
                  modifier = Modifier.testTag("option_chart_zoom_out_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Remove,
                    contentDescription = stringResource(R.string.cd_zoom_out),
                    tint = if (canZoomOut) MaterialTheme.colorScheme.onSurface else market.textMuted.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp),
                  )
                }
                IconButton(
                  onClick = { zoomBy(1.45f) },
                  enabled = canZoomIn,
                  modifier = Modifier.testTag("option_chart_zoom_in_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.cd_zoom_in),
                    tint = if (canZoomIn) MaterialTheme.colorScheme.onSurface else market.textMuted.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp),
                  )
                }
                IconButton(
                  onClick = { resetFit() },
                  enabled = totalBars > 1,
                  modifier = Modifier.testTag("option_chart_zoom_fit_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.FitScreen,
                    contentDescription = stringResource(R.string.cd_zoom_fit),
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }
        }

        HorizontalDivider(color = market.subtleBorder)

        // Contract Stats Grid (2 rows × 3 pills)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ContractMetricCell(
            label = "BID / ASK",
            value = "${Formatters.pricePlain(contract.bid)} / ${Formatters.pricePlain(contract.ask)}",
            modifier = Modifier.weight(1.2f),
          )
          ContractMetricCell(
            label = "VOLUME",
            value = Formatters.compactVolume(contract.volume),
            modifier = Modifier.weight(0.9f),
          )
          ContractMetricCell(
            label = "OPEN INT",
            value = Formatters.compactVolume(contract.openInterest),
            modifier = Modifier.weight(0.9f),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ContractMetricCell(
            label = "IV",
            value = Formatters.ivPercent(contract.impliedVolatility),
            valueColor = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1f),
          )
          ContractMetricCell(
            label = "BS Δ / Γ",
            value = "${Formatters.delta(contract.delta)} / ${gamma?.let { String.format(Locale.US, "%.3f", it) } ?: "--"}",
            valueColor = sideColor,
            modifier = Modifier.weight(1.1f),
          )
          ContractMetricCell(
            label = "BREAKEVEN",
            value = breakeven?.let { Formatters.price(it) } ?: "--",
            modifier = Modifier.weight(1f),
          )
        }

        if (periodLow != null && periodHigh != null) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "${chartState.range.label} Low ${Formatters.price(periodLow)}",
              style = MaterialTheme.typography.labelSmall.copy(
                color = market.bearish,
                fontFamily = MonoFontFamily,
              ),
            )
            Text(
              text = "${chartState.range.label} High ${Formatters.price(periodHigh)}",
              style = MaterialTheme.typography.labelSmall.copy(
                color = market.bullish,
                fontFamily = MonoFontFamily,
              ),
            )
          }
        }
      }
    }
  }
  }
}

@Composable
private fun MiniOhlcLabel(key: String, value: String, color: Color = MaterialTheme.colorScheme.onSurface) {
  Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(
      text = key,
      style = MaterialTheme.typography.labelSmall.copy(
        color = MarketTheme.colors.textMuted,
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
      ),
    )
    Text(
      text = value,
      style = MaterialTheme.typography.labelSmall.copy(
        color = color,
        fontFamily = MonoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
      ),
    )
  }
}

@Composable
private fun ContractMetricCell(
  label: String,
  value: String,
  valueColor: Color = MaterialTheme.colorScheme.onSurface,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .background(MaterialTheme.colorScheme.surfaceContainerLow)
      .padding(horizontal = 9.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(
        color = MarketTheme.colors.textMuted,
        fontSize = 9.sp,
        fontWeight = FontWeight.SemiBold,
      ),
      maxLines = 1,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.labelMedium.copy(
        color = valueColor,
        fontFamily = MonoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
      ),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun OptionMovementCanvas(
  bars: List<OptionPriceBar>,
  startIdx: Int,
  endIdxExclusive: Int,
  minVisibleBars: Float,
  visibleCount: Float,
  endIndex: Float,
  isIntraday: Boolean,
  isCandleStyle: Boolean,
  accent: Color,
  referencePrice: Double?,
  inspectedIdx: Int?,
  onInspectIdx: (Int?) -> Unit,
  onZoomPanChange: (Float, Float) -> Unit,
) {
  val market = MarketTheme.colors
  val dotRingColor = MaterialTheme.colorScheme.surface
  val textMeasurer = rememberTextMeasurer()
  val muted = market.textMuted
  val gridColor = market.subtleBorder
  val bullColor = market.bullish
  val bearColor = market.bearish
  val axisStyle = TextStyle(color = muted, fontSize = 9.sp, fontFamily = MonoFontFamily)

  val visibleBars = remember(bars, startIdx, endIdxExclusive) {
    if (bars.isEmpty() || endIdxExclusive <= startIdx) emptyList()
    else bars.subList(startIdx.coerceIn(0, bars.lastIndex), endIdxExclusive.coerceIn(0, bars.size))
  }
  if (visibleBars.isEmpty()) return

  val rawMin = minOf(visibleBars.minOf { it.low }, referencePrice ?: visibleBars.minOf { it.low })
  val rawMax = maxOf(visibleBars.maxOf { it.high }, referencePrice ?: visibleBars.maxOf { it.high })
  val pad = ((rawMax - rawMin) * 0.12).coerceAtLeast(0.02)
  val minY = (rawMin - pad).coerceAtLeast(0.0)
  val maxY = rawMax + pad
  val spanY = (maxY - minY).coerceAtLeast(0.05)
  val maxVol = (visibleBars.maxOfOrNull { it.volume } ?: 0L).coerceAtLeast(1L)

  val liveVisibleCount by rememberUpdatedState(visibleCount)
  val liveEndIndex by rememberUpdatedState(endIndex)
  val liveStartIdx by rememberUpdatedState(startIdx)
  val liveEndIdxExclusive by rememberUpdatedState(endIdxExclusive)
  val liveInspectedIdx by rememberUpdatedState(inspectedIdx)
  val totalBars = bars.size

  Canvas(
    modifier = Modifier
      .fillMaxWidth()
      .height(228.dp)
      .clip(RoundedCornerShape(14.dp))
      .background(MaterialTheme.colorScheme.surfaceContainerLow)
      .pointerInput(totalBars) {
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          val downPos = down.position
          var didDragOrZoom = false
          var maxPointerCount = 1
          val tapSlopPx = viewConfiguration.touchSlop
          val leftPadPx = 44.dp.toPx()
          val chartW = (size.width - leftPadPx - 10.dp.toPx()).coerceAtLeast(1f)

          do {
            val event = awaitPointerEvent()
            val pressed = event.changes.filter { it.pressed }
            if (pressed.size > maxPointerCount) maxPointerCount = pressed.size
            if (totalBars > 1) {
              if (pressed.size >= 2) {
                didDragOrZoom = true
                val zoomChange = event.calculateZoom()
                val centroidSize = event.calculateCentroidSize(useCurrent = false)
                if (centroidSize > 0f && zoomChange > 0f && abs(zoomChange - 1f) > 0.002f) {
                  val minB = minVisibleBars.coerceAtMost(totalBars.toFloat())
                  val maxB = totalBars.toFloat()
                  val oldVis = liveVisibleCount
                  val newVis = (oldVis / zoomChange).coerceIn(minB, maxB)
                  val centroidX = pressed.map { it.position.x }.average().toFloat()
                  val anchorRatio = ((centroidX - leftPadPx) / chartW).coerceIn(0f, 1f)
                  val oldStart = liveEndIndex - oldVis
                  val anchorBar = oldStart + anchorRatio * oldVis
                  val newEnd = (anchorBar + (1f - anchorRatio) * newVis).coerceIn(newVis, maxB)
                  onZoomPanChange(newVis, newEnd)
                }
                event.changes.forEach { it.consume() }
              } else if (!event.changes.any { it.isConsumed }) {
                val panChange = event.calculatePan()
                val currentPos = event.changes.firstOrNull()?.position ?: downPos
                val totalMoved = (currentPos - downPos).getDistance()
                if (totalMoved > tapSlopPx && abs(panChange.x) >= abs(panChange.y)) {
                  didDragOrZoom = true
                  val barsPerPx = liveVisibleCount / chartW
                  val deltaBars = -panChange.x * barsPerPx
                  val newEnd = (liveEndIndex + deltaBars).coerceIn(liveVisibleCount, totalBars.toFloat())
                  onZoomPanChange(liveVisibleCount, newEnd)
                  event.changes.forEach { if (it.positionChanged()) it.consume() }
                } else if (totalMoved > tapSlopPx) {
                  didDragOrZoom = true
                }
              }
            }
          } while (event.changes.any { it.pressed })

          if (!didDragOrZoom && maxPointerCount == 1 && totalBars > 0) {
            val ratio = ((downPos.x - leftPadPx) / chartW).coerceIn(0f, 1f)
            val visSpan = (liveEndIdxExclusive - liveStartIdx).coerceAtLeast(1)
            val globalIdx = (liveStartIdx + ratio * (visSpan - 1)).roundToInt().coerceIn(0, totalBars - 1)
            onInspectIdx(if (liveInspectedIdx == globalIdx) null else globalIdx)
          }
        }
      },
  ) {
    val leftPad = 44.dp.toPx()
    val rightPad = 10.dp.toPx()
    val topPad = 14.dp.toPx()
    val bottomPad = 24.dp.toPx()
    val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
    val totalPlotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
    val volAreaH = totalPlotH * 0.22f
    val priceH = totalPlotH - volAreaH - 6.dp.toPx()
    val priceBottomY = topPad + priceH
    val plotBottomY = topPad + totalPlotH

    fun yFor(price: Double): Float =
      priceBottomY - (((price - minY) / spanY).toFloat().coerceIn(0f, 1f) * priceH)

    fun xFor(localIdx: Int): Float =
      if (visibleBars.size <= 1) leftPad + chartW / 2f
      else leftPad + (localIdx.toFloat() / visibleBars.lastIndex.toFloat()) * chartW

    // Horizontal grid lines & Y-axis labels
    listOf(maxY, (maxY + minY) / 2.0, minY).forEach { pv ->
      val y = yFor(pv)
      drawLine(
        color = gridColor,
        start = Offset(leftPad, y),
        end = Offset(leftPad + chartW, y),
        strokeWidth = 1.dp.toPx(),
      )
      val measured = textMeasurer.measure("$${Formatters.pricePlain(pv)}", axisStyle)
      drawText(
        measured,
        topLeft = Offset((leftPad - measured.size.width - 5.dp.toPx()).coerceAtLeast(2.dp.toPx()), y - measured.size.height / 2f),
      )
    }

    // Reference baseline (previous close or period open)
    if (referencePrice != null && referencePrice in minY..maxY) {
      val ry = yFor(referencePrice)
      drawLine(
        color = muted.copy(alpha = 0.6f),
        start = Offset(leftPad, ry),
        end = Offset(leftPad + chartW, ry),
        strokeWidth = 1.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
      )
    }

    // Volume bars at bottom
    val slotW = chartW / visibleBars.size.coerceAtLeast(1)
    val volBarW = (slotW * 0.62f).coerceIn(2.dp.toPx(), 10.dp.toPx())
    visibleBars.forEachIndexed { idx, bar ->
      if (bar.volume > 0L) {
        val x = xFor(idx)
        val vh = ((bar.volume.toFloat() / maxVol.toFloat()) * volAreaH).coerceAtLeast(1.5.dp.toPx())
        val vColor = if (bar.close >= bar.open) bullColor.copy(alpha = 0.36f) else bearColor.copy(alpha = 0.36f)
        drawRoundRect(
          color = vColor,
          topLeft = Offset(x - volBarW / 2f, plotBottomY - vh),
          size = Size(volBarW, vh),
          cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
        )
      }
    }

    // Line or Candlestick plot
    if (isCandleStyle && visibleBars.size >= 2) {
      val bodyW = (slotW * 0.6f).coerceIn(2.5.dp.toPx(), 10.dp.toPx())
      visibleBars.forEachIndexed { idx, bar ->
        val x = xFor(idx)
        val isUp = bar.close >= bar.open
        val c = if (isUp) bullColor else bearColor
        drawLine(
          color = c,
          start = Offset(x, yFor(bar.high)),
          end = Offset(x, yFor(bar.low)),
          strokeWidth = 1.2.dp.toPx(),
        )
        val topY = yFor(maxOf(bar.open, bar.close))
        val botY = yFor(minOf(bar.open, bar.close))
        val bodyH = (botY - topY).coerceAtLeast(2.dp.toPx())
        drawRect(
          color = c,
          topLeft = Offset(x - bodyW / 2f, topY),
          size = Size(bodyW, bodyH),
        )
      }
    } else if (visibleBars.size == 1) {
      val x = xFor(0)
      val y = yFor(visibleBars[0].close)
      drawCircle(color = accent, radius = 5.dp.toPx(), center = Offset(x, y))
    } else {
      val linePath = Path()
      val areaPath = Path()
      visibleBars.forEachIndexed { idx, bar ->
        val x = xFor(idx)
        val y = yFor(bar.close)
        if (idx == 0) {
          linePath.moveTo(x, y)
          areaPath.moveTo(x, priceBottomY)
          areaPath.lineTo(x, y)
        } else {
          linePath.lineTo(x, y)
          areaPath.lineTo(x, y)
        }
      }
      areaPath.lineTo(xFor(visibleBars.lastIndex), priceBottomY)
      areaPath.close()

      drawPath(
        path = areaPath,
        brush = Brush.verticalGradient(
          colors = listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.02f)),
          startY = topPad,
          endY = priceBottomY,
        ),
      )
      drawPath(
        path = linePath,
        color = accent,
        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
      )
    }

    // Crosshair inspection marker
    val localInspected = inspectedIdx?.let { it - startIdx }
    if (localInspected != null && localInspected in visibleBars.indices) {
      val bar = visibleBars[localInspected]
      val ix = xFor(localInspected)
      val iy = yFor(bar.close)
      drawLine(
        color = muted.copy(alpha = 0.72f),
        start = Offset(ix, topPad),
        end = Offset(ix, plotBottomY),
        strokeWidth = 1.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f),
      )
      drawCircle(color = dotRingColor, radius = 5.dp.toPx(), center = Offset(ix, iy))
      drawCircle(color = accent, radius = 3.2.dp.toPx(), center = Offset(ix, iy))
    }

    // X-axis labels
    val tickIndices = if (visibleBars.size <= 3) visibleBars.indices.toList()
    else listOf(0, visibleBars.size / 3, (visibleBars.size * 2) / 3, visibleBars.lastIndex).distinct()
    tickIndices.forEach { idx ->
      val x = xFor(idx)
      val measured = textMeasurer.measure(formatOptAxisTime(visibleBars[idx].timestampSec, isIntraday), axisStyle)
      drawText(
        measured,
        topLeft = Offset(
          (x - measured.size.width / 2f).coerceIn(leftPad, size.width - measured.size.width - 2.dp.toPx()),
          plotBottomY + 6.dp.toPx(),
        ),
      )
    }
  }
}
