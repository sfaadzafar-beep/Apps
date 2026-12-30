package com.example.ui.components

import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.example.R
import com.example.model.ChartOverlays
import com.example.model.ChartRange
import com.example.model.ChartStyle
import com.example.model.SignalAction
import com.example.model.SignalConfig
import com.example.model.TickerSnapshot
import com.example.model.TrendlineKind
import com.example.ui.theme.MarketTheme
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PulseDeskTheme
import com.example.util.Formatters
import com.example.viewmodel.ChartFocusRequest
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

private val OrHighColor = Color(0xFF14B8A6) // Teal (15m ORH)
private val OrLowColor = Color(0xFFFB7185)  // Rose (15m ORL)

@Composable
fun ZoomableStockChartCard(
  snapshot: TickerSnapshot,
  selectedRange: ChartRange,
  chartStyle: ChartStyle,
  overlays: ChartOverlays,
  signalConfig: SignalConfig = SignalConfig(),
  isInspectMode: Boolean,
  isChartDarkTheme: Boolean = true,
  focusRequest: ChartFocusRequest?,
  onSelectRange: (ChartRange) -> Unit,
  onToggleChartStyle: () -> Unit,
  onToggleInspectMode: () -> Unit,
  onToggleChartTheme: () -> Unit = {},
  onUpdateOverlays: ((ChartOverlays) -> ChartOverlays) -> Unit,
  onToggleTrendSignalFilter: () -> Unit = {},
  onConsumeFocus: () -> Unit,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val candles = snapshot.candles
  val totalBars = candles.size
  val openingRange = snapshot.openingRange15m
  val minVisibleBars = 8f
  val defaultVisibleBars = remember(totalBars, selectedRange) {
    when {
      totalBars <= 0 -> 42f
      selectedRange == ChartRange.DAY_15M -> totalBars.toFloat()
      selectedRange == ChartRange.DAY_1M -> totalBars.toFloat().coerceAtMost(72f)
      selectedRange == ChartRange.DAY_5M -> totalBars.toFloat().coerceAtMost(54f)
      selectedRange == ChartRange.DAY_2M -> totalBars.toFloat().coerceAtMost(62f)
      else -> totalBars.toFloat().coerceAtMost(96f)
    }
  }

  var isFullScreen by rememberSaveable { mutableStateOf(false) }
  var visibleCount by remember(snapshot.watched, selectedRange) { mutableFloatStateOf(defaultVisibleBars) }
  var endIndex by remember(snapshot.watched, selectedRange) { mutableFloatStateOf(totalBars.toFloat()) }
  var isPinnedToLive by remember(snapshot.watched, selectedRange) { mutableStateOf(true) }
  var userHasAdjustedZoom by remember(snapshot.watched, selectedRange) { mutableStateOf(false) }
  var inspectedGlobalIndex by remember(snapshot.watched, selectedRange) { mutableStateOf<Int?>(null) }
  var highlightedSignalIndex by remember(snapshot.watched, selectedRange) { mutableStateOf<Int?>(null) }
  var lastPlotWidthPx by remember { mutableFloatStateOf(600f) }

  LaunchedEffect(snapshot.watched, selectedRange, totalBars) {
    if (totalBars > 0) {
      if (!userHasAdjustedZoom) {
        visibleCount = defaultVisibleBars.coerceIn(minVisibleBars.coerceAtMost(totalBars.toFloat()), totalBars.toFloat())
        endIndex = totalBars.toFloat()
        isPinnedToLive = true
      } else {
        visibleCount = visibleCount.coerceIn(minVisibleBars.coerceAtMost(totalBars.toFloat()), totalBars.toFloat())
        if (isPinnedToLive) {
          endIndex = totalBars.toFloat()
        } else {
          endIndex = endIndex.coerceIn(visibleCount, totalBars.toFloat())
        }
      }
    }
  }

  LaunchedEffect(focusRequest?.requestId, totalBars) {
    val req = focusRequest ?: return@LaunchedEffect
    if (req.symbol == snapshot.watched && totalBars > 0) {
      val target = req.candleIndex.coerceIn(0, totalBars - 1)
      val targetWindow = minOf(totalBars.toFloat(), 48f).coerceAtLeast(minVisibleBars.coerceAtMost(totalBars.toFloat()))
      visibleCount = targetWindow
      endIndex = (target + targetWindow * 0.5f).coerceIn(targetWindow, totalBars.toFloat())
      isPinnedToLive = endIndex >= totalBars - 1f
      userHasAdjustedZoom = true
      inspectedGlobalIndex = target
      highlightedSignalIndex = target
      onConsumeFocus()
    }
  }

  LaunchedEffect(isInspectMode) {
    if (!isInspectMode) {
      inspectedGlobalIndex = null
    } else if (inspectedGlobalIndex == null && totalBars > 0) {
      inspectedGlobalIndex = (endIndex.toInt() - 1).coerceIn(0, totalBars - 1)
    }
  }

  fun zoomBy(factor: Float) {
    if (totalBars <= 1) return
    val minB = minVisibleBars.coerceAtMost(totalBars.toFloat())
    val maxB = totalBars.toFloat()
    val oldVisible = visibleCount
    val newVisible = (visibleCount / factor).coerceIn(minB, maxB)
    val center = endIndex - oldVisible / 2f
    visibleCount = newVisible
    endIndex = if (isPinnedToLive) {
      totalBars.toFloat()
    } else {
      (center + newVisible / 2f).coerceIn(newVisible, totalBars.toFloat())
    }
    isPinnedToLive = endIndex >= totalBars - 1.5f
    userHasAdjustedZoom = true
  }

  fun resetFit() {
    if (totalBars <= 0) return
    visibleCount = totalBars.toFloat()
    endIndex = totalBars.toFloat()
    isPinnedToLive = true
    userHasAdjustedZoom = true
    highlightedSignalIndex = null
    inspectedGlobalIndex = null
  }

  val clampedVisible = if (totalBars > 0) {
    visibleCount.coerceIn(minVisibleBars.coerceAtMost(totalBars.toFloat()), totalBars.toFloat())
  } else 1f
  val clampedEnd = if (totalBars > 0) {
    endIndex.coerceIn(clampedVisible, totalBars.toFloat())
  } else 0f
  val startIdx = (floor((clampedEnd - clampedVisible).toDouble()).toInt()).coerceIn(0, (totalBars - 1).coerceAtLeast(0))
  val endIdxExclusive = (ceil(clampedEnd.toDouble()).toInt()).coerceIn(startIdx, totalBars)
  val zoomRatio = if (totalBars > 0 && clampedVisible > 0f) totalBars.toFloat() / clampedVisible else 1f

  val visibleSignals = remember(snapshot.signals, signalConfig.filterSignalsByTrend) {
    if (signalConfig.filterSignalsByTrend) snapshot.signals.filter { it.trendAligned }
    else snapshot.signals
  }
  val signalByCandle = remember(visibleSignals) {
    val map = mutableMapOf<Int, com.example.model.TradeSignal>()
    // Put non-trendline signals first, then let LuxAlgo trendline breaks take priority
    visibleSignals.filterNot { it.isTrendlineBreak }.forEach { map[it.candleIndex] = it }
    visibleSignals.filter { it.isTrendlineBreak }.forEach { map[it.candleIndex] = it }
    map.toMap()
  }
  val trendlineBreaks = remember(visibleSignals) {
    visibleSignals.filter { it.isTrendlineBreak }
  }
  val trendlineBreakByCandle = remember(trendlineBreaks) {
    trendlineBreaks.associateBy { it.candleIndex }
  }

  val activeInspectCandle = inspectedGlobalIndex?.let { candles.getOrNull(it) }
  val activeInspectSignal = inspectedGlobalIndex?.let { signalByCandle[it] }

  val pulseTransition = rememberInfiniteTransition(label = "live_price_dot")
  val livePulse by pulseTransition.animateFloat(
    initialValue = 1f,
    targetValue = 0.25f,
    animationSpec = infiniteRepeatable(tween(950), RepeatMode.Reverse),
    label = "dot_pulse",
  )

  val currentStartIdx by rememberUpdatedState(startIdx)
  val currentEndIdxExclusive by rememberUpdatedState(endIdxExclusive)
  val currentPlotWidthPx by rememberUpdatedState(lastPlotWidthPx)

  val textMeasurer = rememberTextMeasurer()

  val chartCardContent: @Composable (Modifier) -> Unit = { cardModifier ->
    PulseDeskTheme(darkTheme = isChartDarkTheme) {
      val market = MarketTheme.colors
      val axisLabelStyle = TextStyle(
        fontFamily = MonoFontFamily,
        fontSize = 10.sp,
        color = market.textMuted,
        fontFeatureSettings = "tnum",
      )
      val badgeTextStyle = TextStyle(
        fontFamily = MonoFontFamily,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        color = Color.White,
        fontFeatureSettings = "tnum",
      )
      val orBadgeStyle = TextStyle(
        fontFamily = MonoFontFamily,
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        color = Color.White,
        fontFeatureSettings = "tnum",
      )
      val tooltipPriceStyle = TextStyle(
        fontFamily = MonoFontFamily,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        fontFeatureSettings = "tnum",
      )
      val tooltipTimeStyle = TextStyle(
        fontFamily = MonoFontFamily,
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontFeatureSettings = "tnum",
      )
      val tooltipBg = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.96f)
      val tooltipBorder = MaterialTheme.colorScheme.secondary
      val tlBuyBadgeTextStyle = TextStyle(
        fontFamily = MonoFontFamily,
        fontSize = 8.5.sp,
        fontWeight = FontWeight.ExtraBold,
        color = if (market.isDark) Color(0xFF041A0E) else Color.White,
        letterSpacing = 0.3.sp,
      )
      val tlSellBadgeTextStyle = TextStyle(
        fontFamily = MonoFontFamily,
        fontSize = 8.5.sp,
        fontWeight = FontWeight.ExtraBold,
        color = Color.White,
        letterSpacing = 0.3.sp,
      )
      val tlBadgeSurfaceStroke = MaterialTheme.colorScheme.surface
      val signalArrowBuyTextStyle = TextStyle(
        fontFamily = MonoFontFamily,
        fontSize = 8.sp,
        fontWeight = FontWeight.Bold,
        color = market.bullish,
        fontFeatureSettings = "tnum",
      )
      val signalArrowSellTextStyle = TextStyle(
        fontFamily = MonoFontFamily,
        fontSize = 8.sp,
        fontWeight = FontWeight.Bold,
        color = market.bearish,
        fontFeatureSettings = "tnum",
      )
      val signalPricePillBg = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)

      Surface(
        shape = if (isFullScreen) RoundedCornerShape(0.dp) else RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = if (isFullScreen) null else BorderStroke(1.dp, market.subtleBorder),
        modifier = if (isFullScreen) cardModifier.fillMaxSize() else cardModifier.fillMaxWidth(),
      ) {
      Column(modifier = if (isFullScreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth()) {
        // Top View Mode Tab Strip (Normal Chart | Full Screen)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(
              if (isFullScreen) MaterialTheme.colorScheme.surfaceContainerLow
              else Color.Transparent
            )
            .padding(
              start = 12.dp,
              end = 10.dp,
              top = if (isFullScreen) 4.dp else 6.dp,
              bottom = if (isFullScreen) 4.dp else 0.dp,
            ),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (isFullScreen) {
            val pctColor = if (snapshot.changePercent >= 0.0) market.bullish else market.bearish
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.weight(1f),
            ) {
              Text(
                text = snapshot.watched.displayTicker,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (snapshot.hasData) {
                Text(
                  text = Formatters.price(snapshot.lastPrice),
                  style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                  ),
                  maxLines = 1,
                )
                Text(
                  text = Formatters.signedPercent(snapshot.changePercent),
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = pctColor,
                    fontFeatureSettings = "tnum",
                  ),
                  maxLines = 1,
                )
              }
            }
            Spacer(modifier = Modifier.width(8.dp))
            FilledTonalButton(
              onClick = { isFullScreen = false },
              shape = RoundedCornerShape(10.dp),
              colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.secondary,
              ),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              modifier = Modifier
                .height(48.dp)
                .testTag("chart_exit_fullscreen_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.FullscreenExit,
                contentDescription = stringResource(R.string.cd_exit_fullscreen),
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = stringResource(R.string.chart_back_to_normal),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
              )
            }
          } else {
            // Segmented mode tab strip visible at the top of every chart card
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(3.dp),
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .clip(RoundedCornerShape(9.dp))
                  .background(MaterialTheme.colorScheme.surface)
                  .clickable(enabled = false) {}
                  .testTag("chart_mode_normal_tab"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Filled.CandlestickChart,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.chart_tab_normal),
                  style = MaterialTheme.typography.labelLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                  ),
                  maxLines = 1,
                )
              }
              Row(
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .clip(RoundedCornerShape(9.dp))
                  .background(Color.Transparent)
                  .clickable { isFullScreen = true }
                  .testTag("chart_mode_fullscreen_tab"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Filled.Fullscreen,
                  contentDescription = stringResource(R.string.cd_enter_fullscreen),
                  tint = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                  text = stringResource(R.string.chart_tab_fullscreen),
                  style = MaterialTheme.typography.labelLarge.copy(
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold,
                  ),
                  maxLines = 1,
                )
              }
            }
          }
        }
        // Top Range Selector + Chart Toolbar
        Row(
          modifier = Modifier
            .fillMaxWidth()
          .padding(start = 12.dp, end = 4.dp, top = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        LazyRow(
          modifier = Modifier.weight(1f),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          contentPadding = PaddingValues(end = 6.dp),
        ) {
          items(ChartRange.entries, key = { it.name }) { range ->
            val selected = range == selectedRange
            Box(
              modifier = Modifier
                .height(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { onSelectRange(range) }
                .testTag("range_${range.name.lowercase()}"),
              contentAlignment = Alignment.Center,
            ) {
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .background(
                    if (selected) MaterialTheme.colorScheme.secondaryContainer
                    else Color.Transparent
                  )
                  .padding(horizontal = 9.dp, vertical = 6.dp),
              ) {
                Text(
                  text = range.chipLabel,
                  style = MaterialTheme.typography.labelMedium.copy(
                    color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  ),
                  maxLines = 1,
                )
              }
            }
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = onToggleChartTheme,
            modifier = Modifier.testTag("chart_theme_toggle"),
          ) {
            Icon(
              imageVector = if (isChartDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
              contentDescription = stringResource(R.string.cd_chart_theme_toggle),
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(19.dp),
            )
          }
          IconButton(
            onClick = onToggleChartStyle,
            modifier = Modifier.testTag("chart_style_toggle"),
          ) {
            Icon(
              imageVector = if (chartStyle == ChartStyle.CANDLES) Icons.Filled.CandlestickChart else Icons.Filled.ShowChart,
              contentDescription = stringResource(R.string.cd_chart_style),
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(20.dp),
            )
          }
          IconButton(
            onClick = onToggleInspectMode,
            modifier = Modifier.testTag("chart_inspect_toggle"),
          ) {
            Box(
              modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                  if (isInspectMode) MaterialTheme.colorScheme.secondaryContainer
                  else Color.Transparent
                ),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Filled.TouchApp,
                contentDescription = stringResource(R.string.cd_crosshair_toggle),
                tint = if (isInspectMode) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }

      // Quick Indicator Toggle Legend OR Crosshair Readout Bar
      if (activeInspectCandle != null) {
        val candleIsUp = activeInspectCandle.close >= activeInspectCandle.open
        val candleColor = if (candleIsUp) market.bullish else market.bearish
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = Formatters.price(activeInspectCandle.close),
                style = MaterialTheme.typography.titleSmall.copy(
                  fontFamily = MonoFontFamily,
                  color = candleColor,
                  fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
              )
              Text(
                text = Formatters.fullDateTime(activeInspectCandle.timestampSec),
                style = MaterialTheme.typography.labelSmall.copy(
                  color = MaterialTheme.colorScheme.secondary,
                  fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
              val inspectRsiSuffix = activeInspectCandle.rsi?.let { "  RSI ${String.format(Locale.US, "%.1f", it)}" }.orEmpty()
              Text(
                text = "O ${Formatters.pricePlain(activeInspectCandle.open)}  H ${Formatters.pricePlain(activeInspectCandle.high)}  L ${Formatters.pricePlain(activeInspectCandle.low)}$inspectRsiSuffix",
                style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (activeInspectSignal != null) {
                SignalBadge(action = activeInspectSignal.action, compact = true)
              }
            }
          }
          IconButton(
            onClick = { inspectedGlobalIndex = null },
            modifier = Modifier.testTag("chart_clear_inspect_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = "Clear chart selection",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      } else {
        LazyRow(
          modifier = Modifier.fillMaxWidth(),
          contentPadding = PaddingValues(horizontal = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          item {
            ToggleLegendPill(
              color = market.trendlineUpper,
              label = "Lux TL",
              value = if (trendlineBreaks.isNotEmpty()) "${trendlineBreaks.size} brk" else null,
              enabled = overlays.showTrendlines,
              onClick = { onUpdateOverlays { it.copy(showTrendlines = !it.showTrendlines) } },
            )
          }
          item {
            val nonBreakCount = visibleSignals.count { !it.isTrendlineBreak }
            ToggleLegendPill(
              color = market.bullish,
              label = "B/S Arrows",
              value = if (nonBreakCount > 0) "$nonBreakCount" else null,
              enabled = overlays.showSignals,
              onClick = { onUpdateOverlays { it.copy(showSignals = !it.showSignals) } },
            )
          }
          if (overlays.showSignals) {
            item {
              ToggleLegendPill(
                color = market.bearish,
                label = "Signal $",
                value = null,
                enabled = overlays.showSignalPrices,
                onClick = { onUpdateOverlays { it.copy(showSignalPrices = !it.showSignalPrices) } },
              )
            }
          }
          item {
            ToggleLegendPill(
              color = market.trendFilter,
              label = "Trend ${signalConfig.trendEmaPeriod}",
              value = snapshot.trendConfirmation.trendEmaValue?.let { Formatters.pricePlain(it) },
              enabled = overlays.showTrendFilter,
              onClick = { onUpdateOverlays { it.copy(showTrendFilter = !it.showTrendFilter) } },
            )
          }
          item {
            ToggleLegendPill(
              color = market.emaFast,
              label = "9 EMA",
              value = snapshot.currentEmaFast?.let { Formatters.pricePlain(it) },
              enabled = overlays.showEmaFast,
              onClick = { onUpdateOverlays { it.copy(showEmaFast = !it.showEmaFast) } },
            )
          }
          item {
            ToggleLegendPill(
              color = market.vwap,
              label = "VWAP",
              value = snapshot.currentVwap?.let { Formatters.pricePlain(it) },
              enabled = overlays.showVwap,
              onClick = { onUpdateOverlays { it.copy(showVwap = !it.showVwap) } },
            )
          }
          if (!snapshot.watched.isCrypto) {
            item {
              ToggleLegendPill(
                color = OrHighColor,
                label = "15m ORB",
                value = openingRange?.let { "${Formatters.pricePlain(it.low)}–${Formatters.pricePlain(it.high)}" },
                enabled = overlays.showOpeningRange,
                onClick = { onUpdateOverlays { it.copy(showOpeningRange = !it.showOpeningRange) } },
              )
            }
          }
          item {
            ToggleLegendPill(
              color = market.emaSlow,
              label = "21 EMA",
              value = snapshot.currentEmaSlow?.let { Formatters.pricePlain(it) },
              enabled = overlays.showEmaSlow,
              onClick = { onUpdateOverlays { it.copy(showEmaSlow = !it.showEmaSlow) } },
            )
          }
          item {
            ToggleLegendPill(
              color = MaterialTheme.colorScheme.secondary,
              label = "MACD/Vol",
              value = snapshot.trendConfirmation.relativeVolume?.let { "${String.format(Locale.US, "%.1f", it)}x" },
              enabled = overlays.showMomentumPane,
              onClick = { onUpdateOverlays { it.copy(showMomentumPane = !it.showMomentumPane) } },
            )
          }
          item {
            val latestRsi = snapshot.currentRsi
            val rsiPillColor = when {
              latestRsi != null && latestRsi >= signalConfig.rsiOverbought -> market.bearish
              latestRsi != null && latestRsi <= signalConfig.rsiOversold -> market.bullish
              else -> market.vwap
            }
            ToggleLegendPill(
              color = rsiPillColor,
              label = "RSI(${signalConfig.rsiPeriod})",
              value = latestRsi?.let { String.format(Locale.US, "%.1f", it) },
              enabled = overlays.showRsiPane,
              onClick = { onUpdateOverlays { it.copy(showRsiPane = !it.showRsiPane) } },
            )
          }
        }
      }

      if (activeInspectCandle == null && snapshot.hasData) {
        TrendConfirmationBar(
          summary = snapshot.trendConfirmation,
          trendEmaPeriod = signalConfig.trendEmaPeriod,
          filterActive = signalConfig.filterSignalsByTrend,
          onToggleFilter = onToggleTrendSignalFilter,
        )
      }

      // Main Interactive Canvas Plot Area (fills available height in fullscreen)
      val hasBottomPane = overlays.showMomentumPane || overlays.showRsiPane
      Box(
        modifier = if (isFullScreen) {
          Modifier
            .fillMaxWidth()
            .weight(1f)
            .padding(horizontal = 6.dp)
        } else {
          Modifier
            .fillMaxWidth()
            .height(if (hasBottomPane) 408.dp else 355.dp)
            .padding(horizontal = 6.dp)
        },
        contentAlignment = Alignment.Center,
      ) {
        when {
          candles.isEmpty() && snapshot.isLoading -> {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              CircularProgressIndicator(
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(28.dp),
                strokeWidth = 2.5.dp,
              )
              Text(
                text = "Connecting to live ${snapshot.watched.ticker} ${selectedRange.chipLabel} feed…",
                style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
              )
            }
          }

          candles.isEmpty() && snapshot.errorMessage != null -> {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.padding(24.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = market.bearish,
                modifier = Modifier.size(32.dp),
              )
              Text(
                text = "Live feed unavailable for ${snapshot.watched.ticker}",
                style = MaterialTheme.typography.titleSmall,
              )
              Text(
                text = snapshot.errorMessage,
                style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Button(
                onClick = onRetry,
                modifier = Modifier.testTag("chart_retry_button"),
              ) {
                Text(text = stringResource(R.string.error_retry))
              }
            }
          }

          else -> {
            val rightAxisWidthDp = if (snapshot.watched.isCrypto) 68.dp else 58.dp
            val bottomAxisHeightDp = 24.dp

            Canvas(
              modifier = Modifier
                .fillMaxSize()
                .testTag("stock_chart_canvas")
                .pointerInput(isInspectMode, totalBars) {
                  awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downPos = down.position
                    var didDragOrZoom = false
                    var maxPointerCount = 1
                    val tapSlopPx = viewConfiguration.touchSlop

                    if (isInspectMode && totalBars > 0 && currentPlotWidthPx > 1f) {
                      val ratio = (downPos.x / currentPlotWidthPx).coerceIn(0f, 1f)
                      val visSpan = (currentEndIdxExclusive - currentStartIdx).coerceAtLeast(1)
                      inspectedGlobalIndex = (currentStartIdx + (ratio * (visSpan - 1))).roundToInt().coerceIn(0, totalBars - 1)
                    }

                    do {
                      val event = awaitPointerEvent()
                      val pressedChanges = event.changes.filter { it.pressed }
                      if (pressedChanges.size > maxPointerCount) {
                        maxPointerCount = pressedChanges.size
                      }
                      if (totalBars > 1) {
                        if (pressedChanges.size >= 2) {
                          // Multi-touch pinch zoom works in both pan and inspect modes
                          didDragOrZoom = true
                          val zoomChange = event.calculateZoom()
                          val centroidSize = event.calculateCentroidSize(useCurrent = false)
                          if (centroidSize > 0f && zoomChange > 0f && abs(zoomChange - 1f) > 0.002f) {
                            val minB = minVisibleBars.coerceAtMost(totalBars.toFloat())
                            val maxB = totalBars.toFloat()
                            val oldVis = visibleCount
                            val newVis = (oldVis / zoomChange).coerceIn(minB, maxB)
                            val centroidX = pressedChanges.map { it.position.x }.average().toFloat()
                            val anchorRatio = (centroidX / currentPlotWidthPx.coerceAtLeast(100f)).coerceIn(0f, 1f)
                            val oldStart = endIndex - oldVis
                            val anchorBar = oldStart + anchorRatio * oldVis
                            val newEnd = (anchorBar + (1f - anchorRatio) * newVis).coerceIn(newVis, totalBars.toFloat())
                            visibleCount = newVis
                            endIndex = newEnd
                            isPinnedToLive = newEnd >= totalBars - 1.5f
                            userHasAdjustedZoom = true
                          }
                          event.changes.forEach { it.consume() }
                        } else if (!event.changes.any { it.isConsumed }) {
                          val panChange = event.calculatePan()
                          val currentPos = event.changes.firstOrNull()?.position ?: downPos
                          val totalMoved = (currentPos - downPos).getDistance()

                          if (isInspectMode) {
                            if (totalMoved > tapSlopPx || didDragOrZoom) {
                              didDragOrZoom = true
                              if (currentPlotWidthPx > 1f) {
                                val ratio = (currentPos.x / currentPlotWidthPx).coerceIn(0f, 1f)
                                val visSpan = (currentEndIdxExclusive - currentStartIdx).coerceAtLeast(1)
                                inspectedGlobalIndex = (currentStartIdx + (ratio * (visSpan - 1))).roundToInt().coerceIn(0, totalBars - 1)
                              }
                              event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                          } else if (totalMoved > tapSlopPx && abs(panChange.x) >= abs(panChange.y)) {
                            didDragOrZoom = true
                            val barsPerPx = visibleCount / currentPlotWidthPx.coerceAtLeast(100f)
                            val deltaBars = -panChange.x * barsPerPx
                            endIndex = (endIndex + deltaBars).coerceIn(visibleCount, totalBars.toFloat())
                            isPinnedToLive = endIndex >= totalBars - 1.5f
                            userHasAdjustedZoom = true
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                          } else if (totalMoved > tapSlopPx) {
                            didDragOrZoom = true
                          }
                        }
                      }
                    } while (event.changes.any { it.pressed })

                    // Single tap anywhere on the chart -> snap crosshair and show price + date/time!
                    if (!isInspectMode && !didDragOrZoom && maxPointerCount == 1 && totalBars > 0 && currentPlotWidthPx > 1f) {
                      val ratio = (downPos.x / currentPlotWidthPx).coerceIn(0f, 1f)
                      val visSpan = (currentEndIdxExclusive - currentStartIdx).coerceAtLeast(1)
                      val tappedIdx = (currentStartIdx + (ratio * (visSpan - 1))).roundToInt().coerceIn(0, totalBars - 1)
                      inspectedGlobalIndex = if (inspectedGlobalIndex == tappedIdx) null else tappedIdx
                    }
                  }
                },
            ) {
              val rightAxisW = rightAxisWidthDp.toPx()
              val bottomAxisH = bottomAxisHeightDp.toPx()
              val topPad = 16.dp.toPx()
              val plotW = (size.width - rightAxisW).coerceAtLeast(10f)
              val plotH = (size.height - bottomAxisH - topPad).coerceAtLeast(10f)
              lastPlotWidthPx = plotW

              val visibleSlice = if (endIdxExclusive > startIdx) candles.subList(startIdx, endIdxExclusive) else emptyList()
              if (visibleSlice.isEmpty()) return@Canvas

              val showMacd = overlays.showMomentumPane
              val showRsi = overlays.showRsiPane
              val momentumPaneH = when {
                showMacd && showRsi -> plotH * 0.16f
                showMacd -> plotH * 0.20f
                else -> 0f
              }
              val momentumGap = when {
                showMacd && showRsi -> 6.dp.toPx()
                showMacd -> 8.dp.toPx()
                else -> 0f
              }
              val rsiPaneH = when {
                showMacd && showRsi -> plotH * 0.18f
                showRsi -> plotH * 0.22f
                else -> 0f
              }
              val rsiGap = when {
                showMacd && showRsi -> 6.dp.toPx()
                showRsi -> 8.dp.toPx()
                else -> 0f
              }
              val upperPlotH = (plotH - momentumPaneH - momentumGap - rsiPaneH - rsiGap).coerceAtLeast(40f)
              val volAreaH = if (overlays.showVolume) upperPlotH * 0.16f else 0f
              val priceAreaH = upperPlotH - volAreaH - (if (overlays.showVolume) 5.dp.toPx() else 0f)

              var minP = Double.MAX_VALUE
              var maxP = Double.MIN_VALUE
              var maxVol = 1L

              visibleSlice.forEach { c ->
                if (c.low < minP) minP = c.low
                if (c.high > maxP) maxP = c.high
                if (overlays.showEmaFast && c.emaFast != null) {
                  minP = minOf(minP, c.emaFast)
                  maxP = maxOf(maxP, c.emaFast)
                }
                if (overlays.showEmaSlow && c.emaSlow != null) {
                  minP = minOf(minP, c.emaSlow)
                  maxP = maxOf(maxP, c.emaSlow)
                }
                if (overlays.showTrendFilter && c.trendEma != null) {
                  minP = minOf(minP, c.trendEma)
                  maxP = maxOf(maxP, c.trendEma)
                }
                if (overlays.showVwap && c.vwap != null) {
                  minP = minOf(minP, c.vwap)
                  maxP = maxOf(maxP, c.vwap)
                }
                if (c.volume > maxVol) maxVol = c.volume
              }

              // Include 15m Opening Range levels in Y scaling when enabled (stocks only)
              if (overlays.showOpeningRange && !snapshot.watched.isCrypto && openingRange != null) {
                minP = minOf(minP, openingRange.low)
                maxP = maxOf(maxP, openingRange.high)
              }

              if (overlays.showPrevClose && snapshot.previousClose > 0.0) {
                val rangePad = (maxP - minP).coerceAtLeast(0.0001)
                if (snapshot.previousClose in (minP - rangePad * 0.35)..(maxP + rangePad * 0.35)) {
                  minP = minOf(minP, snapshot.previousClose)
                  maxP = maxOf(maxP, snapshot.previousClose)
                }
              }

              val rawSpan = (maxP - minP).takeIf { it > 0.0000001 } ?: 1.0
              val paddedMin = minP - rawSpan * 0.09
              val paddedMax = maxP + rawSpan * 0.09
              val span = paddedMax - paddedMin

              fun mapY(price: Double): Float {
                val norm = ((price - paddedMin) / span).toFloat()
                return topPad + priceAreaH * (1f - norm)
              }

              val count = visibleSlice.size
              val slotW = plotW / count.coerceAtLeast(1)
              fun mapX(localIdx: Int): Float = slotW * localIdx + slotW / 2f

              // 0. Session Background Shading (Stocks only — crypto trades 24/7)
              if (selectedRange.isIntraday && !snapshot.watched.isCrypto && visibleSlice.isNotEmpty()) {
                val nyTz = TimeZone.getTimeZone("America/New_York")
                val cal = Calendar.getInstance(nyTz)
                val marketOpenMin = 9 * 60 + 30
                val marketCloseMin = 16 * 60
                val sessionFlags = BooleanArray(count) { idx ->
                  cal.timeInMillis = visibleSlice[idx].timestampSec * 1000L
                  val minOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
                  minOfDay in marketOpenMin until marketCloseMin
                }
                val sessionTagStyle = TextStyle(
                  fontFamily = MonoFontFamily,
                  fontSize = 8.sp,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 0.4.sp,
                )

                var runStart = 0
                while (runStart < count) {
                  val isRegular = sessionFlags[runStart]
                  var runEnd = runStart
                  while (runEnd + 1 < count && sessionFlags[runEnd + 1] == isRegular) {
                    runEnd++
                  }
                  val leftX = if (runStart == 0) 0f else (mapX(runStart) - slotW / 2f).coerceAtLeast(0f)
                  val rightX = if (runEnd == count - 1) plotW else (mapX(runEnd) + slotW / 2f).coerceAtMost(plotW)
                  val bandW = (rightX - leftX).coerceAtLeast(0f)

                  if (bandW > 0f) {
                    drawRect(
                      color = if (isRegular) market.marketHoursBg else market.afterHoursBg,
                      topLeft = Offset(leftX, topPad),
                      size = Size(bandW, plotH),
                    )
                    // Subtle divider line at session open/close boundary
                    if (runStart > 0) {
                      drawLine(
                        color = (if (isRegular) market.bullish else market.bearish).copy(alpha = 0.35f),
                        start = Offset(leftX, topPad),
                        end = Offset(leftX, topPad + plotH),
                        strokeWidth = 0.9.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f)),
                      )
                    }
                    // Compact subtle session label in top corner of wide-enough spans
                    if (bandW >= 34.dp.toPx()) {
                      val tagLabel = if (isRegular) "MKT" else "AH"
                      val tagColor = (if (isRegular) market.bullish else market.bearish).copy(alpha = 0.65f)
                      val measuredTag = textMeasurer.measure(tagLabel, sessionTagStyle.copy(color = tagColor))
                      drawText(
                        textLayoutResult = measuredTag,
                        topLeft = Offset(leftX + 4.dp.toPx(), topPad + 2.dp.toPx()),
                      )
                    }
                  }
                  runStart = runEnd + 1
                }
              }

              // 1. Horizontal Grid Lines + Right Price Labels
              val gridSteps = 4
              for (step in 0..gridSteps) {
                val frac = step.toFloat() / gridSteps.toFloat()
                val y = topPad + priceAreaH * frac
                val priceAtY = paddedMax - span * frac
                drawLine(
                  color = market.gridLine,
                  start = Offset(0f, y),
                  end = Offset(plotW, y),
                  strokeWidth = 1.dp.toPx(),
                )
                val label = Formatters.pricePlain(priceAtY)
                val measured = textMeasurer.measure(label, axisLabelStyle)
                drawText(
                  textLayoutResult = measured,
                  topLeft = Offset(plotW + 6.dp.toPx(), y - measured.size.height / 2f),
                )
              }

              // 2. Vertical Time Grid + Bottom Labels
              val timeLabels = 4
              for (t in 0 until timeLabels) {
                val frac = if (timeLabels <= 1) 0f else t.toFloat() / (timeLabels - 1).toFloat()
                val localIdx = (frac * (count - 1)).roundToInt().coerceIn(0, count - 1)
                val x = mapX(localIdx)
                val label = Formatters.chartAxisTime(visibleSlice[localIdx].timestampSec, selectedRange.isIntraday)
                val measured = textMeasurer.measure(label, axisLabelStyle)
                val clampedX = (x - measured.size.width / 2f).coerceIn(2f, plotW - measured.size.width)
                drawLine(
                  color = market.gridLine.copy(alpha = 0.4f),
                  start = Offset(x, topPad),
                  end = Offset(x, topPad + plotH),
                  strokeWidth = 0.8.dp.toPx(),
                )
                drawText(
                  textLayoutResult = measured,
                  topLeft = Offset(clampedX, topPad + plotH + 6.dp.toPx()),
                )
              }

              // 3. 15-Minute Opening Range Zone + ORH / ORL / Mid Lines (stocks only)
              if (overlays.showOpeningRange && !snapshot.watched.isCrypto && openingRange != null && selectedRange.isIntraday) {
                val orHighY = mapY(openingRange.high)
                val orLowY = mapY(openingRange.low)
                val orMidY = mapY(openingRange.mid)

                // Shaded vertical box across actual 09:30–09:45 ET candles when visible
                if (openingRange.endIndex >= startIdx && openingRange.startIndex < endIdxExclusive) {
                  val boxStartLocal = (openingRange.startIndex - startIdx).coerceAtLeast(0)
                  val boxEndLocal = (openingRange.endIndex - startIdx).coerceAtMost(visibleSlice.size - 1)
                  val leftX = (mapX(boxStartLocal) - slotW / 2f).coerceAtLeast(0f)
                  val rightX = (mapX(boxEndLocal) + slotW / 2f).coerceAtMost(plotW)
                  drawRect(
                    color = OrHighColor.copy(alpha = 0.12f),
                    topLeft = Offset(leftX, orHighY),
                    size = Size((rightX - leftX).coerceAtLeast(2f), (orLowY - orHighY).coerceAtLeast(2f)),
                  )
                }

                // Extend ORH/ORL lines from start of opening range (or left edge if scrolled past)
                val lineStartX = if (openingRange.startIndex in startIdx until endIdxExclusive) {
                  (mapX(openingRange.startIndex - startIdx) - slotW / 2f).coerceAtLeast(0f)
                } else 0f

                // ORH Line
                drawLine(
                  color = OrHighColor.copy(alpha = 0.9f),
                  start = Offset(lineStartX, orHighY),
                  end = Offset(plotW, orHighY),
                  strokeWidth = 1.3.dp.toPx(),
                  pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 5f)),
                )
                // ORL Line
                drawLine(
                  color = OrLowColor.copy(alpha = 0.9f),
                  start = Offset(lineStartX, orLowY),
                  end = Offset(plotW, orLowY),
                  strokeWidth = 1.3.dp.toPx(),
                  pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 5f)),
                )
                // OR Mid subtle dotted line
                drawLine(
                  color = market.textMuted.copy(alpha = 0.5f),
                  start = Offset(lineStartX, orMidY),
                  end = Offset(plotW, orMidY),
                  strokeWidth = 0.9.dp.toPx(),
                  pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f)),
                )

                // Compact inline ORH / ORL badges on the left edge
                val orhText = textMeasurer.measure("ORH ${Formatters.pricePlain(openingRange.high)}", orBadgeStyle)
                val orhPad = 3.dp.toPx()
                drawRoundRect(
                  color = OrHighColor.copy(alpha = 0.92f),
                  topLeft = Offset(4.dp.toPx(), (orHighY - orhText.size.height - orhPad * 2f - 1.dp.toPx()).coerceAtLeast(topPad)),
                  size = Size(orhText.size.width + orhPad * 2.5f, orhText.size.height + orhPad * 1.4f),
                  cornerRadius = CornerRadius(3.dp.toPx()),
                )
                drawText(
                  textLayoutResult = orhText,
                  topLeft = Offset(4.dp.toPx() + orhPad * 1.2f, (orHighY - orhText.size.height - orhPad * 1.5f - 1.dp.toPx()).coerceAtLeast(topPad + 1f)),
                )

                val orlText = textMeasurer.measure("ORL ${Formatters.pricePlain(openingRange.low)}", orBadgeStyle)
                drawRoundRect(
                  color = OrLowColor.copy(alpha = 0.92f),
                  topLeft = Offset(4.dp.toPx(), (orLowY + 2.dp.toPx()).coerceAtMost(topPad + priceAreaH - orlText.size.height - orhPad * 2f)),
                  size = Size(orlText.size.width + orhPad * 2.5f, orlText.size.height + orhPad * 1.4f),
                  cornerRadius = CornerRadius(3.dp.toPx()),
                )
                drawText(
                  textLayoutResult = orlText,
                  topLeft = Offset(4.dp.toPx() + orhPad * 1.2f, (orLowY + 2.dp.toPx() + orhPad * 0.5f).coerceAtMost(topPad + priceAreaH - orlText.size.height - orhPad)),
                )
              }

              // 4. Previous Close Dashed Reference Line
              if (overlays.showPrevClose && snapshot.previousClose in paddedMin..paddedMax) {
                val prevY = mapY(snapshot.previousClose)
                drawLine(
                  color = market.textMuted.copy(alpha = 0.55f),
                  start = Offset(0f, prevY),
                  end = Offset(plotW, prevY),
                  strokeWidth = 1.dp.toPx(),
                  pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                )
              }

              // 5. Volume Histogram (highlights high-volume confirmation bars!)
              if (overlays.showVolume) {
                val volBaseY = topPad + upperPlotH
                val barW = (slotW * 0.68f).coerceIn(1.5f, 14.dp.toPx())
                visibleSlice.forEachIndexed { localIdx, c ->
                  val barH = ((c.volume.toFloat() / maxVol.toFloat()) * volAreaH).coerceAtLeast(1.5f)
                  val isVolSurge = c.relativeVolume != null && c.relativeVolume >= signalConfig.volumeConfirmMult
                  val alpha = if (isVolSurge) 0.68f else 0.22f
                  val baseColor = if (c.close >= c.open) market.bullish else market.bearish
                  drawRect(
                    color = baseColor.copy(alpha = alpha),
                    topLeft = Offset(mapX(localIdx) - barW / 2f, volBaseY - barH),
                    size = Size(barW, barH),
                  )
                }
              }

              // 6. Main Series (5m Candlesticks or Area Line)
              if (chartStyle == ChartStyle.CANDLES) {
                val candleScale = if (selectedRange == ChartRange.DAY_5M) 1.15f else 1f
                val bodyW = (slotW * 0.85f).coerceIn(2.9f * candleScale, (20.2f * candleScale).dp.toPx())
                val wickW = (slotW * (if (selectedRange == ChartRange.DAY_5M) 0.23f else 0.20f))
                  .coerceIn(1.4f * candleScale, (2.9f * candleScale).dp.toPx())
                val minBodyH = (2.6f * candleScale).dp.toPx()
                visibleSlice.forEachIndexed { localIdx, c ->
                  val cx = mapX(localIdx)
                  val isUp = c.close >= c.open
                  val color = if (isUp) market.bullish else market.bearish
                  val highY = mapY(c.high)
                  val lowY = mapY(c.low)
                  val openY = mapY(c.open)
                  val closeY = mapY(c.close)

                  drawLine(color = color, start = Offset(cx, highY), end = Offset(cx, lowY), strokeWidth = wickW)
                  val rectTop = minOf(openY, closeY)
                  val rectH = abs(closeY - openY).coerceAtLeast(minBodyH)
                  drawRect(color = color, topLeft = Offset(cx - bodyW / 2f, rectTop), size = Size(bodyW, rectH))
                }
              } else {
                val isUpOverall = visibleSlice.last().close >= visibleSlice.first().open
                val lineColor = if (isUpOverall) market.bullish else market.bearish
                val strokePath = Path()
                val fillPath = Path()
                visibleSlice.forEachIndexed { localIdx, c ->
                  val x = mapX(localIdx)
                  val y = mapY(c.close)
                  if (localIdx == 0) {
                    strokePath.moveTo(x, y)
                    fillPath.moveTo(x, topPad + priceAreaH)
                    fillPath.lineTo(x, y)
                  } else {
                    strokePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                  }
                }
                val lastX = mapX(visibleSlice.size - 1)
                fillPath.lineTo(lastX, topPad + priceAreaH)
                fillPath.close()

                drawPath(
                  path = fillPath,
                  brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.25f), Color.Transparent),
                    startY = topPad,
                    endY = topPad + priceAreaH,
                  ),
                )
                drawPath(
                  path = strokePath,
                  color = lineColor,
                  style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
              }

              // 7. Indicator Overlay Curves (9 EMA, VWAP, optional 21 EMA)
              fun drawSeriesCurve(color: Color, widthDp: Float = 1.8f, dashed: Boolean = false, selector: (Int) -> Double?) {
                val path = Path()
                var started = false
                for (localIdx in visibleSlice.indices) {
                  val v = selector(localIdx) ?: continue
                  val x = mapX(localIdx)
                  val y = mapY(v)
                  if (!started) {
                    path.moveTo(x, y)
                    started = true
                  } else {
                    path.lineTo(x, y)
                  }
                }
                if (started) {
                  drawPath(
                    path = path,
                    color = color,
                    style = Stroke(
                      width = widthDp.dp.toPx(),
                      cap = StrokeCap.Round,
                      join = StrokeJoin.Round,
                      pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(9f, 5f)) else null,
                    ),
                  )
                }
              }

              if (overlays.showTrendFilter) {
                drawSeriesCurve(market.trendFilter, widthDp = 2.1f) { visibleSlice[it].trendEma }
                // Subtle label pill on last visible trendEma point
                val lastTrendIdx = visibleSlice.indexOfLast { it.trendEma != null }
                if (lastTrendIdx >= 0) {
                  val tVal = visibleSlice[lastTrendIdx].trendEma!!
                  val tLabel = textMeasurer.measure(
                    text = "T${signalConfig.trendEmaPeriod}",
                    style = orBadgeStyle.copy(color = Color.White, fontSize = 8.sp),
                  )
                  val ty = mapY(tVal).coerceIn(topPad + 2f, topPad + priceAreaH - tLabel.size.height - 4f)
                  val tx = (mapX(lastTrendIdx) - tLabel.size.width - 6.dp.toPx()).coerceIn(2.dp.toPx(), plotW - tLabel.size.width - 8.dp.toPx())
                  drawRoundRect(
                    color = market.trendFilter.copy(alpha = 0.9f),
                    topLeft = Offset(tx, ty - tLabel.size.height - 2.dp.toPx()),
                    size = Size(tLabel.size.width + 6.dp.toPx(), tLabel.size.height + 2.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                  )
                  drawText(
                    textLayoutResult = tLabel,
                    topLeft = Offset(tx + 3.dp.toPx(), ty - tLabel.size.height - 1.dp.toPx()),
                  )
                }
              }
              if (overlays.showVwap) {
                drawSeriesCurve(market.vwap, widthDp = 1.7f, dashed = true) { visibleSlice[it].vwap }
              }
              if (overlays.showEmaSlow) {
                drawSeriesCurve(market.emaSlow, widthDp = 1.5f) { visibleSlice[it].emaSlow }
              }
              if (overlays.showEmaFast) {
                drawSeriesCurve(market.emaFast, widthDp = 1.9f) { visibleSlice[it].emaFast }
              }

              // 7b. LuxAlgo Trendlines with Breaks Overlay
              if (overlays.showTrendlines && snapshot.trendlineSegments.isNotEmpty()) {
                fun mapXGlobal(globalIdx: Int): Float = slotW * (globalIdx - startIdx) + slotW / 2f

                clipRect(
                  left = 0f,
                  top = topPad - 2.dp.toPx(),
                  right = plotW,
                  bottom = topPad + priceAreaH + 2.dp.toPx(),
                ) {
                  snapshot.trendlineSegments.forEach { seg ->
                    if (seg.endIndex < startIdx || seg.startIndex >= endIdxExclusive) return@forEach
                    val segColor = if (seg.kind == TrendlineKind.UPPER_RESISTANCE) {
                      market.trendlineUpper
                    } else {
                      market.trendlineLower
                    }
                    val totalSpan = (seg.endIndex - seg.startIndex).coerceAtLeast(1).toDouble()
                    fun priceAt(idx: Int): Double {
                      val t = (idx - seg.startIndex).toDouble() / totalSpan
                      return seg.startPrice + (seg.endPrice - seg.startPrice) * t
                    }

                    val strokeW = (if (seg.isActive) 2.2.dp else 1.5.dp).toPx()
                    val baseAlpha = if (seg.isActive) 0.96f else 0.58f
                    val brkIdx = seg.breakIndex

                    if (brkIdx != null && brkIdx in seg.startIndex..seg.endIndex) {
                      val sX = mapXGlobal(seg.startIndex)
                      val sY = mapY(seg.startPrice)
                      val bX = mapXGlobal(brkIdx)
                      val bY = mapY(priceAt(brkIdx))
                      val eX = mapXGlobal(seg.endIndex)
                      val eY = mapY(seg.endPrice)

                      // Solid line up to breakout candle
                      drawLine(
                        color = segColor.copy(alpha = baseAlpha),
                        start = Offset(sX, sY),
                        end = Offset(bX, bY),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round,
                      )
                      // Dashed projection past breakout
                      if (seg.endIndex > brkIdx) {
                        drawLine(
                          color = segColor.copy(alpha = baseAlpha * 0.5f),
                          start = Offset(bX, bY),
                          end = Offset(eX, eY),
                          strokeWidth = (strokeW * 0.78f).coerceAtLeast(1f),
                          cap = StrokeCap.Round,
                          pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 6f)),
                        )
                      }
                      // Crisp break ring at intersection
                      if (brkIdx in startIdx until endIdxExclusive) {
                        drawCircle(
                          color = segColor.copy(alpha = 0.28f),
                          radius = 7.dp.toPx(),
                          center = Offset(bX, bY),
                        )
                        drawCircle(
                          color = segColor,
                          radius = 3.2.dp.toPx(),
                          center = Offset(bX, bY),
                          style = Stroke(width = 1.6.dp.toPx()),
                        )
                      }
                    } else {
                      drawLine(
                        color = segColor.copy(alpha = baseAlpha),
                        start = Offset(mapXGlobal(seg.startIndex), mapY(seg.startPrice)),
                        end = Offset(mapXGlobal(seg.endIndex), mapY(seg.endPrice)),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round,
                      )
                    }

                    // Pivot anchor dot on the swing high / swing low candle
                    if (seg.startIndex in startIdx until endIdxExclusive) {
                      val ax = mapXGlobal(seg.startIndex)
                      val ay = mapY(seg.startPrice)
                      drawCircle(
                        color = tlBadgeSurfaceStroke,
                        radius = 3.6.dp.toPx(),
                        center = Offset(ax, ay),
                      )
                      drawCircle(
                        color = segColor,
                        radius = 2.4.dp.toPx(),
                        center = Offset(ax, ay),
                      )
                    }
                  }
                }
              }

              // 8. Standard Indicator Signal Markers (small triangles + price label)
              if (overlays.showSignals) {
                val labelGapX = 2.5.dp.toPx()
                val labelPadH = 2.5.dp.toPx()
                val labelPadV = 1.dp.toPx()
                val labelCorner = CornerRadius(3.dp.toPx())
                val placedBuyRects = mutableListOf<androidx.compose.ui.geometry.Rect>()
                val placedSellRects = mutableListOf<androidx.compose.ui.geometry.Rect>()

                visibleSlice.forEachIndexed { localIdx, c ->
                  val globalIdx = startIdx + localIdx
                  if (overlays.showTrendlines && trendlineBreakByCandle.containsKey(globalIdx)) {
                    return@forEachIndexed // Drawn with bold BUY/SELL pill below
                  }
                  val signal = signalByCandle[globalIdx] ?: return@forEachIndexed
                  if (signal.isTrendlineBreak) return@forEachIndexed
                  val cx = mapX(localIdx)
                  val isBuy = signal.action == SignalAction.BUY
                  val markerColor = if (isBuy) market.bullish else market.bearish
                  val isHighlighted = highlightedSignalIndex == globalIdx
                  val markerSize = (if (isHighlighted) 7.dp else 4.8.dp).toPx()
                  val anchorY = if (isBuy) {
                    (mapY(c.low) + 9.dp.toPx()).coerceAtMost(topPad + priceAreaH - markerSize)
                  } else {
                    (mapY(c.high) - 9.dp.toPx()).coerceAtLeast(topPad + markerSize)
                  }

                  if (isHighlighted) {
                    drawCircle(
                      color = markerColor.copy(alpha = 0.28f),
                      radius = 13.dp.toPx(),
                      center = Offset(cx, anchorY),
                    )
                  }

                  val tri = Path().apply {
                    if (isBuy) {
                      moveTo(cx, anchorY - markerSize)
                      lineTo(cx - markerSize * 0.85f, anchorY + markerSize * 0.7f)
                      lineTo(cx + markerSize * 0.85f, anchorY + markerSize * 0.7f)
                    } else {
                      moveTo(cx, anchorY + markerSize)
                      lineTo(cx - markerSize * 0.85f, anchorY - markerSize * 0.7f)
                      lineTo(cx + markerSize * 0.85f, anchorY - markerSize * 0.7f)
                    }
                    close()
                  }
                  drawPath(path = tri, color = markerColor)

                  // Draw signal price right next to the small arrow (flipped left near right edge)
                  if (overlays.showSignalPrices) {
                    val priceText = Formatters.price(signal.price)
                    val priceLayout = textMeasurer.measure(
                      text = priceText,
                      style = if (isBuy) signalArrowBuyTextStyle else signalArrowSellTextStyle,
                    )
                    val pillW = priceLayout.size.width + labelPadH * 2f
                    val pillH = priceLayout.size.height + labelPadV * 2f
                    val rightCandidate = cx + markerSize + labelGapX
                    val leftCandidate = cx - markerSize - labelGapX - pillW
                    val pillLeft = if (rightCandidate + pillW <= plotW - 2.dp.toPx()) {
                      rightCandidate
                    } else {
                      leftCandidate.coerceAtLeast(2.dp.toPx())
                    }
                    val pillTop = (anchorY - pillH / 2f).coerceIn(
                      topPad + 1f,
                      (topPad + priceAreaH - pillH - 1f).coerceAtLeast(topPad + 1f),
                    )
                    val candidateRect = androidx.compose.ui.geometry.Rect(
                      left = pillLeft - 1.dp.toPx(),
                      top = pillTop - 1.dp.toPx(),
                      right = pillLeft + pillW + 1.dp.toPx(),
                      bottom = pillTop + pillH + 1.dp.toPx(),
                    )
                    val placedList = if (isBuy) placedBuyRects else placedSellRects
                    val overlaps = placedList.any { it.overlaps(candidateRect) }
                    if (!overlaps || isHighlighted) {
                      drawRoundRect(
                        color = signalPricePillBg,
                        topLeft = Offset(pillLeft, pillTop),
                        size = Size(pillW, pillH),
                        cornerRadius = labelCorner,
                      )
                      drawRoundRect(
                        color = markerColor.copy(alpha = if (isHighlighted) 0.9f else 0.45f),
                        topLeft = Offset(pillLeft, pillTop),
                        size = Size(pillW, pillH),
                        cornerRadius = labelCorner,
                        style = Stroke(width = 0.75.dp.toPx()),
                      )
                      drawText(
                        textLayoutResult = priceLayout,
                        topLeft = Offset(pillLeft + labelPadH, pillTop + labelPadV),
                      )
                      placedList.add(candidateRect)
                    }
                  }
                }
              }

              // 8b. Bold LuxAlgo Trendline Break BUY / SELL Badges with Price
              if (overlays.showTrendlines && trendlineBreakByCandle.isNotEmpty()) {
                val padH = 4.dp.toPx()
                val padV = 2.dp.toPx()
                val arrowH = 4.5.dp.toPx()
                val arrowHalfW = 4.dp.toPx()
                val cornerR = CornerRadius(4.dp.toPx())
                val gapToCandle = 6.dp.toPx()
                var lastBuyRightX = Float.NEGATIVE_INFINITY
                var lastSellRightX = Float.NEGATIVE_INFINITY

                visibleSlice.forEachIndexed { localIdx, c ->
                  val globalIdx = startIdx + localIdx
                  val signal = trendlineBreakByCandle[globalIdx] ?: return@forEachIndexed
                  val cx = mapX(localIdx)
                  val isBuy = signal.action == SignalAction.BUY
                  val badgeColor = if (isBuy) market.bullish else market.bearish
                  val badgeText = "${if (isBuy) "BUY" else "SELL"} ${Formatters.price(signal.price)}"
                  val labelLayout = textMeasurer.measure(
                    text = badgeText,
                    style = if (isBuy) tlBuyBadgeTextStyle else tlSellBadgeTextStyle,
                  )
                  val badgeW = labelLayout.size.width + padH * 2f
                  val badgeH = labelLayout.size.height + padV * 2f
                  val badgeLeft = (cx - badgeW / 2f).coerceIn(2.dp.toPx(), (plotW - badgeW - 2.dp.toPx()).coerceAtLeast(2.dp.toPx()))
                  val isHighlighted = highlightedSignalIndex == globalIdx
                  val overlaps = if (isBuy) {
                    badgeLeft < lastBuyRightX + 3.dp.toPx()
                  } else {
                    badgeLeft < lastSellRightX + 3.dp.toPx()
                  }

                  if (overlaps && !isHighlighted) {
                    // Compact triangle marker when tightly zoomed out
                    val miniSize = 5.5.dp.toPx()
                    val my = if (isBuy) {
                      (mapY(c.low) + 8.dp.toPx()).coerceAtMost(topPad + priceAreaH - miniSize)
                    } else {
                      (mapY(c.high) - 8.dp.toPx()).coerceAtLeast(topPad + miniSize)
                    }
                    val mini = Path().apply {
                      if (isBuy) {
                        moveTo(cx, my - miniSize)
                        lineTo(cx - miniSize * 0.85f, my + miniSize * 0.6f)
                        lineTo(cx + miniSize * 0.85f, my + miniSize * 0.6f)
                      } else {
                        moveTo(cx, my + miniSize)
                        lineTo(cx - miniSize * 0.85f, my - miniSize * 0.6f)
                        lineTo(cx + miniSize * 0.85f, my - miniSize * 0.6f)
                      }
                      close()
                    }
                    drawPath(path = mini, color = badgeColor)
                    return@forEachIndexed
                  }

                  val badgeTop = if (isBuy) {
                    (mapY(c.low) + gapToCandle + arrowH).coerceIn(topPad + 2f, (topPad + priceAreaH - badgeH).coerceAtLeast(topPad + 2f))
                  } else {
                    (mapY(c.high) - gapToCandle - arrowH - badgeH).coerceIn(topPad + 1f, (topPad + priceAreaH - badgeH).coerceAtLeast(topPad + 1f))
                  }

                  if (isHighlighted) {
                    drawRoundRect(
                      color = badgeColor.copy(alpha = 0.3f),
                      topLeft = Offset(badgeLeft - 3.dp.toPx(), badgeTop - 3.dp.toPx()),
                      size = Size(badgeW + 6.dp.toPx(), badgeH + 6.dp.toPx()),
                      cornerRadius = CornerRadius(6.dp.toPx()),
                    )
                  }

                  val arrowCx = cx.coerceIn(badgeLeft + arrowHalfW + 1f, badgeLeft + badgeW - arrowHalfW - 1f)
                  val arrowPath = Path().apply {
                    if (isBuy) {
                      moveTo(arrowCx, badgeTop - arrowH)
                      lineTo(arrowCx - arrowHalfW, badgeTop + 1f)
                      lineTo(arrowCx + arrowHalfW, badgeTop + 1f)
                    } else {
                      val bottom = badgeTop + badgeH
                      moveTo(arrowCx, bottom + arrowH)
                      lineTo(arrowCx - arrowHalfW, bottom - 1f)
                      lineTo(arrowCx + arrowHalfW, bottom - 1f)
                    }
                    close()
                  }
                  drawPath(path = arrowPath, color = badgeColor)
                  drawRoundRect(
                    color = badgeColor,
                    topLeft = Offset(badgeLeft, badgeTop),
                    size = Size(badgeW, badgeH),
                    cornerRadius = cornerR,
                  )
                  drawRoundRect(
                    color = tlBadgeSurfaceStroke.copy(alpha = 0.85f),
                    topLeft = Offset(badgeLeft, badgeTop),
                    size = Size(badgeW, badgeH),
                    cornerRadius = cornerR,
                    style = Stroke(width = 1.dp.toPx()),
                  )
                  drawText(
                    textLayoutResult = labelLayout,
                    topLeft = Offset(badgeLeft + padH, badgeTop + padV),
                  )

                  if (isBuy) lastBuyRightX = badgeLeft + badgeW else lastSellRightX = badgeLeft + badgeW
                }
              }

              // 9. Live Last Price Line & Tag
              val latestPrice = candles.last().close
              val liveY = mapY(latestPrice).coerceIn(topPad, topPad + priceAreaH)
              val liveColor = if (snapshot.change >= 0.0) market.bullish else market.bearish

              drawLine(
                color = liveColor.copy(alpha = 0.55f),
                start = Offset(0f, liveY),
                end = Offset(plotW, liveY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f)),
              )
              if (endIdxExclusive == totalBars) {
                val lastX = mapX(visibleSlice.size - 1)
                drawCircle(
                  color = liveColor.copy(alpha = 0.35f * livePulse),
                  radius = 7.dp.toPx(),
                  center = Offset(lastX, liveY),
                )
                drawCircle(color = liveColor, radius = 3.dp.toPx(), center = Offset(lastX, liveY))
              }

              val tagText = Formatters.pricePlain(latestPrice)
              val tagMeasure = textMeasurer.measure(tagText, badgeTextStyle)
              val tagPadH = 4.dp.toPx()
              val tagPadV = 2.dp.toPx()
              val tagTop = (liveY - tagMeasure.size.height / 2f - tagPadV).coerceIn(topPad - 4f, topPad + priceAreaH - tagMeasure.size.height)
              drawRoundRect(
                color = liveColor,
                topLeft = Offset(plotW + 2.dp.toPx(), tagTop),
                size = Size(rightAxisW - 3.dp.toPx(), tagMeasure.size.height + tagPadV * 2f),
                cornerRadius = CornerRadius(4.dp.toPx()),
              )
              drawText(
                textLayoutResult = tagMeasure,
                topLeft = Offset(plotW + tagPadH + 2.dp.toPx(), tagTop + tagPadV),
              )

              // 10. Crosshair Overlay with Floating Price + Date/Time Tooltip & Axis Badges
              val inspectIdx = inspectedGlobalIndex
              if (inspectIdx != null && inspectIdx in startIdx until endIdxExclusive) {
                val localIdx = inspectIdx - startIdx
                val c = visibleSlice[localIdx]
                val cx = mapX(localIdx)
                val cy = mapY(c.close)
                val candleColor = if (c.close >= c.open) market.bullish else market.bearish

                drawLine(
                  color = market.crosshair.copy(alpha = 0.85f),
                  start = Offset(cx, topPad),
                  end = Offset(cx, topPad + plotH),
                  strokeWidth = 1.dp.toPx(),
                  pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f)),
                )
                drawLine(
                  color = market.crosshair.copy(alpha = 0.85f),
                  start = Offset(0f, cy),
                  end = Offset(plotW, cy),
                  strokeWidth = 1.dp.toPx(),
                  pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f)),
                )

                // Right-axis price pill for inspected candle
                val yTagText = Formatters.pricePlain(c.close)
                val yTagMeasure = textMeasurer.measure(yTagText, badgeTextStyle)
                val yPadH = 4.dp.toPx()
                val yPadV = 2.dp.toPx()
                val yTagTop = (cy - yTagMeasure.size.height / 2f - yPadV)
                  .coerceIn(topPad - 4f, topPad + priceAreaH - yTagMeasure.size.height)
                drawRoundRect(
                  color = tooltipBorder,
                  topLeft = Offset(plotW + 2.dp.toPx(), yTagTop),
                  size = Size(rightAxisW - 3.dp.toPx(), yTagMeasure.size.height + yPadV * 2f),
                  cornerRadius = CornerRadius(4.dp.toPx()),
                )
                drawText(
                  textLayoutResult = yTagMeasure,
                  topLeft = Offset(plotW + yPadH + 2.dp.toPx(), yTagTop + yPadV),
                )

                // Floating on-chart tooltip showing exact Price + Date & Time
                val pLayout = textMeasurer.measure(Formatters.price(c.close), tooltipPriceStyle.copy(color = candleColor))
                val tLayout = textMeasurer.measure(Formatters.tooltipDateTime(c.timestampSec), tooltipTimeStyle)
                val tipPadH = 8.dp.toPx()
                val tipPadV = 5.dp.toPx()
                val tipGap = 2.dp.toPx()
                val tipW = maxOf(pLayout.size.width, tLayout.size.width) + tipPadH * 2f
                val tipH = pLayout.size.height + tipGap + tLayout.size.height + tipPadV * 2f
                val tipX = if (cx + 12.dp.toPx() + tipW <= plotW) {
                  cx + 12.dp.toPx()
                } else {
                  (cx - 12.dp.toPx() - tipW).coerceAtLeast(4.dp.toPx())
                }
                val tipY = (cy - tipH / 2f).coerceIn(topPad + 2.dp.toPx(), (topPad + priceAreaH - tipH).coerceAtLeast(topPad + 2.dp.toPx()))

                drawRoundRect(
                  color = tooltipBg,
                  topLeft = Offset(tipX, tipY),
                  size = Size(tipW, tipH),
                  cornerRadius = CornerRadius(8.dp.toPx()),
                )
                drawRoundRect(
                  color = tooltipBorder.copy(alpha = 0.7f),
                  topLeft = Offset(tipX, tipY),
                  size = Size(tipW, tipH),
                  cornerRadius = CornerRadius(8.dp.toPx()),
                  style = Stroke(width = 1.dp.toPx()),
                )
                drawText(
                  textLayoutResult = pLayout,
                  topLeft = Offset(tipX + tipPadH, tipY + tipPadV),
                )
                drawText(
                  textLayoutResult = tLayout,
                  topLeft = Offset(tipX + tipPadH, tipY + tipPadV + pLayout.size.height + tipGap),
                )

                // Crosshair focus dot
                drawCircle(color = tlBadgeSurfaceStroke, radius = 5.dp.toPx(), center = Offset(cx, cy))
                drawCircle(color = candleColor, radius = 3.2.dp.toPx(), center = Offset(cx, cy))
              }

              // 11. MACD (12,26,9) Momentum Confirmation Sub-Pane
              if (overlays.showMomentumPane && momentumPaneH > 12f) {
                val paneTop = topPad + upperPlotH + momentumGap
                val paneBottom = paneTop + momentumPaneH
                drawLine(
                  color = market.subtleBorder,
                  start = Offset(0f, paneTop - momentumGap * 0.45f),
                  end = Offset(plotW, paneTop - momentumGap * 0.45f),
                  strokeWidth = 1.dp.toPx(),
                )

                var maxAbsMacd = 0.0001
                visibleSlice.forEach { c ->
                  c.macdHist?.let { maxAbsMacd = maxOf(maxAbsMacd, abs(it)) }
                  c.macdLine?.let { maxAbsMacd = maxOf(maxAbsMacd, abs(it)) }
                  c.macdSignal?.let { maxAbsMacd = maxOf(maxAbsMacd, abs(it)) }
                }
                val zeroY = paneTop + momentumPaneH * 0.52f
                val halfH = momentumPaneH * 0.44f
                fun mapMacdY(v: Double): Float {
                  return (zeroY - (v / maxAbsMacd).toFloat() * halfH).coerceIn(paneTop, paneBottom)
                }

                // Zero baseline
                drawLine(
                  color = market.gridLine.copy(alpha = 0.9f),
                  start = Offset(0f, zeroY),
                  end = Offset(plotW, zeroY),
                  strokeWidth = 0.8.dp.toPx(),
                  pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f)),
                )

                // MACD Histogram Bars (bright = expanding, soft = fading)
                val barW = (slotW * 0.58f).coerceIn(1.2f, 10.dp.toPx())
                visibleSlice.forEachIndexed { localIdx, c ->
                  val h = c.macdHist ?: return@forEachIndexed
                  val prevH = if (localIdx > 0) visibleSlice[localIdx - 1].macdHist else null
                  val isBull = h >= 0.0
                  val isExpanding = prevH == null || abs(h) >= abs(prevH)
                  val barColor = if (isBull) {
                    market.bullish.copy(alpha = if (isExpanding) 0.82f else 0.36f)
                  } else {
                    market.bearish.copy(alpha = if (isExpanding) 0.82f else 0.36f)
                  }
                  val y = mapMacdY(h)
                  val top = minOf(y, zeroY)
                  val height = abs(zeroY - y).coerceAtLeast(1.2f)
                  drawRect(
                    color = barColor,
                    topLeft = Offset(mapX(localIdx) - barW / 2f, top),
                    size = Size(barW, height),
                  )
                }

                // MACD Line & Signal Line
                val macdPath = Path()
                val sigPath = Path()
                var macdStarted = false
                var sigStarted = false
                visibleSlice.forEachIndexed { localIdx, c ->
                  val x = mapX(localIdx)
                  c.macdLine?.let { m ->
                    val my = mapMacdY(m)
                    if (!macdStarted) {
                      macdPath.moveTo(x, my)
                      macdStarted = true
                    } else {
                      macdPath.lineTo(x, my)
                    }
                  }
                  c.macdSignal?.let { s ->
                    val sy = mapMacdY(s)
                    if (!sigStarted) {
                      sigPath.moveTo(x, sy)
                      sigStarted = true
                    } else {
                      sigPath.lineTo(x, sy)
                    }
                  }
                }
                if (macdStarted) {
                  drawPath(
                    path = macdPath,
                    color = market.emaFast.copy(alpha = 0.9f),
                    style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                  )
                }
                if (sigStarted) {
                  drawPath(
                    path = sigPath,
                    color = market.trendFilter.copy(alpha = 0.9f),
                    style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                  )
                }

                // Sub-pane label & right-axis latest value
                val macdTitle = textMeasurer.measure(
                  text = "MACD",
                  style = axisLabelStyle.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                )
                drawText(
                  textLayoutResult = macdTitle,
                  topLeft = Offset(2.dp.toPx(), paneTop + 1.dp.toPx()),
                )
                visibleSlice.lastOrNull()?.macdHist?.let { latestH ->
                  val hLabel = "${if (latestH >= 0) "+" else ""}${String.format(Locale.US, "%.2f", latestH)}"
                  val hMeasured = textMeasurer.measure(
                    text = hLabel,
                    style = axisLabelStyle.copy(
                      color = if (latestH >= 0) market.bullish else market.bearish,
                      fontWeight = FontWeight.Bold,
                      fontSize = 9.sp,
                    ),
                  )
                  drawText(
                    textLayoutResult = hMeasured,
                    topLeft = Offset(plotW + 6.dp.toPx(), zeroY - hMeasured.size.height / 2f),
                  )
                }
              }

              // 12. RSI(14) Oscillator Sub-Pane at Bottom of Chart
              if (overlays.showRsiPane && rsiPaneH > 12f) {
                val rsiTop = topPad + upperPlotH + (if (showMacd) momentumGap + momentumPaneH else 0f) + rsiGap
                val rsiBottom = rsiTop + rsiPaneH
                val obLevel = signalConfig.rsiOverbought.coerceIn(55.0, 95.0)
                val osLevel = signalConfig.rsiOversold.coerceIn(5.0, 45.0)

                fun mapRsiY(rsi: Double): Float {
                  val clamped = rsi.coerceIn(0.0, 100.0).toFloat()
                  return rsiBottom - (clamped / 100f) * rsiPaneH
                }

                // Sub-pane top divider
                drawLine(
                  color = market.subtleBorder,
                  start = Offset(0f, rsiTop - rsiGap * 0.45f),
                  end = Offset(plotW, rsiTop - rsiGap * 0.45f),
                  strokeWidth = 1.dp.toPx(),
                )

                val obY = mapRsiY(obLevel)
                val osY = mapRsiY(osLevel)
                val midY = mapRsiY(50.0)

                // Shaded normal zone between oversold and overbought
                drawRect(
                  color = market.vwap.copy(alpha = 0.06f),
                  topLeft = Offset(0f, obY),
                  size = Size(plotW, (osY - obY).coerceAtLeast(1f)),
                )

                // Overbought (default 80) dashed line
                drawLine(
                  color = market.bearish.copy(alpha = 0.62f),
                  start = Offset(0f, obY),
                  end = Offset(plotW, obY),
                  strokeWidth = 0.9.dp.toPx(),
                  pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f)),
                )
                // Oversold (default 20) dashed line
                drawLine(
                  color = market.bullish.copy(alpha = 0.62f),
                  start = Offset(0f, osY),
                  end = Offset(plotW, osY),
                  strokeWidth = 0.9.dp.toPx(),
                  pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f)),
                )
                // 50 midline
                drawLine(
                  color = market.gridLine.copy(alpha = 0.6f),
                  start = Offset(0f, midY),
                  end = Offset(plotW, midY),
                  strokeWidth = 0.7.dp.toPx(),
                  pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 5f)),
                )

                // Right-axis OB / OS guide numbers
                val guideStyle = axisLabelStyle.copy(fontSize = 8.sp)
                val obGuide = textMeasurer.measure(obLevel.toInt().toString(), guideStyle.copy(color = market.bearish.copy(alpha = 0.78f)))
                drawText(
                  textLayoutResult = obGuide,
                  topLeft = Offset(plotW + 6.dp.toPx(), (obY - obGuide.size.height / 2f).coerceAtLeast(rsiTop - 2f)),
                )
                val osGuide = textMeasurer.measure(osLevel.toInt().toString(), guideStyle.copy(color = market.bullish.copy(alpha = 0.78f)))
                drawText(
                  textLayoutResult = osGuide,
                  topLeft = Offset(plotW + 6.dp.toPx(), (osY - osGuide.size.height / 2f).coerceAtMost(rsiBottom - osGuide.size.height + 2f)),
                )

                // RSI line colored red when >= OB, green when <= OS, purple otherwise
                var prevX: Float? = null
                var prevY: Float? = null
                var prevRsi: Double? = null
                var lastPt: Offset? = null
                var lastRsiVal: Double? = null
                visibleSlice.forEachIndexed { localIdx, c ->
                  val r = c.rsi ?: return@forEachIndexed
                  val x = mapX(localIdx)
                  val y = mapRsiY(r)
                  if (prevX != null && prevY != null && prevRsi != null) {
                    val segColor = when {
                      r >= obLevel || prevRsi!! >= obLevel -> market.bearish
                      r <= osLevel || prevRsi!! <= osLevel -> market.bullish
                      else -> market.vwap
                    }
                    drawLine(
                      color = segColor,
                      start = Offset(prevX!!, prevY!!),
                      end = Offset(x, y),
                      strokeWidth = 1.4.dp.toPx(),
                      cap = StrokeCap.Round,
                    )
                  }
                  prevX = x
                  prevY = y
                  prevRsi = r
                  lastPt = Offset(x, y)
                  lastRsiVal = r
                }

                // Latest RSI marker dot
                val endPt = lastPt
                val endRsi = lastRsiVal
                if (endPt != null && endRsi != null) {
                  val dotColor = when {
                    endRsi >= obLevel -> market.bearish
                    endRsi <= osLevel -> market.bullish
                    else -> market.vwap
                  }
                  drawCircle(color = dotColor, radius = 2.6.dp.toPx(), center = endPt)

                  val rsiLabel = String.format(Locale.US, "%.1f", endRsi)
                  val rsiBadge = textMeasurer.measure(
                    text = rsiLabel,
                    style = axisLabelStyle.copy(
                      color = dotColor,
                      fontWeight = FontWeight.Bold,
                      fontSize = 9.sp,
                    ),
                  )
                  drawText(
                    textLayoutResult = rsiBadge,
                    topLeft = Offset(
                      plotW + 26.dp.toPx(),
                      (midY - rsiBadge.size.height / 2f).coerceIn(rsiTop, rsiBottom - rsiBadge.size.height),
                    ),
                  )
                }

                // Sub-pane left label
                val rsiTitle = textMeasurer.measure(
                  text = "RSI(${signalConfig.rsiPeriod})",
                  style = axisLabelStyle.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                )
                drawText(
                  textLayoutResult = rsiTitle,
                  topLeft = Offset(2.dp.toPx(), rsiTop + 1.dp.toPx()),
                )
              }
            }
          }
        }
      }

      // Bottom Zoom Toolbar & Gesture Hint
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 14.dp, end = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (isInspectMode) stringResource(R.string.chart_hint_inspect) else stringResource(R.string.chart_hint_pan),
            style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted, fontSize = 10.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (totalBars > 0) {
            Text(
              text = "${endIdxExclusive - startIdx} / $totalBars bars • ${String.format(Locale.US, "%.1f", zoomRatio)}x",
              style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.secondary),
            )
          }
        }

        val canZoomOut = totalBars > 1 && clampedVisible < totalBars - 0.5f
        val canZoomIn = totalBars > 1 && clampedVisible > minVisibleBars.coerceAtMost(totalBars.toFloat()) + 0.5f
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = { zoomBy(0.68f) },
            enabled = canZoomOut,
            modifier = Modifier.testTag("chart_zoom_out_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Remove,
              contentDescription = stringResource(R.string.cd_zoom_out),
              tint = if (canZoomOut) MaterialTheme.colorScheme.onSurface else market.textMuted.copy(alpha = 0.4f),
              modifier = Modifier.size(20.dp),
            )
          }
          IconButton(
            onClick = { zoomBy(1.45f) },
            enabled = canZoomIn,
            modifier = Modifier.testTag("chart_zoom_in_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Add,
              contentDescription = stringResource(R.string.cd_zoom_in),
              tint = if (canZoomIn) MaterialTheme.colorScheme.onSurface else market.textMuted.copy(alpha = 0.4f),
              modifier = Modifier.size(20.dp),
            )
          }
          IconButton(
            onClick = { resetFit() },
            enabled = totalBars > 1,
            modifier = Modifier.testTag("chart_zoom_fit_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.FitScreen,
              contentDescription = stringResource(R.string.cd_zoom_fit),
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    }
    }
    }
  }

  if (isFullScreen) {
    val placeholderH = if (overlays.showMomentumPane || overlays.showRsiPane) 408.dp else 355.dp
    Spacer(modifier = modifier.fillMaxWidth().height(placeholderH))
    Dialog(
      onDismissRequest = { isFullScreen = false },
      properties = DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
      ),
    ) {
      val dialogView = LocalView.current
      val isDark = isChartDarkTheme
      SideEffect {
        val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        WindowCompat.setDecorFitsSystemWindows(dialogWindow, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          dialogWindow.attributes = dialogWindow.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
          }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          dialogWindow.attributes = dialogWindow.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
          }
        }
        dialogWindow.setLayout(
          WindowManager.LayoutParams.MATCH_PARENT,
          WindowManager.LayoutParams.MATCH_PARENT,
        )
        dialogWindow.setBackgroundDrawableResource(android.R.color.transparent)
        val controller = WindowCompat.getInsetsController(dialogWindow, dialogView)
        controller.isAppearanceLightStatusBars = !isDark
        controller.isAppearanceLightNavigationBars = !isDark
      }
      BackHandler { isFullScreen = false }
      PulseDeskTheme(darkTheme = isChartDarkTheme) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .safeDrawingPadding(),
        ) {
          chartCardContent(Modifier.fillMaxSize())
        }
      }
    }
  } else {
    chartCardContent(modifier)
  }
}

@Composable
private fun ToggleLegendPill(
  color: Color,
  label: String,
  value: String?,
  enabled: Boolean,
  onClick: () -> Unit,
) {
  Box(
    modifier = Modifier
      .height(48.dp)
      .clip(RoundedCornerShape(10.dp))
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Row(
      modifier = Modifier
        .clip(RoundedCornerShape(8.dp))
        .background(if (enabled) color.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh)
        .padding(horizontal = 8.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Box(
        modifier = Modifier
          .size(7.dp)
          .clip(CircleShape)
          .background(if (enabled) color else color.copy(alpha = 0.25f)),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(
          color = if (enabled) color else MarketTheme.colors.textMuted,
          fontWeight = FontWeight.Bold,
        ),
        maxLines = 1,
      )
      if (!value.isNullOrBlank()) {
        Text(
          text = value,
          style = MaterialTheme.typography.labelSmall.copy(
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MarketTheme.colors.textMuted,
          ),
          maxLines = 1,
        )
      }
    }
  }
}
