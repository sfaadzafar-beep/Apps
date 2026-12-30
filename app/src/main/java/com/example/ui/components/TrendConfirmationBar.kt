package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.TrendConfirmationSummary
import com.example.model.TrendDirection
import com.example.ui.theme.MarketTheme
import com.example.ui.theme.MonoFontFamily
import java.util.Locale

@Composable
fun TrendConfirmationBar(
  summary: TrendConfirmationSummary,
  trendEmaPeriod: Int,
  filterActive: Boolean,
  onToggleFilter: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors

  val trendColor = when (summary.direction) {
    TrendDirection.UPTREND -> market.bullish
    TrendDirection.DOWNTREND -> market.bearish
    TrendDirection.RANGING -> market.neutral
  }
  val trendBg = when (summary.direction) {
    TrendDirection.UPTREND -> market.bullishContainer
    TrendDirection.DOWNTREND -> market.bearishContainer
    TrendDirection.RANGING -> MaterialTheme.colorScheme.surfaceContainerHigh
  }
  val trendIcon = when (summary.direction) {
    TrendDirection.UPTREND -> Icons.AutoMirrored.Filled.TrendingUp
    TrendDirection.DOWNTREND -> Icons.AutoMirrored.Filled.TrendingDown
    TrendDirection.RANGING -> Icons.AutoMirrored.Filled.TrendingFlat
  }
  val trendSub = summary.distanceFromTrendPct?.let { pct ->
    val sign = if (pct >= 0) "+" else ""
    "EMA$trendEmaPeriod $sign${String.format(Locale.US, "%.2f", pct)}%"
  } ?: "EMA$trendEmaPeriod warming"

  val momColor = when (summary.momentumBullish) {
    true -> market.bullish
    false -> market.bearish
    null -> market.textMuted
  }
  val momBg = when (summary.momentumBullish) {
    true -> market.bullishContainer.copy(alpha = 0.72f)
    false -> market.bearishContainer.copy(alpha = 0.72f)
    null -> MaterialTheme.colorScheme.surfaceContainerHigh
  }
  val momMain = summary.macdHist?.let { h ->
    val sign = if (h >= 0) "+" else ""
    val arrow = if (summary.momentumRising) "▲" else "▼"
    "$sign${String.format(Locale.US, "%.2f", h)} $arrow"
  } ?: "--"
  val momSub = when (summary.momentumBullish) {
    true -> if (summary.momentumRising) "Bull Expanding" else "Bull Fading"
    false -> if (!summary.momentumRising) "Bear Expanding" else "Bear Fading"
    null -> "MACD (12,26,9)"
  }

  val volColor = if (summary.volumeConfirmed) market.bullish else MaterialTheme.colorScheme.onSurfaceVariant
  val volBg = if (summary.volumeConfirmed) {
    market.bullishContainer.copy(alpha = 0.72f)
  } else {
    MaterialTheme.colorScheme.surfaceContainerHigh
  }
  val volMain = summary.relativeVolume?.let {
    "${String.format(Locale.US, "%.2f", it)}x${if (summary.volumeConfirmed) " ✓" else ""}"
  } ?: "--"
  val volSub = when {
    summary.relativeVolume == null -> "RVOL 20-bar"
    summary.volumeConfirmed -> "Confirmed (≥${String.format(Locale.US, "%.1f", summary.volumeThreshold)}x)"
    summary.relativeVolume >= 0.9 -> "Normal Vol"
    else -> "Weak Vol"
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp, vertical = 2.dp),
    verticalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      ConfirmationTile(
        icon = trendIcon,
        kicker = "TREND",
        value = summary.direction.label,
        subtitle = trendSub,
        accent = trendColor,
        container = trendBg,
        border = if (filterActive) market.trendFilter else null,
        onClick = onToggleFilter,
        modifier = Modifier
          .weight(1.08f)
          .testTag("trend_filter_status_tile"),
      )
      ConfirmationTile(
        icon = Icons.Filled.Speed,
        kicker = "MACD",
        value = momMain,
        subtitle = momSub,
        accent = momColor,
        container = momBg,
        modifier = Modifier.weight(1f),
      )
      ConfirmationTile(
        icon = Icons.Filled.BarChart,
        kicker = "RVOL",
        value = volMain,
        subtitle = volSub,
        accent = volColor,
        container = volBg,
        modifier = Modifier.weight(0.95f),
      )
    }

    // Compact Verdict + Filter State line
    val verdictColor = when {
      summary.overallLabel.contains("LONG") -> market.bullish
      summary.overallLabel.contains("SHORT") -> market.bearish
      summary.direction == TrendDirection.UPTREND -> market.bullish.copy(alpha = 0.85f)
      summary.direction == TrendDirection.DOWNTREND -> market.bearish.copy(alpha = 0.85f)
      else -> market.textMuted
    }
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 2.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        if (summary.isFullyConfirmed) {
          Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = verdictColor,
            modifier = Modifier.size(12.dp),
          )
        }
        Text(
          text = summary.overallLabel,
          style = MaterialTheme.typography.labelSmall.copy(
            color = verdictColor,
            fontWeight = FontWeight.Bold,
            fontSize = 9.5.sp,
          ),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        text = if (filterActive) "Filter ON • Trend-aligned only" else "Tap Trend to filter signals",
        style = MaterialTheme.typography.labelSmall.copy(
          color = if (filterActive) market.trendFilter else market.textMuted,
          fontWeight = if (filterActive) FontWeight.Bold else FontWeight.Normal,
          fontSize = 9.sp,
        ),
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun ConfirmationTile(
  icon: ImageVector,
  kicker: String,
  value: String,
  subtitle: String,
  accent: Color,
  container: Color,
  modifier: Modifier = Modifier,
  border: Color? = null,
  onClick: (() -> Unit)? = null,
) {
  val content: @Composable () -> Unit = {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(12.dp),
        )
        Text(
          text = kicker,
          style = MaterialTheme.typography.labelSmall.copy(
            color = accent.copy(alpha = 0.85f),
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
          ),
          maxLines = 1,
        )
      }
      Text(
        text = value,
        style = MaterialTheme.typography.labelMedium.copy(
          fontFamily = MonoFontFamily,
          color = accent,
          fontWeight = FontWeight.ExtraBold,
          fontSize = 10.sp,
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall.copy(
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          fontSize = 8.5.sp,
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }

  Surface(
    shape = RoundedCornerShape(10.dp),
    color = container,
    border = border?.let { BorderStroke(1.2.dp, it) },
    modifier = modifier
      .heightIn(min = if (onClick != null) 48.dp else 0.dp)
      .then(
        if (onClick != null) Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick)
        else Modifier
      ),
  ) {
    content()
  }
}
