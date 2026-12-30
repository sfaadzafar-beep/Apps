package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
import com.example.model.PollInterval
import com.example.model.SignalAction
import com.example.model.TickerSnapshot
import com.example.model.TradeSignal
import com.example.model.TrendDirection
import com.example.ui.theme.MarketTheme
import com.example.ui.theme.MonoFontFamily
import com.example.util.Formatters
import java.util.Locale

@Composable
fun TerminalTopBar(
  isRefreshing: Boolean,
  pollInterval: PollInterval,
  isOffline: Boolean,
  isDarkTheme: Boolean,
  onStatusClick: () -> Unit,
  onRefreshClick: () -> Unit,
  onToggleTheme: () -> Unit,
  onSettingsClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      // Custom crisp brand pulse glyph
      Box(
        modifier = Modifier
          .size(30.dp)
          .clip(RoundedCornerShape(9.dp))
          .background(market.bullishContainer),
        contentAlignment = Alignment.Center,
      ) {
        Canvas(modifier = Modifier.size(18.dp)) {
          val p = Path().apply {
            moveTo(0f, size.height * 0.78f)
            lineTo(size.width * 0.36f, size.height * 0.38f)
            lineTo(size.width * 0.6f, size.height * 0.62f)
            lineTo(size.width, size.height * 0.16f)
          }
          drawPath(
            path = p,
            color = market.bullish,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
          )
          drawCircle(
            color = market.bearish,
            radius = 2.2.dp.toPx(),
            center = Offset(size.width * 0.6f, size.height * 0.62f),
          )
        }
      }
      Text(
        text = stringResource(R.string.app_name),
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        maxLines = 1,
      )
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
      LiveStatusPill(
        isRefreshing = isRefreshing,
        pollInterval = pollInterval,
        isOffline = isOffline,
        onClick = onStatusClick,
      )
      IconButton(
        onClick = onRefreshClick,
        modifier = Modifier.testTag("refresh_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Refresh,
          contentDescription = stringResource(R.string.cd_refresh),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
      }
      IconButton(
        onClick = onToggleTheme,
        modifier = Modifier.testTag("theme_toggle_button"),
      ) {
        Icon(
          imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
          contentDescription = stringResource(R.string.cd_theme_toggle),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
      }
      IconButton(
        onClick = onSettingsClick,
        modifier = Modifier.testTag("settings_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Tune,
          contentDescription = stringResource(R.string.cd_settings),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}

@Composable
fun HeroQuoteSection(
  snapshot: TickerSnapshot,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  val isPos = snapshot.change >= 0.0
  val changeColor = if (snapshot.hasData) {
    if (isPos) market.bullish else market.bearish
  } else {
    market.textMuted
  }
  val activeBg = when (snapshot.activeSignal.action) {
    SignalAction.BUY -> market.bullishContainer
    SignalAction.SELL -> market.bearishContainer
    SignalAction.HOLD -> market.neutralContainer
  }
  val activeFg = when (snapshot.activeSignal.action) {
    SignalAction.BUY -> market.bullish
    SignalAction.SELL -> market.bearish
    SignalAction.HOLD -> market.neutral
  }

  var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
  LaunchedEffect(Unit) {
    while (true) {
      nowMs = System.currentTimeMillis()
      delay(1_000L)
    }
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = snapshot.watched.displayTicker,
            style = MaterialTheme.typography.headlineMedium,
            maxLines = 1,
          )
          if (snapshot.marketState.isNotBlank()) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
              Text(
                text = snapshot.marketState,
                style = MaterialTheme.typography.labelSmall.copy(
                  color = MaterialTheme.colorScheme.secondary,
                  fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
              )
            }
          }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Row(
          modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag("ticker_current_time"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Schedule,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(13.dp),
          )
          Text(
            text = Formatters.currentTimeEt(nowMs),
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = MonoFontFamily,
              color = MaterialTheme.colorScheme.onSurface,
              fontWeight = FontWeight.SemiBold,
              fontFeatureSettings = "tnum",
            ),
            maxLines = 1,
          )
        }
      }
      Text(
        text = "${snapshot.displayName} • ${snapshot.exchangeName}",
        style = MaterialTheme.typography.bodyMedium.copy(
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.Bottom,
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = if (snapshot.hasData) Formatters.price(snapshot.lastPrice) else "$--.--",
          style = MaterialTheme.typography.displayMedium.copy(
            color = MaterialTheme.colorScheme.onBackground,
          ),
          maxLines = 1,
        )
        Text(
          text = if (snapshot.hasData) {
            "${Formatters.signedChange(snapshot.change)} (${Formatters.signedPercent(snapshot.changePercent)}) today"
          } else {
            "Fetching live quote…"
          },
          style = MaterialTheme.typography.labelLarge.copy(
            color = changeColor,
            fontFamily = MonoFontFamily,
          ),
          maxLines = 1,
        )
      }

      if (snapshot.hasData) {
        SignalBadge(
          action = snapshot.activeSignal.action,
          strength = snapshot.activeSignal.strength,
          compact = false,
        )
      }
    }

    // Active Signal Rationale Banner
    if (snapshot.hasData) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .background(activeBg)
          .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
          Text(
            text = snapshot.activeSignal.headline,
            style = MaterialTheme.typography.titleSmall.copy(
              color = activeFg,
              fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
          )
          Text(
            text = snapshot.activeSignal.detail,
            style = MaterialTheme.typography.labelSmall.copy(
              color = activeFg.copy(alpha = 0.85f),
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Text(
          text = "Strength ${snapshot.activeSignal.strength}/3",
          style = MaterialTheme.typography.labelSmall.copy(
            color = activeFg,
            fontWeight = FontWeight.Bold,
          ),
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
fun IntradayStatsGrid(
  snapshot: TickerSnapshot,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, market.subtleBorder),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatCell(
          label = stringResource(R.string.stat_open),
          value = if (snapshot.hasData) Formatters.price(snapshot.openPrice) else "--",
          modifier = Modifier.weight(1f),
        )
        StatCell(
          label = stringResource(R.string.stat_high),
          value = if (snapshot.hasData) Formatters.price(snapshot.dayHigh) else "--",
          valueColor = market.bullish,
          modifier = Modifier.weight(1f),
        )
        StatCell(
          label = stringResource(R.string.stat_low),
          value = if (snapshot.hasData) Formatters.price(snapshot.dayLow) else "--",
          valueColor = market.bearish,
          modifier = Modifier.weight(1f),
        )
        StatCell(
          label = stringResource(R.string.stat_prev),
          value = if (snapshot.hasData) Formatters.price(snapshot.previousClose) else "--",
          modifier = Modifier.weight(1f),
        )
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatCell(
          label = stringResource(R.string.stat_vol),
          value = if (snapshot.hasData) Formatters.compactVolume(snapshot.volume) else "--",
          modifier = Modifier.weight(1f),
        )
        StatCell(
          label = stringResource(R.string.stat_vwap),
          value = snapshot.currentVwap?.let { Formatters.price(it) } ?: "--",
          valueColor = market.vwap,
          modifier = Modifier.weight(1f),
        )
        val rsi = snapshot.currentRsi
        val rsiColor = when {
          rsi == null -> MaterialTheme.colorScheme.onSurface
          rsi <= 20.0 -> market.bullish
          rsi >= 80.0 -> market.bearish
          else -> MaterialTheme.colorScheme.onSurface
        }
        StatCell(
          label = stringResource(R.string.stat_rsi),
          value = rsi?.let { String.format(Locale.US, "%.1f", it) } ?: "--",
          valueColor = rsiColor,
          modifier = Modifier.weight(1f),
        )
        val emaSpread = if (snapshot.currentEmaFast != null && snapshot.currentEmaSlow != null) {
          val diff = snapshot.currentEmaFast - snapshot.currentEmaSlow
          "${if (diff >= 0) "+" else "-"}${Formatters.pricePlain(kotlin.math.abs(diff))}"
        } else "--"
        val emaColor = if ((snapshot.currentEmaFast ?: 0.0) >= (snapshot.currentEmaSlow ?: 0.0)) {
          market.bullish
        } else market.bearish
        StatCell(
          label = stringResource(R.string.stat_ema),
          value = emaSpread,
          valueColor = if (snapshot.currentEmaFast != null) emaColor else MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.weight(1f),
        )
      }

      val or15 = snapshot.openingRange15m
      if (or15 != null && !snapshot.watched.isCrypto) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 10.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          StatCell(
            label = stringResource(R.string.stat_orh),
            value = Formatters.price(or15.high),
            valueColor = Color(0xFF14B8A6),
            modifier = Modifier.weight(1f),
          )
          StatCell(
            label = stringResource(R.string.stat_orl),
            value = Formatters.price(or15.low),
            valueColor = Color(0xFFFB7185),
            modifier = Modifier.weight(1f),
          )
          StatCell(
            label = "OR Mid",
            value = Formatters.price(or15.mid),
            modifier = Modifier.weight(1f),
          )
          val orStateLabel = when {
            !or15.isComplete -> "Forming"
            snapshot.lastPrice > or15.high -> "Above ORH"
            snapshot.lastPrice < or15.low -> "Below ORL"
            else -> "Inside OR"
          }
          val orStateColor = when {
            !or15.isComplete -> market.textMuted
            snapshot.lastPrice > or15.high -> market.bullish
            snapshot.lastPrice < or15.low -> market.bearish
            else -> MaterialTheme.colorScheme.secondary
          }
          StatCell(
            label = "OR Status",
            value = orStateLabel,
            valueColor = orStateColor,
            modifier = Modifier.weight(1f),
          )
        }
      }

      val tc = snapshot.trendConfirmation
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .background(MaterialTheme.colorScheme.surfaceContainerHigh)
          .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val tColor = when (tc.direction) {
          TrendDirection.UPTREND -> market.bullish
          TrendDirection.DOWNTREND -> market.bearish
          TrendDirection.RANGING -> market.neutral
        }
        StatCell(
          label = "Trend Filter",
          value = tc.direction.label,
          valueColor = tColor,
          modifier = Modifier.weight(1.1f),
        )
        StatCell(
          label = "Trend EMA",
          value = tc.trendEmaValue?.let { Formatters.price(it) } ?: "--",
          valueColor = market.trendFilter,
          modifier = Modifier.weight(1f),
        )
        val macdColor = when (tc.momentumBullish) {
          true -> market.bullish
          false -> market.bearish
          null -> MaterialTheme.colorScheme.onSurface
        }
        StatCell(
          label = "MACD Hist",
          value = tc.macdHist?.let { "${if (it >= 0) "+" else ""}${String.format(Locale.US, "%.2f", it)}" } ?: "--",
          valueColor = macdColor,
          modifier = Modifier.weight(0.95f),
        )
        StatCell(
          label = "RVOL",
          value = tc.relativeVolume?.let { "${String.format(Locale.US, "%.2f", it)}x" } ?: "--",
          valueColor = if (tc.volumeConfirmed) market.bullish else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.weight(0.8f),
        )
      }
    }
  }
}

@Composable
private fun StatCell(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
  valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall.copy(
        color = MarketTheme.colors.textMuted,
        fontSize = 10.sp,
      ),
      maxLines = 1,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.labelMedium.copy(
        color = valueColor,
        fontWeight = FontWeight.SemiBold,
      ),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
fun SignalEventCard(
  signal: TradeSignal,
  isIntraday: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  val accentColor = when (signal.action) {
    SignalAction.BUY -> market.bullish
    SignalAction.SELL -> market.bearish
    SignalAction.HOLD -> market.neutral
  }

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, market.subtleBorder),
    modifier = modifier
      .fillMaxWidth()
      .testTag("signal_card_${signal.symbol.lowercase()}_${signal.candleIndex}"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 11.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier = Modifier
          .width(4.dp)
          .height(38.dp)
          .clip(CircleShape)
          .background(accentColor),
      )

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = signal.symbol.removeSuffix("-USD"),
            style = MaterialTheme.typography.titleMedium.copy(
              fontWeight = FontWeight.Bold,
              fontSize = 15.sp,
            ),
          )
          SignalBadge(action = signal.action, compact = true)
          Text(
            text = signal.indicator,
            style = MaterialTheme.typography.labelSmall.copy(
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Text(
          text = signal.reason,
          style = MaterialTheme.typography.bodySmall.copy(
            color = market.textMuted,
          ),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(5.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          ConfirmationChip(
            label = if (signal.trendAligned) "TREND ✓" else "COUNTER",
            color = if (signal.trendAligned) market.bullish else market.trendFilter,
            bg = if (signal.trendAligned) market.bullishContainer else market.trendFilter.copy(alpha = 0.16f),
          )
          if (signal.momentumConfirmed) {
            val isBuy = signal.action == SignalAction.BUY
            ConfirmationChip(
              label = "MACD ✓",
              color = if (isBuy) market.bullish else market.bearish,
              bg = if (isBuy) market.bullishContainer else market.bearishContainer,
            )
          }
          if (signal.volumeConfirmed && signal.relativeVolume != null) {
            ConfirmationChip(
              label = "VOL ${String.format(Locale.US, "%.1f", signal.relativeVolume)}x",
              color = MaterialTheme.colorScheme.secondary,
              bg = MaterialTheme.colorScheme.secondaryContainer,
            )
          }
        }
      }

      Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = Formatters.price(signal.price),
          style = MaterialTheme.typography.labelLarge.copy(
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
          ),
          maxLines = 1,
        )
        Text(
          text = Formatters.signalTime(signal.timestampSec, isIntraday),
          style = MaterialTheme.typography.labelSmall.copy(
            color = market.textMuted,
          ),
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
fun FeedDisclaimerFooter(
  onInfoClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .clickable(onClick = onInfoClick)
      .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(
      imageVector = Icons.Outlined.Info,
      contentDescription = null,
      tint = MarketTheme.colors.textMuted,
      modifier = Modifier.size(16.dp),
    )
    Text(
      text = stringResource(R.string.disclaimer_short),
      style = MaterialTheme.typography.bodySmall.copy(color = MarketTheme.colors.textMuted),
      modifier = Modifier.weight(1f),
    )
  }
}

@Composable
private fun ConfirmationChip(
  label: String,
  color: Color,
  bg: Color,
) {
  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(4.dp))
      .background(bg)
      .padding(horizontal = 5.dp, vertical = 1.5.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(
        color = color,
        fontSize = 8.5.sp,
        fontWeight = FontWeight.Bold,
      ),
      maxLines = 1,
    )
  }
}
