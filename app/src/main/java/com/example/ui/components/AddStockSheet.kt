package com.example.ui.components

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.WatchedSymbol
import com.example.ui.theme.MarketTheme
import com.example.viewmodel.MarketUiState

@Composable
fun AddStockBottomSheet(
  state: MarketUiState,
  onDismiss: () -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onSubmitTicker: (String) -> Unit,
  onAddSymbol: (WatchedSymbol) -> Unit,
  onRemoveSymbol: (WatchedSymbol) -> Unit,
  onResetDefaults: () -> Unit,
) {
  ManageSymbolsBottomSheet(
    title = stringResource(R.string.add_stock_title),
    placeholder = stringResource(R.string.add_stock_placeholder),
    popularHeading = stringResource(R.string.add_stock_popular),
    activeHeading = stringResource(R.string.add_stock_active),
    removeContentDescription = stringResource(R.string.cd_remove_stock),
    query = state.searchQuery,
    searchResults = state.searchResults,
    isSearching = state.isSearching,
    isAdding = state.isAddingTicker,
    errorMessage = state.addStockError,
    activeList = state.watchlist,
    defaults = WatchedSymbol.DEFAULTS,
    suggestions = WatchedSymbol.POPULAR_SUGGESTIONS,
    isCryptoMode = false,
    onDismiss = onDismiss,
    onSearchQueryChange = onSearchQueryChange,
    onSubmitTicker = onSubmitTicker,
    onAddSymbol = onAddSymbol,
    onRemoveSymbol = onRemoveSymbol,
    onResetDefaults = onResetDefaults,
  )
}

@Composable
fun AddCryptoBottomSheet(
  state: MarketUiState,
  onDismiss: () -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onSubmitTicker: (String) -> Unit,
  onAddSymbol: (WatchedSymbol) -> Unit,
  onRemoveSymbol: (WatchedSymbol) -> Unit,
  onResetDefaults: () -> Unit,
) {
  ManageSymbolsBottomSheet(
    title = stringResource(R.string.add_crypto_title),
    placeholder = stringResource(R.string.add_crypto_placeholder),
    popularHeading = stringResource(R.string.add_crypto_popular),
    activeHeading = stringResource(R.string.add_crypto_active),
    removeContentDescription = stringResource(R.string.cd_remove_crypto),
    query = state.cryptoSearchQuery,
    searchResults = state.cryptoSearchResults,
    isSearching = state.isSearchingCrypto,
    isAdding = state.isAddingCrypto,
    errorMessage = state.addCryptoError,
    activeList = state.cryptoWatchlist,
    defaults = WatchedSymbol.CRYPTO_DEFAULTS,
    suggestions = WatchedSymbol.CRYPTO_SUGGESTIONS,
    isCryptoMode = true,
    onDismiss = onDismiss,
    onSearchQueryChange = onSearchQueryChange,
    onSubmitTicker = onSubmitTicker,
    onAddSymbol = onAddSymbol,
    onRemoveSymbol = onRemoveSymbol,
    onResetDefaults = onResetDefaults,
  )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ManageSymbolsBottomSheet(
  title: String,
  placeholder: String,
  popularHeading: String,
  activeHeading: String,
  removeContentDescription: String,
  query: String,
  searchResults: List<com.example.model.SymbolSearchResult>,
  isSearching: Boolean,
  isAdding: Boolean,
  errorMessage: String?,
  activeList: List<WatchedSymbol>,
  defaults: List<WatchedSymbol>,
  suggestions: List<WatchedSymbol>,
  isCryptoMode: Boolean,
  onDismiss: () -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onSubmitTicker: (String) -> Unit,
  onAddSymbol: (WatchedSymbol) -> Unit,
  onRemoveSymbol: (WatchedSymbol) -> Unit,
  onResetDefaults: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val market = MarketTheme.colors
  val activeTickers = activeList.map { it.ticker.uppercase() }.toSet()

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
        .padding(bottom = 32.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleLarge,
        )
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.testTag(if (isCryptoMode) "close_add_crypto_button" else "close_add_stock_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = stringResource(R.string.cd_close_sheet),
          )
        }
      }

      // Search & Direct Add Bar
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = query,
          onValueChange = onSearchQueryChange,
          placeholder = {
            Text(
              text = placeholder,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              style = MaterialTheme.typography.bodyMedium,
            )
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Filled.Search,
              contentDescription = null,
              modifier = Modifier.size(20.dp),
            )
          },
          trailingIcon = {
            if (isSearching) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
              )
            } else if (query.isNotEmpty()) {
              IconButton(onClick = { onSearchQueryChange("") }) {
                Icon(
                  imageVector = Icons.Filled.Close,
                  contentDescription = "Clear search",
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            imeAction = ImeAction.Done,
          ),
          keyboardActions = KeyboardActions(
            onDone = {
              if (query.isNotBlank()) onSubmitTicker(query)
            },
          ),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .weight(1f)
            .testTag(if (isCryptoMode) "add_crypto_input" else "add_stock_input"),
        )

        Button(
          onClick = { onSubmitTicker(query) },
          enabled = query.isNotBlank() && !isAdding,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .height(54.dp)
            .testTag(if (isCryptoMode) "add_crypto_submit_button" else "add_stock_submit_button"),
        ) {
          if (isAdding) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
          } else {
            Text(text = stringResource(R.string.add_stock_button))
          }
        }
      }

      // Inline Error Message
      if (errorMessage != null) {
        Text(
          text = errorMessage,
          style = MaterialTheme.typography.bodySmall.copy(color = market.bearish),
        )
      }

      // Live Yahoo Search Results
      if (query.isNotBlank()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Search Results",
            style = MaterialTheme.typography.titleSmall.copy(
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
          )
          if (searchResults.isEmpty() && !isSearching) {
            Text(
              text = "No autocomplete matches. Tap Add to verify '${query.trim().uppercase()}' directly.",
              style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
            )
          } else {
            searchResults.forEach { result ->
              val isResultCrypto = isCryptoMode || result.quoteType.equals("CRYPTOCURRENCY", ignoreCase = true)
              val alreadyAdded = result.ticker in activeTickers
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, market.subtleBorder),
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable(enabled = !isAdding) {
                    onAddSymbol(
                      WatchedSymbol(
                        ticker = result.ticker,
                        companyName = result.companyName,
                        shortTag = if (isResultCrypto) "Crypto" else result.quoteType.lowercase().replaceFirstChar { it.uppercase() },
                        defaultExchange = if (isResultCrypto) "Crypto 24/7" else result.exchange,
                        isCustom = true,
                        isCrypto = isResultCrypto,
                      )
                    )
                  }
                  .testTag("search_result_${result.ticker.lowercase()}"),
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Text(
                        text = if (isResultCrypto) result.ticker.removeSuffix("-USD") else result.ticker,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                      )
                      Box(
                        modifier = Modifier
                          .clip(RoundedCornerShape(5.dp))
                          .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                          .padding(horizontal = 5.dp, vertical = 1.dp),
                      ) {
                        Text(
                          text = if (isResultCrypto) "CRYPTO" else result.exchange,
                          style = MaterialTheme.typography.labelSmall.copy(color = market.textMuted, fontSize = 9.sp),
                        )
                      }
                    }
                    Text(
                      text = result.companyName,
                      style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  Icon(
                    imageVector = if (alreadyAdded) Icons.Filled.Check else Icons.Filled.Add,
                    contentDescription = if (alreadyAdded) "Added" else "Add ${result.ticker}",
                    tint = if (alreadyAdded) market.bullish else MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp),
                  )
                }
              }
            }
          }
        }
      } else {
        // Popular Quick-Add Suggestions
        val availableSuggestions = suggestions.filterNot { it.ticker in activeTickers }
        if (availableSuggestions.isNotEmpty()) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = popularHeading,
              style = MaterialTheme.typography.titleSmall.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              ),
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              availableSuggestions.forEach { sym ->
                Surface(
                  onClick = { onAddSymbol(sym) },
                  enabled = !isAdding,
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.surfaceContainerHigh,
                  border = BorderStroke(1.dp, market.subtleBorder),
                  modifier = Modifier
                    .height(48.dp)
                    .testTag("popular_chip_${sym.ticker.lowercase()}"),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Add,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.secondary,
                      modifier = Modifier.size(16.dp),
                    )
                    Text(
                      text = sym.displayTicker,
                      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                  }
                }
              }
            }
          }
        }
      }

      HorizontalDivider(color = market.subtleBorder)

      // Active Watchlist Management
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "$activeHeading (${activeList.size})",
          style = MaterialTheme.typography.titleSmall.copy(
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          ),
        )
        val hasChangedFromDefaults = activeList.map { it.ticker } != defaults.map { it.ticker }
        if (hasChangedFromDefaults) {
          TextButton(
            onClick = onResetDefaults,
            modifier = Modifier.testTag(if (isCryptoMode) "reset_crypto_button" else "reset_watchlist_button"),
          ) {
            Text(text = stringResource(R.string.add_stock_reset))
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        activeList.forEach { sym ->
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, market.subtleBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                  text = sym.displayTicker,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                  text = sym.companyName,
                  style = MaterialTheme.typography.bodySmall.copy(color = market.textMuted),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              IconButton(
                onClick = { onRemoveSymbol(sym) },
                enabled = activeList.size > 1,
                modifier = Modifier.testTag("remove_ticker_${sym.ticker.lowercase()}"),
              ) {
                Icon(
                  imageVector = Icons.Filled.DeleteOutline,
                  contentDescription = removeContentDescription,
                  tint = if (activeList.size > 1) market.bearish else market.textMuted.copy(alpha = 0.4f),
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
    }
  }
}
