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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DailyVolumeBar
import com.example.model.DailyVolumeState
import com.example.model.TickerSnapshot
import com.example.ui.theme.MarketTheme
import com.example.ui.theme.MonoFontFamily
import com.example.util.Formatters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val VolumeAvgLineColor = Color(0xFFF59E0B) // Amber reference line

@Composable
fun DailyVolumeComparisonCard(
  snapshot: TickerSnapshot,
  volumeState: DailyVolumeState,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  var selectedWindow by rememberSaveable { mutableIntStateOf(20) } // 20D / 30D / 60D
  var inspectedIndex by remember(snapshot.watched.ticker, selectedWindow) { mutableStateOf<Int?>(null) }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, market.subtleBorder),
    modifier = modifier
      .fillMaxWidth()
      .testTag("daily_volume_comparison_card"),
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
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = "${snapshot.watched.displayTicker} ${stringResource(R.string.daily_volume_title)}",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )
          Text(
            text = "Current session vs ${selectedWindow}-day historical average",
            style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
          )
        }
        IconButton(
          onClick = onRefresh,
          enabled = !volumeState.isLoading,
          modifier = Modifier.testTag("daily_volume_refresh_button"),
        ) {
          if (volumeState.isLoading && volumeState.hasData) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.secondary,
            )
          } else {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = stringResource(R.string.cd_refresh_daily_volume),
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }

      when {
        !volumeState.hasData && volumeState.isLoading -> {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp, top = 36.dp, bottom = 36.dp),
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
                text = "Loading daily volume history for ${snapshot.watched.displayTicker}…",
                style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
              )
            }
          }
        }

        !volumeState.hasData && volumeState.errorMessage != null -> {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp, top = 16.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.ErrorOutline,
              contentDescription = null,
              tint = market.bearish,
              modifier = Modifier.size(26.dp),
            )
            Text(
              text = volumeState.errorMessage,
              style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Button(
              onClick = onRefresh,
              modifier = Modifier.testTag("daily_volume_retry_button"),
            ) {
              Text(text = stringResource(R.string.error_retry))
            }
          }
        }

        volumeState.hasData -> {
          // Merge latest live intraday quote volume into today's bar if fresher/higher
          val allBars = remember(volumeState.bars, snapshot.volume) {
            val base = volumeState.bars
            if (base.isEmpty()) return@remember emptyList()
            val last = base.last()
            val mergedVol = maxOf(last.volume, snapshot.volume)
            if (mergedVol != last.volume) {
              base.dropLast(1) + last.copy(volume = mergedVol)
            } else {
              base
            }
          }

          val displayBars = allBars.takeLast(selectedWindow).ifEmpty { allBars }
          val todayBar = displayBars.last()
          val priorBars = allBars.dropLast(1).takeLast(selectedWindow)
          val avgVolume = (if (priorBars.isNotEmpty()) priorBars else displayBars)
            .map { it.volume.toDouble() }
            .average()
            .toLong()
            .coerceAtLeast(1L)

          val currentVolume = todayBar.volume
          val rvol = currentVolume.toDouble() / avgVolume.toDouble()
          val deltaPct = (rvol - 1.0) * 100.0
          val isAboveAvg = currentVolume >= avgVolume
          val statusColor = when {
            rvol >= 1.50 -> market.bullish
            isAboveAvg -> MaterialTheme.colorScheme.secondary
            else -> market.textMuted
          }
          val statusLabel = when {
            rvol >= 2.0 -> "HIGH SPIKE"
            rvol >= 1.2 -> "ABOVE AVG"
            rvol >= 0.85 -> "NEAR AVG"
            else -> "BELOW AVG"
          }

          val peakVol = displayBars.maxOfOrNull { it.volume } ?: currentVolume
          val lowVol = displayBars.minOfOrNull { it.volume } ?: currentVolume

          // Window toggle pills: 20D / 30D / 60D
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(3.dp),
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              listOf(20, 30, 60).forEach { win ->
                val selected = selectedWindow == win
                Box(
                  modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
                    .clickable { selectedWindow = win }
                    .testTag("volume_window_${win}d"),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = "${win}D Avg",
                    style = MaterialTheme.typography.labelLarge.copy(
                      color = if (selected) MaterialTheme.colorScheme.onSurface else market.textMuted,
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    maxLines = 1,
                  )
                }
              }
            }

            // KPI Summary Row
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                  text = "Today's Volume",
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = market.textMuted,
                    fontSize = 10.sp,
                  ),
                )
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = Formatters.compactVolume(currentVolume),
                    style = MaterialTheme.typography.headlineLarge.copy(
                      fontFamily = MonoFontFamily,
                      fontWeight = FontWeight.ExtraBold,
                      fontFeatureSettings = "tnum",
                    ),
                  )
                  Box(
                    modifier = Modifier
                      .clip(RoundedCornerShape(6.dp))
                      .background(statusColor.copy(alpha = 0.16f))
                      .padding(horizontal = 7.dp, vertical = 3.dp),
                  ) {
                    Text(
                      text = statusLabel,
                      style = MaterialTheme.typography.labelSmall.copy(
                        color = statusColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                      ),
                    )
                  }
                }
              }

              Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = "RVOL (${selectedWindow}D)",
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = market.textMuted,
                    fontSize = 10.sp,
                  ),
                )
                Text(
                  text = "${String.format(Locale.US, "%.2f", rvol)}x",
                  style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = statusColor,
                    fontFeatureSettings = "tnum",
                  ),
                )
                Text(
                  text = "${Formatters.signedPercent(deltaPct)} vs avg",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = MonoFontFamily,
                    color = statusColor,
                    fontSize = 9.5.sp,
                    fontFeatureSettings = "tnum",
                  ),
                )
              }
            }

            // Direct Current vs Avg Progress Comparison Bar
            val barScaleMax = maxOf(currentVolume, avgVolume).toDouble().coerceAtLeast(1.0) * 1.15
            val animatedTodayFrac by animateFloatAsState(
              targetValue = (currentVolume.toDouble() / barScaleMax).toFloat().coerceIn(0.02f, 1f),
              animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
              label = "today_vol_bar",
            )
            val avgTickFrac = (avgVolume.toDouble() / barScaleMax).toFloat().coerceIn(0.05f, 0.95f)
            val tickColor = MaterialTheme.colorScheme.onSurface
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "Today: ${Formatters.compactVolume(currentVolume)}",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = statusColor,
                  ),
                )
                Text(
                  text = "Avg (${selectedWindow}D): ${Formatters.compactVolume(avgVolume)}",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = VolumeAvgLineColor,
                  ),
                )
              }
              Canvas(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(18.dp),
              ) {
                val trackH = 10.dp.toPx()
                val cy = size.height / 2f
                val trackTop = cy - trackH / 2f
                drawRoundRect(
                  color = market.subtleBorder.copy(alpha = 0.65f),
                  topLeft = Offset(0f, trackTop),
                  size = Size(size.width, trackH),
                  cornerRadius = CornerRadius(trackH / 2f),
                )
                drawRoundRect(
                  color = statusColor,
                  topLeft = Offset(0f, trackTop),
                  size = Size(size.width * animatedTodayFrac, trackH),
                  cornerRadius = CornerRadius(trackH / 2f),
                )
                // Average marker line
                val ax = size.width * avgTickFrac
                drawLine(
                  color = VolumeAvgLineColor,
                  start = Offset(ax, 0f),
                  end = Offset(ax, size.height),
                  strokeWidth = 2.5.dp.toPx(),
                )
                drawCircle(
                  color = tickColor,
                  radius = 2.dp.toPx(),
                  center = Offset(ax, cy),
                )
              }
            }

            // Inspection readout strip when tapping/dragging a bar
            val inspectedBar = inspectedIndex?.let { displayBars.getOrNull(it) }
            val dateFmt = remember { SimpleDateFormat("MMM d, yyyy", Locale.US) }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (inspectedBar != null) {
                val isToday = inspectedIndex == displayBars.lastIndex
                val ratioVsAvg = ((inspectedBar.volume.toDouble() / avgVolume.toDouble()) - 1.0) * 100.0
                Text(
                  text = "${if (isToday) "Today • " else ""}${dateFmt.format(Date(inspectedBar.timestampSec * 1000L))}: ${Formatters.compactVolume(inspectedBar.volume)} (${Formatters.signedPercent(ratioVsAvg)} vs avg)",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = MonoFontFamily,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                  ),
                )
              } else {
                Text(
                  text = "Daily Volume (${displayBars.size} sessions) • Tap bar to inspect",
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = market.textMuted,
                    fontSize = 10.sp,
                  ),
                )
              }
            }

            // Daily Volume vs Average Bar Chart
            DailyVolumeBarsChart(
              bars = displayBars,
              avgVolume = avgVolume,
              selectedIndex = inspectedIndex,
              onSelectIndex = { inspectedIndex = it },
              modifier = Modifier
                .fillMaxWidth()
                .height(216.dp),
            )

            // Legend
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              VolLegendChip(color = market.bullish, label = "Up Day")
              VolLegendChip(color = market.bearish, label = "Down Day")
              VolLegendChip(color = VolumeAvgLineColor, label = "${selectedWindow}D Avg", isLine = true)
            }

            // 4-Stat Summary Grid
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              VolStatMiniChip("Today", Formatters.compactVolume(currentVolume), statusColor, Modifier.weight(1f))
              VolStatMiniChip("${selectedWindow}D Avg", Formatters.compactVolume(avgVolume), VolumeAvgLineColor, Modifier.weight(1f))
              VolStatMiniChip("Peak", Formatters.compactVolume(peakVol), market.bullish, Modifier.weight(1f))
              VolStatMiniChip("Low", Formatters.compactVolume(lowVol), market.textMuted, Modifier.weight(1f))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DailyVolumeBarsChart(
  bars: List<DailyVolumeBar>,
  avgVolume: Long,
  selectedIndex: Int?,
  onSelectIndex: (Int?) -> Unit,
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
  val avgBadgeStyle = TextStyle(
    fontFamily = MonoFontFamily,
    fontSize = 8.5.sp,
    fontWeight = FontWeight.Bold,
    color = Color(0xFF1A1200),
    fontFeatureSettings = "tnum",
  )
  val gridColor = market.subtleBorder
  val highlightStroke = MaterialTheme.colorScheme.onSurface
  val dateFmt = remember { SimpleDateFormat("MMM d", Locale.US) }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, market.subtleBorder),
    modifier = modifier,
  ) {
    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 6.dp, end = 6.dp, top = 10.dp, bottom = 6.dp)
        .pointerInput(bars.size) {
          detectTapGestures { offset ->
            val rightAxisW = 50.dp.toPx()
            val plotW = (size.width - rightAxisW).coerceAtLeast(40f)
            if (bars.isNotEmpty() && offset.x in 0f..plotW) {
              val idx = ((offset.x / plotW) * bars.size).toInt().coerceIn(0, bars.lastIndex)
              onSelectIndex(if (selectedIndex == idx) null else idx)
            }
          }
        }
        .pointerInput(bars.size) {
          detectHorizontalDragGestures { change, _ ->
            change.consume()
            val rightAxisW = 50.dp.toPx()
            val plotW = (size.width - rightAxisW).coerceAtLeast(40f)
            if (bars.isNotEmpty()) {
              val idx = ((change.position.x / plotW) * bars.size).toInt().coerceIn(0, bars.lastIndex)
              onSelectIndex(idx)
            }
          }
        },
    ) {
      if (bars.isEmpty()) return@Canvas
      val rightAxisW = 50.dp.toPx()
      val bottomAxisH = 16.dp.toPx()
      val topPad = 6.dp.toPx()
      val plotW = (size.width - rightAxisW).coerceAtLeast(40f)
      val plotH = (size.height - topPad - bottomAxisH).coerceAtLeast(40f)
      val maxVol = maxOf(bars.maxOf { it.volume }, avgVolume).toDouble().coerceAtLeast(1.0) * 1.12

      fun mapY(v: Double): Float {
        val frac = (v / maxVol).toFloat().coerceIn(0f, 1f)
        return topPad + (1f - frac) * plotH
      }

      // Grid lines: max, mid, 0
      listOf(maxVol, maxVol / 2.0, 0.0).forEach { v ->
        val y = mapY(v)
        drawLine(
          color = gridColor.copy(alpha = 0.55f),
          start = Offset(0f, y),
          end = Offset(plotW, y),
          strokeWidth = 0.75.dp.toPx(),
        )
        val lbl = textMeasurer.measure(Formatters.compactVolume(v.toLong()), axisStyle)
        drawText(
          lbl,
          topLeft = Offset(
            plotW + 5.dp.toPx(),
            (y - lbl.size.height / 2f).coerceIn(0f, size.height - bottomAxisH - lbl.size.height),
          ),
        )
      }

      // Draw daily volume bars
      val slotW = plotW / bars.size.toFloat()
      val barW = (slotW * 0.68f).coerceIn(2.dp.toPx(), 18.dp.toPx())
      val corner = CornerRadius(2.dp.toPx())
      val baseY = topPad + plotH

      bars.forEachIndexed { idx, bar ->
        val cx = idx * slotW + slotW / 2f
        val left = cx - barW / 2f
        val top = mapY(bar.volume.toDouble())
        val h = (baseY - top).coerceAtLeast(2.dp.toPx())
        val isToday = idx == bars.lastIndex
        val isSelected = selectedIndex == idx
        val baseColor = if (bar.isUpDay) market.bullish else market.bearish
        val fillColor = when {
          isToday || isSelected -> baseColor
          else -> baseColor.copy(alpha = 0.68f)
        }

        drawRoundRect(
          color = fillColor,
          topLeft = Offset(left, top),
          size = Size(barW, h),
          cornerRadius = corner,
        )

        if (isToday || isSelected) {
          drawRoundRect(
            color = highlightStroke.copy(alpha = if (isSelected) 0.95f else 0.7f),
            topLeft = Offset(left, top),
            size = Size(barW, h),
            cornerRadius = corner,
            style = Stroke(width = if (isSelected) 1.6.dp.toPx() else 1.2.dp.toPx()),
          )
        }
      }

      // Horizontal Average Daily Volume dashed reference line drawn over bars
      val avgY = mapY(avgVolume.toDouble())
      val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
      drawLine(
        color = VolumeAvgLineColor,
        start = Offset(0f, avgY),
        end = Offset(plotW, avgY),
        strokeWidth = 2.dp.toPx(),
        pathEffect = dash,
      )

      // Inline AVG badge on right axis
      val avgLbl = textMeasurer.measure(Formatters.compactVolume(avgVolume), avgBadgeStyle)
      val badgeW = avgLbl.size.width + 8.dp.toPx()
      val badgeH = avgLbl.size.height + 4.dp.toPx()
      val badgeY = (avgY - badgeH / 2f).coerceIn(0f, size.height - bottomAxisH - badgeH)
      drawRoundRect(
        color = VolumeAvgLineColor,
        topLeft = Offset(plotW + 3.dp.toPx(), badgeY),
        size = Size(badgeW.coerceAtMost(rightAxisW - 2.dp.toPx()), badgeH),
        cornerRadius = CornerRadius(4.dp.toPx()),
      )
      drawText(
        avgLbl,
        topLeft = Offset(plotW + 7.dp.toPx(), badgeY + 2.dp.toPx()),
      )

      // Bottom Date labels: Start, Mid, Today
      val firstLbl = textMeasurer.measure(dateFmt.format(Date(bars.first().timestampSec * 1000L)), axisStyle)
      drawText(firstLbl, topLeft = Offset(0f, size.height - firstLbl.size.height))
      if (bars.size >= 4) {
        val midLbl = textMeasurer.measure(dateFmt.format(Date(bars[bars.size / 2].timestampSec * 1000L)), axisStyle)
        drawText(
          midLbl,
          topLeft = Offset(
            (plotW / 2f - midLbl.size.width / 2f).coerceAtLeast(firstLbl.size.width + 6f),
            size.height - midLbl.size.height,
          ),
        )
      }
      val endLbl = textMeasurer.measure("Today", axisStyle)
      drawText(endLbl, topLeft = Offset((plotW - endLbl.size.width).coerceAtLeast(0f), size.height - endLbl.size.height))
    }
  }
}

@Composable
private fun VolLegendChip(color: Color, label: String, isLine: Boolean = false) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    if (isLine) {
      Box(
        modifier = Modifier
          .size(width = 12.dp, height = 2.5.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(color),
      )
    } else {
      Box(
        modifier = Modifier
          .size(8.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(color),
      )
    }
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(
        color = color,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
      ),
    )
  }
}

@Composable
private fun VolStatMiniChip(
  label: String,
  value: String,
  accent: Color,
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
        .padding(horizontal = 6.dp, vertical = 7.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(
          color = market.textMuted,
          fontSize = 9.5.sp,
        ),
        maxLines = 1,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.labelMedium.copy(
          fontFamily = MonoFontFamily,
          fontWeight = FontWeight.Bold,
          color = accent,
          fontSize = 11.sp,
          fontFeatureSettings = "tnum",
        ),
        maxLines = 1,
      )
    }
  }
}
