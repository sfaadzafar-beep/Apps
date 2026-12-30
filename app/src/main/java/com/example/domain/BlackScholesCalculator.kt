package com.example.domain

import com.example.model.OptionSide
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

object BlackScholesCalculator {
  private const val DEFAULT_RISK_FREE_RATE = 0.0425
  private const val SECONDS_PER_YEAR = 365.0 * 24.0 * 3600.0

  /**
   * Computes analytical Black-Scholes Delta from live underlying spot price, strike,
   * expiration timestamp (epoch seconds), and implied volatility (decimal, e.g. 0.35 = 35%).
   */
  fun delta(
    side: OptionSide,
    spotPrice: Double,
    strike: Double,
    expirationSec: Long,
    impliedVolatility: Double,
    nowSec: Long = System.currentTimeMillis() / 1000L,
    riskFreeRate: Double = DEFAULT_RISK_FREE_RATE,
  ): Double? {
    if (spotPrice <= 0.0 || strike <= 0.0 || impliedVolatility <= 0.0001 || impliedVolatility.isNaN()) {
      return null
    }
    // Market closes at 16:00 ET; Yahoo expiration dates are typically midnight UTC/EST of expiry day.
    // Ensure a small positive time floor on 0DTE contracts so delta remains well-behaved intraday.
    val rawSeconds = (expirationSec + 16L * 3600L) - nowSec
    val yearsToExpiry = (rawSeconds.toDouble() / SECONDS_PER_YEAR).coerceAtLeast(1.0 / (365.0 * 24.0 * 6.0))
    val sqrtT = sqrt(yearsToExpiry)
    val d1 = (ln(spotPrice / strike) + (riskFreeRate + 0.5 * impliedVolatility * impliedVolatility) * yearsToExpiry) /
      (impliedVolatility * sqrtT)
    val nd1 = normalCdf(d1)
    return when (side) {
      OptionSide.CALL -> nd1.coerceIn(0.0, 1.0)
      OptionSide.PUT -> (nd1 - 1.0).coerceIn(-1.0, 0.0)
    }
  }

  /**
   * Computes analytical Black-Scholes Gamma (Γ) — the rate of change of delta per $1 move in spot.
   */
  fun gamma(
    spotPrice: Double,
    strike: Double,
    expirationSec: Long,
    impliedVolatility: Double,
    nowSec: Long = System.currentTimeMillis() / 1000L,
    riskFreeRate: Double = DEFAULT_RISK_FREE_RATE,
  ): Double? {
    if (spotPrice <= 0.0 || strike <= 0.0 || impliedVolatility <= 0.0001 || impliedVolatility.isNaN()) {
      return null
    }
    val rawSeconds = (expirationSec + 16L * 3600L) - nowSec
    val yearsToExpiry = (rawSeconds.toDouble() / SECONDS_PER_YEAR).coerceAtLeast(1.0 / (365.0 * 24.0 * 6.0))
    val sqrtT = sqrt(yearsToExpiry)
    val denom = spotPrice * impliedVolatility * sqrtT
    if (denom <= 0.0 || denom.isNaN() || denom.isInfinite()) return null
    val d1 = (ln(spotPrice / strike) + (riskFreeRate + 0.5 * impliedVolatility * impliedVolatility) * yearsToExpiry) /
      (impliedVolatility * sqrtT)
    val pdf = 0.3989422804014327 * exp(-d1 * d1 / 2.0)
    val g = pdf / denom
    return if (g.isFinite() && g >= 0.0) g else null
  }

  /**
   * Standard normal cumulative distribution function using Abramowitz & Stegun approximation.
   */
  private fun normalCdf(x: Double): Double {
    val t = 1.0 / (1.0 + 0.2316419 * abs(x))
    val d = 0.3989422804014327 * exp(-x * x / 2.0)
    val poly = t * (0.319381530 +
      t * (-0.356563782 +
        t * (1.781477937 +
          t * (-1.821255978 +
            t * 1.330274429))))
    val cdf = 1.0 - d * poly
    return if (x >= 0.0) cdf else 1.0 - cdf
  }
}
