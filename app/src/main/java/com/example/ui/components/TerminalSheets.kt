package com.example.ui.components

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ChartOverlays
import com.example.model.ChartStyle
import com.example.model.PollInterval
import com.example.model.SignalConfig
import com.example.ui.theme.MarketTheme
import com.example.util.Formatters
import com.example.viewmodel.MarketUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
  state: MarketUiState,
  onDismiss: () -> Unit,
  onPollIntervalChange: (PollInterval) -> Unit,
  onChartStyleChange: (ChartStyle) -> Unit,
  onToggleExtendedHours: () -> Unit,
  onToggleTheme: () -> Unit,
  onToggleChartTheme: () -> Unit,
  onUpdateOverlays: ((ChartOverlays) -> ChartOverlays) -> Unit,
  onUpdateSignalConfig: ((SignalConfig) -> SignalConfig) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val market = MarketTheme.colors

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.settings_title),
          style = MaterialTheme.typography.titleLarge,
        )
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.testTag("close_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = stringResource(R.string.cd_close_sheet),
          )
        }
      }

      // Auto-Refresh Interval
      SectionLabel(stringResource(R.string.settings_polling))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        PollInterval.entries.forEach { interval ->
          val selected = interval == state.pollInterval
          Box(
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(
                if (selected) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHigh
              )
              .clickable { onPollIntervalChange(interval) }
              .testTag("poll_${interval.name.lowercase()}"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = interval.label,
              style = MaterialTheme.typography.labelMedium.copy(
                color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              ),
              maxLines = 1,
            )
          }
        }
      }

      // Chart Style
      SectionLabel(stringResource(R.string.settings_chart_style))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        listOf(
          ChartStyle.CANDLES to stringResource(R.string.chart_style_candles),
          ChartStyle.LINE to stringResource(R.string.chart_style_line),
        ).forEach { (style, label) ->
          val selected = state.chartStyle == style
          Box(
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHigh
              )
              .clickable { onChartStyleChange(style) },
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = label,
              style = MaterialTheme.typography.titleSmall.copy(
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold,
              ),
            )
          }
        }
      }

      HorizontalDivider(color = market.subtleBorder)

      // Overlays
      SectionLabel(stringResource(R.string.settings_overlays))
      SettingSwitchRow(
        label = "EMA ${state.signalConfig.fastEmaPeriod} (Fast)",
        checked = state.overlays.showEmaFast,
        onToggle = { onUpdateOverlays { it.copy(showEmaFast = !it.showEmaFast) } },
      )
      SettingSwitchRow(
        label = "EMA ${state.signalConfig.slowEmaPeriod} (Slow)",
        checked = state.overlays.showEmaSlow,
        onToggle = { onUpdateOverlays { it.copy(showEmaSlow = !it.showEmaSlow) } },
      )
      SettingSwitchRow(
        label = "VWAP Line",
        checked = state.overlays.showVwap,
        onToggle = { onUpdateOverlays { it.copy(showVwap = !it.showVwap) } },
      )
      SettingSwitchRow(
        label = "15m Opening Range (ORH / ORL)",
        checked = state.overlays.showOpeningRange,
        onToggle = { onUpdateOverlays { it.copy(showOpeningRange = !it.showOpeningRange) } },
      )
      SettingSwitchRow(
        label = "LuxAlgo Trendlines w/ Breaks",
        checked = state.overlays.showTrendlines,
        onToggle = { onUpdateOverlays { it.copy(showTrendlines = !it.showTrendlines) } },
      )
      SettingSwitchRow(
        label = "Trend Filter Line (EMA ${state.signalConfig.trendEmaPeriod})",
        checked = state.overlays.showTrendFilter,
        onToggle = { onUpdateOverlays { it.copy(showTrendFilter = !it.showTrendFilter) } },
      )
      SettingSwitchRow(
        label = "MACD Momentum Sub-Pane",
        checked = state.overlays.showMomentumPane,
        onToggle = { onUpdateOverlays { it.copy(showMomentumPane = !it.showMomentumPane) } },
      )
      SettingSwitchRow(
        label = "RSI(${state.signalConfig.rsiPeriod}) Sub-Pane",
        checked = state.overlays.showRsiPane,
        onToggle = { onUpdateOverlays { it.copy(showRsiPane = !it.showRsiPane) } },
      )
      SettingSwitchRow(
        label = "Volume Bars",
        checked = state.overlays.showVolume,
        onToggle = { onUpdateOverlays { it.copy(showVolume = !it.showVolume) } },
      )
      SettingSwitchRow(
        label = "Buy / Sell Signal Markers",
        checked = state.overlays.showSignals,
        onToggle = { onUpdateOverlays { it.copy(showSignals = !it.showSignals) } },
      )
      SettingSwitchRow(
        label = "Signal Arrow Prices",
        checked = state.overlays.showSignalPrices,
        onToggle = { onUpdateOverlays { it.copy(showSignalPrices = !it.showSignalPrices) } },
      )
      SettingSwitchRow(
        label = stringResource(R.string.settings_extended_hours),
        checked = state.includePrePost,
        onToggle = onToggleExtendedHours,
      )
      SettingSwitchRow(
        label = stringResource(R.string.settings_appearance),
        checked = state.isDarkTheme,
        onToggle = onToggleTheme,
      )
      SettingSwitchRow(
        label = stringResource(R.string.settings_chart_appearance),
        checked = state.isChartDarkTheme,
        onToggle = onToggleChartTheme,
      )

      HorizontalDivider(color = market.subtleBorder)

      // Signal Engine Sensitivity
      SectionLabel(stringResource(R.string.settings_signal_engine))
      StepperRow(
        label = "Fast EMA Period",
        value = state.signalConfig.fastEmaPeriod.toString(),
        onDecrement = {
          onUpdateSignalConfig { cfg ->
            cfg.copy(fastEmaPeriod = (cfg.fastEmaPeriod - 1).coerceAtLeast(3))
          }
        },
        onIncrement = {
          onUpdateSignalConfig { cfg ->
            cfg.copy(fastEmaPeriod = (cfg.fastEmaPeriod + 1).coerceAtMost(cfg.slowEmaPeriod - 2))
          }
        },
      )
      StepperRow(
        label = "Slow EMA Period",
        value = state.signalConfig.slowEmaPeriod.toString(),
        onDecrement = {
          onUpdateSignalConfig { cfg ->
            cfg.copy(slowEmaPeriod = (cfg.slowEmaPeriod - 1).coerceAtLeast(cfg.fastEmaPeriod + 2))
          }
        },
        onIncrement = {
          onUpdateSignalConfig { cfg ->
            cfg.copy(slowEmaPeriod = (cfg.slowEmaPeriod + 1).coerceAtMost(50))
          }
        },
      )
      StepperRow(
        label = "RSI Oversold (Buy)",
        value = state.signalConfig.rsiOversold.toInt().toString(),
        onDecrement = {
          onUpdateSignalConfig { cfg -> cfg.copy(rsiOversold = (cfg.rsiOversold - 2.0).coerceAtLeast(10.0)) }
        },
        onIncrement = {
          onUpdateSignalConfig { cfg -> cfg.copy(rsiOversold = (cfg.rsiOversold + 2.0).coerceAtMost(45.0)) }
        },
      )
      StepperRow(
        label = "RSI Overbought (Sell)",
        value = state.signalConfig.rsiOverbought.toInt().toString(),
        onDecrement = {
          onUpdateSignalConfig { cfg -> cfg.copy(rsiOverbought = (cfg.rsiOverbought - 2.0).coerceAtLeast(55.0)) }
        },
        onIncrement = {
          onUpdateSignalConfig { cfg -> cfg.copy(rsiOverbought = (cfg.rsiOverbought + 2.0).coerceAtMost(90.0)) }
        },
      )
      StepperRow(
        label = "Trendline Swing Length",
        value = state.signalConfig.trendlineLength.toString(),
        onDecrement = {
          onUpdateSignalConfig { cfg -> cfg.copy(trendlineLength = (cfg.trendlineLength - 1).coerceAtLeast(4)) }
        },
        onIncrement = {
          onUpdateSignalConfig { cfg -> cfg.copy(trendlineLength = (cfg.trendlineLength + 1).coerceAtMost(30)) }
        },
      )
      StepperRow(
        label = "Trendline Slope Mult",
        value = String.format(java.util.Locale.US, "%.1f", state.signalConfig.trendlineSlope),
        onDecrement = {
          onUpdateSignalConfig { cfg ->
            val next = kotlin.math.round((cfg.trendlineSlope - 0.2) * 10.0) / 10.0
            cfg.copy(trendlineSlope = next.coerceIn(0.4, 2.6))
          }
        },
        onIncrement = {
          onUpdateSignalConfig { cfg ->
            val next = kotlin.math.round((cfg.trendlineSlope + 0.2) * 10.0) / 10.0
            cfg.copy(trendlineSlope = next.coerceIn(0.4, 2.6))
          }
        },
      )
      SettingSwitchRow(
        label = "Trend-Aligned Signals Only",
        checked = state.signalConfig.filterSignalsByTrend,
        onToggle = {
          onUpdateSignalConfig { cfg -> cfg.copy(filterSignalsByTrend = !cfg.filterSignalsByTrend) }
        },
      )
      StepperRow(
        label = "Trend EMA Period",
        value = state.signalConfig.trendEmaPeriod.toString(),
        onDecrement = {
          onUpdateSignalConfig { cfg -> cfg.copy(trendEmaPeriod = (cfg.trendEmaPeriod - 10).coerceAtLeast(20)) }
        },
        onIncrement = {
          onUpdateSignalConfig { cfg -> cfg.copy(trendEmaPeriod = (cfg.trendEmaPeriod + 10).coerceAtMost(200)) }
        },
      )
      StepperRow(
        label = "Volume Confirm (RVOL)",
        value = "${String.format(java.util.Locale.US, "%.1f", state.signalConfig.volumeConfirmMult)}x",
        onDecrement = {
          onUpdateSignalConfig { cfg ->
            val next = kotlin.math.round((cfg.volumeConfirmMult - 0.1) * 10.0) / 10.0
            cfg.copy(volumeConfirmMult = next.coerceIn(0.8, 2.5))
          }
        },
        onIncrement = {
          onUpdateSignalConfig { cfg ->
            val next = kotlin.math.round((cfg.volumeConfirmMult + 0.1) * 10.0) / 10.0
            cfg.copy(volumeConfirmMult = next.coerceIn(0.8, 2.5))
          }
        },
      )

      // Data Source Transparency Card
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, market.subtleBorder),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.CloudSync,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = stringResource(R.string.data_source_title),
              style = MaterialTheme.typography.titleSmall,
            )
          }
          Text(
            text = stringResource(R.string.data_source_body),
            style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
          )
        }
      }
    }
  }
}

@Composable
fun FeedInfoDialog(
  state: MarketUiState,
  onDismiss: () -> Unit,
  onRefreshNow: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(text = stringResource(R.string.data_source_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = stringResource(R.string.data_source_body),
          style = MaterialTheme.typography.bodyMedium,
        )
        HorizontalDivider(color = MarketTheme.colors.subtleBorder)
        Text(
          text = "Last Sync: ${Formatters.lastSyncTime(state.lastSyncMs)}",
          style = MaterialTheme.typography.labelMedium,
        )
        Text(
          text = "Poll Interval: ${state.pollInterval.label}",
          style = MaterialTheme.typography.labelMedium,
        )
        Text(
          text = "Active Range: ${state.selectedRange.chipLabel}",
          style = MaterialTheme.typography.labelMedium,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = stringResource(R.string.disclaimer_short),
          style = MaterialTheme.typography.bodySmall.copy(color = MarketTheme.colors.textMuted),
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          onRefreshNow()
          onDismiss()
        },
      ) {
        Text("Sync Now")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Close")
      }
    },
  )
}

@Composable
private fun SectionLabel(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.titleSmall.copy(
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    ),
  )
}

@Composable
private fun SettingSwitchRow(
  label: String,
  checked: Boolean,
  onToggle: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .height(48.dp)
      .clickable(onClick = onToggle),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(text = label, style = MaterialTheme.typography.bodyMedium)
    Switch(checked = checked, onCheckedChange = { onToggle() })
  }
}

@Composable
private fun StepperRow(
  label: String,
  value: String,
  onDecrement: () -> Unit,
  onIncrement: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(text = label, style = MaterialTheme.typography.bodyMedium)
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      IconButton(onClick = onDecrement) {
        Icon(
          imageVector = Icons.Filled.Remove,
          contentDescription = "Decrease $label",
          modifier = Modifier.size(18.dp),
        )
      }
      Text(
        text = value,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
      )
      IconButton(onClick = onIncrement) {
        Icon(
          imageVector = Icons.Filled.Add,
          contentDescription = "Increase $label",
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}
