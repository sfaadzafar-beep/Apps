package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CurrencyBitcoin
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.EarningsEvent
import com.example.model.EarningsQuarterResult
import com.example.model.NewsArticle
import com.example.model.NewsImpactTag
import com.example.model.NewsViewMode
import com.example.model.WatchedSymbol
import com.example.ui.components.FeedDisclaimerFooter
import com.example.ui.theme.MarketTheme
import com.example.ui.theme.MonoFontFamily
import com.example.util.Formatters
import com.example.viewmodel.MarketUiState
import java.util.Locale

@Composable
fun NewsEarningsScreen(
  state: MarketUiState,
  onViewModeChange: (NewsViewMode) -> Unit,
  onTickerFilterChange: (String?) -> Unit,
  onToggleHighImpactOnly: () -> Unit,
  onSelectSymbolToChart: (WatchedSymbol) -> Unit,
  onRefresh: () -> Unit,
  onOpenFeedInfo: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val market = MarketTheme.colors
  val ne = state.newsEarnings
  val watchlistByTicker = remember(state.watchlist, state.cryptoWatchlist) {
    buildMap {
      state.watchlist.forEach { put(it.ticker.uppercase(), it) }
      state.cryptoWatchlist.forEach {
        put(it.ticker.uppercase(), it)
        put(it.displayTicker.uppercase(), it)
      }
    }
  }

  val filteredArticles = remember(ne.articles, ne.selectedTickerFilter, ne.highImpactOnly) {
    ne.articles.filter { article ->
      val filter = ne.selectedTickerFilter
      val shortFilter = filter?.removeSuffix("-USD")
      val matchesTicker = filter == null ||
        article.relatedTickers.any {
          it.equals(filter, ignoreCase = true) ||
            (shortFilter != null && it.equals(shortFilter, ignoreCase = true))
        } ||
        article.title.contains(filter, ignoreCase = true) ||
        (shortFilter != null && shortFilter != filter && article.title.contains(shortFilter, ignoreCase = true))
      val matchesImpact = !ne.highImpactOnly ||
        article.impactTag != NewsImpactTag.MARKET ||
        article.isDirectPriceImpact ||
        article.isCryptoDirectPriceImpact
      matchesTicker && matchesImpact
    }
  }

  val govArticles = remember(filteredArticles) {
    filteredArticles
      .filter { it.isGovRelated }
      .sortedWith(compareByDescending<NewsArticle> { it.isDirectPriceImpact }.thenByDescending { it.publishedSec })
  }

  val cryptoArticles = remember(filteredArticles) {
    filteredArticles
      .filter { it.isCryptoRelated }
      .sortedWith(compareByDescending<NewsArticle> { it.isCryptoDirectPriceImpact }.thenByDescending { it.publishedSec })
  }

  val filteredEarnings = remember(ne.earnings, ne.selectedTickerFilter) {
    if (ne.selectedTickerFilter == null) ne.earnings
    else ne.earnings.filter { it.symbol.equals(ne.selectedTickerFilter, ignoreCase = true) }
  }

  fun openArticle(url: String) {
    runCatching {
      val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
      context.startActivity(intent)
    }
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Header
    item {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.news_title),
            style = MaterialTheme.typography.headlineMedium,
          )
          if (ne.lastUpdatedMs > 0L) {
            Text(
              text = Formatters.lastSyncTime(ne.lastUpdatedMs),
              style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
            )
          }
        }
        Text(
          text = stringResource(R.string.news_subtitle),
          style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
        )
      }
    }

    // View Mode Segmented Pills: All / News / Fed/Gov / Crypto / Earnings
    item {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        listOf(
          Triple(NewsViewMode.ALL, stringResource(R.string.news_mode_all), null),
          Triple(NewsViewMode.NEWS, stringResource(R.string.news_mode_news), filteredArticles.size),
          Triple(NewsViewMode.GOV, stringResource(R.string.news_mode_gov), govArticles.size),
          Triple(NewsViewMode.CRYPTO, stringResource(R.string.news_mode_crypto), cryptoArticles.size),
          Triple(NewsViewMode.EARNINGS, stringResource(R.string.news_mode_earnings), filteredEarnings.size),
        ).forEach { (mode, label, count) ->
          val selected = ne.selectedViewMode == mode
          val isImpactTab = mode == NewsViewMode.GOV || mode == NewsViewMode.CRYPTO
          val directCount = when (mode) {
            NewsViewMode.GOV -> govArticles.count { it.isDirectPriceImpact }
            NewsViewMode.CRYPTO -> cryptoArticles.count { it.isCryptoDirectPriceImpact }
            else -> 0
          }
          val bg = when {
            selected && isImpactTab && directCount > 0 -> market.bearishContainer
            selected -> MaterialTheme.colorScheme.secondaryContainer
            else -> MaterialTheme.colorScheme.surface
          }
          val fg = when {
            selected && isImpactTab && directCount > 0 -> market.bearish
            selected -> MaterialTheme.colorScheme.secondary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
          }
          Box(
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(bg)
              .clickable { onViewModeChange(mode) }
              .testTag("news_mode_${mode.name.lowercase()}"),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                  color = fg,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  fontSize = 10.5.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (count != null) {
                Text(
                  text = if (isImpactTab && directCount > 0) "$count ($directCount!)" else count.toString(),
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = if (isImpactTab && directCount > 0) market.bearish else fg.copy(alpha = 0.78f),
                    fontSize = 8.5.sp,
                    fontWeight = if (isImpactTab && directCount > 0) FontWeight.Bold else FontWeight.Normal,
                  ),
                  maxLines = 1,
                )
              }
            }
          }
        }
      }
    }

    // Ticker & High-Impact Filter Strip
    item {
      LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        item {
          FilterChip(
            selected = ne.selectedTickerFilter == null,
            onClick = { onTickerFilterChange(null) },
            label = { Text("All", style = MaterialTheme.typography.labelMedium) },
            modifier = Modifier
              .height(48.dp)
              .testTag("news_filter_all"),
          )
        }
        val filterSymbols = if (ne.selectedViewMode == NewsViewMode.CRYPTO) state.cryptoWatchlist else state.watchlist
        items(filterSymbols, key = { it.ticker }) { sym ->
          FilterChip(
            selected = ne.selectedTickerFilter == sym.ticker,
            onClick = {
              onTickerFilterChange(if (ne.selectedTickerFilter == sym.ticker) null else sym.ticker)
            },
            label = { Text(sym.displayTicker, style = MaterialTheme.typography.labelMedium) },
            modifier = Modifier
              .height(48.dp)
              .testTag("news_filter_${sym.ticker.lowercase()}"),
          )
        }
        if (ne.selectedViewMode != NewsViewMode.EARNINGS) {
          item {
            FilterChip(
              selected = ne.highImpactOnly,
              onClick = onToggleHighImpactOnly,
              leadingIcon = {
                Icon(
                  imageVector = Icons.Filled.Bolt,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
              label = { Text("High Impact", style = MaterialTheme.typography.labelMedium) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                selectedLabelColor = market.emaSlow,
                selectedLeadingIconColor = market.emaSlow,
              ),
              modifier = Modifier
                .height(48.dp)
                .testTag("news_high_impact_chip"),
            )
          }
        }
      }
    }

    // --- EARNINGS SECTION ---
    if (ne.selectedViewMode == NewsViewMode.ALL || ne.selectedViewMode == NewsViewMode.EARNINGS) {
      item {
        SectionHeaderRow(
          icon = Icons.Outlined.CalendarMonth,
          title = "Upcoming Earnings Calls",
          count = filteredEarnings.size,
          modifier = Modifier.padding(horizontal = 16.dp),
        )
      }

      when {
        ne.isLoadingEarnings && ne.earnings.isEmpty() -> {
          item {
            LoadingCard(
              text = "Fetching earnings calendar & EPS estimates…",
              modifier = Modifier.padding(horizontal = 16.dp),
            )
          }
        }

        ne.earningsError != null && ne.earnings.isEmpty() -> {
          item {
            ErrorBannerCard(
              title = "Earnings calendar unavailable",
              message = ne.earningsError,
              onRetry = onRefresh,
              modifier = Modifier.padding(horizontal = 16.dp),
            )
          }
        }

        filteredEarnings.isEmpty() -> {
          item {
            EmptyStateCard(
              icon = Icons.Outlined.CalendarMonth,
              title = stringResource(R.string.earnings_empty_title),
              body = stringResource(R.string.earnings_empty_body),
              modifier = Modifier.padding(horizontal = 16.dp),
            )
          }
        }

        ne.selectedViewMode == NewsViewMode.ALL -> {
          // Compact horizontal strip in All Feed mode
          item {
            LazyRow(
              contentPadding = PaddingValues(horizontal = 16.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              items(filteredEarnings, key = { it.symbol }) { event ->
                CompactEarningsCard(
                  event = event,
                  onClick = {
                    watchlistByTicker[event.symbol.uppercase()]?.let(onSelectSymbolToChart)
                  },
                )
              }
            }
          }
        }

        else -> {
          // Detailed earnings call cards with last 4 quarters beat/miss history
          items(filteredEarnings, key = { it.symbol }) { event ->
            DetailedEarningsCard(
              event = event,
              onTickerClick = {
                watchlistByTicker[event.symbol.uppercase()]?.let(onSelectSymbolToChart)
              },
              modifier = Modifier.padding(horizontal = 16.dp),
            )
          }
        }
      }
    }

    // --- FEDERAL GOVERNMENT STOCK NEWS SECTION ---
    if (ne.selectedViewMode == NewsViewMode.GOV) {
      val directImpactCount = govArticles.count { it.isDirectPriceImpact }
      item {
        SectionHeaderRow(
          icon = Icons.Outlined.AccountBalance,
          title = "Federal Gov & Policy News",
          count = govArticles.size,
          modifier = Modifier.padding(horizontal = 16.dp),
        )
      }

      if (govArticles.isNotEmpty()) {
        item {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = market.bearishContainer.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, market.bearish.copy(alpha = 0.5f)),
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Bolt,
                contentDescription = null,
                tint = market.bearish,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "Highlighted in red: direct stock price impact ($directImpactCount of ${govArticles.size})",
                style = MaterialTheme.typography.labelSmall.copy(
                  color = market.bearish,
                  fontWeight = FontWeight.Bold,
                ),
                maxLines = 2,
              )
            }
          }
        }
      }

      when {
        ne.isLoadingNews && ne.articles.isEmpty() -> {
          item {
            LoadingCard(
              text = "Scanning Fed, White House, tariff & regulatory news…",
              modifier = Modifier.padding(horizontal = 16.dp),
            )
          }
        }

        ne.newsError != null && ne.articles.isEmpty() -> {
          item {
            ErrorBannerCard(
              title = "Unable to load federal gov headlines",
              message = ne.newsError,
              onRetry = onRefresh,
              modifier = Modifier.padding(horizontal = 16.dp),
            )
          }
        }

        govArticles.isEmpty() -> {
          item {
            EmptyStateCard(
              icon = Icons.Outlined.AccountBalance,
              title = stringResource(R.string.news_gov_empty_title),
              body = stringResource(R.string.news_gov_empty_body),
              modifier = Modifier.padding(horizontal = 16.dp),
            )
          }
        }

        else -> {
          items(govArticles, key = { "gov_${it.id}" }) { article ->
            NewsArticleCard(
              article = article,
              watchlistByTicker = watchlistByTicker,
              onArticleClick = { openArticle(article.url) },
              onTickerClick = onSelectSymbolToChart,
              modifier = Modifier.padding(horizontal = 16.dp),
            )
          }
        }
      }
    }

    // --- CRYPTO NEWS SECTION ---
    if (ne.selectedViewMode == NewsViewMode.CRYPTO) {
      val directCryptoImpactCount = cryptoArticles.count { it.isCryptoDirectPriceImpact }
      item {
        SectionHeaderRow(
          icon = Icons.Outlined.CurrencyBitcoin,
          title = "Crypto Market News",
          count = cryptoArticles.size,
          modifier = Modifier.padding(horizontal = 16.dp),
        )
      }

      if (cryptoArticles.isNotEmpty()) {
        item {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = market.bearishContainer.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, market.bearish.copy(alpha = 0.5f)),
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Bolt,
                contentDescription = null,
                tint = market.bearish,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "Highlighted in red: direct crypto price impact ($directCryptoImpactCount of ${cryptoArticles.size})",
                style = MaterialTheme.typography.labelSmall.copy(
                  color = market.bearish,
                  fontWeight = FontWeight.Bold,
                ),
                maxLines = 2,
              )
            }
          }
        }
      }

      when {
        ne.isLoadingNews && ne.articles.isEmpty() -> {
          item {
            LoadingCard(
              text = "Scanning Bitcoin, Ethereum, ETF & crypto market news…",
              modifier = Modifier.padding(horizontal = 16.dp),
            )
          }
        }

        ne.newsError != null && ne.articles.isEmpty() -> {
          item {
            ErrorBannerCard(
              title = "Unable to load crypto headlines",
              message = ne.newsError,
              onRetry = onRefresh,
              modifier = Modifier.padding(horizontal = 16.dp),
            )
          }
        }

        cryptoArticles.isEmpty() -> {
          item {
            EmptyStateCard(
              icon = Icons.Outlined.CurrencyBitcoin,
              title = stringResource(R.string.news_crypto_empty_title),
              body = stringResource(R.string.news_crypto_empty_body),
              modifier = Modifier.padding(horizontal = 16.dp),
            )
          }
        }

        else -> {
          items(cryptoArticles, key = { "crypto_${it.id}" }) { article ->
            NewsArticleCard(
              article = article,
              watchlistByTicker = watchlistByTicker,
              onArticleClick = { openArticle(article.url) },
              onTickerClick = onSelectSymbolToChart,
              modifier = Modifier.padding(horizontal = 16.dp),
            )
          }
        }
      }
    }

    // --- NEWS HEADLINES SECTION ---
    if (ne.selectedViewMode == NewsViewMode.ALL || ne.selectedViewMode == NewsViewMode.NEWS) {
      item {
        SectionHeaderRow(
          icon = Icons.Outlined.Newspaper,
          title = "Market-Moving Headlines",
          count = filteredArticles.size,
          modifier = Modifier.padding(horizontal = 16.dp),
        )
      }

      when {
        ne.isLoadingNews && ne.articles.isEmpty() -> {
          item {
            LoadingCard(
              text = "Compiling live headlines across your watchlist…",
              modifier = Modifier.padding(horizontal = 16.dp),
            )
          }
        }

        ne.newsError != null && ne.articles.isEmpty() -> {
          item {
            ErrorBannerCard(
              title = "Unable to load live headlines",
              message = ne.newsError,
              onRetry = onRefresh,
              modifier = Modifier.padding(horizontal = 16.dp),
            )
          }
        }

        filteredArticles.isEmpty() -> {
          item {
            EmptyStateCard(
              icon = Icons.Outlined.Newspaper,
              title = stringResource(R.string.news_empty_title),
              body = stringResource(R.string.news_empty_body),
              modifier = Modifier.padding(horizontal = 16.dp),
            )
          }
        }

        else -> {
          items(filteredArticles, key = { it.id }) { article ->
            NewsArticleCard(
              article = article,
              watchlistByTicker = watchlistByTicker,
              onArticleClick = { openArticle(article.url) },
              onTickerClick = onSelectSymbolToChart,
              modifier = Modifier.padding(horizontal = 16.dp),
            )
          }
        }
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

@Composable
private fun SectionHeaderRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  count: Int,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.secondary,
      modifier = Modifier.size(18.dp),
    )
    Text(text = title, style = MaterialTheme.typography.titleMedium)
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
}

@Composable
private fun CompactEarningsCard(
  event: EarningsEvent,
  onClick: () -> Unit,
) {
  val market = MarketTheme.colors
  val dateLabel = when {
    event.nextEarningsDateSec == null -> "TBD"
    event.isDateRange && event.nextEarningsEndDateSec != null ->
      "${Formatters.earningsDateShort(event.nextEarningsDateSec)} – ${Formatters.earningsDateShort(event.nextEarningsEndDateSec)}"
    else -> Formatters.earningsDateShort(event.nextEarningsDateSec)
  }
  val countdown = event.nextEarningsDateSec?.let { Formatters.daysUntilLabel(it) } ?: "TBD"
  val isSoon = countdown == "TODAY" || countdown == "TOMORROW"

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, if (isSoon) market.emaSlow else market.subtleBorder),
    modifier = Modifier.padding(vertical = 2.dp),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
      verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = event.symbol,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        )
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (isSoon) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
          Text(
            text = countdown,
            style = MaterialTheme.typography.labelSmall.copy(
              color = if (isSoon) market.emaSlow else MaterialTheme.colorScheme.secondary,
              fontWeight = FontWeight.Bold,
              fontSize = 9.sp,
            ),
          )
        }
      }
      Text(
        text = dateLabel,
        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "EPS ${event.epsEstimateAvg?.let { Formatters.price(it) } ?: "--"}",
          style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
        )
        Text(
          text = "Rev ${Formatters.compactCurrency(event.revenueEstimateAvg)}",
          style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
        )
      }
    }
  }
}

@Composable
private fun DetailedEarningsCard(
  event: EarningsEvent,
  onTickerClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  val dateLabel = when {
    event.nextEarningsDateSec == null -> "Date TBD"
    event.isDateRange && event.nextEarningsEndDateSec != null ->
      "${Formatters.earningsDateShort(event.nextEarningsDateSec)} – ${Formatters.earningsDate(event.nextEarningsEndDateSec)}"
    else -> Formatters.earningsDate(event.nextEarningsDateSec)
  }
  val countdown = event.nextEarningsDateSec?.let { Formatters.daysUntilLabel(it) } ?: "TBD"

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
        modifier = Modifier
          .fillMaxWidth()
          .clickable(onClick = onTickerClick),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = event.symbol,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
          )
          Text(
            text = event.companyName,
            style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(6.dp))
              .background(MaterialTheme.colorScheme.tertiaryContainer)
              .padding(horizontal = 8.dp, vertical = 3.dp),
          ) {
            Text(
              text = countdown,
              style = MaterialTheme.typography.labelSmall.copy(
                color = market.emaSlow,
                fontWeight = FontWeight.Bold,
              ),
            )
          }
          Text(
            text = dateLabel,
            style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
          )
        }
      }

      // Estimates Row
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .background(MaterialTheme.colorScheme.surfaceContainerHigh)
          .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text("EPS ESTIMATE", style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted, fontSize = 9.sp))
          Text(
            text = event.epsEstimateAvg?.let { Formatters.price(it) } ?: "--",
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
          )
          if (event.epsEstimateLow != null && event.epsEstimateHigh != null) {
            Text(
              text = "Range ${Formatters.pricePlain(event.epsEstimateLow)}–${Formatters.pricePlain(event.epsEstimateHigh)}",
              style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted, fontSize = 9.sp),
            )
          }
        }
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text("REVENUE EST.", style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted, fontSize = 9.sp))
          Text(
            text = Formatters.compactCurrency(event.revenueEstimateAvg),
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
          )
          if (event.revenueEstimateLow != null && event.revenueEstimateHigh != null) {
            Text(
              text = "${Formatters.compactCurrency(event.revenueEstimateLow)}–${Formatters.compactCurrency(event.revenueEstimateHigh)}",
              style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted, fontSize = 9.sp),
            )
          }
        }
      }

      if (event.history.isNotEmpty()) {
        HorizontalDivider(color = market.subtleBorder)
        Text(
          text = "Recent Quarters (Actual vs Est.)",
          style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          event.history.forEach { q ->
            QuarterHistoryRow(result = q)
          }
        }
      }
    }
  }
}

@Composable
private fun QuarterHistoryRow(result: EarningsQuarterResult) {
  val market = MarketTheme.colors
  val isBeat = result.isBeat
  val badgeColor = when (isBeat) {
    true -> market.bullish
    false -> market.bearish
    null -> market.neutral
  }
  val badgeBg = when (isBeat) {
    true -> market.bullishContainer
    false -> market.bearishContainer
    null -> market.neutralContainer
  }

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = result.quarterLabel.ifBlank { "Quarter" },
      style = MaterialTheme.typography.labelMedium,
      modifier = Modifier.weight(1.1f),
    )
    Text(
      text = "Est ${result.epsEstimate?.let { Formatters.price(it) } ?: "--"}",
      style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted),
      modifier = Modifier.weight(1f),
    )
    Text(
      text = "Act ${result.epsActual?.let { Formatters.price(it) } ?: "--"}",
      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
      modifier = Modifier.weight(1f),
    )
    Box(
      modifier = Modifier
        .clip(RoundedCornerShape(6.dp))
        .background(badgeBg)
        .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
      val label = when {
        isBeat == null -> "--"
        result.surprisePercent != null -> {
          val prefix = if (isBeat) "BEAT" else "MISS"
          val sign = if (result.surprisePercent >= 0) "+" else ""
          "$prefix $sign${String.format(Locale.US, "%.1f", result.surprisePercent)}%"
        }
        isBeat -> "BEAT"
        else -> "MISS"
      }
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(
          color = badgeColor,
          fontWeight = FontWeight.Bold,
          fontSize = 9.sp,
        ),
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun NewsArticleCard(
  article: NewsArticle,
  watchlistByTicker: Map<String, WatchedSymbol>,
  onArticleClick: () -> Unit,
  onTickerClick: (WatchedSymbol) -> Unit,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  val tagColor: Color
  val tagBg: Color
  when (article.impactTag) {
    NewsImpactTag.EARNINGS -> {
      tagColor = market.emaSlow
      tagBg = MaterialTheme.colorScheme.tertiaryContainer
    }
    NewsImpactTag.MACRO -> {
      tagColor = MaterialTheme.colorScheme.secondary
      tagBg = MaterialTheme.colorScheme.secondaryContainer
    }
    NewsImpactTag.ANALYST -> {
      tagColor = market.vwap
      tagBg = market.vwap.copy(alpha = 0.16f)
    }
    NewsImpactTag.CATALYST -> {
      tagColor = market.bullish
      tagBg = market.bullishContainer
    }
    NewsImpactTag.MARKET -> {
      tagColor = market.neutral
      tagBg = market.neutralContainer
    }
  }

  val isPriceImpactRed = article.isDirectPriceImpact || article.isCryptoDirectPriceImpact
  val cardColor = if (isPriceImpactRed) {
    market.bearishContainer.copy(alpha = 0.72f)
  } else {
    MaterialTheme.colorScheme.surface
  }
  val cardBorder = if (isPriceImpactRed) {
    BorderStroke(1.5.dp, market.bearish.copy(alpha = 0.85f))
  } else {
    BorderStroke(1.dp, market.subtleBorder)
  }

  Surface(
    onClick = onArticleClick,
    shape = RoundedCornerShape(14.dp),
    color = cardColor,
    border = cardBorder,
    modifier = modifier
      .fillMaxWidth()
      .testTag("news_article_${article.id.take(10)}"),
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
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f),
        ) {
          if (isPriceImpactRed) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(market.bearish)
                .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
              Text(
                text = "PRICE IMPACT",
                style = MaterialTheme.typography.labelSmall.copy(
                  color = Color.White,
                  fontWeight = FontWeight.ExtraBold,
                  fontSize = 8.5.sp,
                ),
              )
            }
          }
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(6.dp))
              .background(tagBg)
              .padding(horizontal = 7.dp, vertical = 2.dp),
          ) {
            Text(
              text = article.impactTag.label,
              style = MaterialTheme.typography.labelSmall.copy(
                color = tagColor,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
              ),
            )
          }
          Text(
            text = article.publisher,
            style = MaterialTheme.typography.labelSmall.copy(
              color = if (isPriceImpactRed) MaterialTheme.colorScheme.onSurfaceVariant else market.textMuted,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = Formatters.relativeTime(article.publishedSec),
            style = MaterialTheme.typography.labelSmall.copy(
              color = if (isPriceImpactRed) market.bearish else market.textMuted,
            ),
          )
          Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = stringResource(R.string.cd_open_article),
            tint = if (isPriceImpactRed) market.bearish else market.textMuted,
            modifier = Modifier.size(13.dp),
          )
        }
      }

      Text(
        text = article.title,
        style = MaterialTheme.typography.titleSmall.copy(
          color = MaterialTheme.colorScheme.onSurface,
          fontWeight = if (isPriceImpactRed) FontWeight.Bold else FontWeight.SemiBold,
          lineHeight = 19.sp,
        ),
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
      )

      if (article.relatedTickers.isNotEmpty()) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          article.relatedTickers.take(5).forEach { ticker ->
            val inWatchlist = watchlistByTicker[ticker.uppercase()]
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(
                  if (inWatchlist != null) MaterialTheme.colorScheme.secondaryContainer
                  else MaterialTheme.colorScheme.surfaceContainerHigh
                )
                .then(
                  if (inWatchlist != null) {
                    Modifier.clickable { onTickerClick(inWatchlist) }
                  } else Modifier
                )
                .padding(horizontal = 7.dp, vertical = 3.dp),
            ) {
              Text(
                text = ticker,
                style = MaterialTheme.typography.labelSmall.copy(
                  color = if (inWatchlist != null) MaterialTheme.colorScheme.secondary else market.textMuted,
                  fontWeight = FontWeight.Bold,
                  fontSize = 10.sp,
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
private fun LoadingCard(text: String, modifier: Modifier = Modifier) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MarketTheme.colors.subtleBorder),
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(18.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      CircularProgressIndicator(
        color = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.size(20.dp),
        strokeWidth = 2.dp,
      )
      Spacer(modifier = Modifier.size(10.dp))
      Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(color = MarketTheme.colors.textMuted),
      )
    }
  }
}

@Composable
private fun ErrorBannerCard(
  title: String,
  message: String,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val market = MarketTheme.colors
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = market.bearishContainer,
    border = BorderStroke(1.dp, market.bearish.copy(alpha = 0.4f)),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.ErrorOutline,
        contentDescription = null,
        tint = market.bearish,
        modifier = Modifier.size(24.dp),
      )
      Text(text = title, style = MaterialTheme.typography.titleSmall.copy(color = market.bearish))
      Text(
        text = message,
        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Button(onClick = onRetry) {
        Text(text = stringResource(R.string.error_retry))
      }
    }
  }
}

@Composable
private fun EmptyStateCard(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  body: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MarketTheme.colors.subtleBorder),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(22.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MarketTheme.colors.textMuted,
        modifier = Modifier.size(26.dp),
      )
      Text(text = title, style = MaterialTheme.typography.titleSmall)
      Text(
        text = body,
        style = MaterialTheme.typography.bodySmall.copy(color = MarketTheme.colors.textMuted),
      )
    }
  }
}
