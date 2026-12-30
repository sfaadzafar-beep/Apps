package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.SignalAction
import com.example.model.SignalFilter
import com.example.model.StocksSubTab
import com.example.model.TickerSnapshot
import com.example.model.TradeSignal
import com.example.model.WatchedSymbol
import com.example.ui.components.AltcoinSeasonCard
import com.example.ui.components.BtcDominanceCard
import com.example.ui.components.BullMarketPeakSignalsCard
import com.example.ui.components.CryptoLiquidationsCard
import com.example.ui.components.DailyVolumeComparisonCard
import com.example.ui.components.FeedDisclaimerFooter
import com.example.ui.components.CryptoFearGreedCard
import com.example.ui.components.PricePredictorCard
import com.example.ui.components.QuarterlyDividendsCard
import com.example.ui.components.StockAiInsightCard
import com.example.ui.components.StockFearGreedCard
import com.example.ui.components.StockLongShortCard
import com.example.ui.components.HeroQuoteSection
import com.example.ui.components.IntradayStatsGrid
import com.example.ui.components.MiniSparkline
import com.example.ui.components.SignalBadge
import com.example.ui.components.SignalEventCard
import com.example.ui.components.TickerSelectorStrip
import com.example.ui.components.ZoomableStockChartCard
import com.example.ui.theme.MarketTheme
import com.example.ui.theme.MonoFontFamily
import com.example.util.Formatters
import com.example.viewmodel.MarketUiState
import java.util.Locale

@Composable
fun ChartDeskScreen(
  state: MarketUiState,
  isExpanded: Boolean,
  onSelectSymbol: (WatchedSymbol) -> Unit,
  onOpenAddStock: () -> Unit,
  onSelectRange: (com.example.model.ChartRange) -> Unit,
  onToggleChartStyle: () -> Unit,
  onToggleInspectMode: () -> Unit,
  onToggleChartTheme: () -> Unit = {},
  onUpdateOverlays: ((com.example.model.ChartOverlays) -> com.example.model.ChartOverlays) -> Unit,
  onToggleTrendSignalFilter: () -> Unit,
  onToggleAllTickersFeed: () -> Unit,
  onClearChartSignals: () -> Unit,
  onRestoreChartSignals: () -> Unit,
  onFocusSignal: (TradeSignal) -> Unit,
  onConsumeFocus: () -> Unit,
  onRetry: () -> Unit,
  onOpenFeedInfo: () -> Unit,
  modifier: Modifier = Modifier,
  isCryptoMode: Boolean = false,
  onRefreshFearGreed: () -> Unit = {},
  onRefreshStockFearGreed: () -> Unit = {},
  onRefreshCryptoMacro: () -> Unit = {},
  onRefreshBullPeak: () -> Unit = {},
  onRefreshLiquidations: () -> Unit = {},
  onStocksSubTabChange: (StocksSubTab) -> Unit = {},
  onRefreshDailyVolume: () -> Unit = {},
  onRefreshDividends: () -> Unit = {},
  onRefreshLongShort: () -> Unit = {},
  onScanStockWithAi: () -> Unit = {},
  onCancelStockAiScan: () -> Unit = {},
  onPredictPrice: () -> Unit = {},
  onCancelPredictPrice: () -> Unit = {},
) {
  val activeWatchlist = if (isCryptoMode) state.cryptoWatchlist else state.watchlist
  val activeSnapshots = if (isCryptoMode) state.cryptoSnapshots else state.snapshots
  val activeSelectedSymbol = if (isCryptoMode) state.selectedCryptoSymbol else state.selectedSymbol
  val snapshot = if (isCryptoMode) state.selectedCryptoSnapshot else state.selectedSnapshot
  val feedSignals = if (isCryptoMode) state.cryptoFeedSignals else state.chartFeedSignals
  val clearedCount = if (isCryptoMode) state.clearedCryptoSignalsCount else state.clearedChartSignalsCount
  val showAllInFeed = if (isCryptoMode) state.showAllCryptoInChartFeed else state.showAllTickersInChartFeed
  val offlineBanner = if (isCryptoMode) state.anyCryptoOfflineError else state.anyOfflineError

  if (isExpanded) {
    // Supporting Pane canonical layout for tablets / unfolded foldables
    Row(
      modifier = modifier
        .fillMaxSize()
        .padding(horizontal = 12.dp),
      horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      LazyColumn(
        modifier = Modifier
          .weight(1.45f)
          .fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        item {
          TickerSelectorStrip(
            watchlist = activeWatchlist,
            snapshots = activeSnapshots,
            selectedSymbol = activeSelectedSymbol,
            onSelect = onSelectSymbol,
            onAddClick = onOpenAddStock,
          )
        }
        item {
          HeroQuoteSection(snapshot = snapshot)
        }
        item {
          ZoomableStockChartCard(
            snapshot = snapshot,
            selectedRange = state.selectedRange,
            chartStyle = state.chartStyle,
            overlays = state.overlays,
            signalConfig = state.signalConfig,
            isInspectMode = state.isInspectMode,
            isChartDarkTheme = state.isChartDarkTheme,
            focusRequest = state.focusRequest,
            onSelectRange = onSelectRange,
            onToggleChartStyle = onToggleChartStyle,
            onToggleInspectMode = onToggleInspectMode,
            onToggleChartTheme = onToggleChartTheme,
            onUpdateOverlays = onUpdateOverlays,
            onToggleTrendSignalFilter = onToggleTrendSignalFilter,
            onConsumeFocus = onConsumeFocus,
            onRetry = onRetry,
            modifier = Modifier.padding(horizontal = 16.dp),
          )
        }
        item {
          IntradayStatsGrid(
            snapshot = snapshot,
            modifier = Modifier.padding(horizontal = 16.dp),
          )
        }
        item {
          StockAiInsightCard(
            snapshot = snapshot,
            state = if (isCryptoMode) state.selectedCryptoAiInsight else state.selectedAiInsight,
            onScanClick = onScanStockWithAi,
            onCancelClick = onCancelStockAiScan,
            isCryptoMode = isCryptoMode,
            modifier = Modifier.padding(horizontal = 16.dp),
          )
        }
        item {
          PricePredictorCard(
            snapshot = snapshot,
            state = if (isCryptoMode) state.selectedCryptoPricePrediction else state.selectedPricePrediction,
            onPredictClick = onPredictPrice,
            onCancelClick = onCancelPredictPrice,
            isCryptoMode = isCryptoMode,
            modifier = Modifier.padding(horizontal = 16.dp),
          )
        }
      }

      LazyColumn(
        modifier = Modifier
          .weight(0.95f)
          .fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp, end = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        item {
          SignalsSectionHeader(
            showAllTickers = showAllInFeed,
            totalTickers = activeWatchlist.size,
            count = feedSignals.size,
            clearedCount = clearedCount,
            onToggle = onToggleAllTickersFeed,
            onClear = onClearChartSignals,
            onRestore = onRestoreChartSignals,
          )
        }
        if (clearedCount > 0 && feedSignals.isNotEmpty()) {
          item {
            ClearedSignalsInlineBanner(
              clearedCount = clearedCount,
              onRestore = onRestoreChartSignals,
              testTag = "restore_chart_signals_banner_button",
            )
          }
        }
        if (feedSignals.isEmpty()) {
          item {
            if (clearedCount > 0) {
              ClearedSignalsCard(
                clearedCount = clearedCount,
                onRestore = onRestoreChartSignals,
              )
            } else {
              EmptySignalsCard()
            }
          }
        } else {
          items(feedSignals.take(25), key = { it.id }) { sig ->
            SignalEventCard(
              signal = sig,
              isIntraday = state.selectedRange.isIntraday,
              onClick = { onFocusSignal(sig) },
            )
          }
        }
        if (isCryptoMode) {
          item {
            CryptoFearGreedCard(
              state = state.cryptoFearGreed,
              onRefresh = onRefreshFearGreed,
            )
          }
          item {
            AltcoinSeasonCard(
              state = state.altcoinSeason,
              onRefresh = onRefreshCryptoMacro,
            )
          }
          item {
            BtcDominanceCard(
              state = state.btcDominance,
              onRefresh = onRefreshCryptoMacro,
            )
          }
          item {
            BullMarketPeakSignalsCard(
              state = state.effectiveBullMarketPeak,
              onRefresh = onRefreshBullPeak,
            )
          }
          item {
            CryptoLiquidationsCard(
              state = state.cryptoLiquidations,
              onRefresh = onRefreshLiquidations,
            )
          }
        } else {
          item {
            QuarterlyDividendsCard(
              snapshot = snapshot,
              state = state.selectedDividends,
              onRefresh = onRefreshDividends,
            )
          }
          item {
            StockFearGreedCard(
              state = state.stockFearGreed,
              onRefresh = onRefreshStockFearGreed,
            )
          }
          item {
            DailyVolumeComparisonCard(
              snapshot = snapshot,
              volumeState = state.selectedDailyVolume,
              onRefresh = onRefreshDailyVolume,
            )
          }
          item {
            StockLongShortCard(
              snapshot = snapshot,
              state = state.selectedLongShort,
              onRefresh = onRefreshLongShort,
            )
          }
        }
        item {
          FeedDisclaimerFooter(onInfoClick = onOpenFeedInfo)
        }
      }
    }
  } else {
    LazyColumn(
      modifier = modifier.fillMaxSize(),
      contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        TickerSelectorStrip(
          watchlist = activeWatchlist,
          snapshots = activeSnapshots,
          selectedSymbol = activeSelectedSymbol,
          onSelect = onSelectSymbol,
          onAddClick = onOpenAddStock,
        )
      }
      if (offlineBanner) {
        item {
          OfflineBanner(
            onRetry = onRetry,
            modifier = Modifier.padding(horizontal = 16.dp),
          )
        }
      }
      item {
        HeroQuoteSection(snapshot = snapshot)
      }
      item {
        ZoomableStockChartCard(
          snapshot = snapshot,
          selectedRange = state.selectedRange,
          chartStyle = state.chartStyle,
          overlays = state.overlays,
          signalConfig = state.signalConfig,
          isInspectMode = state.isInspectMode,
          isChartDarkTheme = state.isChartDarkTheme,
          focusRequest = state.focusRequest,
          onSelectRange = onSelectRange,
          onToggleChartStyle = onToggleChartStyle,
          onToggleInspectMode = onToggleInspectMode,
          onToggleChartTheme = onToggleChartTheme,
          onUpdateOverlays = onUpdateOverlays,
          onToggleTrendSignalFilter = onToggleTrendSignalFilter,
          onConsumeFocus = onConsumeFocus,
          onRetry = onRetry,
          modifier = Modifier.padding(horizontal = 16.dp),
        )
      }
      item {
        IntradayStatsGrid(
          snapshot = snapshot,
          modifier = Modifier.padding(horizontal = 16.dp),
        )
      }
      item {
        StockAiInsightCard(
          snapshot = snapshot,
          state = if (isCryptoMode) state.selectedCryptoAiInsight else state.selectedAiInsight,
          onScanClick = onScanStockWithAi,
          onCancelClick = onCancelStockAiScan,
          isCryptoMode = isCryptoMode,
          modifier = Modifier.padding(horizontal = 16.dp),
        )
      }
      item {
        PricePredictorCard(
          snapshot = snapshot,
          state = if (isCryptoMode) state.selectedCryptoPricePrediction else state.selectedPricePrediction,
          onPredictClick = onPredictPrice,
          onCancelClick = onCancelPredictPrice,
          isCryptoMode = isCryptoMode,
          modifier = Modifier.padding(horizontal = 16.dp),
        )
      }
      item {
        SignalsSectionHeader(
          showAllTickers = showAllInFeed,
          totalTickers = activeWatchlist.size,
          count = feedSignals.size,
          clearedCount = clearedCount,
          onToggle = onToggleAllTickersFeed,
          onClear = onClearChartSignals,
          onRestore = onRestoreChartSignals,
          modifier = Modifier.padding(horizontal = 16.dp),
        )
      }
      if (clearedCount > 0 && feedSignals.isNotEmpty()) {
        item {
          ClearedSignalsInlineBanner(
            clearedCount = clearedCount,
            onRestore = onRestoreChartSignals,
            testTag = "restore_chart_signals_banner_button",
            modifier = Modifier.padding(horizontal = 16.dp),
          )
        }
      }
      if (feedSignals.isEmpty()) {
        item {
          if (clearedCount > 0) {
            ClearedSignalsCard(
              clearedCount = clearedCount,
              onRestore = onRestoreChartSignals,
              modifier = Modifier.padding(horizontal = 16.dp),
            )
          } else {
            EmptySignalsCard(modifier = Modifier.padding(horizontal = 16.dp))
          }
        }
      } else {
        items(feedSignals.take(15), key = { it.id }) { sig ->
          SignalEventCard(
            signal = sig,
            isIntraday = state.selectedRange.isIntraday,
            onClick = { onFocusSignal(sig) },
            modifier = Modifier.padding(horizontal = 16.dp),
          )
        }
      }
      if (isCryptoMode) {
        item {
          CryptoFearGreedCard(
            state = state.cryptoFearGreed,
            onRefresh = onRefreshFearGreed,
            modifier = Modifier.padding(horizontal = 16.dp),
          )
        }
        item {
          AltcoinSeasonCard(
            state = state.altcoinSeason,
            onRefresh = onRefreshCryptoMacro,
            modifier = Modifier.padding(horizontal = 16.dp),
          )
        }
        item {
          BtcDominanceCard(
            state = state.btcDominance,
            onRefresh = onRefreshCryptoMacro,
            modifier = Modifier.padding(horizontal = 16.dp),
          )
        }
        item {
          BullMarketPeakSignalsCard(
            state = state.effectiveBullMarketPeak,
            onRefresh = onRefreshBullPeak,
            modifier = Modifier.padding(horizontal = 16.dp),
          )
        }
        item {
          CryptoLiquidationsCard(
            state = state.cryptoLiquidations,
            onRefresh = onRefreshLiquidations,
            modifier = Modifier.padding(horizontal = 16.dp),
          )
        }
      } else {
        item {
          QuarterlyDividendsCard(
            snapshot = snapshot,
            state = state.selectedDividends,
            onRefresh = onRefreshDividends,
            modifier = Modifier.padding(horizontal = 16.dp),
          )
        }
        item {
          StockFearGreedCard(
            state = state.stockFearGreed,
            onRefresh = onRefreshStockFearGreed,
            modifier = Modifier.padding(horizontal = 16.dp),
          )
        }
        item {
          DailyVolumeComparisonCard(
            snapshot = snapshot,
            volumeState = state.selectedDailyVolume,
            onRefresh = onRefreshDailyVolume,
            modifier = Modifier.padding(horizontal = 16.dp),
          )
        }
        item {
          StockLongShortCard(
            snapshot = snapshot,
            state = state.selectedLongShort,
            onRefresh = onRefreshLongShort,
            modifier = Modifier.padding(horizontal = 16.dp),
          )
        }
      }
      item {
        FeedDisclaimerFooter(
          onInfoClick = onOpenFeedInfo,
          modifier = Modifier.padding(horizontal = 8.dp),
        )
      }
    }
  }
}

@Composable
fun SignalsScannerScreen(
  state: MarketUiState,
  onFilterChange: (SignalFilter) -> Unit,
  onToggleTrendSignalFilter: () -> Unit,
  onFocusSignal: (TradeSignal) -> Unit,
  onClearSignals: () -> Unit,
  onRestoreSignals: () -> Unit,
  onOpenFeedInfo: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  val allSignals = state.scannerSignalsSorted
  val clearedCount = state.clearedSignalsCount
  val buyCount = allSignals.count { it.action == SignalAction.BUY }
  val sellCount = allSignals.count { it.action == SignalAction.SELL }
  val filtered = state.filteredGlobalSignals

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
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
            text = stringResource(R.string.signals_title),
            style = MaterialTheme.typography.headlineMedium,
          )
          Text(
            text = "EMA ${state.signalConfig.fastEmaPeriod}/${state.signalConfig.slowEmaPeriod}, RSI(${state.signalConfig.rsiPeriod}), VWAP & Lux TL (${state.selectedRange.chipLabel})",
            style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
          )
        }
        Spacer(modifier = Modifier.size(8.dp))
        if (allSignals.isNotEmpty()) {
          OutlinedButton(
            onClick = onClearSignals,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, market.subtleBorder),
            colors = ButtonDefaults.outlinedButtonColors(
              contentColor = market.bearish,
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier
              .height(48.dp)
              .testTag("clear_signals_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.DeleteSweep,
              contentDescription = stringResource(R.string.cd_clear_signals),
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
              text = stringResource(R.string.signals_clear),
              style = MaterialTheme.typography.labelLarge,
            )
          }
        } else if (clearedCount > 0) {
          OutlinedButton(
            onClick = onRestoreSignals,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, market.subtleBorder),
            colors = ButtonDefaults.outlinedButtonColors(
              contentColor = MaterialTheme.colorScheme.secondary,
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier
              .height(48.dp)
              .testTag("restore_signals_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Restore,
              contentDescription = stringResource(R.string.cd_restore_signals),
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
              text = stringResource(R.string.signals_restore),
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }
      }
    }

    // Buy vs Sell Tally Card
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        TallyCard(
          label = "Buy Triggers",
          count = buyCount,
          accent = market.bullish,
          container = market.bullishContainer,
          modifier = Modifier.weight(1f),
        )
        TallyCard(
          label = "Sell Triggers",
          count = sellCount,
          accent = market.bearish,
          container = market.bearishContainer,
          modifier = Modifier.weight(1f),
        )
      }
    }

    // Filter Chips (including Trend Filter gating toggle)
    item {
      val filterItems = listOf(
        SignalFilter.ALL to "${stringResource(R.string.filter_all)} (${allSignals.size})",
        SignalFilter.BUY to "${stringResource(R.string.filter_buy)} ($buyCount)",
        SignalFilter.SELL to "${stringResource(R.string.filter_sell)} ($sellCount)",
      )
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(
          items = filterItems,
          key = { it.first.name },
        ) { (filter, label) ->
          FilterChip(
            selected = state.signalFilter == filter,
            onClick = { onFilterChange(filter) },
            label = { Text(text = label, style = MaterialTheme.typography.labelMedium) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = when (filter) {
                SignalFilter.BUY -> market.bullishContainer
                SignalFilter.SELL -> market.bearishContainer
                SignalFilter.ALL -> MaterialTheme.colorScheme.secondaryContainer
              },
              selectedLabelColor = when (filter) {
                SignalFilter.BUY -> market.bullish
                SignalFilter.SELL -> market.bearish
                SignalFilter.ALL -> MaterialTheme.colorScheme.secondary
              },
            ),
            modifier = Modifier
              .height(48.dp)
              .testTag("signal_filter_${filter.name.lowercase()}"),
          )
        }
        item {
          val trendOn = state.signalConfig.filterSignalsByTrend
          FilterChip(
            selected = trendOn,
            onClick = onToggleTrendSignalFilter,
            label = {
              Text(
                text = if (trendOn) "Trend Only ✓" else "Trend Only",
                style = MaterialTheme.typography.labelMedium,
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = market.trendFilter.copy(alpha = 0.2f),
              selectedLabelColor = market.trendFilter,
            ),
            modifier = Modifier
              .height(48.dp)
              .testTag("signal_filter_trend_only"),
          )
        }
      }
    }

    if (clearedCount > 0 && allSignals.isNotEmpty()) {
      item {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = 12.dp, end = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "$clearedCount earlier ${if (clearedCount == 1) "signal" else "signals"} cleared",
              style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
            )
            TextButton(
              onClick = onRestoreSignals,
              modifier = Modifier
                .height(48.dp)
                .testTag("restore_signals_banner_button"),
            ) {
              Text(
                text = stringResource(R.string.signals_restore),
                style = MaterialTheme.typography.labelMedium.copy(
                  color = MaterialTheme.colorScheme.secondary,
                  fontWeight = FontWeight.Bold,
                ),
              )
            }
          }
        }
      }
    }

    if (filtered.isEmpty()) {
      item {
        if (allSignals.isEmpty() && clearedCount > 0) {
          ClearedSignalsCard(
            clearedCount = clearedCount,
            onRestore = onRestoreSignals,
          )
        } else {
          EmptySignalsCard()
        }
      }
    } else {
      items(filtered, key = { it.id }) { signal ->
        SignalEventCard(
          signal = signal,
          isIntraday = state.selectedRange.isIntraday,
          onClick = { onFocusSignal(signal) },
        )
      }
    }

    item {
      FeedDisclaimerFooter(onInfoClick = onOpenFeedInfo)
    }
  }
}

@Composable
fun OverviewDeskScreen(
  state: MarketUiState,
  onSelectSymbolToChart: (WatchedSymbol) -> Unit,
  onOpenAddStock: () -> Unit,
  onRetry: () -> Unit,
  onOpenFeedInfo: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = stringResource(R.string.overview_title),
            style = MaterialTheme.typography.headlineMedium,
          )
          Text(
            text = "${state.watchlist.joinToString(", ") { it.ticker }} • Tap card for chart",
            style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(modifier = Modifier.size(8.dp))
        Button(
          onClick = onOpenAddStock,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.testTag("overview_add_stock_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = stringResource(R.string.cd_add_stock),
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.size(4.dp))
          Text(text = stringResource(R.string.add_stock_button))
        }
      }
    }

    if (state.anyOfflineError) {
      item { OfflineBanner(onRetry = onRetry) }
    }

    items(state.watchlist, key = { it.ticker }) { watched ->
      val snap = state.snapshots[watched.ticker] ?: TickerSnapshot(watched = watched, isLoading = true)
      WatchlistFullCard(
        snapshot = snap,
        onClick = { onSelectSymbolToChart(watched) },
      )
    }

    item {
      FeedDisclaimerFooter(onInfoClick = onOpenFeedInfo)
    }
  }
}

@Composable
private fun WatchlistFullCard(
  snapshot: TickerSnapshot,
  onClick: () -> Unit,
) {
  val market = MarketTheme.colors
  val isPos = snapshot.change >= 0.0
  val changeColor = if (snapshot.hasData) {
    if (isPos) market.bullish else market.bearish
  } else {
    market.textMuted
  }

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, market.subtleBorder),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("overview_card_${snapshot.watched.ticker.lowercase()}"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(text = snapshot.watched.ticker, style = MaterialTheme.typography.titleLarge)
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
              Text(
                text = snapshot.watched.shortTag,
                style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
              )
            }
          }
          Text(
            text = snapshot.displayName,
            style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = if (snapshot.hasData) Formatters.price(snapshot.lastPrice) else "--",
            style = MaterialTheme.typography.titleLarge.copy(
              fontFamily = MonoFontFamily,
              fontWeight = FontWeight.Bold,
            ),
          )
          Text(
            text = if (snapshot.hasData) {
              "${Formatters.signedChange(snapshot.change)} (${Formatters.signedPercent(snapshot.changePercent)})"
            } else "Loading…",
            style = MaterialTheme.typography.labelMedium.copy(color = changeColor),
          )
        }
      }

      MiniSparkline(
        candles = snapshot.candles,
        previousClose = snapshot.previousClose,
        isPositive = isPos,
        modifier = Modifier
          .fillMaxWidth()
          .height(54.dp),
      )

      // Day Range Progress Bar
      if (snapshot.hasData && snapshot.dayHigh > snapshot.dayLow) {
        val progress = ((snapshot.lastPrice - snapshot.dayLow) / (snapshot.dayHigh - snapshot.dayLow))
          .toFloat()
          .coerceIn(0f, 1f)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
              text = "L ${Formatters.price(snapshot.dayLow)}",
              style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
            )
            Text(
              text = "Day Range",
              style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
            )
            Text(
              text = "H ${Formatters.price(snapshot.dayHigh)}",
              style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
            )
          }
          LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
              .fillMaxWidth()
              .height(5.dp)
              .clip(RoundedCornerShape(3.dp)),
            color = changeColor,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            text = "RSI ${snapshot.currentRsi?.let { String.format(Locale.US, "%.1f", it) } ?: "--"}",
            style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
          )
          Text(
            text = "VWAP ${snapshot.currentVwap?.let { Formatters.price(it) } ?: "--"}",
            style = MaterialTheme.typography.labelSmall.copy(color = market.vwap),
          )
          Text(
            text = "Vol ${if (snapshot.hasData) Formatters.compactVolume(snapshot.volume) else "--"}",
            style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
          )
        }
        SignalBadge(
          action = snapshot.activeSignal.action,
          strength = snapshot.activeSignal.strength,
          compact = true,
        )
      }
    }
  }
}

@Composable
private fun SignalsSectionHeader(
  showAllTickers: Boolean,
  totalTickers: Int,
  count: Int,
  clearedCount: Int,
  onToggle: () -> Unit,
  onClear: () -> Unit,
  onRestore: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      modifier = Modifier.weight(1f),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = stringResource(R.string.recent_signals_title),
        style = MaterialTheme.typography.titleMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f, fill = false),
      )
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(6.dp))
          .background(MaterialTheme.colorScheme.surfaceContainerHigh)
          .padding(horizontal = 6.dp, vertical = 2.dp),
      ) {
        Text(
          text = count.toString(),
          style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.secondary),
        )
      }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
      Box(
        modifier = Modifier
          .height(48.dp)
          .clip(RoundedCornerShape(10.dp))
          .clickable(onClick = onToggle)
          .testTag("toggle_all_tickers_signals"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (showAllTickers) "All $totalTickers" else "Selected",
          style = MaterialTheme.typography.labelMedium.copy(
            color = MaterialTheme.colorScheme.secondary,
            fontWeight = FontWeight.Bold,
          ),
          maxLines = 1,
          modifier = Modifier.padding(horizontal = 6.dp),
        )
      }
      if (count > 0) {
        TextButton(
          onClick = onClear,
          contentPadding = PaddingValues(horizontal = 6.dp),
          modifier = Modifier
            .height(48.dp)
            .testTag("clear_chart_signals_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.DeleteSweep,
            contentDescription = stringResource(R.string.cd_clear_signals),
            tint = market.bearish,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.size(3.dp))
          Text(
            text = stringResource(R.string.signals_clear),
            style = MaterialTheme.typography.labelMedium.copy(
              color = market.bearish,
              fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
          )
        }
      } else if (clearedCount > 0) {
        TextButton(
          onClick = onRestore,
          contentPadding = PaddingValues(horizontal = 6.dp),
          modifier = Modifier
            .height(48.dp)
            .testTag("restore_chart_signals_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Restore,
            contentDescription = stringResource(R.string.cd_restore_signals),
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.size(3.dp))
          Text(
            text = stringResource(R.string.signals_restore),
            style = MaterialTheme.typography.labelMedium.copy(
              color = MaterialTheme.colorScheme.secondary,
              fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
          )
        }
      }
    }
  }
}

@Composable
private fun ClearedSignalsInlineBanner(
  clearedCount: Int,
  onRestore: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 12.dp, end = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "$clearedCount earlier ${if (clearedCount == 1) "signal" else "signals"} cleared",
        style = MaterialTheme.typography.bodySmall.copy(color = MarketTheme.colors.textMuted),
      )
      TextButton(
        onClick = onRestore,
        modifier = Modifier
          .height(48.dp)
          .testTag(testTag),
      ) {
        Text(
          text = stringResource(R.string.signals_restore),
          style = MaterialTheme.typography.labelMedium.copy(
            color = MaterialTheme.colorScheme.secondary,
            fontWeight = FontWeight.Bold,
          ),
        )
      }
    }
  }
}

@Composable
private fun TallyCard(
  label: String,
  count: Int,
  accent: androidx.compose.ui.graphics.Color,
  container: androidx.compose.ui.graphics.Color,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(14.dp))
      .background(container)
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(color = accent),
    )
    Text(
      text = count.toString(),
      style = MaterialTheme.typography.headlineMedium.copy(
        fontFamily = MonoFontFamily,
        color = accent,
        fontSize = 26.sp,
      ),
    )
  }
}

@Composable
private fun EmptySignalsCard(modifier: Modifier = Modifier) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MarketTheme.colors.subtleBorder),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.CandlestickChart,
        contentDescription = null,
        tint = MarketTheme.colors.textMuted,
        modifier = Modifier.size(30.dp),
      )
      Text(
        text = stringResource(R.string.empty_signals_title),
        style = MaterialTheme.typography.titleSmall,
      )
      Text(
        text = stringResource(R.string.empty_signals_body),
        style = MaterialTheme.typography.bodySmall.copy(color = MarketTheme.colors.textMuted),
      )
    }
  }
}

@Composable
private fun ClearedSignalsCard(
  clearedCount: Int,
  onRestore: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MarketTheme.colors.subtleBorder),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.DeleteSweep,
        contentDescription = null,
        tint = MarketTheme.colors.textMuted,
        modifier = Modifier.size(30.dp),
      )
      Text(
        text = stringResource(R.string.signals_cleared_title),
        style = MaterialTheme.typography.titleSmall,
      )
      Text(
        text = "$clearedCount ${if (clearedCount == 1) "signal" else "signals"} cleared. ${stringResource(R.string.signals_cleared_body)}",
        style = MaterialTheme.typography.bodySmall.copy(color = MarketTheme.colors.textMuted),
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(4.dp))
      OutlinedButton(
        onClick = onRestore,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .height(48.dp)
          .testTag("restore_signals_empty_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Restore,
          contentDescription = stringResource(R.string.cd_restore_signals),
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.size(6.dp))
        Text(text = stringResource(R.string.signals_restore))
      }
    }
  }
}

@Composable
private fun OfflineBanner(
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MarketTheme.colors.bearishContainer,
    border = BorderStroke(1.dp, MarketTheme.colors.bearish.copy(alpha = 0.4f)),
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "Unable to reach live market feed",
          style = MaterialTheme.typography.titleSmall.copy(color = MarketTheme.colors.bearish),
        )
        Text(
          text = "Check internet connectivity and tap retry.",
          style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
        )
      }
      Spacer(modifier = Modifier.size(8.dp))
      Button(onClick = onRetry) {
        Text(text = stringResource(R.string.error_retry))
      }
    }
  }
}
