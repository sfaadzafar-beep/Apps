package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.RemoveRedEye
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.StockAiInsight
import com.example.model.StockAiScanState
import com.example.model.StockAiStance
import com.example.model.TickerSnapshot
import com.example.ui.theme.MarketTheme
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val StanceNeutralSlate = Color(0xFF94A3B8)
private val StanceCautiousAmber = Color(0xFFF59E0B)

private fun formatScanTime(timestampMs: Long): String {
  if (timestampMs <= 0L) return ""
  return SimpleDateFormat("h:mm a", Locale.US).format(Date(timestampMs))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StockAiInsightCard(
  snapshot: TickerSnapshot,
  state: StockAiScanState,
  onScanClick: () -> Unit,
  onCancelClick: () -> Unit,
  modifier: Modifier = Modifier,
  isCryptoMode: Boolean = false,
) {
  val market = MarketTheme.colors
  var activeSection by rememberSaveable(snapshot.watched.ticker) { mutableIntStateOf(0) }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)),
    modifier = modifier
      .fillMaxWidth()
      .testTag("stock_ai_insight_card"),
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
              imageVector = Icons.Outlined.AutoAwesome,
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
                text = "${snapshot.watched.displayTicker} AI Insights",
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
                  text = "GEMINI",
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = MaterialTheme.colorScheme.secondary,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                  ),
                )
              }
            }
            Text(
              text = stringResource(R.string.ai_scan_subtitle),
              style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        if (state.hasInsight && !state.isLoading) {
          IconButton(
            onClick = onScanClick,
            modifier = Modifier.testTag("ai_rescan_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = stringResource(R.string.cd_rescan_ai),
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }

      // Main Body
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
                .padding(horizontal = 14.dp, vertical = 16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  strokeWidth = 2.5.dp,
                  color = MaterialTheme.colorScheme.secondary,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = "Scanning ${snapshot.watched.displayTicker} with Google Gemini…",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                  )
                  Text(
                    text = if (isCryptoMode) {
                      "Analyzing trend signals, EMAs, VWAP, RSI, liquidations, BTC.D & crypto sentiment"
                    } else {
                      "Analyzing trend signals, EMAs, VWAP, RSI, volume, short interest & options flow"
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
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
              ) {
                TextButton(
                  onClick = onCancelClick,
                  modifier = Modifier
                    .height(48.dp)
                    .testTag("ai_scan_cancel_button"),
                ) {
                  Text(
                    text = stringResource(R.string.ai_scan_cancel),
                    style = MaterialTheme.typography.labelLarge.copy(color = market.textMuted),
                  )
                }
              }
            }
          }

          state.errorMessage != null && !state.hasInsight -> {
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
                modifier = Modifier.size(24.dp),
              )
              Text(
                text = "Gemini scan could not complete",
                style = MaterialTheme.typography.titleSmall.copy(color = market.bearish),
              )
              Text(
                text = state.errorMessage,
                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
              )
              Button(
                onClick = onScanClick,
                modifier = Modifier
                  .height(48.dp)
                  .testTag("ai_scan_retry_button"),
              ) {
                Text(text = stringResource(R.string.error_retry))
              }
            }
          }

          state.hasInsight -> {
            val insight = state.insight!!
            if (state.errorMessage != null) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(10.dp))
                  .background(market.bearishContainer.copy(alpha = 0.5f))
                  .padding(horizontal = 10.dp, vertical = 8.dp),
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
                  text = "Last re-scan failed: ${state.errorMessage}",
                  style = MaterialTheme.typography.labelSmall.copy(color = market.bearish),
                  modifier = Modifier.weight(1f),
                )
              }
            }

            AiInsightBody(
              insight = insight,
              modelUsed = state.modelUsed,
              generatedAtMs = state.generatedAtMs,
              activeSection = activeSection,
              onSectionChange = { activeSection = it },
              isCryptoMode = isCryptoMode,
            )
          }

          else -> {
            // Idle prompt card
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Text(
                text = if (isCryptoMode) {
                  "Get an instant structured breakdown of ${snapshot.watched.displayTicker} combining live price action, technical indicators, liquidations, BTC dominance, altcoin season, and crypto sentiment."
                } else {
                  "Get an instant structured breakdown of ${snapshot.watched.displayTicker} combining live price action, technical indicators, volume, short interest, options flow, and market sentiment."
                },
                style = MaterialTheme.typography.bodySmall.copy(
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  lineHeight = 18.sp,
                ),
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                val previewChips = if (isCryptoMode) {
                  listOf("EMA / VWAP / RSI", "MACD & Momentum", "Liquidations", "BTC.D & Alt Season", "Cycle Peak Heat")
                } else {
                  listOf("EMA / VWAP / RSI", "MACD & ORB", "Volume vs Avg", "Short Interest & OI", "Bull / Bear Thesis")
                }
                previewChips.forEach { chip ->
                  Box(
                    modifier = Modifier
                      .clip(RoundedCornerShape(8.dp))
                      .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                      .padding(horizontal = 8.dp, vertical = 4.dp),
                  ) {
                    Text(
                      text = chip,
                      style = MaterialTheme.typography.labelSmall.copy(
                        color = market.textMuted,
                        fontSize = 10.sp,
                      ),
                    )
                  }
                }
              }
              Button(
                onClick = onScanClick,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.secondary,
                  contentColor = MaterialTheme.colorScheme.onSecondary,
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("ai_scan_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.AutoAwesome,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                  text = stringResource(R.string.ai_scan_action),
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
              }
            }
          }
        }

        // Disclaimer
        Text(
          text = stringResource(R.string.ai_scan_disclaimer),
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
private fun AiInsightBody(
  insight: StockAiInsight,
  modelUsed: String,
  generatedAtMs: Long,
  activeSection: Int,
  onSectionChange: (Int) -> Unit,
  isCryptoMode: Boolean,
) {
  val market = MarketTheme.colors
  val stanceColor = when (insight.stance) {
    StockAiStance.BULLISH -> market.bullish
    StockAiStance.BEARISH -> market.bearish
    StockAiStance.CAUTIOUS -> StanceCautiousAmber
    StockAiStance.NEUTRAL -> StanceNeutralSlate
  }
  val animatedConfidence by animateFloatAsState(
    targetValue = (insight.confidenceScore / 100f).coerceIn(0.02f, 1f),
    animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
    label = "ai_confidence_bar",
  )

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    // Verdict & Confidence Banner
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(stanceColor.copy(alpha = 0.11f))
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(stanceColor.copy(alpha = 0.22f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
          Text(
            text = insight.stance.label,
            style = MaterialTheme.typography.labelSmall.copy(
              color = stanceColor,
              fontFamily = MonoFontFamily,
              fontWeight = FontWeight.Bold,
              fontSize = 10.sp,
            ),
          )
        }
        Text(
          text = buildString {
            append("Confidence ${insight.confidenceScore}%")
            val timeStr = formatScanTime(generatedAtMs)
            if (timeStr.isNotEmpty()) append(" • $timeStr")
          },
          style = MaterialTheme.typography.labelSmall.copy(
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontFamily = MonoFontFamily,
            fontSize = 10.sp,
          ),
        )
      }
      Text(
        text = insight.headline,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
      )
      LinearProgressIndicator(
        progress = { animatedConfidence },
        modifier = Modifier
          .fillMaxWidth()
          .height(6.dp)
          .clip(RoundedCornerShape(3.dp)),
        color = stanceColor,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
      )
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

    // Key Levels Strip
    if (insight.supportLevels.isNotEmpty() || insight.resistanceLevels.isNotEmpty()) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        KeyLevelsBox(
          title = "SUPPORT",
          levels = insight.supportLevels,
          accent = market.bullish,
          icon = {
            Icon(
              imageVector = Icons.Filled.ArrowDownward,
              contentDescription = null,
              tint = market.bullish,
              modifier = Modifier.size(12.dp),
            )
          },
          modifier = Modifier.weight(1f),
        )
        KeyLevelsBox(
          title = "RESISTANCE",
          levels = insight.resistanceLevels,
          accent = market.bearish,
          icon = {
            Icon(
              imageVector = Icons.Filled.ArrowUpward,
              contentDescription = null,
              tint = market.bearish,
              modifier = Modifier.size(12.dp),
            )
          },
          modifier = Modifier.weight(1f),
        )
      }
    }

    // Segmented Sub-Sections
    val tabs = listOf("Overview", "Technicals", if (isCryptoMode) "Macro/Flow" else "Flow", "Bull / Bear")
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        .padding(3.dp),
      horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      tabs.forEachIndexed { idx, label ->
        val selected = activeSection == idx
        Box(
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .clickable { onSectionChange(idx) }
            .testTag("ai_tab_${label.lowercase().replace(" ", "").replace("/", "_")}"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
              color = if (selected) MaterialTheme.colorScheme.secondary else market.textMuted,
              fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
              fontSize = 10.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    AnimatedContent(
      targetState = activeSection,
      label = "ai_insight_section",
    ) { tabIndex ->
      when (tabIndex) {
        0 -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = insight.summary,
            style = MaterialTheme.typography.bodySmall.copy(
              color = MaterialTheme.colorScheme.onSurface,
              lineHeight = 19.sp,
            ),
          )
          if (insight.watchNext.isNotEmpty()) {
            HorizontalDivider(color = market.subtleBorder)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.RemoveRedEye,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(15.dp),
                )
                Text(
                  text = "WHAT TO WATCH NEXT",
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                  ),
                )
              }
              insight.watchNext.forEach { point ->
                BulletRow(text = point, bulletColor = MaterialTheme.colorScheme.secondary)
              }
            }
          }
        }

        1 -> Text(
          text = insight.technicalBreakdown.ifBlank { "No technical breakdown available for this scan." },
          style = MaterialTheme.typography.bodySmall.copy(
            color = MaterialTheme.colorScheme.onSurface,
            lineHeight = 19.sp,
          ),
        )

        2 -> Text(
          text = insight.positioningAndFlow.ifBlank { "No positioning or flow metrics were available for this scan." },
          style = MaterialTheme.typography.bodySmall.copy(
            color = MaterialTheme.colorScheme.onSurface,
            lineHeight = 19.sp,
          ),
        )

        else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          ThesisBlock(
            title = "BULL CASE",
            items = insight.bullCase,
            accent = market.bullish,
            container = market.bullishContainer.copy(alpha = 0.4f),
          )
          ThesisBlock(
            title = "BEAR CASE / RISKS",
            items = insight.bearCase,
            accent = market.bearish,
            container = market.bearishContainer.copy(alpha = 0.4f),
          )
        }
      }
    }
  }
}

@Composable
private fun KeyLevelsBox(
  title: String,
  levels: List<String>,
  accent: Color,
  icon: @Composable () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(12.dp))
      .background(MaterialTheme.colorScheme.surfaceContainerLow)
      .padding(horizontal = 10.dp, vertical = 9.dp),
    verticalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      icon()
      Text(
        text = title,
        style = MaterialTheme.typography.labelSmall.copy(
          color = accent,
          fontSize = 9.sp,
          fontWeight = FontWeight.Bold,
        ),
      )
    }
    if (levels.isEmpty()) {
      Text(
        text = "--",
        style = MaterialTheme.typography.labelSmall.copy(color = MarketTheme.colors.textMuted),
      )
    } else {
      levels.forEach { lvl ->
        Text(
          text = lvl,
          style = MaterialTheme.typography.labelSmall.copy(
            color = MaterialTheme.colorScheme.onSurface,
            fontFamily = MonoFontFamily,
            fontSize = 10.sp,
            lineHeight = 14.sp,
          ),
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun ThesisBlock(
  title: String,
  items: List<String>,
  accent: Color,
  container: Color,
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(container)
      .padding(11.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.CheckCircle,
        contentDescription = null,
        tint = accent,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = title,
        style = MaterialTheme.typography.labelSmall.copy(
          color = accent,
          fontWeight = FontWeight.Bold,
          fontSize = 10.sp,
        ),
      )
    }
    if (items.isEmpty()) {
      Text(
        text = "No factors noted.",
        style = MaterialTheme.typography.bodySmall.copy(color = MarketTheme.colors.textMuted),
      )
    } else {
      items.forEach { item ->
        BulletRow(text = item, bulletColor = accent)
      }
    }
  }
}

@Composable
private fun BulletRow(
  text: String,
  bulletColor: Color,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.Top,
  ) {
    Box(
      modifier = Modifier
        .padding(top = 6.dp)
        .size(5.dp)
        .clip(CircleShape)
        .background(bulletColor),
    )
    Text(
      text = text,
      style = MaterialTheme.typography.bodySmall.copy(
        color = MaterialTheme.colorScheme.onSurface,
        lineHeight = 17.sp,
      ),
      modifier = Modifier.weight(1f),
    )
  }
}
