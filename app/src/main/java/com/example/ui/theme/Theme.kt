package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class MarketColors(
  val bullish: Color,
  val bullishContainer: Color,
  val bearish: Color,
  val bearishContainer: Color,
  val neutral: Color,
  val neutralContainer: Color,
  val emaFast: Color,
  val emaSlow: Color,
  val vwap: Color,
  val trendlineUpper: Color,
  val trendlineLower: Color,
  val trendFilter: Color,
  val marketHoursBg: Color,
  val afterHoursBg: Color,
  val gridLine: Color,
  val subtleBorder: Color,
  val crosshair: Color,
  val textMuted: Color,
  val isDark: Boolean,
)

val LocalMarketColors = staticCompositionLocalOf {
  MarketColors(
    bullish = SignalBuyDark,
    bullishContainer = SignalBuyContainerDark,
    bearish = SignalSellDark,
    bearishContainer = SignalSellContainerDark,
    neutral = SignalHoldDark,
    neutralContainer = SignalHoldContainerDark,
    emaFast = EmaFastColor,
    emaSlow = EmaSlowColor,
    vwap = VwapLineColor,
    trendlineUpper = TrendlineUpperDark,
    trendlineLower = TrendlineLowerDark,
    trendFilter = TrendFilterDark,
    marketHoursBg = MarketHoursBgDark,
    afterHoursBg = AfterHoursBgDark,
    gridLine = ObsidianOutlineSubtle,
    subtleBorder = ObsidianOutline,
    crosshair = CrosshairColor,
    textMuted = TextMutedDark,
    isDark = true,
  )
}

private val PulseDeskDarkColorScheme = darkColorScheme(
  primary = SignalBuyDark,
  onPrimary = Color(0xFF041D10),
  primaryContainer = SignalBuyContainerDark,
  onPrimaryContainer = SignalBuyDark,
  secondary = ChartCyanDark,
  onSecondary = Color(0xFF031926),
  secondaryContainer = Color(0xFF0C2A3D),
  onSecondaryContainer = ChartCyanDark,
  tertiary = EmaSlowColor,
  onTertiary = Color(0xFF231600),
  tertiaryContainer = Color(0xFF312207),
  onTertiaryContainer = EmaSlowColor,
  background = ObsidianBg,
  onBackground = TextPrimaryDark,
  surface = ObsidianSurface,
  onSurface = TextPrimaryDark,
  surfaceVariant = ObsidianSurfaceHigh,
  onSurfaceVariant = TextSecondaryDark,
  surfaceContainerLowest = ObsidianBg,
  surfaceContainerLow = ObsidianSurface,
  surfaceContainer = ObsidianSurface,
  surfaceContainerHigh = ObsidianSurfaceHigh,
  surfaceContainerHighest = ObsidianSurfaceHighest,
  outline = ObsidianOutline,
  outlineVariant = ObsidianOutlineSubtle,
  error = SignalSellDark,
  onError = Color(0xFFFFFFFF),
  errorContainer = SignalSellContainerDark,
  onErrorContainer = SignalSellDark,
)

private val PulseDeskLightColorScheme = lightColorScheme(
  primary = SignalBuyLight,
  onPrimary = Color.White,
  primaryContainer = SignalBuyContainerLight,
  onPrimaryContainer = Color(0xFF005C2B),
  secondary = ChartCyanLight,
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFE0F2FE),
  onSecondaryContainer = Color(0xFF075985),
  tertiary = Color(0xFFD97706),
  onTertiary = Color.White,
  tertiaryContainer = Color(0xFFFEF3C7),
  onTertiaryContainer = Color(0xFF92400E),
  background = SlateBgLight,
  onBackground = TextPrimaryLight,
  surface = SlateSurfaceLight,
  onSurface = TextPrimaryLight,
  surfaceVariant = SlateSurfaceHighLight,
  onSurfaceVariant = TextSecondaryLight,
  surfaceContainerLowest = Color.White,
  surfaceContainerLow = SlateBgLight,
  surfaceContainer = SlateSurfaceLight,
  surfaceContainerHigh = SlateSurfaceHighLight,
  surfaceContainerHighest = SlateSurfaceHighestLight,
  outline = SlateOutlineLight,
  outlineVariant = SlateOutlineSubtleLight,
  error = SignalSellLight,
  onError = Color.White,
  errorContainer = SignalSellContainerLight,
  onErrorContainer = Color(0xFF881337),
)

private val PulseDeskShapes = Shapes(
  small = RoundedCornerShape(8.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(20.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun PulseDeskTheme(
  darkTheme: Boolean = true,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) PulseDeskDarkColorScheme else PulseDeskLightColorScheme
  val marketColors = if (darkTheme) {
    MarketColors(
      bullish = SignalBuyDark,
      bullishContainer = SignalBuyContainerDark,
      bearish = SignalSellDark,
      bearishContainer = SignalSellContainerDark,
      neutral = SignalHoldDark,
      neutralContainer = SignalHoldContainerDark,
      emaFast = EmaFastColor,
      emaSlow = EmaSlowColor,
      vwap = VwapLineColor,
      trendlineUpper = TrendlineUpperDark,
      trendlineLower = TrendlineLowerDark,
      trendFilter = TrendFilterDark,
      marketHoursBg = MarketHoursBgDark,
      afterHoursBg = AfterHoursBgDark,
      gridLine = ObsidianOutlineSubtle,
      subtleBorder = ObsidianOutline,
      crosshair = CrosshairColor,
      textMuted = TextMutedDark,
      isDark = true,
    )
  } else {
    MarketColors(
      bullish = SignalBuyLight,
      bullishContainer = SignalBuyContainerLight,
      bearish = SignalSellLight,
      bearishContainer = SignalSellContainerLight,
      neutral = SignalHoldLight,
      neutralContainer = SignalHoldContainerLight,
      emaFast = ChartCyanLight,
      emaSlow = Color(0xFFD97706),
      vwap = Color(0xFF7C3AED),
      trendlineUpper = TrendlineUpperLight,
      trendlineLower = TrendlineLowerLight,
      trendFilter = TrendFilterLight,
      marketHoursBg = MarketHoursBgLight,
      afterHoursBg = AfterHoursBgLight,
      gridLine = SlateOutlineSubtleLight,
      subtleBorder = SlateOutlineLight,
      crosshair = Color(0xFF334155),
      textMuted = TextMutedLight,
      isDark = false,
    )
  }

  CompositionLocalProvider(LocalMarketColors provides marketColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = PulseDeskTypography,
      shapes = PulseDeskShapes,
      content = content,
    )
  }
}

object MarketTheme {
  val colors: MarketColors
    @Composable
    get() = LocalMarketColors.current
}
