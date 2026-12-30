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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.FearGreedEntry
import com.example.model.FearGreedState
import com.example.ui.theme.MarketTheme
import com.example.ui.theme.MonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val ExtremeFearColor = Color(0xFFEF4444)
private val FearColor = Color(0xFFF97316)
private val NeutralZoneColor = Color(0xFFEAB308)
private val GreedColor = Color(0xFF84CC16)
private val ExtremeGreedColor = Color(0xFF22C55E)

@Composable
fun CryptoFearGreedCard(
  state: FearGreedState,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
) {
  FearGreedGaugeCard(
    title = stringResource(R.string.fear_greed_title),
    subtitle = stringResource(R.string.fear_greed_subtitle),
    loadingText = "Loading live Crypto Fear & Greed Index…",
    refreshContentDescription = stringResource(R.string.cd_refresh_fear_greed),
    prevLabel = "Yesterday",
    weekLabel = "7d Ago",
    monthLabel = null,
    cardTestTag = "crypto_fear_greed_card",
    refreshTestTag = "fear_greed_refresh_button",
    retryTestTag = "fear_greed_retry_button",
    state = state,
    onRefresh = onRefresh,
    modifier = modifier,
  )
}

@Composable
fun StockFearGreedCard(
  state: FearGreedState,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val subtitle = if (state.sourceName.isNotBlank()) {
    "Live US equity sentiment • ${state.sourceName}"
  } else {
    stringResource(R.string.stock_fear_greed_subtitle)
  }
  FearGreedGaugeCard(
    title = stringResource(R.string.stock_fear_greed_title),
    subtitle = subtitle,
    loadingText = "Loading live Stock Fear & Greed Index…",
    refreshContentDescription = stringResource(R.string.cd_refresh_stock_fear_greed),
    prevLabel = "Prev Close",
    weekLabel = "1W Ago",
    monthLabel = if (state.lastMonth != null) "1M Ago" else null,
    cardTestTag = "stock_fear_greed_card",
    refreshTestTag = "stock_fear_greed_refresh_button",
    retryTestTag = "stock_fear_greed_retry_button",
    state = state,
    onRefresh = onRefresh,
    modifier = modifier,
  )
}

@Composable
private fun FearGreedGaugeCard(
  title: String,
  subtitle: String,
  loadingText: String,
  refreshContentDescription: String,
  prevLabel: String,
  weekLabel: String,
  monthLabel: String?,
  cardTestTag: String,
  refreshTestTag: String,
  retryTestTag: String,
  state: FearGreedState,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  val current = state.current

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, market.subtleBorder),
    modifier = modifier
      .fillMaxWidth()
      .testTag(cardTestTag),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 10.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall.copy(
              color = market.textMuted,
              fontSize = 9.5.sp,
            ),
            maxLines = 1,
          )
        }
        IconButton(
          onClick = onRefresh,
          enabled = !state.isLoading,
          modifier = Modifier.testTag(refreshTestTag),
        ) {
          if (state.isLoading && current != null) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.secondary,
            )
          } else {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = refreshContentDescription,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      when {
        current == null && state.isLoading -> {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp, top = 10.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CircularProgressIndicator(
              color = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
              text = loadingText,
              style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
              maxLines = 1,
            )
          }
        }

        current == null && state.errorMessage != null -> {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp, top = 4.dp, bottom = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = market.bearish,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = state.errorMessage,
                style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
                maxLines = 2,
              )
            }
            Button(
              onClick = onRefresh,
              modifier = Modifier.testTag(retryTestTag),
            ) {
              Text(text = stringResource(R.string.error_retry))
            }
          }
        }

        current != null -> {
          val score = current.value.coerceIn(0, 100)
          val zoneColor = fearGreedColor(score)
          val animatedScore by animateFloatAsState(
            targetValue = score.toFloat(),
            animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            label = "${cardTestTag}_needle",
          )
          val needleColor = MaterialTheme.colorScheme.onSurface
          val trackGapColor = MaterialTheme.colorScheme.surface

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            // Left: Compact Semicircular Gauge + Score
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(width = 118.dp, height = 66.dp),
                contentAlignment = Alignment.BottomCenter,
              ) {
                Canvas(
                  modifier = Modifier
                    .size(width = 116.dp, height = 64.dp),
                ) {
                  val strokeW = 10.dp.toPx()
                  val pad = strokeW / 2f + 2.dp.toPx()
                  val radius = minOf(size.width / 2f - pad, size.height - pad - 4.dp.toPx())
                    .coerceAtLeast(24f)
                  val center = Offset(size.width / 2f, size.height - 4.dp.toPx())
                  val arcSize = Size(radius * 2f, radius * 2f)
                  val arcTopLeft = Offset(center.x - radius, center.y - radius)

                  val segments = listOf(
                    ExtremeFearColor to 44f,
                    FearColor to 34f,
                    NeutralZoneColor to 18f,
                    GreedColor to 36f,
                    ExtremeGreedColor to 44f,
                  )
                  var startAngle = 180f
                  val gap = 1.8f
                  segments.forEach { (color, sweep) ->
                    drawArc(
                      color = color,
                      startAngle = startAngle,
                      sweepAngle = sweep - gap,
                      useCenter = false,
                      topLeft = arcTopLeft,
                      size = arcSize,
                      style = Stroke(width = strokeW, cap = StrokeCap.Butt),
                    )
                    startAngle += sweep
                  }

                  val angleRad = ((180f + (animatedScore / 100f) * 180f) * PI / 180.0)
                  val needleLen = radius - strokeW * 0.48f
                  val tip = Offset(
                    x = center.x + (cos(angleRad) * needleLen).toFloat(),
                    y = center.y + (sin(angleRad) * needleLen).toFloat(),
                  )
                  drawLine(
                    color = needleColor,
                    start = center,
                    end = tip,
                    strokeWidth = 2.4.dp.toPx(),
                    cap = StrokeCap.Round,
                  )
                  drawCircle(
                    color = needleColor,
                    radius = 4.5.dp.toPx(),
                    center = center,
                  )
                  drawCircle(
                    color = trackGapColor,
                    radius = 2.dp.toPx(),
                    center = center,
                  )
                }

                Text(
                  text = score.toString(),
                  style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = zoneColor,
                    fontSize = 20.sp,
                    fontFeatureSettings = "tnum",
                  ),
                  modifier = Modifier.padding(bottom = 12.dp),
                )
              }

              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(5.dp))
                  .background(zoneColor.copy(alpha = 0.16f))
                  .padding(horizontal = 6.dp, vertical = 1.5.dp),
              ) {
                Text(
                  text = current.classification.uppercase(),
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = zoneColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.5.sp,
                  ),
                  maxLines = 1,
                )
              }
            }

            // Right: Compact History Grid (2x2 or 1x3)
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                SentimentHistoryChip(
                  label = "Now",
                  entry = current,
                  modifier = Modifier.weight(1f),
                )
                SentimentHistoryChip(
                  label = prevLabel,
                  entry = state.yesterday,
                  modifier = Modifier.weight(1f),
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                SentimentHistoryChip(
                  label = weekLabel,
                  entry = state.lastWeek,
                  modifier = Modifier.weight(1f),
                )
                if (monthLabel != null) {
                  SentimentHistoryChip(
                    label = monthLabel,
                    entry = state.lastMonth,
                    modifier = Modifier.weight(1f),
                  )
                } else {
                  Box(
                    modifier = Modifier
                      .weight(1f)
                      .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = "0 Fear • 100 Greed",
                      style = MaterialTheme.typography.labelSmall.copy(
                        color = market.textMuted,
                        fontSize = 8.5.sp,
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
}

@Composable
private fun SentimentHistoryChip(
  label: String,
  entry: FearGreedEntry?,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  val color = entry?.let { fearGreedColor(it.value) } ?: market.textMuted
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, market.subtleBorder),
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall.copy(
            color = market.textMuted,
            fontSize = 9.sp,
          ),
          maxLines = 1,
        )
        Text(
          text = entry?.classification ?: "N/A",
          style = MaterialTheme.typography.labelSmall.copy(
            color = color.copy(alpha = 0.85f),
            fontSize = 8.sp,
            fontWeight = FontWeight.Medium,
          ),
          maxLines = 1,
        )
      }
      Text(
        text = entry?.value?.toString() ?: "--",
        style = MaterialTheme.typography.titleSmall.copy(
          fontFamily = MonoFontFamily,
          fontWeight = FontWeight.Bold,
          color = color,
          fontSize = 14.sp,
          fontFeatureSettings = "tnum",
        ),
        maxLines = 1,
      )
    }
  }
}

private fun fearGreedColor(value: Int): Color = when {
  value <= 24 -> ExtremeFearColor
  value <= 44 -> FearColor
  value <= 54 -> NeutralZoneColor
  value <= 74 -> GreedColor
  else -> ExtremeGreedColor
}
