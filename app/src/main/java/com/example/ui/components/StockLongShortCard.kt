package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.StockLongShortState
import com.example.model.TickerSnapshot
import com.example.ui.theme.MarketTheme
import com.example.ui.theme.MonoFontFamily
import com.example.util.Formatters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

private val LongBiasGreen = Color(0xFF10B981)
private val ShortBiasRed = Color(0xFFEF4444)
private val NeutralBiasAmber = Color(0xFFF59E0B)

private fun formatSettlementDate(epochSec: Long): String {
  val fmt = SimpleDateFormat("MMM d, yyyy", Locale.US).apply {
    timeZone = TimeZone.getTimeZone("UTC")
  }
  return fmt.format(Date(epochSec * 1000L))
}

@Composable
fun StockLongShortCard(
  snapshot: TickerSnapshot,
  state: StockLongShortState,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  var flowMode by rememberSaveable { mutableIntStateOf(0) } // 0 = Open Interest, 1 = Volume

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, market.subtleBorder),
    modifier = modifier
      .fillMaxWidth()
      .testTag("stock_long_short_card"),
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
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Outlined.Balance,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(19.dp),
          )
          Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
              text = "${snapshot.watched.displayTicker} ${stringResource(R.string.stock_long_short_title)}",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = buildString {
                append("Live market positioning")
                if (state.hasShareShortData && state.hasOptionsOi) append(" • Short interest & options flow")
                else if (state.hasShareShortData) append(" • FINRA short interest")
                else if (state.hasOptionsOi || state.hasOptionsVolume) append(" • Options Call vs Put bias")
                else append(" • Yahoo Finance")
              },
              style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        IconButton(
          onClick = onRefresh,
          enabled = !state.isLoading,
          modifier = Modifier.testTag("long_short_refresh_button"),
        ) {
          if (state.isLoading && state.hasAnyData) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.secondary,
            )
          } else {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = stringResource(R.string.cd_refresh_long_short),
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }

      when {
        !state.hasAnyData && state.isLoading -> {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp, top = 20.dp, bottom = 20.dp),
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
                text = "Loading Long vs Short positioning for ${snapshot.watched.displayTicker}…",
                style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
              )
            }
          }
        }

        !state.hasAnyData && state.errorMessage != null -> {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp, top = 8.dp, bottom = 6.dp),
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
              modifier = Modifier.testTag("long_short_retry_button"),
            ) {
              Text(text = stringResource(R.string.error_retry))
            }
          }
        }

        state.hasLoaded && !state.hasAnyData -> {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(MaterialTheme.colorScheme.surfaceContainerLow)
              .padding(horizontal = 14.dp, vertical = 14.dp),
          ) {
            Text(
              text = "No short interest or options positioning data reported for ${snapshot.watched.displayTicker}.",
              style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
            )
          }
        }

        else -> {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            // Section 1: Options Directional Positioning (Long Calls vs Short/Hedge Puts)
            if (state.hasOptionsOi || state.hasOptionsVolume) {
              val useOi = flowMode == 0 && state.hasOptionsOi || (flowMode == 1 && !state.hasOptionsVolume)
              val longVal = if (useOi) state.callOpenInterest else state.callVolume
              val shortVal = if (useOi) state.putOpenInterest else state.putVolume
              val longPct = if (useOi) state.callOiSharePct else state.callVolSharePct
              val shortPct = if (useOi) state.putOiSharePct else state.putVolSharePct
              val pcr = if (longVal > 0L) shortVal.toDouble() / longVal.toDouble() else null

              val (biasLabel, biasColor) = when {
                pcr == null -> "N/A" to market.textMuted
                pcr < 0.70 -> "LONG BIAS" to LongBiasGreen
                pcr <= 1.00 -> "BALANCED" to NeutralBiasAmber
                else -> "SHORT / HEDGED" to ShortBiasRed
              }

              val animatedLongFrac by animateFloatAsState(
                targetValue = (longPct / 100.0).toFloat().coerceIn(0.05f, 0.95f),
                animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
                label = "ls_opt_bar",
              )

              // Toggle pill (only show when both OI and Volume exist)
              if (state.hasOptionsOi && state.hasOptionsVolume) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(3.dp),
                  horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                  listOf("Open Interest" to "ls_mode_oi", "Volume Flow" to "ls_mode_vol").forEachIndexed { idx, (label, tag) ->
                    val selected = flowMode == idx
                    Box(
                      modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                        .clickable { flowMode = idx }
                        .testTag(tag),
                      contentAlignment = Alignment.Center,
                    ) {
                      Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                          color = if (selected) MaterialTheme.colorScheme.secondary else market.textMuted,
                          fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        ),
                      )
                    }
                  }
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = buildString {
                    append(if (useOi) "CALLS vs PUTS OI" else "CALLS vs PUTS VOLUME")
                    state.optionsExpirySec?.let { append(" • ${Formatters.optionExpiry(it)}") }
                  },
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = market.textMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                  ),
                )
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(biasColor.copy(alpha = 0.15f))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                  Text(
                    text = "$biasLabel${pcr?.let { " • PCR ${String.format(Locale.US, "%.2f", it)}" } ?: ""}",
                    style = MaterialTheme.typography.labelSmall.copy(
                      color = biasColor,
                      fontSize = 9.sp,
                      fontFamily = MonoFontFamily,
                      fontWeight = FontWeight.Bold,
                    ),
                  )
                }
              }

              // Opposing Split Bar
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(14.dp)
                  .clip(RoundedCornerShape(7.dp)),
              ) {
                Box(
                  modifier = Modifier
                    .weight(animatedLongFrac)
                    .height(14.dp)
                    .background(LongBiasGreen),
                )
                Box(
                  modifier = Modifier
                    .weight(1f - animatedLongFrac)
                    .height(14.dp)
                    .background(ShortBiasRed),
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                  Text(
                    text = "LONG (CALLS) ${String.format(Locale.US, "%.1f", longPct)}%",
                    style = MaterialTheme.typography.labelSmall.copy(
                      color = LongBiasGreen,
                      fontFamily = MonoFontFamily,
                      fontWeight = FontWeight.Bold,
                      fontSize = 10.sp,
                    ),
                  )
                  Text(
                    text = "${Formatters.compactVolume(longVal)} contracts",
                    style = MaterialTheme.typography.labelSmall.copy(
                      color = market.textMuted,
                      fontSize = 10.sp,
                    ),
                  )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                  Text(
                    text = "SHORT/HEDGE (PUTS) ${String.format(Locale.US, "%.1f", shortPct)}%",
                    style = MaterialTheme.typography.labelSmall.copy(
                      color = ShortBiasRed,
                      fontFamily = MonoFontFamily,
                      fontWeight = FontWeight.Bold,
                      fontSize = 10.sp,
                    ),
                  )
                  Text(
                    text = "${Formatters.compactVolume(shortVal)} contracts",
                    style = MaterialTheme.typography.labelSmall.copy(
                      color = market.textMuted,
                      fontSize = 10.sp,
                    ),
                  )
                }
              }
            }

            // Section 2: Equity Share Short Interest & Ownership
            if (state.hasShareShortData) {
              if (state.hasOptionsOi || state.hasOptionsVolume) {
                HorizontalDivider(color = market.subtleBorder)
              }

              val shortPct = state.shortFloatPctSafe ?: 0.0
              val longFloatPct = (100.0 - shortPct).coerceIn(0.0, 100.0)
              val animatedFloatShort = animateFloatAsState(
                targetValue = (shortPct / 100.0).toFloat().coerceIn(0.015f, 0.95f),
                animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
                label = "ls_short_float",
              ).value

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "EQUITY FLOAT: LONG vs SHORT",
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = market.textMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                  ),
                )
                state.dateShortInterestSec?.let { dateSec ->
                  Text(
                    text = "As of ${formatSettlementDate(dateSec)}",
                    style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted, fontSize = 9.sp),
                  )
                }
              }

              // Float ratio bar (green unshorted vs red short interest)
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(10.dp)
                  .clip(RoundedCornerShape(5.dp)),
              ) {
                Box(
                  modifier = Modifier
                    .weight((1f - animatedFloatShort).coerceAtLeast(0.05f))
                    .height(10.dp)
                    .background(LongBiasGreen.copy(alpha = 0.88f)),
                )
                Box(
                  modifier = Modifier
                    .weight(animatedFloatShort)
                    .height(10.dp)
                    .background(ShortBiasRed),
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "Unshorted Float ${String.format(Locale.US, "%.2f", longFloatPct)}%",
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = LongBiasGreen,
                    fontFamily = MonoFontFamily,
                    fontSize = 10.sp,
                  ),
                )
                Text(
                  text = "Short Interest ${String.format(Locale.US, "%.2f", shortPct)}%",
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = ShortBiasRed,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                  ),
                )
              }

              // 4 KPI pills
              val mom = state.shortChangeMoMPct
              val momColor = when {
                mom == null -> market.textMuted
                mom > 0.0 -> ShortBiasRed
                mom < 0.0 -> LongBiasGreen
                else -> market.textMuted
              }
              val momText = mom?.let {
                val sign = if (it > 0.0) "+" else "-"
                "$sign${String.format(Locale.US, "%.1f", abs(it))}%"
              } ?: "--"

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                LsMetricTile(
                  label = "SHARES SHORT",
                  value = state.sharesShort?.let { Formatters.compactVolume(it) } ?: "--",
                  accent = ShortBiasRed,
                  modifier = Modifier.weight(1f),
                )
                LsMetricTile(
                  label = "SHORT % FLT",
                  value = state.shortFloatPctSafe?.let { "${String.format(Locale.US, "%.2f", it)}%" } ?: "--",
                  accent = ShortBiasRed,
                  modifier = Modifier.weight(1f),
                )
                LsMetricTile(
                  label = "DAYS COVER",
                  value = state.shortRatioDaysToCover?.let { String.format(Locale.US, "%.2f", it) } ?: "--",
                  accent = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.weight(1f),
                )
                LsMetricTile(
                  label = "VS PRIOR MO",
                  value = momText,
                  accent = momColor,
                  modifier = Modifier.weight(1f),
                )
              }

              if (state.heldPercentInstitutions != null || state.heldPercentInsiders != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text(
                    text = "Institutions Long: ${state.heldPercentInstitutions?.let { "${String.format(Locale.US, "%.1f", it)}%" } ?: "--"}",
                    style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted, fontSize = 10.sp),
                  )
                  Text(
                    text = "Insiders: ${state.heldPercentInsiders?.let { "${String.format(Locale.US, "%.1f", it)}%" } ?: "--"}",
                    style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted, fontSize = 10.sp),
                  )
                }
              }
            } else if (state.hasOptionsOi || state.hasOptionsVolume) {
              Text(
                text = "Share short interest is not reported for ${snapshot.watched.displayTicker} (common for ETFs) — showing live front-expiry options Call/Put positioning.",
                style = MaterialTheme.typography.labelSmall.copy(
                  color = market.textMuted,
                  fontSize = 10.sp,
                  lineHeight = 14.sp,
                ),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun LsMetricTile(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .background(MaterialTheme.colorScheme.surfaceContainerLow)
      .padding(horizontal = 6.dp, vertical = 7.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(
        color = MarketTheme.colors.textMuted,
        fontSize = 8.sp,
        fontWeight = FontWeight.SemiBold,
      ),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.labelMedium.copy(
        color = accent,
        fontFamily = MonoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
      ),
      maxLines = 1,
    )
  }
}
