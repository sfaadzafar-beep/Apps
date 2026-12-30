package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Payments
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
import androidx.compose.ui.graphics.PathEffect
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
import com.example.model.QuarterlyDividend
import com.example.model.StockDividendsState
import com.example.model.TickerSnapshot
import com.example.ui.theme.MarketTheme
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

private val DividendTeal = Color(0xFF10B981)
private val DividendEmeraldBright = Color(0xFF34D399)
private val DividendAvgAmber = Color(0xFFF59E0B)

@Composable
fun QuarterlyDividendsCard(
  snapshot: TickerSnapshot,
  state: StockDividendsState,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  var shareCount by rememberSaveable { mutableIntStateOf(1) }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, market.subtleBorder),
    modifier = modifier
      .fillMaxWidth()
      .testTag("quarterly_dividends_card"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 6.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      // Compact Header Row (Title + TTM Total + Yield + Refresh)
      val annualYieldPct = if (state.hasDividends && snapshot.lastPrice > 0.0) {
        (state.total4QPerShare / snapshot.lastPrice) * 100.0
      } else {
        null
      }
      val totalAnnual = state.total4QPerShare * shareCount
      val firstQ = state.quarters.firstOrNull()?.amountPerShare ?: 0.0
      val lastQ = state.quarters.lastOrNull()?.amountPerShare ?: 0.0
      val growthPct = if (state.quarters.size >= 2 && firstQ > 0.0) {
        ((lastQ - firstQ) / firstQ) * 100.0
      } else {
        null
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "${snapshot.watched.displayTicker} Div (4Q)",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (state.hasDividends) {
              Text(
                text = formatDividendDollar(totalAnnual),
                style = MaterialTheme.typography.titleSmall.copy(
                  fontFamily = MonoFontFamily,
                  fontWeight = FontWeight.ExtraBold,
                  color = DividendTeal,
                  fontFeatureSettings = "tnum",
                ),
                maxLines = 1,
              )
              if (growthPct != null && abs(growthPct) >= 0.1) {
                val isUp = growthPct >= 0.0
                val gColor = if (isUp) market.bullish else market.bearish
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(gColor.copy(alpha = 0.16f))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
                ) {
                  Text(
                    text = "${if (isUp) "+" else ""}${String.format(Locale.US, "%.1f", growthPct)}%",
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontFamily = MonoFontFamily,
                      color = gColor,
                      fontWeight = FontWeight.Bold,
                      fontSize = 8.5.sp,
                      fontFeatureSettings = "tnum",
                    ),
                    maxLines = 1,
                  )
                }
              }
            }
          }
          if (state.hasDividends) {
            Text(
              text = buildString {
                append(if (shareCount == 1) "TTM / share" else "TTM ($shareCount sh)")
                annualYieldPct?.let { append(" • Yield ${String.format(Locale.US, "%.2f", it)}%") }
              },
              style = MaterialTheme.typography.labelSmall.copy(
                color = DividendEmeraldBright,
                fontSize = 9.5.sp,
                fontFamily = MonoFontFamily,
                fontFeatureSettings = "tnum",
              ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          } else {
            Text(
              text = "Quarterly payouts • Yahoo Finance",
              style = MaterialTheme.typography.labelSmall.copy(
                color = market.textMuted,
                fontSize = 9.5.sp,
              ),
              maxLines = 1,
            )
          }
        }

        IconButton(
          onClick = onRefresh,
          enabled = !state.isLoading,
          modifier = Modifier.testTag("dividends_refresh_button"),
        ) {
          if (state.isLoading && state.hasLoaded) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.secondary,
            )
          } else {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = stringResource(R.string.cd_refresh_dividends),
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      when {
        !state.hasLoaded && state.isLoading -> {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp, top = 8.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CircularProgressIndicator(
              color = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
              text = "Loading ${snapshot.watched.displayTicker} dividends…",
              style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
            )
          }
        }

        !state.hasDividends && state.errorMessage != null -> {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp, top = 4.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.ErrorOutline,
              contentDescription = null,
              tint = market.bearish,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = state.errorMessage,
              style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            Button(
              onClick = onRefresh,
              modifier = Modifier.testTag("dividends_retry_button"),
            ) {
              Text(text = stringResource(R.string.error_retry))
            }
          }
        }

        state.hasLoaded && !state.hasDividends -> {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp, bottom = 4.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(MaterialTheme.colorScheme.surfaceContainerLow)
              .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Payments,
              contentDescription = null,
              tint = market.textMuted,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = "No cash dividends paid by ${snapshot.watched.displayTicker} in the last 2 years.",
              style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        state.hasDividends -> {
          val quarters = state.quarters
          val avgQuarter = state.avgPerQuarterPerShare * shareCount
          val latestQuarter = quarters.last().amountPerShare * shareCount
          val dateFmt = SimpleDateFormat("MMM d, yy", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
          }
          val latestDateText = quarters.lastOrNull()?.payoutDateSec
            ?.takeIf { it > 0L }
            ?.let { dateFmt.format(Date(it * 1000L)) } ?: "--"

          // Compact Side-by-Side Body: 4Q Bar Chart + Stacked Mini KPIs
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            QuarterlyDividendsBarChart(
              quarters = quarters,
              shareCount = shareCount,
              avgQuarterAmount = avgQuarter,
              modifier = Modifier
                .weight(1.75f)
                .height(92.dp),
            )
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              DividendCompactStat("Latest Q", formatDividendDollar(latestQuarter), DividendTeal)
              DividendCompactStat("Avg / Q", formatDividendDollar(avgQuarter), DividendAvgAmber)
              DividendCompactStat("Ex-Date", latestDateText, MaterialTheme.colorScheme.onSurface)
            }
          }

          // Compact Share Multiplier Row (visually slim 26dp pills inside 48dp accessible hit targets)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            listOf(1, 10, 50, 100).forEach { count ->
              val selected = shareCount == count
              Box(
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .clickable { shareCount = count }
                  .testTag("dividend_shares_$count"),
                contentAlignment = Alignment.Center,
              ) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(
                      if (selected) MaterialTheme.colorScheme.secondaryContainer
                      else MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = if (count == 1) "1 sh" else "$count sh",
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontFamily = MonoFontFamily,
                      color = if (selected) MaterialTheme.colorScheme.secondary else market.textMuted,
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                      fontSize = 10.sp,
                    ),
                    maxLines = 1,
                  )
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
private fun QuarterlyDividendsBarChart(
  quarters: List<QuarterlyDividend>,
  shareCount: Int,
  avgQuarterAmount: Double,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  val textMeasurer = rememberTextMeasurer()
  val valueLabelStyle = TextStyle(
    fontFamily = MonoFontFamily,
    fontSize = 8.sp,
    fontWeight = FontWeight.Bold,
    color = MaterialTheme.colorScheme.onSurface,
    fontFeatureSettings = "tnum",
  )
  val quarterLabelStyle = TextStyle(
    fontFamily = MonoFontFamily,
    fontSize = 8.sp,
    fontWeight = FontWeight.SemiBold,
    color = market.textMuted,
  )
  val avgLabelStyle = TextStyle(
    fontFamily = MonoFontFamily,
    fontSize = 7.sp,
    fontWeight = FontWeight.Bold,
    color = DividendAvgAmber,
    fontFeatureSettings = "tnum",
  )
  val gridColor = market.subtleBorder
  val animProgress by animateFloatAsState(
    targetValue = 1f,
    animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
    label = "dividend_bars_anim",
  )

  Surface(
    shape = RoundedCornerShape(10.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, market.subtleBorder),
    modifier = modifier,
  ) {
    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
      if (quarters.isEmpty()) return@Canvas
      val topLabelSpace = 13.dp.toPx()
      val bottomLabelSpace = 13.dp.toPx()
      val plotH = (size.height - topLabelSpace - bottomLabelSpace).coerceAtLeast(24f)
      val baseY = topLabelSpace + plotH
      val amounts = quarters.map { it.amountPerShare * shareCount }
      val maxAmt = maxOf(amounts.maxOrNull() ?: 1.0, avgQuarterAmount).coerceAtLeast(0.01) * 1.22

      fun mapY(v: Double): Float {
        val ratio = (v / maxAmt).toFloat().coerceIn(0f, 1f)
        return baseY - (ratio * plotH)
      }

      drawLine(
        color = gridColor,
        start = Offset(0f, baseY),
        end = Offset(size.width, baseY),
        strokeWidth = 1.dp.toPx(),
      )

      val slotW = size.width / quarters.size.toFloat()
      val barW = (slotW * 0.50f).coerceIn(14.dp.toPx(), 34.dp.toPx())
      val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())

      quarters.forEachIndexed { idx, q ->
        val amt = amounts[idx]
        val cx = idx * slotW + slotW / 2f
        val left = cx - barW / 2f
        val fullTop = mapY(amt)
        val barH = ((baseY - fullTop) * animProgress).coerceAtLeast(3.dp.toPx())
        val top = baseY - barH
        val isLatest = idx == quarters.lastIndex

        drawRoundRect(
          brush = Brush.verticalGradient(
            colors = if (isLatest) {
              listOf(DividendEmeraldBright, DividendTeal)
            } else {
              listOf(DividendTeal.copy(alpha = 0.85f), DividendTeal.copy(alpha = 0.52f))
            },
            startY = top,
            endY = baseY,
          ),
          topLeft = Offset(left, top),
          size = Size(barW, barH),
          cornerRadius = corner,
        )

        val valText = textMeasurer.measure(formatDividendDollar(amt), valueLabelStyle)
        drawText(
          valText,
          topLeft = Offset(
            (cx - valText.size.width / 2f).coerceIn(0f, (size.width - valText.size.width).coerceAtLeast(0f)),
            (top - valText.size.height - 2.dp.toPx()).coerceAtLeast(0f),
          ),
        )

        val qLabel = if (q.payoutCount > 1) "${q.label}*" else q.label
        val qText = textMeasurer.measure(qLabel, quarterLabelStyle)
        drawText(
          qText,
          topLeft = Offset(
            (cx - qText.size.width / 2f).coerceIn(0f, (size.width - qText.size.width).coerceAtLeast(0f)),
            baseY + 2.dp.toPx(),
          ),
        )
      }

      if (avgQuarterAmount > 0.0) {
        val avgY = mapY(avgQuarterAmount)
        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
        drawLine(
          color = DividendAvgAmber,
          start = Offset(0f, avgY),
          end = Offset(size.width, avgY),
          strokeWidth = 1.dp.toPx(),
          pathEffect = dash,
        )
        val avgLbl = textMeasurer.measure("AVG", avgLabelStyle)
        drawText(
          avgLbl,
          topLeft = Offset(
            (size.width - avgLbl.size.width).coerceAtLeast(0f),
            (avgY - avgLbl.size.height - 1.dp.toPx()).coerceAtLeast(0f),
          ),
        )
      }
    }
  }
}

@Composable
private fun DividendCompactStat(
  label: String,
  value: String,
  accent: Color,
) {
  val market = MarketTheme.colors
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(7.dp))
      .background(MaterialTheme.colorScheme.surfaceContainerLow)
      .padding(horizontal = 7.dp, vertical = 5.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(
        color = market.textMuted,
        fontSize = 8.5.sp,
      ),
      maxLines = 1,
    )
    Spacer(modifier = Modifier.size(4.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.labelSmall.copy(
        fontFamily = MonoFontFamily,
        fontWeight = FontWeight.Bold,
        color = accent,
        fontSize = 9.5.sp,
        fontFeatureSettings = "tnum",
      ),
      maxLines = 1,
    )
  }
}

private fun formatDividendDollar(amount: Double): String = when {
  amount >= 100.0 -> "$${String.format(Locale.US, "%.2f", amount)}"
  amount >= 1.0 -> "$${String.format(Locale.US, "%.2f", amount)}"
  amount >= 0.01 -> "$${String.format(Locale.US, "%.3f", amount)}"
  amount > 0.0 -> "$${String.format(Locale.US, "%.4f", amount)}"
  else -> "$0.00"
}
