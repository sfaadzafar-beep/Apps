package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.CurrencyBitcoin
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.CurrencyBitcoin
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.AddCryptoBottomSheet
import com.example.ui.components.AddStockBottomSheet
import com.example.ui.components.FeedInfoDialog
import com.example.ui.components.SettingsBottomSheet
import com.example.ui.components.TerminalTopBar
import com.example.ui.screens.ChartDeskScreen
import com.example.ui.screens.NewsEarningsScreen
import com.example.ui.screens.OptionsDepthScreen
import com.example.ui.screens.OverviewDeskScreen
import com.example.ui.screens.SignalsScannerScreen
import com.example.ai.configureAppCheck
import com.example.ui.theme.PulseDeskTheme
import com.example.viewmodel.MarketViewModel
import com.example.viewmodel.TerminalTab

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    setContent {
      val appContext = LocalContext.current.applicationContext
      val factory = androidx.compose.runtime.remember(appContext) { MarketViewModel.factory(appContext) }
      val viewModel: MarketViewModel = viewModel(factory = factory)
      val state by viewModel.uiState.collectAsStateWithLifecycle()

      val lifecycleOwner = LocalLifecycleOwner.current
      DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
          when (event) {
            Lifecycle.Event.ON_RESUME -> viewModel.setAppActive(true)
            Lifecycle.Event.ON_PAUSE -> viewModel.setAppActive(false)
            Lifecycle.Event.ON_STOP -> {
              if (!this@MainActivity.isChangingConfigurations) {
                viewModel.resetRangeToDefaultOnClose()
              }
            }
            else -> Unit
          }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
      }

      SideEffect {
        enableEdgeToEdge(
          statusBarStyle = if (state.isDarkTheme) {
            SystemBarStyle.dark(Color.Transparent.toArgb())
          } else {
            SystemBarStyle.light(Color.Transparent.toArgb(), Color.Transparent.toArgb())
          },
          navigationBarStyle = if (state.isDarkTheme) {
            SystemBarStyle.dark(Color.Transparent.toArgb())
          } else {
            SystemBarStyle.light(Color.Transparent.toArgb(), Color.Transparent.toArgb())
          },
        )
      }

      PulseDeskTheme(darkTheme = state.isDarkTheme) {
        PulseDeskApp(viewModel = viewModel, state = state)
      }
    }
  }
}

@Composable
private fun PulseDeskApp(
  viewModel: MarketViewModel,
  state: com.example.viewmodel.MarketUiState,
) {
  if (state.currentTab != TerminalTab.CHART) {
    BackHandler { viewModel.selectTab(TerminalTab.CHART) }
  }

  val navItems = listOf(
    Triple(TerminalTab.CHART, R.string.nav_chart, Icons.Filled.CandlestickChart to Icons.Outlined.CandlestickChart),
    Triple(TerminalTab.CRYPTO, R.string.nav_crypto, Icons.Filled.CurrencyBitcoin to Icons.Outlined.CurrencyBitcoin),
    Triple(TerminalTab.OPTIONS, R.string.nav_options, Icons.Filled.Layers to Icons.Outlined.Layers),
    Triple(TerminalTab.NEWS, R.string.nav_news, Icons.Filled.Newspaper to Icons.Outlined.Newspaper),
    Triple(TerminalTab.SIGNALS, R.string.nav_signals, Icons.Filled.Bolt to Icons.Outlined.Bolt),
    Triple(TerminalTab.OVERVIEW, R.string.nav_overview, Icons.Filled.Dashboard to Icons.Outlined.Dashboard),
  )

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isExpanded = maxWidth >= 840.dp

    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
      bottomBar = {
        if (!isExpanded) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            windowInsets = WindowInsets.navigationBars,
          ) {
            navItems.forEach { (tab, labelRes, icons) ->
              val selected = state.currentTab == tab
              NavigationBarItem(
                selected = selected,
                onClick = { viewModel.selectTab(tab) },
                icon = {
                  Icon(
                    imageVector = if (selected) icons.first else icons.second,
                    contentDescription = stringResource(labelRes),
                  )
                },
                label = {
                  Text(
                    text = stringResource(labelRes),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                  )
                },
                colors = NavigationBarItemDefaults.colors(
                  selectedIconColor = MaterialTheme.colorScheme.secondary,
                  selectedTextColor = MaterialTheme.colorScheme.secondary,
                  indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                  unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        if (isExpanded) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier
              .fillMaxHeight()
              .statusBarsPadding(),
          ) {
            navItems.forEach { (tab, labelRes, icons) ->
              val selected = state.currentTab == tab
              NavigationRailItem(
                selected = selected,
                onClick = { viewModel.selectTab(tab) },
                icon = {
                  Icon(
                    imageVector = if (selected) icons.first else icons.second,
                    contentDescription = stringResource(labelRes),
                  )
                },
                label = { Text(text = stringResource(labelRes), maxLines = 1) },
                modifier = Modifier.testTag("rail_${tab.name.lowercase()}"),
              )
            }
          }
        }

        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
          TerminalTopBar(
            isRefreshing = state.isRefreshing,
            pollInterval = state.pollInterval,
            isOffline = state.anyOfflineError,
            isDarkTheme = state.isDarkTheme,
            onStatusClick = { viewModel.setShowFeedInfoSheet(true) },
            onRefreshClick = { viewModel.refreshNow() },
            onToggleTheme = { viewModel.toggleTheme() },
            onSettingsClick = { viewModel.setShowSettingsSheet(true) },
          )

          Box(modifier = Modifier.weight(1f)) {
            Crossfade(
              targetState = state.currentTab,
              animationSpec = tween(180),
              label = "tab_crossfade",
            ) { tab ->
              when (tab) {
                TerminalTab.CHART -> ChartDeskScreen(
                  state = state,
                  isExpanded = isExpanded,
                  onSelectSymbol = viewModel::selectSymbol,
                  onOpenAddStock = { viewModel.setShowAddStockSheet(true) },
                  onSelectRange = viewModel::selectRange,
                  onToggleChartStyle = viewModel::toggleChartStyle,
                  onToggleInspectMode = viewModel::toggleInspectMode,
                  onToggleChartTheme = viewModel::toggleChartTheme,
                  onUpdateOverlays = viewModel::updateOverlays,
                  onToggleTrendSignalFilter = {
                    viewModel.updateSignalConfig { it.copy(filterSignalsByTrend = !it.filterSignalsByTrend) }
                  },
                  onToggleAllTickersFeed = viewModel::toggleAllTickersInChartFeed,
                  onClearChartSignals = viewModel::clearChartSignals,
                  onRestoreChartSignals = viewModel::restoreChartSignals,
                  onFocusSignal = viewModel::focusSignal,
                  onConsumeFocus = viewModel::consumeFocusRequest,
                  onRetry = viewModel::refreshNow,
                  onRefreshStockFearGreed = viewModel::refreshStockFearGreed,
                  onStocksSubTabChange = viewModel::setStocksSubTab,
                  onRefreshDailyVolume = { viewModel.refreshDailyVolume(state.selectedSymbol) },
                  onRefreshDividends = { viewModel.refreshQuarterlyDividends(state.selectedSymbol) },
                  onRefreshLongShort = { viewModel.refreshLongShort(state.selectedSymbol) },
                  onScanStockWithAi = { viewModel.scanStockWithAi(state.selectedSymbol) },
                  onCancelStockAiScan = { viewModel.cancelStockAiScan(state.selectedSymbol) },
                  onPredictPrice = { viewModel.predictStockPrice(state.selectedSymbol) },
                  onCancelPredictPrice = { viewModel.cancelPricePrediction(state.selectedSymbol) },
                  onOpenFeedInfo = { viewModel.setShowFeedInfoSheet(true) },
                )

                TerminalTab.CRYPTO -> ChartDeskScreen(
                  state = state,
                  isExpanded = isExpanded,
                  isCryptoMode = true,
                  onSelectSymbol = viewModel::selectCryptoSymbol,
                  onOpenAddStock = { viewModel.setShowAddCryptoSheet(true) },
                  onSelectRange = viewModel::selectRange,
                  onToggleChartStyle = viewModel::toggleChartStyle,
                  onToggleInspectMode = viewModel::toggleInspectMode,
                  onToggleChartTheme = viewModel::toggleChartTheme,
                  onUpdateOverlays = viewModel::updateOverlays,
                  onToggleTrendSignalFilter = {
                    viewModel.updateSignalConfig { it.copy(filterSignalsByTrend = !it.filterSignalsByTrend) }
                  },
                  onToggleAllTickersFeed = viewModel::toggleAllCryptoInChartFeed,
                  onClearChartSignals = viewModel::clearCryptoSignals,
                  onRestoreChartSignals = viewModel::restoreCryptoSignals,
                  onFocusSignal = viewModel::focusCryptoSignal,
                  onConsumeFocus = viewModel::consumeFocusRequest,
                  onRetry = viewModel::refreshNow,
                  onRefreshFearGreed = viewModel::refreshCryptoFearGreed,
                  onRefreshCryptoMacro = viewModel::refreshCryptoMacroMetrics,
                  onRefreshBullPeak = viewModel::refreshBullMarketPeakSignals,
                  onRefreshLiquidations = viewModel::refreshCryptoLiquidations,
                  onScanStockWithAi = { viewModel.scanCryptoWithAi(state.selectedCryptoSymbol) },
                  onCancelStockAiScan = { viewModel.cancelStockAiScan(state.selectedCryptoSymbol) },
                  onPredictPrice = { viewModel.predictCryptoPrice(state.selectedCryptoSymbol) },
                  onCancelPredictPrice = { viewModel.cancelPricePrediction(state.selectedCryptoSymbol) },
                  onOpenFeedInfo = { viewModel.setShowFeedInfoSheet(true) },
                )

                TerminalTab.OPTIONS -> OptionsDepthScreen(
                  state = state,
                  onSelectSymbol = viewModel::selectSymbol,
                  onOpenAddStock = { viewModel.setShowAddStockSheet(true) },
                  onSelectExpiration = viewModel::selectOptionExpiration,
                  onSelectSide = viewModel::selectOptionSide,
                  onToggleAllStrikes = viewModel::toggleShowAllStrikes,
                  onRefreshOptions = viewModel::refreshSelectedOptions,
                  onRefreshIvRank = { viewModel.refreshIvRank(state.selectedSymbol) },
                  onOpenContractChart = viewModel::openOptionContractChart,
                  onSelectContractChartRange = viewModel::selectOptionChartRange,
                  onRefreshContractChart = viewModel::refreshOptionContractChart,
                  onCloseContractChart = viewModel::closeOptionContractChart,
                  onToggleChartTheme = viewModel::toggleChartTheme,
                  onOpenFeedInfo = { viewModel.setShowFeedInfoSheet(true) },
                )

                TerminalTab.NEWS -> NewsEarningsScreen(
                  state = state,
                  onViewModeChange = viewModel::setNewsViewMode,
                  onTickerFilterChange = viewModel::setNewsTickerFilter,
                  onToggleHighImpactOnly = viewModel::toggleHighImpactNewsOnly,
                  onSelectSymbolToChart = { sym ->
                    if (sym.isCrypto) {
                      viewModel.selectCryptoSymbol(sym)
                      viewModel.selectTab(TerminalTab.CRYPTO)
                    } else {
                      viewModel.selectSymbol(sym)
                      viewModel.selectTab(TerminalTab.CHART)
                    }
                  },
                  onRefresh = viewModel::refreshNewsAndEarnings,
                  onOpenFeedInfo = { viewModel.setShowFeedInfoSheet(true) },
                )

                TerminalTab.SIGNALS -> SignalsScannerScreen(
                  state = state,
                  onFilterChange = viewModel::setSignalFilter,
                  onToggleTrendSignalFilter = {
                    viewModel.updateSignalConfig { it.copy(filterSignalsByTrend = !it.filterSignalsByTrend) }
                  },
                  onFocusSignal = viewModel::focusSignal,
                  onClearSignals = viewModel::clearSignalsTab,
                  onRestoreSignals = viewModel::restoreClearedSignals,
                  onOpenFeedInfo = { viewModel.setShowFeedInfoSheet(true) },
                )

                TerminalTab.OVERVIEW -> OverviewDeskScreen(
                  state = state,
                  onSelectSymbolToChart = { sym ->
                    viewModel.selectSymbol(sym)
                    viewModel.selectTab(TerminalTab.CHART)
                  },
                  onOpenAddStock = { viewModel.setShowAddStockSheet(true) },
                  onRetry = viewModel::refreshNow,
                  onOpenFeedInfo = { viewModel.setShowFeedInfoSheet(true) },
                )
              }
            }
          }
        }
      }
    }
  }

  if (state.showSettingsSheet) {
    SettingsBottomSheet(
      state = state,
      onDismiss = { viewModel.setShowSettingsSheet(false) },
      onPollIntervalChange = viewModel::setPollInterval,
      onChartStyleChange = viewModel::setChartStyle,
      onToggleExtendedHours = viewModel::toggleExtendedHours,
      onToggleTheme = viewModel::toggleTheme,
      onToggleChartTheme = viewModel::toggleChartTheme,
      onUpdateOverlays = viewModel::updateOverlays,
      onUpdateSignalConfig = viewModel::updateSignalConfig,
    )
  }

  if (state.showAddStockSheet) {
    AddStockBottomSheet(
      state = state,
      onDismiss = { viewModel.setShowAddStockSheet(false) },
      onSearchQueryChange = viewModel::onSearchQueryChange,
      onSubmitTicker = viewModel::addTickerByInput,
      onAddSymbol = { sym -> viewModel.addSymbol(sym, validateLive = false) },
      onRemoveSymbol = viewModel::removeSymbol,
      onResetDefaults = viewModel::resetWatchlistToDefaults,
    )
  }

  if (state.showAddCryptoSheet) {
    AddCryptoBottomSheet(
      state = state,
      onDismiss = { viewModel.setShowAddCryptoSheet(false) },
      onSearchQueryChange = viewModel::onCryptoSearchQueryChange,
      onSubmitTicker = viewModel::addCryptoByInput,
      onAddSymbol = { sym -> viewModel.addCryptoSymbol(sym, validateLive = false) },
      onRemoveSymbol = viewModel::removeCryptoSymbol,
      onResetDefaults = viewModel::resetCryptoWatchlistToDefaults,
    )
  }

  if (state.showFeedInfoSheet) {
    FeedInfoDialog(
      state = state,
      onDismiss = { viewModel.setShowFeedInfoSheet(false) },
      onRefreshNow = viewModel::refreshNow,
    )
  }
}
