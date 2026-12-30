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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AssetPricePrediction
import com.example.model.PricePredictionState
import com.example.model.StockAiStance
import com.example.model.TickerSnapshot
import com.example.ui.theme.MarketTheme
import com.example.ui.theme.MonoFontFamily
import com.example.util.Formatters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val PredictorAmber = Color(0xFFF59E0B)
private val PredictorSlate = Color(0xFF94A3B8)

private fun todayLabel(): String =
  SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date())

private fun formatPredictTime(ts: Long): String =
  if (ts > 0L) SimpleDateFormat("h:mm a", Locale.US).format(Date(ts)) else ""

@Composable
fun PricePredictorCard(
  snapshot: TickerSnapshot,
  state: PricePredictionState,
  onPredictClick: () -> Unit,
  onCancelClick: () -> Unit,
  modifier: Modifier = Modifier,
  isCryptoMode: Boolean = false,
) {
  val market = MarketTheme.colors
  val activeDate = state.prediction?.predictionDateLabel ?: todayLabel()
  var selectedScenarioIdx by rememberSaveable(snapshot.watched.ticker) { mutableIntStateOf(1) }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)),
    modifier = modifier
      .fillMaxWidth()
      .testTag(if (isCryptoMode) "crypto_price_predictor_card" else "stock_price_predictor_card"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f),
        ) {
          Box(
            modifier = Modifier
              .size(34.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Outlined.AutoGraph,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(19.dp),
            )
          }
          Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = "${snapshot.watched.displayTicker} Price Predictor",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(5.dp))
                  .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f))
                  .padding(horizontal = 5.dp, vertical = 1.dp),
              ) {
                Text(
                  text = activeDate.uppercase(Locale.US),
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = MaterialTheme.colorScheme.secondary,
                    fontFamily = MonoFontFamily,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                  ),
                )
              }
            }
            Text(
              text = stringResource(R.string.ai_predict_subtitle),
              style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        if (state.hasPrediction && !state.isLoading) {
          IconButton(
            onClick = onPredictClick,
            modifier = Modifier.testTag("ai_predict_rerun_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = stringResource(R.string.cd_rerun_prediction),
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(end = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        when {
          state.isLoading -> {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(horizontal = 14.dp, vertical = 14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  strokeWidth = 2.5.dp,
                  color = MaterialTheme.colorScheme.secondary,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = "Modeling ${snapshot.watched.displayTicker} for $activeDate…",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                  )
                  Text(
                    text = if (isCryptoMode) {
                      "Calibrating 24h UTC range using volatility, momentum, BTC.D & liquidations"
                    } else {
                      "Calibrating today's close target using volatility, EMAs, VWAP & options flow"
                    },
                    style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
                  )
                }
              }
              LinearProgressIndicator(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(4.dp)
                  .clip(RoundedCornerShape(2.dp)),
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
              )
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(
                  onClick = onCancelClick,
                  modifier = Modifier
                    .height(48.dp)
                    .testTag("ai_predict_cancel_button"),
                ) {
                  Text(
                    text = stringResource(R.string.ai_scan_cancel),
                    style = MaterialTheme.typography.labelLarge.copy(color = market.textMuted),
                  )
                }
              }
            }
          }

          state.errorMessage != null && !state.hasPrediction -> {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(market.bearishContainer.copy(alpha = 0.45f))
                .padding(14.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = market.bearish,
                modifier = Modifier.size(22.dp),
              )
              Text(
                text = "Price prediction could not complete",
                style = MaterialTheme.typography.titleSmall.copy(color = market.bearish),
              )
              Text(
                text = state.errorMessage,
                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
              )
              Button(
                onClick = onPredictClick,
                modifier = Modifier
                  .height(48.dp)
                  .testTag("ai_predict_retry_button"),
              ) {
                Text(text = stringResource(R.string.error_retry))
              }
            }
          }

          state.hasPrediction -> {
            val prediction = state.prediction!!
            if (state.errorMessage != null) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(10.dp))
                  .background(market.bearishContainer.copy(alpha = 0.5f))
                  .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.ErrorOutline,
                  contentDescription = null,
                  tint = market.bearish,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = "Last update failed: ${state.errorMessage}",
                  style = MaterialTheme.typography.labelSmall.copy(color = market.bearish),
                  modifier = Modifier.weight(1f),
                )
              }
            }
            PredictionBody(
              prediction = prediction,
              liveSpotPrice = snapshot.lastPrice.takeIf { it > 0.0 } ?: prediction.spotPriceAtScan,
              modelUsed = state.modelUsed,
              generatedAtMs = state.generatedAtMs,
              selectedScenarioIdx = selectedScenarioIdx,
              onSelectScenario = { selectedScenarioIdx = it },
              isCryptoMode = isCryptoMode,
            )
          }

          else -> {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = if (isCryptoMode) {
                  "Estimate ${snapshot.watched.displayTicker}'s end-of-day (24h UTC) target price, expected range band, and Bear / Base / Bull scenarios for $activeDate from live market data."
                } else {
                  "Estimate ${snapshot.watched.displayTicker}'s closing price target, expected intraday range, and Bear / Base / Bull scenarios for $activeDate from live market data."
                },
                style = MaterialTheme.typography.bodySmall.copy(
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  lineHeight = 18.sp,
                ),
              )
              Button(
                onClick = onPredictClick,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.secondary,
                  contentColor = MaterialTheme.colorScheme.onSecondary,
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("ai_predict_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.AutoGraph,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                  text = stringResource(R.string.ai_predict_action),
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
              }
            }
          }
        }

        Text(
          text = stringResource(R.string.ai_predict_disclaimer),
          style = MaterialTheme.typography.labelSmall.copy(
            color = market.textMuted,
            fontSize = 9.sp,
            lineHeight = 13.sp,
          ),
        )
      }
    }
  }
}

@Composable
private fun PredictionBody(
  prediction: AssetPricePrediction,
  liveSpotPrice: Double,
  modelUsed: String,
  generatedAtMs: Long,
  selectedScenarioIdx: Int,
  onSelectScenario: (Int) -> Unit,
  isCryptoMode: Boolean,
) {
  val market = MarketTheme.colors
  val isUp = prediction.predictedChangePct >= 0.0
  val moveColor = when {
    prediction.directionBias == StockAiStance.BULLISH || prediction.predictedChangePct > 0.15 -> market.bullish
    prediction.directionBias == StockAiStance.BEARISH || prediction.predictedChangePct < -0.15 -> market.bearish
    prediction.directionBias == StockAiStance.CAUTIOUS -> PredictorAmber
    else -> PredictorSlate
  }
  val signedMove = "${if (isUp) "+" else ""}${String.format(Locale.US, "%.2f", prediction.predictedChangePct)}%"

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    // Hero Predicted Close Banner
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(moveColor.copy(alpha = 0.11f))
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = if (isCryptoMode) "PROJECTED 24H TARGET" else "PROJECTED CLOSE TARGET",
          style = MaterialTheme.typography.labelSmall.copy(
            color = market.textMuted,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
          ),
        )
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(moveColor.copy(alpha = 0.22f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
        ) {
          Text(
            text = "${prediction.directionBias.label} • ${prediction.confidenceScore}%",
            style = MaterialTheme.typography.labelSmall.copy(
              color = moveColor,
              fontFamily = MonoFontFamily,
              fontWeight = FontWeight.Bold,
              fontSize = 9.5.sp,
            ),
          )
        }
      }

      Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = Formatters.price(prediction.predictedClosePrice),
          style = MaterialTheme.typography.headlineMedium.copy(
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            fontFeatureSettings = "tnum",
          ),
        )
        Text(
          text = "$signedMove vs ${Formatters.price(prediction.spotPriceAtScan)}",
          style = MaterialTheme.typography.labelMedium.copy(
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            color = moveColor,
            fontFeatureSettings = "tnum",
          ),
          modifier = Modifier.padding(bottom = 4.dp),
        )
      }

      // Range Gauge (Low -> Spot / Predicted -> High)
      ProjectedRangeGauge(
        low = prediction.expectedRangeLow,
        high = prediction.expectedRangeHigh,
        spot = liveSpotPrice,
        predicted = prediction.predictedClosePrice,
        accentColor = moveColor,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Low ${Formatters.price(prediction.expectedRangeLow)}",
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = MonoFontFamily,
            color = market.bearish,
            fontSize = 10.sp,
          ),
        )
        Text(
          text = buildString {
            append(prediction.predictionDateLabel)
            val t = formatPredictTime(generatedAtMs)
            if (t.isNotEmpty()) append(" • $t")
          },
          style = MaterialTheme.typography.labelSmall.copy(
            color = market.textMuted,
            fontSize = 9.sp,
          ),
        )
        Text(
          text = "High ${Formatters.price(prediction.expectedRangeHigh)}",
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = MonoFontFamily,
            color = market.bullish,
            fontSize = 10.sp,
          ),
        )
      }
    }

    // Bear / Base / Bull Scenario Selector Tiles
    if (prediction.scenarios.isNotEmpty()) {
      val safeIdx = selectedScenarioIdx.coerceIn(0, prediction.scenarios.lastIndex)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        prediction.scenarios.forEachIndexed { idx, sc ->
          val scColor = when (sc.label) {
            "BULL" -> market.bullish
            "BEAR" -> market.bearish
            else -> MaterialTheme.colorScheme.secondary
          }
          val isSelected = idx == safeIdx
          Column(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(12.dp))
              .background(if (isSelected) scColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLow)
              .clickable { onSelectScenario(idx) }
              .padding(horizontal = 8.dp, vertical = 9.dp)
              .testTag("ai_scenario_${sc.label.lowercase(Locale.US)}"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = "${sc.label} • ${sc.probabilityPct}%",
              style = MaterialTheme.typography.labelSmall.copy(
                color = scColor,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
              ),
              maxLines = 1,
            )
            Text(
              text = Formatters.price(sc.targetPrice),
              style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 11.sp,
                fontFeatureSettings = "tnum",
              ),
              maxLines = 1,
            )
            Text(
              text = "${if (sc.movePercent >= 0) "+" else ""}${String.format(Locale.US, "%.2f", sc.movePercent)}%",
              style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = MonoFontFamily,
                color = scColor,
                fontSize = 9.5.sp,
                fontFeatureSettings = "tnum",
              ),
              maxLines = 1,
            )
          }
        }
      }

      val activeScenario = prediction.scenarios[safeIdx]
      if (activeScenario.rationale.isNotBlank()) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 11.dp, vertical = 8.dp),
        ) {
          Text(
            text = "${activeScenario.label}: ${activeScenario.rationale}",
            style = MaterialTheme.typography.bodySmall.copy(
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              lineHeight = 16.sp,
            ),
          )
        }
      }
    }

    if (prediction.summary.isNotBlank()) {
      Text(
        text = prediction.summary,
        style = MaterialTheme.typography.bodySmall.copy(
          color = MaterialTheme.colorScheme.onSurface,
          lineHeight = 18.sp,
        ),
      )
    }

    if (prediction.keyDrivers.isNotEmpty()) {
      HorizontalDivider(color = market.subtleBorder)
      Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
          text = "KEY DRIVERS",
          style = MaterialTheme.typography.labelSmall.copy(
            color = MaterialTheme.colorScheme.secondary,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
          ),
        )
        prediction.keyDrivers.forEach { driver ->
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Box(
              modifier = Modifier
                .padding(top = 6.dp)
                .size(5.dp)
                .clip(CircleShape)
                .background(moveColor),
            )
            Text(
              text = driver,
              style = MaterialTheme.typography.bodySmall.copy(
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 16.sp,
              ),
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }

    if (prediction.invalidationLevel.isNotBlank()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .background(MaterialTheme.colorScheme.surfaceContainerHigh)
          .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.Shield,
          contentDescription = null,
          tint = PredictorAmber,
          modifier = Modifier.size(15.dp),
        )
        Text(
          text = "Invalidation: ${prediction.invalidationLevel}",
          style = MaterialTheme.typography.labelSmall.copy(
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 10.sp,
          ),
        )
      }
    }

    if (modelUsed.isNotBlank()) {
      Text(
        text = "Model: $modelUsed",
        style = MaterialTheme.typography.labelSmall.copy(
          color = market.textMuted,
          fontSize = 9.sp,
        ),
      )
    }
  }
}

@Composable
private fun ProjectedRangeGauge(
  low: Double,
  high: Double,
  spot: Double,
  predicted: Double,
  accentColor: Color,
) {
  val market = MarketTheme.colors
  val span = (high - low).takeIf { it > 0.0 } ?: 1.0
  val targetSpotFrac = ((spot - low) / span).toFloat().coerceIn(0.02f, 0.98f)
  val targetPredFrac = ((predicted - low) / span).toFloat().coerceIn(0.02f, 0.98f)

  val spotFrac by animateFloatAsState(
    targetValue = targetSpotFrac,
    animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
    label = "pred_spot_pos",
  )
  val predFrac by animateFloatAsState(
    targetValue = targetPredFrac,
    animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing),
    label = "pred_target_pos",
  )

  val trackBg = MaterialTheme.colorScheme.surfaceContainerHighest
  val spotMarkerColor = MaterialTheme.colorScheme.onSurface

  Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(22.dp),
    ) {
      val cy = size.height / 2f
      val trackH = 6.dp.toPx()
      val r = CornerRadius(3.dp.toPx(), 3.dp.toPx())

      drawRoundRect(
        color = trackBg,
        topLeft = Offset(0f, cy - trackH / 2f),
        size = Size(size.width, trackH),
        cornerRadius = r,
      )

      val spotX = size.width * spotFrac
      val predX = size.width * predFrac
      val segLeft = minOf(spotX, predX)
      val segWidth = kotlin.math.abs(predX - spotX).coerceAtLeast(3.dp.toPx())
      drawRoundRect(
        brush = Brush.horizontalGradient(
          colors = listOf(market.bearish.copy(alpha = 0.7f), accentColor, market.bullish.copy(alpha = 0.85f)),
          startX = segLeft,
          endX = segLeft + segWidth,
        ),
        topLeft = Offset(segLeft, cy - trackH / 2f),
        size = Size(segWidth, trackH),
        cornerRadius = r,
      )

      // Spot vertical tick
      drawLine(
        color = spotMarkerColor,
        start = Offset(spotX, cy - 8.dp.toPx()),
        end = Offset(spotX, cy + 8.dp.toPx()),
        strokeWidth = 2.dp.toPx(),
      )

      // Predicted target dot
      drawCircle(
        color = accentColor,
        radius = 6.dp.toPx(),
        center = Offset(predX, cy),
      )
      drawCircle(
        color = Color.White,
        radius = 2.2.dp.toPx(),
        center = Offset(predX, cy),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = "| Spot ${Formatters.price(spot)}",
        style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted, fontSize = 8.5.sp),
      )
      Text(
        text = "● Predicted ${Formatters.price(predicted)}",
        style = MaterialTheme.typography.labelSmall.copy(color = accentColor, fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
      )
    }
  }
}
