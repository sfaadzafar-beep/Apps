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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AltcoinPerformance
import com.example.model.AltcoinSeasonState
import com.example.model.BtcDominanceState
import com.example.model.IndexPoint
import com.example.ui.theme.MarketTheme
import com.example.ui.theme.MonoFontFamily
import com.example.util.Formatters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BtcOrangeColor = Color(0xFFF7931A)
private val EthBlueColor = Color(0xFF627EEA)
private val AltCyanColor = Color(0xFF06B6D4)

@Composable
fun AltcoinSeasonCard(
  state: AltcoinSeasonState,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  val index = state.index

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, market.subtleBorder),
    modifier = modifier
      .fillMaxWidth()
      .testTag("altcoin_season_card"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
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
            text = stringResource(R.string.altcoin_season_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )
          Text(
            text = if (state.totalAlts > 0) {
              "Rolling 90d vs BTC • ${state.outperformingCount}/${state.totalAlts} top alts outperforming"
            } else {
              "Rolling 90-day performance vs Bitcoin"
            },
            style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
          )
        }
        IconButton(
          onClick = onRefresh,
          enabled = !state.isLoading,
          modifier = Modifier.testTag("altcoin_season_refresh_button"),
        ) {
          if (state.isLoading && index != null) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.secondary,
            )
          } else {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = stringResource(R.string.cd_refresh_crypto_macro),
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }

      when {
        index == null && state.isLoading -> {
          MacroLoadingBox("Computing rolling 90-day returns vs BTC…")
        }

        index == null && state.errorMessage != null -> {
          MacroErrorBox(
            message = state.errorMessage,
            onRetry = onRefresh,
            testTag = "altcoin_season_retry_button",
          )
        }

        index != null -> {
          val clamped = index.coerceIn(0, 100)
          val statusLabel: String
          val statusColor: Color
          when {
            clamped >= 75 -> {
              statusLabel = "ALTCOIN SEASON"
              statusColor = market.bullish
            }
            clamped <= 25 -> {
              statusLabel = "BITCOIN SEASON"
              statusColor = BtcOrangeColor
            }
            else -> {
              statusLabel = "NEUTRAL / MIXED"
              statusColor = AltCyanColor
            }
          }
          val animatedPct by animateFloatAsState(
            targetValue = clamped / 100f,
            animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            label = "altcoin_season_marker",
          )

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            // Big Score + Status + BTC 90d Baseline
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(
                  text = "$clamped",
                  style = MaterialTheme.typography.headlineLarge.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = statusColor,
                    fontFeatureSettings = "tnum",
                  ),
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Box(
                    modifier = Modifier
                      .clip(RoundedCornerShape(6.dp))
                      .background(statusColor.copy(alpha = 0.16f))
                      .padding(horizontal = 8.dp, vertical = 2.dp),
                  ) {
                    Text(
                      text = statusLabel,
                      style = MaterialTheme.typography.labelSmall.copy(
                        color = statusColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                      ),
                    )
                  }
                  Text(
                    text = "Score out of 100 (≥75 Alt Season)",
                    style = MaterialTheme.typography.labelSmall.copy(
                      color = market.textMuted,
                      fontSize = 10.sp,
                    ),
                  )
                }
              }
              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = "BTC 90d",
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = market.textMuted,
                    fontSize = 10.sp,
                  ),
                )
                Text(
                  text = Formatters.signedPercent(state.btcReturn90dPct),
                  style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = if (state.btcReturn90dPct >= 0.0) market.bullish else market.bearish,
                    fontFeatureSettings = "tnum",
                  ),
                )
              }
            }

            // Horizontal Season Spectrum Meter (0 BTC Season -> 100 Altcoin Season)
            val markerOutline = MaterialTheme.colorScheme.onSurface
            val markerFill = MaterialTheme.colorScheme.surface
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Canvas(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(24.dp),
              ) {
                val trackH = 10.dp.toPx()
                val cy = size.height / 2f
                val trackTop = cy - trackH / 2f
                drawRoundRect(
                  brush = Brush.horizontalGradient(
                    colors = listOf(BtcOrangeColor, AltCyanColor, market.bullish),
                  ),
                  topLeft = Offset(0f, trackTop),
                  size = androidx.compose.ui.geometry.Size(size.width, trackH),
                  cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackH / 2f),
                )
                // Threshold ticks at 25 and 75
                listOf(0.25f, 0.75f).forEach { frac ->
                  val tx = size.width * frac
                  drawLine(
                    color = Color.White.copy(alpha = 0.75f),
                    start = Offset(tx, trackTop),
                    end = Offset(tx, trackTop + trackH),
                    strokeWidth = 1.5.dp.toPx(),
                  )
                }
                val mx = (size.width * animatedPct).coerceIn(9.dp.toPx(), size.width - 9.dp.toPx())
                drawCircle(
                  color = markerOutline,
                  radius = 9.dp.toPx(),
                  center = Offset(mx, cy),
                )
                drawCircle(
                  color = markerFill,
                  radius = 5.5.dp.toPx(),
                  center = Offset(mx, cy),
                )
                drawCircle(
                  color = statusColor,
                  radius = 3.2.dp.toPx(),
                  center = Offset(mx, cy),
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text("0 BTC", style = MaterialTheme.typography.labelSmall.copy(color = BtcOrangeColor, fontSize = 10.sp))
                Text("25", style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted, fontSize = 10.sp))
                Text("50 Mixed", style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted, fontSize = 10.sp))
                Text("75", style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted, fontSize = 10.sp))
                Text("100 Alts", style = MaterialTheme.typography.labelSmall.copy(color = market.bullish, fontSize = 10.sp))
              }
            }

            // Rolling 90-Day Index History Graph
            if (state.history.size >= 3) {
              Text(
                text = "Rolling 90d Index Trend (${state.history.size}d)",
                style = MaterialTheme.typography.labelSmall.copy(
                  color = market.textMuted,
                  fontWeight = FontWeight.SemiBold,
                ),
              )
              MetricHistoryChart(
                points = state.history,
                lineColor = statusColor,
                fixedMin = 0.0,
                fixedMax = 100.0,
                thresholdLines = listOf(
                  ThresholdLine(25.0, "25", BtcOrangeColor),
                  ThresholdLine(75.0, "75", market.bullish),
                ),
                valueFormatter = { "${it.toInt()}" },
                modifier = Modifier
                  .fillMaxWidth()
                  .height(126.dp),
              )
            }

            // Leaders vs Laggards over 90d
            if (state.topOutperformers.isNotEmpty() || state.bottomPerformers.isNotEmpty()) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                PerformerMiniList(
                  title = "Top vs BTC (90d)",
                  items = state.topOutperformers,
                  positiveTone = true,
                  modifier = Modifier.weight(1f),
                )
                PerformerMiniList(
                  title = "Lagging BTC (90d)",
                  items = state.bottomPerformers,
                  positiveTone = false,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun BtcDominanceCard(
  state: BtcDominanceState,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  val btcDom = state.btcDominancePct

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, market.subtleBorder),
    modifier = modifier
      .fillMaxWidth()
      .testTag("btc_dominance_card"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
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
            text = stringResource(R.string.btc_dominance_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )
          Text(
            text = buildString {
              append("Live share of total crypto market cap")
              if (state.sourceName.isNotBlank()) append(" • ${state.sourceName}")
            },
            style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
          )
        }
        IconButton(
          onClick = onRefresh,
          enabled = !state.isLoading,
          modifier = Modifier.testTag("btc_dominance_refresh_button"),
        ) {
          if (state.isLoading && btcDom != null) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.secondary,
            )
          } else {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = stringResource(R.string.cd_refresh_crypto_macro),
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }

      when {
        btcDom == null && state.isLoading -> {
          MacroLoadingBox("Loading live Bitcoin Dominance (BTC.D)…")
        }

        btcDom == null && state.errorMessage != null -> {
          MacroErrorBox(
            message = state.errorMessage,
            onRetry = onRefresh,
            testTag = "btc_dominance_retry_button",
          )
        }

        btcDom != null -> {
          val firstHist = state.history.firstOrNull()?.value
          val delta90d = if (firstHist != null) btcDom - firstHist else null

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            // Big BTC.D % + Market Cap readout
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = "${String.format(Locale.US, "%.2f", btcDom)}%",
                  style = MaterialTheme.typography.headlineLarge.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = BtcOrangeColor,
                    fontFeatureSettings = "tnum",
                  ),
                )
                if (delta90d != null) {
                  val sign = if (delta90d >= 0.0) "+" else ""
                  Text(
                    text = "${sign}${String.format(Locale.US, "%.2f", delta90d)}pp (90d)",
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontFamily = MonoFontFamily,
                      fontWeight = FontWeight.Bold,
                      color = if (delta90d >= 0.0) BtcOrangeColor else AltCyanColor,
                      fontFeatureSettings = "tnum",
                    ),
                    modifier = Modifier.padding(bottom = 5.dp),
                  )
                }
              }
              state.totalMarketCapUsd?.let { cap ->
                Column(horizontalAlignment = Alignment.End) {
                  Text(
                    text = "Total Cap",
                    style = MaterialTheme.typography.labelSmall.copy(
                      color = market.textMuted,
                      fontSize = 10.sp,
                    ),
                  )
                  Text(
                    text = formatCompactUsd(cap),
                    style = MaterialTheme.typography.labelLarge.copy(
                      fontFamily = MonoFontFamily,
                      fontWeight = FontWeight.Bold,
                      fontFeatureSettings = "tnum",
                    ),
                  )
                  state.marketCapChange24hPct?.let { chg ->
                    Text(
                      text = "${Formatters.signedPercent(chg)} 24h",
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily,
                        color = if (chg >= 0.0) market.bullish else market.bearish,
                        fontSize = 9.5.sp,
                      ),
                    )
                  }
                }
              }
            }

            // Segmented BTC / ETH / Others Dominance Share Bar
            val ethPct = (state.ethDominancePct ?: 0.0).coerceAtLeast(0.0)
            val othersPct = (state.othersPct ?: (100.0 - btcDom - ethPct)).coerceAtLeast(0.0)
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(10.dp)
                  .clip(RoundedCornerShape(5.dp)),
              ) {
                Box(
                  modifier = Modifier
                    .weight(btcDom.toFloat().coerceAtLeast(1f))
                    .height(10.dp)
                    .background(BtcOrangeColor),
                )
                if (ethPct > 0.5) {
                  Box(
                    modifier = Modifier
                      .weight(ethPct.toFloat())
                      .height(10.dp)
                      .background(EthBlueColor),
                  )
                }
                Box(
                  modifier = Modifier
                    .weight(othersPct.toFloat().coerceAtLeast(1f))
                    .height(10.dp)
                    .background(AltCyanColor),
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                DominanceLegendDot(color = BtcOrangeColor, text = "BTC ${String.format(Locale.US, "%.1f", btcDom)}%")
                if (ethPct > 0.5) {
                  DominanceLegendDot(color = EthBlueColor, text = "ETH ${String.format(Locale.US, "%.1f", ethPct)}%")
                }
                DominanceLegendDot(color = AltCyanColor, text = "Alts ${String.format(Locale.US, "%.1f", othersPct)}%")
              }
            }

            // 90-Day BTC.D Chart / Graph
            if (state.history.size >= 3) {
              val minVal = state.history.minOf { it.value }
              val maxVal = state.history.maxOf { it.value }
              val pad = ((maxVal - minVal) * 0.18).coerceAtLeast(0.8)
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "BTC.D ${state.history.size}d Trend (BTC vs top alts)",
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = market.textMuted,
                    fontWeight = FontWeight.SemiBold,
                  ),
                )
                Text(
                  text = "${String.format(Locale.US, "%.1f", minVal)}–${String.format(Locale.US, "%.1f", maxVal)}%",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = MonoFontFamily,
                    color = market.textMuted,
                    fontSize = 9.5.sp,
                  ),
                )
              }
              MetricHistoryChart(
                points = state.history,
                lineColor = BtcOrangeColor,
                fixedMin = (minVal - pad).coerceAtLeast(0.0),
                fixedMax = (maxVal + pad).coerceAtMost(100.0),
                thresholdLines = emptyList(),
                valueFormatter = { "${String.format(Locale.US, "%.1f", it)}%" },
                modifier = Modifier
                  .fillMaxWidth()
                  .height(132.dp),
              )
            }
          }
        }
      }
    }
  }
}

private data class ThresholdLine(
  val value: Double,
  val label: String,
  val color: Color,
)

@Composable
private fun MetricHistoryChart(
  points: List<IndexPoint>,
  lineColor: Color,
  fixedMin: Double,
  fixedMax: Double,
  thresholdLines: List<ThresholdLine>,
  valueFormatter: (Double) -> String,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  val textMeasurer = rememberTextMeasurer()
  val axisStyle = TextStyle(
    fontFamily = MonoFontFamily,
    fontSize = 9.sp,
    color = market.textMuted,
    fontFeatureSettings = "tnum",
  )
  val gridColor = market.subtleBorder
  val dotInner = MaterialTheme.colorScheme.surface
  val dateFmt = SimpleDateFormat("MMM d", Locale.US)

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
      if (points.size < 2) return@Canvas
      val rightAxisW = 38.dp.toPx()
      val bottomAxisH = 14.dp.toPx()
      val topPad = 4.dp.toPx()
      val plotW = (size.width - rightAxisW).coerceAtLeast(40f)
      val plotH = (size.height - topPad - bottomAxisH).coerceAtLeast(30f)
      val span = (fixedMax - fixedMin).coerceAtLeast(0.1)

      fun mapX(idx: Int): Float = (idx.toFloat() / (points.size - 1).toFloat()) * plotW
      fun mapY(v: Double): Float {
        val ratio = ((v - fixedMin) / span).toFloat().coerceIn(0f, 1f)
        return topPad + (1f - ratio) * plotH
      }

      // Subtle top/mid/bottom gridlines + right labels
      listOf(fixedMax, (fixedMax + fixedMin) / 2.0, fixedMin).forEach { v ->
        val y = mapY(v)
        drawLine(
          color = gridColor.copy(alpha = 0.55f),
          start = Offset(0f, y),
          end = Offset(plotW, y),
          strokeWidth = 0.75.dp.toPx(),
        )
        val lbl = textMeasurer.measure(valueFormatter(v), axisStyle)
        drawText(
          textLayoutResult = lbl,
          topLeft = Offset(plotW + 4.dp.toPx(), (y - lbl.size.height / 2f).coerceIn(0f, size.height - bottomAxisH - lbl.size.height)),
        )
      }

      // Optional threshold dashed lines (e.g., 25 / 75 for Altcoin Season)
      val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
      thresholdLines.forEach { tl ->
        val ty = mapY(tl.value)
        drawLine(
          color = tl.color.copy(alpha = 0.7f),
          start = Offset(0f, ty),
          end = Offset(plotW, ty),
          strokeWidth = 1.dp.toPx(),
          pathEffect = dash,
        )
      }

      // Line + gradient area fill
      val linePath = Path()
      val fillPath = Path()
      points.forEachIndexed { idx, pt ->
        val x = mapX(idx)
        val y = mapY(pt.value)
        if (idx == 0) {
          linePath.moveTo(x, y)
          fillPath.moveTo(x, topPad + plotH)
          fillPath.lineTo(x, y)
        } else {
          linePath.lineTo(x, y)
          fillPath.lineTo(x, y)
        }
      }
      val lastX = mapX(points.lastIndex)
      val lastY = mapY(points.last().value)
      fillPath.lineTo(lastX, topPad + plotH)
      fillPath.close()

      drawPath(
        path = fillPath,
        brush = Brush.verticalGradient(
          colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.02f)),
          startY = topPad,
          endY = topPad + plotH,
        ),
      )
      drawPath(
        path = linePath,
        color = lineColor,
        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
      )

      // Current value dot
      drawCircle(color = lineColor, radius = 4.dp.toPx(), center = Offset(lastX, lastY))
      drawCircle(color = dotInner, radius = 1.8.dp.toPx(), center = Offset(lastX, lastY))

      // Start & End date labels
      val firstLbl = textMeasurer.measure(dateFmt.format(Date(points.first().timestampSec * 1000L)), axisStyle)
      drawText(firstLbl, topLeft = Offset(0f, size.height - firstLbl.size.height))
      val midPt = points[points.size / 2]
      val midLbl = textMeasurer.measure(dateFmt.format(Date(midPt.timestampSec * 1000L)), axisStyle)
      drawText(midLbl, topLeft = Offset((plotW / 2f - midLbl.size.width / 2f).coerceAtLeast(firstLbl.size.width + 6f), size.height - midLbl.size.height))
      val endLbl = textMeasurer.measure("Today", axisStyle)
      drawText(endLbl, topLeft = Offset((plotW - endLbl.size.width).coerceAtLeast(0f), size.height - endLbl.size.height))
    }
  }
}

@Composable
private fun PerformerMiniList(
  title: String,
  items: List<AltcoinPerformance>,
  positiveTone: Boolean,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, market.subtleBorder),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 9.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.labelSmall.copy(
          color = market.textMuted,
          fontSize = 9.5.sp,
          fontWeight = FontWeight.SemiBold,
        ),
        maxLines = 1,
      )
      if (items.isEmpty()) {
        Text(
          text = "None",
          style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted, fontSize = 10.sp),
        )
      } else {
        items.forEach { item ->
          val color = when {
            positiveTone && item.return90dPct >= 0.0 -> market.bullish
            positiveTone -> AltCyanColor
            else -> market.bearish
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = item.symbol.removeSuffix("-USD"),
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
              ),
              maxLines = 1,
            )
            Text(
              text = Formatters.signedPercent(item.return90dPct),
              style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = MonoFontFamily,
                color = color,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                fontFeatureSettings = "tnum",
              ),
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DominanceLegendDot(color: Color, text: String) {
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
      text = text,
      style = MaterialTheme.typography.labelSmall.copy(
        fontFamily = MonoFontFamily,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
      ),
    )
  }
}

@Composable
private fun MacroLoadingBox(text: String) {
  val market = MarketTheme.colors
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .padding(end = 8.dp, top = 16.dp, bottom = 16.dp),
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
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
      )
    }
  }
}

@Composable
private fun MacroErrorBox(
  message: String,
  onRetry: () -> Unit,
  testTag: String,
) {
  val market = MarketTheme.colors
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
      text = message,
      style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
    )
    Spacer(modifier = Modifier.height(2.dp))
    Button(
      onClick = onRetry,
      modifier = Modifier.testTag(testTag),
    ) {
      Text(text = stringResource(R.string.error_retry))
    }
  }
}

private fun formatCompactUsd(amount: Double): String = when {
  amount >= 1_000_000_000_000.0 -> "$${String.format(Locale.US, "%.2f", amount / 1_000_000_000_000.0)}T"
  amount >= 1_000_000_000.0 -> "$${String.format(Locale.US, "%.2f", amount / 1_000_000_000.0)}B"
  else -> Formatters.price(amount)
}
