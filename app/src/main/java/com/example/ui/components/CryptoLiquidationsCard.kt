package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.CoinLiquidation
import com.example.model.LiquidationBucket
import com.example.model.LiquidationState
import com.example.ui.theme.MarketTheme
import com.example.ui.theme.MonoFontFamily
import java.util.Locale

private val LongLiqRed = Color(0xFFEF4444)
private val ShortLiqGreen = Color(0xFF22C55E)

@Composable
fun CryptoLiquidationsCard(
  state: LiquidationState,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, market.subtleBorder),
    modifier = modifier
      .fillMaxWidth()
      .testTag("crypto_liquidations_card"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = stringResource(R.string.liquidations_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )
          Text(
            text = buildString {
              append("${state.windowLabel} forced liquidations")
              if (state.sourceName.isNotBlank()) append(" • ${state.sourceName}")
            },
            style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
          )
        }
        IconButton(
          onClick = onRefresh,
          enabled = !state.isLoading,
          modifier = Modifier.testTag("liquidations_refresh_button"),
        ) {
          if (state.isLoading && state.hasData) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.secondary,
            )
          } else {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = stringResource(R.string.cd_refresh_liquidations),
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }

      when {
        !state.hasData && state.isLoading -> {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp, top = 18.dp, bottom = 18.dp),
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
                text = "Loading live Long vs Short liquidations…",
                style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
              )
            }
          }
        }

        !state.hasData && state.errorMessage != null -> {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp, top = 8.dp, bottom = 4.dp),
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
              text = state.errorMessage,
              style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Button(
              onClick = onRefresh,
              modifier = Modifier.testTag("liquidations_retry_button"),
            ) {
              Text(text = stringResource(R.string.error_retry))
            }
          }
        }

        state.hasData -> {
          val total = state.totalUsd ?: (state.longUsd + state.shortUsd)
          val longShare = state.longSharePct.toFloat() / 100f
          val animatedLongShare by animateFloatAsState(
            targetValue = longShare.coerceIn(0f, 1f),
            animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
            label = "liq_split_bar",
          )
          val dominantInfo = when {
            state.longSharePct >= 54.0 -> "LONGS WIPED" to LongLiqRed
            state.shortSharePct >= 54.0 -> "SHORTS SQUEEZED" to ShortLiqGreen
            else -> "BALANCED" to Color(0xFFEAB308)
          }

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            // Total + Dominant Side Badge
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = formatLiqUsd(total),
                  style = MaterialTheme.typography.headlineLarge.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum",
                  ),
                )
                Text(
                  text = "Total ${state.windowLabel} liquidated",
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = market.textMuted,
                    fontSize = 10.sp,
                  ),
                )
              }
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(6.dp))
                  .background(dominantInfo.second.copy(alpha = 0.16f))
                  .padding(horizontal = 8.dp, vertical = 4.dp),
              ) {
                Text(
                  text = dominantInfo.first,
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = dominantInfo.second,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                  ),
                )
              }
            }

            // Longs vs Shorts side-by-side summary pills
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              LiqSideSummaryBox(
                label = "Longs Liquidated",
                amountUsd = state.longUsd,
                sharePct = state.longSharePct,
                color = LongLiqRed,
                modifier = Modifier.weight(1f),
              )
              LiqSideSummaryBox(
                label = "Shorts Liquidated",
                amountUsd = state.shortUsd,
                sharePct = state.shortSharePct,
                color = ShortLiqGreen,
                modifier = Modifier.weight(1f),
              )
            }

            // Split ratio bar
            Canvas(
              modifier = Modifier
                .fillMaxWidth()
                .height(10.dp),
            ) {
              val r = CornerRadius(size.height / 2f)
              drawRoundRect(
                color = ShortLiqGreen,
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = r,
              )
              val longW = (size.width * animatedLongShare).coerceIn(0f, size.width)
              if (longW > 0f) {
                drawRoundRect(
                  color = LongLiqRed,
                  topLeft = Offset.Zero,
                  size = Size(longW, size.height),
                  cornerRadius = r,
                )
              }
              // Clean white center divider between Longs and Shorts
              if (longW in 4f..(size.width - 4f)) {
                drawLine(
                  color = Color.White,
                  start = Offset(longW, 0f),
                  end = Offset(longW, size.height),
                  strokeWidth = 2.dp.toPx(),
                )
              }
            }

            // Opposing Bar Chart (Shorts UP in Green, Longs DOWN in Red)
            if (state.buckets.size >= 2) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Liquidation Timeline (${state.buckets.size} bars)",
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = market.textMuted,
                    fontWeight = FontWeight.SemiBold,
                  ),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                  LiqLegendDot(color = ShortLiqGreen, label = "Shorts ↑")
                  LiqLegendDot(color = LongLiqRed, label = "Longs ↓")
                }
              }
              LongShortLiquidationChart(
                buckets = state.buckets,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(152.dp),
              )
            }

            // Top Liquidated Coins Breakdown
            if (state.topCoins.isNotEmpty()) {
              Text(
                text = "Top Liquidated Coins",
                style = MaterialTheme.typography.labelSmall.copy(
                  color = market.textMuted,
                  fontWeight = FontWeight.SemiBold,
                ),
              )
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, market.subtleBorder),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                  verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                  val maxCoinUsd = state.topCoins.maxOf { it.totalUsd }.coerceAtLeast(1.0)
                  state.topCoins.forEach { coin ->
                    CoinLiqRow(item = coin, maxTotalUsd = maxCoinUsd)
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun LiqSideSummaryBox(
  label: String,
  amountUsd: Double,
  sharePct: Double,
  color: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = color.copy(alpha = 0.10f),
    border = BorderStroke(1.dp, color.copy(alpha = 0.28f)),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 10.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(
          color = color,
          fontSize = 10.sp,
          fontWeight = FontWeight.SemiBold,
        ),
        maxLines = 1,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
      ) {
        Text(
          text = formatLiqUsd(amountUsd),
          style = MaterialTheme.typography.titleMedium.copy(
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            color = color,
            fontFeatureSettings = "tnum",
          ),
        )
        Text(
          text = "${String.format(Locale.US, "%.1f", sharePct)}%",
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            color = color.copy(alpha = 0.9f),
            fontFeatureSettings = "tnum",
          ),
        )
      }
    }
  }
}

@Composable
private fun LongShortLiquidationChart(
  buckets: List<LiquidationBucket>,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  val textMeasurer = rememberTextMeasurer()
  val axisStyle = TextStyle(
    fontFamily = MonoFontFamily,
    fontSize = 8.5.sp,
    color = market.textMuted,
    fontFeatureSettings = "tnum",
  )
  val gridColor = market.subtleBorder
  val centerLineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)

  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, market.subtleBorder),
    modifier = modifier,
  ) {
    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
    ) {
      if (buckets.isEmpty()) return@Canvas
      val rightAxisW = 42.dp.toPx()
      val bottomAxisH = 14.dp.toPx()
      val topPad = 4.dp.toPx()
      val plotW = (size.width - rightAxisW).coerceAtLeast(40f)
      val plotH = (size.height - topPad - bottomAxisH).coerceAtLeast(40f)
      val midY = topPad + plotH / 2f
      val halfH = (plotH / 2f) - 2.dp.toPx()

      val maxBar = buckets.maxOf { maxOf(it.longUsd, it.shortUsd) }.coerceAtLeast(1.0)
      val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)

      // Top (max Short), Center ($0), Bottom (max Long) gridlines
      drawLine(
        color = gridColor.copy(alpha = 0.5f),
        start = Offset(0f, topPad),
        end = Offset(plotW, topPad),
        strokeWidth = 0.75.dp.toPx(),
        pathEffect = dash,
      )
      drawLine(
        color = centerLineColor,
        start = Offset(0f, midY),
        end = Offset(plotW, midY),
        strokeWidth = 1.dp.toPx(),
      )
      drawLine(
        color = gridColor.copy(alpha = 0.5f),
        start = Offset(0f, topPad + plotH),
        end = Offset(plotW, topPad + plotH),
        strokeWidth = 0.75.dp.toPx(),
        pathEffect = dash,
      )

      val maxLbl = textMeasurer.measure(formatLiqUsd(maxBar), axisStyle)
      drawText(maxLbl, topLeft = Offset(plotW + 4.dp.toPx(), (topPad - 2.dp.toPx()).coerceAtLeast(0f)))
      val zeroLbl = textMeasurer.measure("$0", axisStyle)
      drawText(zeroLbl, topLeft = Offset(plotW + 4.dp.toPx(), midY - zeroLbl.size.height / 2f))
      val botLbl = textMeasurer.measure(formatLiqUsd(maxBar), axisStyle)
      drawText(botLbl, topLeft = Offset(plotW + 4.dp.toPx(), (topPad + plotH - botLbl.size.height).coerceAtLeast(0f)))

      val slotW = plotW / buckets.size.toFloat()
      val barW = (slotW * 0.64f).coerceIn(3.dp.toPx(), 18.dp.toPx())
      val corner = CornerRadius(2.5.dp.toPx())

      buckets.forEachIndexed { idx, bucket ->
        val cx = idx * slotW + slotW / 2f
        val left = cx - barW / 2f

        // Shorts UP (green)
        if (bucket.shortUsd > 0.0) {
          val h = ((bucket.shortUsd / maxBar) * halfH).toFloat().coerceAtLeast(2.dp.toPx())
          drawRoundRect(
            color = ShortLiqGreen,
            topLeft = Offset(left, midY - h),
            size = Size(barW, h),
            cornerRadius = corner,
          )
        }

        // Longs DOWN (red)
        if (bucket.longUsd > 0.0) {
          val h = ((bucket.longUsd / maxBar) * halfH).toFloat().coerceAtLeast(2.dp.toPx())
          drawRoundRect(
            color = LongLiqRed,
            topLeft = Offset(left, midY),
            size = Size(barW, h),
            cornerRadius = corner,
          )
        }
      }

      // Bottom time labels: first, middle, last
      val firstLbl = textMeasurer.measure(buckets.first().label, axisStyle)
      drawText(firstLbl, topLeft = Offset(0f, size.height - firstLbl.size.height))
      if (buckets.size >= 3) {
        val midLbl = textMeasurer.measure(buckets[buckets.size / 2].label, axisStyle)
        drawText(
          midLbl,
          topLeft = Offset(
            (plotW / 2f - midLbl.size.width / 2f).coerceAtLeast(firstLbl.size.width + 6f),
            size.height - midLbl.size.height,
          ),
        )
      }
      val endLbl = textMeasurer.measure(buckets.last().label, axisStyle)
      drawText(endLbl, topLeft = Offset((plotW - endLbl.size.width).coerceAtLeast(0f), size.height - endLbl.size.height))
    }
  }
}

@Composable
private fun CoinLiqRow(item: CoinLiquidation, maxTotalUsd: Double) {
  val market = MarketTheme.colors
  val relWidth = (item.totalUsd / maxTotalUsd).toFloat().coerceIn(0.08f, 1f)
  val hasSplit = (item.longUsd + item.shortUsd) > 0.0
  val longFrac = if (hasSplit) (item.longUsd / (item.longUsd + item.shortUsd)).toFloat() else 0.5f

  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = item.coin,
      style = MaterialTheme.typography.labelSmall.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
      ),
      modifier = Modifier.weight(0.22f),
      maxLines = 1,
    )
    Box(
      modifier = Modifier
        .weight(0.52f)
        .height(7.dp)
        .clip(RoundedCornerShape(4.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
      if (hasSplit) {
        Row(
          modifier = Modifier
            .fillMaxWidth(relWidth)
            .height(7.dp)
            .clip(RoundedCornerShape(4.dp)),
        ) {
          if (longFrac > 0f) {
            Box(
              modifier = Modifier
                .weight(longFrac.coerceAtLeast(0.01f))
                .height(7.dp)
                .background(LongLiqRed),
            )
          }
          if (longFrac < 1f) {
            Box(
              modifier = Modifier
                .weight((1f - longFrac).coerceAtLeast(0.01f))
                .height(7.dp)
                .background(ShortLiqGreen),
            )
          }
        }
      } else {
        Box(
          modifier = Modifier
            .fillMaxWidth(relWidth)
            .height(7.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(market.textMuted.copy(alpha = 0.7f)),
        )
      }
    }
    Text(
      text = formatLiqUsd(item.totalUsd),
      style = MaterialTheme.typography.labelSmall.copy(
        fontFamily = MonoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 10.5.sp,
        fontFeatureSettings = "tnum",
      ),
      modifier = Modifier.weight(0.26f),
      maxLines = 1,
    )
  }
}

@Composable
private fun LiqLegendDot(color: Color, label: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(3.dp),
  ) {
    Box(
      modifier = Modifier
        .size(7.dp)
        .clip(RoundedCornerShape(2.dp))
        .background(color),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(
        fontSize = 9.5.sp,
        color = color,
        fontWeight = FontWeight.SemiBold,
      ),
    )
  }
}

private fun formatLiqUsd(amount: Double): String = when {
  amount >= 1_000_000_000.0 -> "$${String.format(Locale.US, "%.2f", amount / 1_000_000_000.0)}B"
  amount >= 1_000_000.0 -> "$${String.format(Locale.US, "%.1f", amount / 1_000_000.0)}M"
  amount >= 1_000.0 -> "$${String.format(Locale.US, "%.0f", amount / 1_000.0)}K"
  else -> "$${String.format(Locale.US, "%.0f", amount)}"
}
