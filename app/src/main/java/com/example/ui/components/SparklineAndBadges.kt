package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.CandlePoint
import com.example.model.PollInterval
import com.example.model.SignalAction
import com.example.model.TickerSnapshot
import com.example.model.WatchedSymbol
import com.example.ui.theme.MarketTheme
import com.example.ui.theme.MonoFontFamily
import com.example.util.Formatters

@Composable
fun LiveStatusPill(
  isRefreshing: Boolean,
  pollInterval: PollInterval,
  isOffline: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  val statusText = when {
    isOffline -> stringResource(R.string.status_offline)
    isRefreshing -> stringResource(R.string.status_syncing)
    pollInterval == PollInterval.MANUAL -> stringResource(R.string.status_paused)
    else -> "${stringResource(R.string.status_live)} • ${pollInterval.label}"
  }
  val dotColor = when {
    isOffline -> market.bearish
    pollInterval == PollInterval.MANUAL -> market.emaSlow
    else -> market.bullish
  }
  val bgColor = when {
    isOffline -> market.bearishContainer
    pollInterval == PollInterval.MANUAL -> MaterialTheme.colorScheme.tertiaryContainer
    else -> market.bullishContainer
  }

  val infinite = rememberInfiniteTransition(label = "live_pulse")
  val pulseAlpha by infinite.animateFloat(
    initialValue = 1f,
    targetValue = if (isOffline || pollInterval == PollInterval.MANUAL) 1f else 0.3f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = if (isRefreshing) 450 else 1000, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "pulse_alpha",
  )

  Box(
    modifier = modifier
      .height(48.dp)
      .clip(RoundedCornerShape(24.dp))
      .clickable(onClick = onClick)
      .testTag("live_status_pill"),
    contentAlignment = Alignment.Center,
  ) {
    Row(
      modifier = Modifier
        .clip(RoundedCornerShape(20.dp))
        .background(bgColor)
        .padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier = Modifier
          .size(7.dp)
          .alpha(pulseAlpha)
          .clip(CircleShape)
          .background(dotColor),
      )
      Text(
        text = statusText,
        style = MaterialTheme.typography.labelSmall.copy(
          color = dotColor,
          fontWeight = FontWeight.Bold,
          letterSpacing = 0.5.sp,
        ),
        maxLines = 1,
      )
    }
  }
}

@Composable
fun SignalBadge(
  action: SignalAction,
  strength: Int = 0,
  compact: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  val fg = when (action) {
    SignalAction.BUY -> market.bullish
    SignalAction.SELL -> market.bearish
    SignalAction.HOLD -> market.neutral
  }
  val bg = when (action) {
    SignalAction.BUY -> market.bullishContainer
    SignalAction.SELL -> market.bearishContainer
    SignalAction.HOLD -> market.neutralContainer
  }
  val label = when (action) {
    SignalAction.BUY -> stringResource(R.string.signal_buy)
    SignalAction.SELL -> stringResource(R.string.signal_sell)
    SignalAction.HOLD -> stringResource(R.string.signal_hold)
  }
  val icon = when (action) {
    SignalAction.BUY -> Icons.AutoMirrored.Filled.TrendingUp
    SignalAction.SELL -> Icons.AutoMirrored.Filled.TrendingDown
    SignalAction.HOLD -> Icons.AutoMirrored.Filled.TrendingFlat
  }

  Row(
    modifier = modifier
      .clip(RoundedCornerShape(if (compact) 6.dp else 10.dp))
      .background(bg)
      .padding(horizontal = if (compact) 6.dp else 10.dp, vertical = if (compact) 3.dp else 5.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = stringResource(R.string.cd_signal_icon),
      tint = fg,
      modifier = Modifier.size(if (compact) 12.dp else 15.dp),
    )
    Text(
      text = label,
      style = (if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium).copy(
        color = fg,
        fontWeight = FontWeight.Bold,
      ),
      maxLines = 1,
    )
    if (strength > 0 && !compact) {
      Spacer(modifier = Modifier.width(2.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(3) { idx ->
          Box(
            modifier = Modifier
              .size(4.dp)
              .clip(CircleShape)
              .background(if (idx < strength) fg else fg.copy(alpha = 0.25f)),
          )
        }
      }
    }
  }
}

@Composable
fun MiniSparkline(
  candles: List<CandlePoint>,
  previousClose: Double,
  isPositive: Boolean,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  val lineColor = if (isPositive) market.bullish else market.bearish
  val baselineColor = market.textMuted.copy(alpha = 0.45f)

  Canvas(modifier = modifier) {
    if (candles.size < 2) {
      val midY = size.height / 2f
      drawLine(
        color = baselineColor,
        start = Offset(0f, midY),
        end = Offset(size.width, midY),
        strokeWidth = 1.5f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
      )
      return@Canvas
    }

    val sampleStep = (candles.size / 60).coerceAtLeast(1)
    val points = ArrayList<Double>(64)
    var i = 0
    while (i < candles.size) {
      points.add(candles[i].close)
      i += sampleStep
    }
    if (points.last() != candles.last().close) {
      points.add(candles.last().close)
    }

    val minVal = minOf(points.minOrNull() ?: 0.0, if (previousClose > 0) previousClose else Double.MAX_VALUE)
    val maxVal = maxOf(points.maxOrNull() ?: 1.0, if (previousClose > 0) previousClose else Double.MIN_VALUE)
    val span = (maxVal - minVal).takeIf { it > 0.0001 } ?: 1.0

    val padY = size.height * 0.12f
    val drawH = size.height - padY * 2f

    fun mapY(price: Double): Float {
      val norm = ((price - minVal) / span).toFloat()
      return padY + drawH * (1f - norm)
    }

    if (previousClose in minVal..maxVal) {
      val baseY = mapY(previousClose)
      drawLine(
        color = baselineColor,
        start = Offset(0f, baseY),
        end = Offset(size.width, baseY),
        strokeWidth = 1.2f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f)),
      )
    }

    val strokePath = Path()
    val fillPath = Path()
    val stepX = size.width / (points.size - 1).coerceAtLeast(1)

    points.forEachIndexed { idx, value ->
      val x = idx * stepX
      val y = mapY(value)
      if (idx == 0) {
        strokePath.moveTo(x, y)
        fillPath.moveTo(x, size.height)
        fillPath.lineTo(x, y)
      } else {
        strokePath.lineTo(x, y)
        fillPath.lineTo(x, y)
      }
    }
    fillPath.lineTo(size.width, size.height)
    fillPath.close()

    drawPath(
      path = fillPath,
      brush = Brush.verticalGradient(
        colors = listOf(lineColor.copy(alpha = 0.25f), Color.Transparent),
        startY = 0f,
        endY = size.height,
      ),
    )
    drawPath(
      path = strokePath,
      color = lineColor,
      style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    val lastY = mapY(points.last())
    drawCircle(
      color = lineColor,
      radius = 2.8.dp.toPx(),
      center = Offset(size.width, lastY),
    )
  }
}

@Composable
fun TickerSelectorStrip(
  watchlist: List<WatchedSymbol>,
  snapshots: Map<String, TickerSnapshot>,
  selectedSymbol: WatchedSymbol,
  onSelect: (WatchedSymbol) -> Unit,
  onAddClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  LazyRow(
    modifier = modifier.fillMaxWidth(),
    contentPadding = PaddingValues(horizontal = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    items(watchlist, key = { it.ticker }) { watched ->
      val snap = snapshots[watched.ticker] ?: TickerSnapshot(watched = watched, isLoading = true)
      TickerSelectorCard(
        snapshot = snap,
        isSelected = watched.ticker == selectedSymbol.ticker,
        onClick = { onSelect(watched) },
      )
    }
    item(key = "add_stock_card") {
      AddStockStripCard(onClick = onAddClick)
    }
  }
}

@Composable
private fun AddStockStripCard(
  onClick: () -> Unit,
) {
  val market = MarketTheme.colors
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, market.subtleBorder),
    modifier = Modifier
      .width(86.dp)
      .height(86.dp)
      .testTag("add_stock_strip_card"),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.padding(8.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.Add,
        contentDescription = stringResource(R.string.cd_add_stock),
        tint = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.size(24.dp),
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = stringResource(R.string.add_stock_button),
        style = MaterialTheme.typography.labelMedium.copy(
          color = MaterialTheme.colorScheme.secondary,
          fontWeight = FontWeight.Bold,
        ),
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun TickerSelectorCard(
  snapshot: TickerSnapshot,
  isSelected: Boolean,
  onClick: () -> Unit,
) {
  val market = MarketTheme.colors
  val isPos = snapshot.change >= 0.0
  val changeColor = if (snapshot.hasData) {
    if (isPos) market.bullish else market.bearish
  } else {
    market.textMuted
  }
  val borderColor by animateColorAsState(
    targetValue = if (isSelected) MaterialTheme.colorScheme.secondary else market.subtleBorder,
    animationSpec = tween(200),
    label = "ticker_border",
  )
  val bgColor by animateColorAsState(
    targetValue = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface,
    animationSpec = tween(200),
    label = "ticker_bg",
  )

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = bgColor,
    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
    modifier = Modifier
      .width(126.dp)
      .testTag("ticker_card_${snapshot.watched.ticker.lowercase()}"),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
      verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = snapshot.watched.displayTicker,
          style = MaterialTheme.typography.titleMedium.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
          ),
          maxLines = 1,
        )
        if (snapshot.hasData) {
          SignalBadge(action = snapshot.activeSignal.action, compact = true)
        }
      }

      MiniSparkline(
        candles = snapshot.candles,
        previousClose = snapshot.previousClose,
        isPositive = isPos,
        modifier = Modifier
          .fillMaxWidth()
          .height(26.dp),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
      ) {
        Text(
          text = if (snapshot.hasData) Formatters.pricePlain(snapshot.lastPrice) else "--",
          style = MaterialTheme.typography.labelLarge.copy(
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
          ),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = if (snapshot.hasData) Formatters.signedPercent(snapshot.changePercent) else "--%",
          style = MaterialTheme.typography.labelSmall.copy(
            color = changeColor,
            fontWeight = FontWeight.SemiBold,
          ),
          maxLines = 1,
        )
      }
    }
  }
}
