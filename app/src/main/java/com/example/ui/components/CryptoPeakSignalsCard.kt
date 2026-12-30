package com.example.ui.components

import androidx.compose.animation.animateContentSize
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
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BullMarketPeakState
import com.example.model.PeakSignalItem
import com.example.ui.theme.MarketTheme
import com.example.ui.theme.MonoFontFamily
import com.example.util.Formatters

private val PeakCoolGreen = Color(0xFF22C55E)
private val PeakWarmAmber = Color(0xFFEAB308)
private val PeakHotOrange = Color(0xFFF97316)
private val PeakAlertRed = Color(0xFFEF4444)

private const val DEFAULT_VISIBLE_SIGNALS = 6

@Composable
fun BullMarketPeakSignalsCard(
  state: BullMarketPeakState,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  var expanded by rememberSaveable { mutableStateOf(false) }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, market.subtleBorder),
    modifier = modifier
      .fillMaxWidth()
      .animateContentSize(animationSpec = tween(220))
      .testTag("bull_market_peak_card"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 14.dp),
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
            text = stringResource(R.string.bull_peak_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )
          Text(
            text = stringResource(R.string.bull_peak_subtitle),
            style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
          )
        }
        IconButton(
          onClick = onRefresh,
          enabled = !state.isLoading,
          modifier = Modifier.testTag("bull_peak_refresh_button"),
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
              contentDescription = stringResource(R.string.cd_refresh_bull_peak),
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
                text = "Analyzing 5-year BTC cycle-top indicators…",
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
            Button(
              onClick = onRefresh,
              modifier = Modifier.testTag("bull_peak_retry_button"),
            ) {
              Text(text = stringResource(R.string.error_retry))
            }
          }
        }

        state.hasData -> {
          val triggered = state.triggeredCount
          val total = state.evaluatedCount.coerceAtLeast(1)
          val ratio = triggered.toFloat() / total.toFloat()
          val heatPct = state.averageHeatPct
          val statusInfo = when {
            ratio >= 0.60f || triggered >= 7 -> "PEAK WARNING" to PeakAlertRed
            ratio >= 0.35f || triggered >= 4 -> "ELEVATED RISK" to PeakHotOrange
            heatPct >= 55 || triggered >= 2 -> "HEATING UP" to PeakWarmAmber
            else -> "COOL / HOLD" to PeakCoolGreen
          }
          val statusLabel = statusInfo.first
          val statusColor = statusInfo.second

          val animatedHeat by animateFloatAsState(
            targetValue = (heatPct / 100f).coerceIn(0f, 1f),
            animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            label = "bull_peak_heat",
          )

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            // Top Summary Row: Triggered Count + Risk Pill + Avg Heat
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
                  text = "$triggered/$total",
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
                    text = "Peak signals triggered",
                    style = MaterialTheme.typography.labelSmall.copy(
                      color = market.textMuted,
                      fontSize = 10.sp,
                    ),
                  )
                }
              }

              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = "Cycle Heat",
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = market.textMuted,
                    fontSize = 10.sp,
                  ),
                )
                Text(
                  text = "$heatPct%",
                  style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = peakProgressColor(heatPct / 100f),
                    fontFeatureSettings = "tnum",
                  ),
                )
              }
            }

            // Spectrum Heat Bar
            val markerOutline = MaterialTheme.colorScheme.onSurface
            val markerFill = MaterialTheme.colorScheme.surface
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Canvas(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(20.dp),
              ) {
                val trackH = 9.dp.toPx()
                val cy = size.height / 2f
                val trackTop = cy - trackH / 2f
                drawRoundRect(
                  brush = Brush.horizontalGradient(
                    colors = listOf(PeakCoolGreen, PeakWarmAmber, PeakHotOrange, PeakAlertRed),
                  ),
                  topLeft = Offset(0f, trackTop),
                  size = Size(size.width, trackH),
                  cornerRadius = CornerRadius(trackH / 2f),
                )
                val mx = (size.width * animatedHeat).coerceIn(8.dp.toPx(), size.width - 8.dp.toPx())
                drawCircle(
                  color = markerOutline,
                  radius = 8.dp.toPx(),
                  center = Offset(mx, cy),
                )
                drawCircle(
                  color = markerFill,
                  radius = 4.8.dp.toPx(),
                  center = Offset(mx, cy),
                )
                drawCircle(
                  color = peakProgressColor(heatPct / 100f),
                  radius = 2.8.dp.toPx(),
                  center = Offset(mx, cy),
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text("0% Cool", style = MaterialTheme.typography.labelSmall.copy(color = PeakCoolGreen, fontSize = 10.sp))
                Text("50% Warm", style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted, fontSize = 10.sp))
                Text("100% Peak", style = MaterialTheme.typography.labelSmall.copy(color = PeakAlertRed, fontSize = 10.sp))
              }
            }

            // Pi Cycle Reference Mini-Strip when available
            if (state.btcSpotPrice != null && state.sma111 != null && state.sma350x2 != null) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                MiniReferenceChip(
                  label = "BTC Spot",
                  value = Formatters.price(state.btcSpotPrice),
                  accent = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.weight(1f),
                )
                MiniReferenceChip(
                  label = "111d MA",
                  value = Formatters.price(state.sma111),
                  accent = PeakWarmAmber,
                  modifier = Modifier.weight(1f),
                )
                MiniReferenceChip(
                  label = "350d MA×2",
                  value = Formatters.price(state.sma350x2),
                  accent = PeakAlertRed,
                  modifier = Modifier.weight(1f),
                )
              }
            }

            // Checklist Table Container
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, market.subtleBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              val visibleSignals = if (expanded) state.signals else state.signals.take(DEFAULT_VISIBLE_SIGNALS)
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(vertical = 4.dp),
              ) {
                visibleSignals.forEachIndexed { idx, item ->
                  PeakSignalChecklistRow(item = item)
                  if (idx < visibleSignals.lastIndex) {
                    HorizontalDivider(
                      color = market.subtleBorder.copy(alpha = 0.65f),
                      thickness = 0.75.dp,
                      modifier = Modifier.padding(horizontal = 12.dp),
                    )
                  }
                }
              }
            }

            if (state.signals.size > DEFAULT_VISIBLE_SIGNALS) {
              Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
              ) {
                TextButton(
                  onClick = { expanded = !expanded },
                  modifier = Modifier
                    .height(48.dp)
                    .testTag("bull_peak_expand_button"),
                ) {
                  Text(
                    text = if (expanded) "Show fewer indicators" else "Show all ${state.signals.size} indicators",
                    style = MaterialTheme.typography.labelLarge.copy(
                      color = MaterialTheme.colorScheme.secondary,
                      fontWeight = FontWeight.Bold,
                    ),
                  )
                  Spacer(modifier = Modifier.size(4.dp))
                  Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }

            Text(
              text = "Historical cycle-top thresholds are informational analytics only and do not guarantee future market peaks.",
              style = MaterialTheme.typography.labelSmall.copy(
                color = market.textMuted,
                fontSize = 9.5.sp,
                lineHeight = 13.sp,
              ),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MiniReferenceChip(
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
        .padding(horizontal = 8.dp, vertical = 7.dp),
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
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun PeakSignalChecklistRow(item: PeakSignalItem) {
  val market = MarketTheme.colors
  val barColor = if (!item.isAvailable) market.textMuted else peakProgressColor(item.progress)
  val badgeText = when {
    !item.isAvailable -> "--"
    item.isTriggered -> "HIT"
    else -> "NO"
  }
  val badgeColor = when {
    !item.isAvailable -> market.textMuted
    item.isTriggered -> PeakAlertRed
    else -> PeakCoolGreen
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp, vertical = 9.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(
        modifier = Modifier
          .weight(1f)
          .padding(end = 8.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
      ) {
        Text(
          text = item.name,
          style = MaterialTheme.typography.bodySmall.copy(
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          ),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = item.formulaHint,
          style = MaterialTheme.typography.labelSmall.copy(
            color = market.textMuted,
            fontSize = 9.5.sp,
          ),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = item.currentDisplay,
            style = MaterialTheme.typography.labelMedium.copy(
              fontFamily = MonoFontFamily,
              fontWeight = FontWeight.Bold,
              color = if (item.isTriggered) PeakAlertRed else MaterialTheme.colorScheme.onSurface,
              fontFeatureSettings = "tnum",
            ),
            maxLines = 1,
          )
          Text(
            text = "Peak ${item.targetDisplay}",
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = MonoFontFamily,
              color = market.textMuted,
              fontSize = 9.sp,
              fontFeatureSettings = "tnum",
            ),
            maxLines = 1,
          )
        }

        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(badgeColor.copy(alpha = 0.16f))
            .padding(horizontal = 7.dp, vertical = 3.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = badgeText,
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = MonoFontFamily,
              fontWeight = FontWeight.ExtraBold,
              color = badgeColor,
              fontSize = 10.sp,
            ),
          )
        }
      }
    }

    // Slim progress track showing proximity to peak threshold
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(4.dp)
        .clip(RoundedCornerShape(2.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
      if (item.isAvailable && item.progress > 0f) {
        Box(
          modifier = Modifier
            .fillMaxWidth(item.progress.coerceIn(0.02f, 1f))
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(barColor),
        )
      }
    }
  }
}

private fun peakProgressColor(progress: Float): Color = when {
  progress >= 0.90f -> PeakAlertRed
  progress >= 0.70f -> PeakHotOrange
  progress >= 0.45f -> PeakWarmAmber
  else -> PeakCoolGreen
}
