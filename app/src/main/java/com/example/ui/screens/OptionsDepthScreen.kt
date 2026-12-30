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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.OptionChartRange
import com.example.model.OptionContract
import com.example.model.OptionSide
import com.example.model.OptionsChainState
import com.example.model.TopOfBookQuote
import com.example.model.WatchedSymbol
import com.example.ui.components.FeedDisclaimerFooter
import com.example.ui.components.GammaExposureCard
import com.example.ui.components.IvRankCard
import com.example.ui.components.OpenInterestVolumeCard
import com.example.ui.components.OptionContractChartDialog
import com.example.ui.components.PutCallRatioCard
import com.example.ui.components.TickerSelectorStrip
import com.example.ui.theme.MarketTheme
import com.example.ui.theme.MonoFontFamily
import com.example.util.Formatters
import com.example.viewmodel.MarketUiState
import java.util.Locale
import kotlin.math.abs

@Composable
fun OptionsDepthScreen(
  state: MarketUiState,
  onSelectSymbol: (WatchedSymbol) -> Unit,
  onOpenAddStock: () -> Unit,
  onSelectExpiration: (Long) -> Unit,
  onSelectSide: (OptionSide) -> Unit,
  onToggleAllStrikes: () -> Unit,
  onRefreshOptions: () -> Unit,
  onRefreshIvRank: () -> Unit = {},
  onOpenContractChart: (OptionContract) -> Unit = {},
  onSelectContractChartRange: (OptionChartRange) -> Unit = {},
  onRefreshContractChart: () -> Unit = {},
  onCloseContractChart: () -> Unit = {},
  onToggleChartTheme: () -> Unit = {},
  onOpenFeedInfo: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  val chain = state.selectedOptionsChain
  val snapshot = state.selectedSnapshot
  val spotPrice = if (chain.underlyingPrice > 0.0) chain.underlyingPrice else snapshot.lastPrice
  val contracts = if (state.selectedOptionSide == OptionSide.CALL) chain.calls else chain.puts

  val displayedContracts = remember(contracts, spotPrice, state.showAllStrikes) {
    if (state.showAllStrikes || contracts.size <= 24 || spotPrice <= 0.0) {
      contracts
    } else {
      val atmIdx = contracts.indices.minByOrNull { abs(contracts[it].strike - spotPrice) } ?: 0
      val from = (atmIdx - 11).coerceAtLeast(0)
      val to = (atmIdx + 12).coerceAtMost(contracts.size - 1)
      contracts.subList(from, to + 1)
    }
  }

  val atmStrike = remember(displayedContracts, spotPrice) {
    if (spotPrice <= 0.0 || displayedContracts.isEmpty()) null
    else displayedContracts.minByOrNull { abs(it.strike - spotPrice) }?.strike
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Prominent Current Price & Day Range Card right at the top when opening Options
    item {
      CurrentPriceRangeCard(
        snapshot = snapshot,
        spotPrice = spotPrice,
        modifier = Modifier.padding(horizontal = 16.dp),
      )
    }

    item {
      TickerSelectorStrip(
        watchlist = state.watchlist,
        snapshots = state.snapshots,
        selectedSymbol = state.selectedSymbol,
        onSelect = onSelectSymbol,
        onAddClick = onOpenAddStock,
      )
    }

    // Level 1 Top-of-Book & Level 2 Depth Transparency Card
    item {
      MarketDepthCard(
        topOfBook = chain.topOfBook,
        fallbackPrice = snapshot.lastPrice,
        isLoading = chain.isLoading && !chain.hasData,
        modifier = Modifier.padding(horizontal = 16.dp),
      )
    }

    // Expiration Date Chips
    if (chain.expirationDates.isNotEmpty()) {
      item {
        LazyRow(
          contentPadding = PaddingValues(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          items(chain.expirationDates.take(12), key = { it }) { expSec ->
            val selected = expSec == chain.selectedExpiration
            Box(
              modifier = Modifier
                .height(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { onSelectExpiration(expSec) }
                .testTag("opt_exp_$expSec"),
              contentAlignment = Alignment.Center,
            ) {
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .background(
                    if (selected) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surface
                  )
                  .padding(horizontal = 12.dp, vertical = 7.dp),
              ) {
                Text(
                  text = Formatters.optionExpiry(expSec),
                  style = MaterialTheme.typography.labelMedium.copy(
                    color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  ),
                )
              }
            }
          }
        }
      }
    }

    // Calls / Puts Toggle & Strike Window Toggle
    item {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OptionSideToggle(
          label = "${stringResource(R.string.options_calls)} (${chain.calls.size})",
          selected = state.selectedOptionSide == OptionSide.CALL,
          accent = market.bullish,
          container = market.bullishContainer,
          onClick = { onSelectSide(OptionSide.CALL) },
          modifier = Modifier
            .weight(1f)
            .testTag("opt_side_calls"),
        )
        OptionSideToggle(
          label = "${stringResource(R.string.options_puts)} (${chain.puts.size})",
          selected = state.selectedOptionSide == OptionSide.PUT,
          accent = market.bearish,
          container = market.bearishContainer,
          onClick = { onSelectSide(OptionSide.PUT) },
          modifier = Modifier
            .weight(1f)
            .testTag("opt_side_puts"),
        )
        Box(
          modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onToggleAllStrikes)
            .padding(horizontal = 12.dp)
            .testTag("opt_strikes_toggle"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = if (state.showAllStrikes) "All" else "±12 ATM",
            style = MaterialTheme.typography.labelMedium.copy(
              color = MaterialTheme.colorScheme.secondary,
              fontWeight = FontWeight.Bold,
            ),
          )
        }
      }
    }

    // Main Options Table State
    when {
      chain.isLoading && !chain.hasData -> {
        item {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, market.subtleBorder),
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp),
          ) {
            Column(
              modifier = Modifier.padding(32.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              CircularProgressIndicator(
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(28.dp),
                strokeWidth = 2.5.dp,
              )
              Text(
                text = "Loading live ${state.selectedSymbol.ticker} options chain…",
                style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
              )
            }
          }
        }
      }

      chain.errorMessage != null && !chain.hasData -> {
        item {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = market.bearishContainer,
            border = BorderStroke(1.dp, market.bearish.copy(alpha = 0.4f)),
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp),
          ) {
            Column(
              modifier = Modifier.padding(20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = market.bearish,
                modifier = Modifier.size(28.dp),
              )
              Text(
                text = "Options chain unavailable",
                style = MaterialTheme.typography.titleSmall.copy(color = market.bearish),
              )
              Text(
                text = chain.errorMessage,
                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                textAlign = TextAlign.Center,
              )
              Spacer(modifier = Modifier.height(2.dp))
              Button(
                onClick = onRefreshOptions,
                modifier = Modifier.testTag("options_retry_button"),
              ) {
                Text(text = stringResource(R.string.error_retry))
              }
            }
          }
        }
      }

      displayedContracts.isNotEmpty() -> {
        item(key = "options_strike_scroll_card") {
          val isCallsSelected = state.selectedOptionSide == OptionSide.CALL
          OptionsStrikeListCard(
            symbolTicker = state.selectedSymbol.ticker,
            expirationSec = chain.selectedExpiration ?: 0L,
            isCallsSelected = isCallsSelected,
            contracts = displayedContracts,
            atmStrike = atmStrike,
            spotPrice = spotPrice,
            onOpenContractChart = onOpenContractChart,
            modifier = Modifier.padding(horizontal = 16.dp),
          )
        }

        item {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              imageVector = Icons.Outlined.Info,
              contentDescription = null,
              tint = market.textMuted,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = stringResource(R.string.options_delta_note),
              style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted, fontSize = 11.sp),
            )
          }
        }
      }
    }

    if (chain.hasData) {
      item(key = "options_pcr_section") {
        PutCallRatioCard(
          chain = chain,
          spotPrice = spotPrice,
          modifier = Modifier.padding(horizontal = 16.dp),
        )
      }

      item(key = "options_oi_volume_section") {
        OpenInterestVolumeCard(
          chain = chain,
          spotPrice = spotPrice,
          modifier = Modifier.padding(horizontal = 16.dp),
        )
      }

      item(key = "options_gex_section") {
        GammaExposureCard(
          chain = chain,
          spotPrice = spotPrice,
          modifier = Modifier.padding(horizontal = 16.dp),
        )
      }
    }

    item(key = "options_iv_rank_section") {
      IvRankCard(
        symbol = state.selectedSymbol.ticker,
        chain = chain,
        spotPrice = spotPrice,
        ivState = state.selectedIvRank,
        onRefresh = onRefreshIvRank,
        modifier = Modifier.padding(horizontal = 16.dp),
      )
    }

    item {
      FeedDisclaimerFooter(
        onInfoClick = onOpenFeedInfo,
        modifier = Modifier.padding(horizontal = 8.dp),
      )
    }
  }

  val activeContract = state.selectedOptionContract
  if (activeContract != null) {
    OptionContractChartDialog(
      underlyingTicker = state.selectedSymbol.ticker,
      spotPrice = spotPrice,
      contract = activeContract,
      chartState = state.optionContractChart,
      isChartDarkTheme = state.isChartDarkTheme,
      onToggleChartTheme = onToggleChartTheme,
      onSelectRange = onSelectContractChartRange,
      onRefresh = onRefreshContractChart,
      onDismiss = onCloseContractChart,
    )
  }
}

@Composable
private fun CurrentPriceRangeCard(
  snapshot: com.example.model.TickerSnapshot,
  spotPrice: Double,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  val activePrice = if (spotPrice > 0.0) spotPrice else snapshot.lastPrice
  val isPos = snapshot.change >= 0.0
  val changeColor = if (snapshot.hasData) {
    if (isPos) market.bullish else market.bearish
  } else {
    market.textMuted
  }
  val hasRange = snapshot.hasData && snapshot.dayHigh > snapshot.dayLow
  val progress = if (hasRange && activePrice > 0.0) {
    ((activePrice - snapshot.dayLow) / (snapshot.dayHigh - snapshot.dayLow)).toFloat().coerceIn(0f, 1f)
  } else 0.5f

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
    modifier = modifier
      .fillMaxWidth()
      .testTag("options_price_range_card"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "${snapshot.watched.ticker} ${stringResource(R.string.options_title)}",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .padding(horizontal = 5.dp, vertical = 1.dp),
            ) {
              Text(
                text = snapshot.exchangeName,
                style = MaterialTheme.typography.labelSmall.copy(
                  color = MaterialTheme.colorScheme.secondary,
                  fontSize = 9.sp,
                ),
              )
            }
          }
          Text(
            text = snapshot.displayName,
            style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(1.dp)) {
          Text(
            text = if (activePrice > 0.0) Formatters.price(activePrice) else "$--.--",
            style = MaterialTheme.typography.titleLarge.copy(
              fontFamily = MonoFontFamily,
              fontWeight = FontWeight.Bold,
            ),
          )
          Text(
            text = if (snapshot.hasData) {
              "${Formatters.signedChange(snapshot.change)} (${Formatters.signedPercent(snapshot.changePercent)})"
            } else "Loading…",
            style = MaterialTheme.typography.labelSmall.copy(
              color = changeColor,
              fontWeight = FontWeight.Bold,
            ),
          )
        }
      }

      if (hasRange) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "LOW ${Formatters.price(snapshot.dayLow)}",
              style = MaterialTheme.typography.labelSmall.copy(
                color = market.bearish,
                fontWeight = FontWeight.Bold,
              ),
            )
            Text(
              text = "DAY PRICE RANGE",
              style = MaterialTheme.typography.labelSmall.copy(
                color = market.textMuted,
                fontSize = 9.sp,
              ),
            )
            Text(
              text = "HIGH ${Formatters.price(snapshot.dayHigh)}",
              style = MaterialTheme.typography.labelSmall.copy(
                color = market.bullish,
                fontWeight = FontWeight.Bold,
              ),
            )
          }
          LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
              .fillMaxWidth()
              .height(6.dp)
              .clip(RoundedCornerShape(3.dp)),
            color = changeColor,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Prev ${if (snapshot.hasData) Formatters.price(snapshot.previousClose) else "--"}",
          style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
        )
        Text(
          text = "Open ${if (snapshot.hasData) Formatters.price(snapshot.openPrice) else "--"}",
          style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
        )
        val or15 = snapshot.openingRange15m
        Text(
          text = if (or15 != null) "OR ${Formatters.pricePlain(or15.low)}–${Formatters.pricePlain(or15.high)}" else "OR --",
          style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.secondary),
        )
      }
    }
  }
}

@Composable
private fun MarketDepthCard(
  topOfBook: TopOfBookQuote,
  fallbackPrice: Double,
  isLoading: Boolean,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, market.subtleBorder),
    modifier = modifier.fillMaxWidth(),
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
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Layers,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = stringResource(R.string.depth_title),
            style = MaterialTheme.typography.titleMedium,
          )
        }
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        ) {
          Text(
            text = if (topOfBook.hasBidAsk) "LEVEL 1 NBBO" else "L2 UNAVAILABLE",
            style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
          )
        }
      }

      if (topOfBook.hasBidAsk) {
        val bidSz = (topOfBook.bidSize ?: 0L).coerceAtLeast(0L)
        val askSz = (topOfBook.askSize ?: 0L).coerceAtLeast(0L)
        val totalSz = (bidSz + askSz).coerceAtLeast(1L)
        val bidRatio = if (bidSz + askSz > 0L) (bidSz.toFloat() / totalSz.toFloat()).coerceIn(0.08f, 0.92f) else 0.5f

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("BID", style = MaterialTheme.typography.labelSmall.copy(color = market.bullish))
            Text(
              text = topOfBook.bid?.let { Formatters.price(it) } ?: "--",
              style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = MonoFontFamily,
                color = market.bullish,
                fontWeight = FontWeight.Bold,
              ),
            )
            Text(
              text = "Size: ${topOfBook.bidSize ?: "--"}",
              style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
            )
          }

          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text("SPREAD", style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted))
            Text(
              text = topOfBook.spread?.let { "$${String.format(Locale.US, "%.2f", it)}" } ?: "--",
              style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
            )
            Text(
              text = topOfBook.spreadPercent?.let { "${String.format(Locale.US, "%.3f", it)}%" } ?: "Last ${Formatters.price(fallbackPrice)}",
              style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
            )
          }

          Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("ASK", style = MaterialTheme.typography.labelSmall.copy(color = market.bearish))
            Text(
              text = topOfBook.ask?.let { Formatters.price(it) } ?: "--",
              style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = MonoFontFamily,
                color = market.bearish,
                fontWeight = FontWeight.Bold,
              ),
            )
            Text(
              text = "Size: ${topOfBook.askSize ?: "--"}",
              style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
            )
          }
        }

        // Visual Bid vs Ask Imbalance Bar
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp)),
        ) {
          Box(
            modifier = Modifier
              .weight(bidRatio)
              .height(6.dp)
              .background(market.bullish),
          )
          Box(
            modifier = Modifier
              .weight(1f - bidRatio)
              .height(6.dp)
              .background(market.bearish),
          )
        }
      } else if (!isLoading) {
        Text(
          text = "Top-of-book bid/ask quotes are unavailable outside active quote sessions or when blocked by the feed.",
          style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
        )
      }

      HorizontalDivider(color = market.subtleBorder)
      Text(
        text = stringResource(R.string.depth_l2_notice),
        style = MaterialTheme.typography.bodySmall.copy(
          color = market.textMuted,
          fontSize = 11.sp,
        ),
      )
    }
  }
}

@Composable
private fun OptionSideToggle(
  label: String,
  selected: Boolean,
  accent: Color,
  container: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .height(48.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(if (selected) container else MaterialTheme.colorScheme.surfaceContainerHigh)
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.titleSmall.copy(
        color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.Bold,
      ),
      maxLines = 1,
    )
  }
}

@Composable
private fun OptionsStrikeListCard(
  symbolTicker: String,
  expirationSec: Long,
  isCallsSelected: Boolean,
  contracts: List<OptionContract>,
  atmStrike: Double?,
  spotPrice: Double,
  onOpenContractChart: (OptionContract) -> Unit,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  val listState = rememberLazyListState()
  val atmIndex = remember(contracts, atmStrike) {
    if (atmStrike == null) 0
    else contracts.indexOfFirst { it.strike == atmStrike }.coerceAtLeast(0)
  }

  LaunchedEffect(symbolTicker, expirationSec, isCallsSelected, contracts.size) {
    if (contracts.isNotEmpty()) {
      listState.scrollToItem((atmIndex - 2).coerceAtLeast(0))
    }
  }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, market.subtleBorder),
    modifier = modifier
      .fillMaxWidth()
      .testTag("options_strike_list_card"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      // Compact Legend + Strike Count Row
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Box(
              modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(market.bearishContainer),
            )
            Text(
              text = if (isCallsSelected) "Above (ITM)" else "Above (OTM)",
              style = MaterialTheme.typography.labelSmall.copy(
                color = market.bearish,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
              ),
              maxLines = 1,
            )
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Box(
              modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(market.bullishContainer),
            )
            Text(
              text = if (isCallsSelected) "Below (OTM)" else "Below (ITM)",
              style = MaterialTheme.typography.labelSmall.copy(
                color = market.bullish,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
              ),
              maxLines = 1,
            )
          }
        }
        Text(
          text = "${contracts.size} strikes • Scroll",
          style = MaterialTheme.typography.labelSmall.copy(
            color = MaterialTheme.colorScheme.secondary,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
          ),
          maxLines = 1,
        )
      }

      OptionsTableHeader(
        modifier = Modifier
          .background(MaterialTheme.colorScheme.surfaceContainerLow)
          .padding(horizontal = 2.dp, vertical = 4.dp),
      )
      HorizontalDivider(color = market.subtleBorder)

      // Compact scrollable strikes viewport (shows ~5 rows at once, scroll through all strikes)
      val listHeight = (contracts.size.coerceIn(1, 5) * 48).dp
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(listHeight),
      ) {
        LazyColumn(
          state = listState,
          modifier = Modifier
            .fillMaxSize()
            .testTag("options_strike_scroll_list"),
        ) {
          items(
            items = contracts,
            key = { it.contractSymbol.ifBlank { "${it.side}_${it.strike}_${it.expirationSec}" } },
          ) { contract ->
            val isAtm = atmStrike != null && contract.strike == atmStrike
            OptionRowCard(
              contract = contract,
              isAtm = isAtm,
              spotPrice = spotPrice,
              onClick = { onOpenContractChart(contract) },
            )
          }
        }

        // Subtle right-edge scroll position indicator when list exceeds viewport
        if (contracts.size > 5) {
          val firstIdx = listState.firstVisibleItemIndex
          val maxFirst = (contracts.size - 5).coerceAtLeast(1)
          val fraction = (firstIdx.toFloat() / maxFirst.toFloat()).coerceIn(0f, 1f)
          val thumbFraction = (5f / contracts.size.toFloat()).coerceIn(0.14f, 0.65f)
          Box(
            modifier = Modifier
              .align(Alignment.CenterEnd)
              .padding(end = 2.dp, top = 4.dp, bottom = 4.dp)
              .width(3.dp)
              .fillMaxHeight()
              .clip(RoundedCornerShape(2.dp))
              .background(market.subtleBorder.copy(alpha = 0.35f)),
          ) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(thumbFraction)
                .align(
                  when {
                    fraction < 0.33f -> Alignment.TopCenter
                    fraction > 0.66f -> Alignment.BottomCenter
                    else -> Alignment.Center
                  }
                )
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun OptionsTableHeader(modifier: Modifier = Modifier) {
  val muted = MarketTheme.colors.textMuted
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 10.dp, vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text("STRIKE", style = MaterialTheme.typography.labelSmall.copy(color = muted, fontSize = 9.5.sp), modifier = Modifier.weight(1.05f))
    Text("BS Δ", style = MaterialTheme.typography.labelSmall.copy(color = muted, fontSize = 9.5.sp), modifier = Modifier.weight(0.72f), textAlign = TextAlign.End)
    Text("BID / ASK", style = MaterialTheme.typography.labelSmall.copy(color = muted, fontSize = 9.5.sp), modifier = Modifier.weight(1.55f), textAlign = TextAlign.End)
    Text("VOL", style = MaterialTheme.typography.labelSmall.copy(color = muted, fontSize = 9.5.sp), modifier = Modifier.weight(0.78f), textAlign = TextAlign.End)
    Text("OI", style = MaterialTheme.typography.labelSmall.copy(color = muted, fontSize = 9.5.sp), modifier = Modifier.weight(0.85f), textAlign = TextAlign.End)
  }
}

@Composable
private fun OptionRowCard(
  contract: OptionContract,
  isAtm: Boolean,
  spotPrice: Double,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  val isCall = contract.side == OptionSide.CALL
  val isPriceAboveStrike = if (spotPrice > 0.0) {
    spotPrice > contract.strike
  } else {
    if (isCall) contract.inTheMoney else !contract.inTheMoney
  }
  val bgColor = if (isPriceAboveStrike) {
    market.bearishContainer.copy(alpha = 0.78f)
  } else {
    market.bullishContainer.copy(alpha = 0.78f)
  }
  val borderColor = when {
    isAtm -> MaterialTheme.colorScheme.secondary
    isPriceAboveStrike -> market.bearish.copy(alpha = 0.35f)
    else -> market.bullish.copy(alpha = 0.35f)
  }
  val accentColor = if (isPriceAboveStrike) market.bearish else market.bullish

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(0.dp),
    color = bgColor,
    border = if (isAtm) BorderStroke(1.2.dp, borderColor) else null,
    modifier = modifier
      .fillMaxWidth()
      .height(48.dp)
      .testTag("opt_row_${contract.side.name.lowercase(Locale.US)}_${Formatters.strike(contract.strike)}"),
  ) {
    Column(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f)
          .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1.05f), verticalArrangement = Arrangement.spacedBy(0.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            Text(
              text = "$${Formatters.strike(contract.strike)}",
              style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = accentColor,
                fontFamily = MonoFontFamily,
              ),
              maxLines = 1,
            )
            if (isAtm) {
              Text(
                text = "ATM",
                style = MaterialTheme.typography.labelSmall.copy(
                  color = MaterialTheme.colorScheme.secondary,
                  fontSize = 7.5.sp,
                  fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
              )
            }
          }
          Text(
            text = "IV ${Formatters.ivPercent(contract.impliedVolatility)}",
            style = MaterialTheme.typography.labelSmall.copy(
              color = market.textMuted,
              fontSize = 8.5.sp,
            ),
            maxLines = 1,
          )
        }

        Text(
          text = Formatters.delta(contract.delta),
          style = MaterialTheme.typography.labelMedium.copy(
            color = if (contract.delta != null) accentColor else market.textMuted,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            fontFamily = MonoFontFamily,
          ),
          modifier = Modifier.weight(0.72f),
          textAlign = TextAlign.End,
          maxLines = 1,
        )

        Column(modifier = Modifier.weight(1.55f), horizontalAlignment = Alignment.End) {
          Text(
            text = "${Formatters.pricePlain(contract.bid)} / ${Formatters.pricePlain(contract.ask)}",
            style = MaterialTheme.typography.labelMedium.copy(
              color = accentColor,
              fontWeight = FontWeight.SemiBold,
              fontSize = 11.sp,
              fontFamily = MonoFontFamily,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "L ${Formatters.pricePlain(contract.lastPrice)}",
            style = MaterialTheme.typography.labelSmall.copy(
              color = market.textMuted,
              fontSize = 8.5.sp,
              fontFamily = MonoFontFamily,
            ),
            maxLines = 1,
          )
        }

        Text(
          text = Formatters.compactVolume(contract.volume),
          style = MaterialTheme.typography.labelMedium.copy(
            fontSize = 11.sp,
            fontFamily = MonoFontFamily,
          ),
          modifier = Modifier.weight(0.78f),
          textAlign = TextAlign.End,
          maxLines = 1,
        )

        Text(
          text = Formatters.compactVolume(contract.openInterest),
          style = MaterialTheme.typography.labelMedium.copy(
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            fontFamily = MonoFontFamily,
          ),
          modifier = Modifier.weight(0.85f),
          textAlign = TextAlign.End,
          maxLines = 1,
        )
      }
      if (!isAtm) {
        HorizontalDivider(color = borderColor, thickness = 0.6.dp)
      }
    }
  }
}
