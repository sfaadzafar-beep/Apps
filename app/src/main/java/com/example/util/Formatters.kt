package com.example.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object Formatters {
  private val nyTimeZone: TimeZone = TimeZone.getTimeZone("America/New_York")
  private val utcTimeZone: TimeZone = TimeZone.getTimeZone("UTC")

  private fun formatter(pattern: String, tz: TimeZone = nyTimeZone): SimpleDateFormat =
    SimpleDateFormat(pattern, Locale.US).apply { timeZone = tz }

  private fun formatDecimals(value: Double): String {
    val mag = abs(value)
    return when {
      mag > 0.0 && mag < 0.01 -> String.format(Locale.US, "%.6f", value)
      mag > 0.0 && mag < 1.0 -> String.format(Locale.US, "%.4f", value)
      else -> String.format(Locale.US, "%.2f", value)
    }
  }

  fun price(value: Double): String {
    if (value.isNaN() || value.isInfinite()) return "--"
    return "$${formatDecimals(value)}"
  }

  fun pricePlain(value: Double): String {
    if (value.isNaN() || value.isInfinite()) return "--"
    return formatDecimals(value)
  }

  fun signedChange(change: Double): String {
    val sign = if (change >= 0.0) "+" else "-"
    return "$sign$${formatDecimals(abs(change))}"
  }

  fun signedPercent(pct: Double): String {
    val sign = if (pct >= 0.0) "+" else "-"
    return "$sign${String.format(Locale.US, "%.2f", abs(pct))}%"
  }

  fun compactVolume(volume: Long): String = when {
    volume >= 1_000_000_000L -> String.format(Locale.US, "%.2fB", volume / 1_000_000_000.0)
    volume >= 1_000_000L -> String.format(Locale.US, "%.2fM", volume / 1_000_000.0)
    volume >= 1_000L -> String.format(Locale.US, "%.1fK", volume / 1_000.0)
    else -> volume.toString()
  }

  fun delta(value: Double?): String {
    if (value == null || value.isNaN()) return "--"
    val sign = if (value > 0.0) "+" else ""
    return "$sign${String.format(Locale.US, "%.2f", value)}"
  }

  fun ivPercent(iv: Double): String {
    if (iv <= 0.0 || iv.isNaN()) return "--"
    return "${String.format(Locale.US, "%.1f", iv * 100.0)}%"
  }

  fun optionExpiry(epochSec: Long): String {
    if (epochSec <= 0L) return "--"
    return formatter("MMM d", utcTimeZone).format(Date(epochSec * 1000L))
  }

  fun strike(value: Double): String {
    return if (value % 1.0 == 0.0) {
      String.format(Locale.US, "%.0f", value)
    } else {
      String.format(Locale.US, "%.2f", value)
    }
  }

  fun chartAxisTime(epochSec: Long, isIntraday: Boolean): String {
    if (epochSec <= 0L) return ""
    val pattern = if (isIntraday) "HH:mm" else "MMM d"
    return formatter(pattern).format(Date(epochSec * 1000L))
  }

  fun signalTime(epochSec: Long, isIntraday: Boolean): String {
    if (epochSec <= 0L) return "--"
    return if (isIntraday) {
      "${formatter("HH:mm").format(Date(epochSec * 1000L))} ET"
    } else {
      formatter("MMM d HH:mm").format(Date(epochSec * 1000L))
    }
  }

  fun fullDateTime(epochSec: Long): String {
    if (epochSec <= 0L) return "--"
    return "${formatter("MMM d, yyyy • h:mm a").format(Date(epochSec * 1000L))} ET"
  }

  fun tooltipDateTime(epochSec: Long): String {
    if (epochSec <= 0L) return "--"
    return "${formatter("MMM d • h:mm a").format(Date(epochSec * 1000L))} ET"
  }

  fun lastSyncTime(epochMs: Long): String {
    if (epochMs <= 0L) return "--:--:--"
    return "${formatter("HH:mm:ss").format(Date(epochMs))} ET"
  }

  fun currentTimeEt(epochMs: Long): String {
    return "${formatter("h:mm:ss a").format(Date(epochMs))} ET"
  }

  fun relativeTime(epochSec: Long): String {
    if (epochSec <= 0L) return ""
    val nowSec = System.currentTimeMillis() / 1000L
    val diff = (nowSec - epochSec).coerceAtLeast(0L)
    return when {
      diff < 60L -> "Just now"
      diff < 3600L -> "${diff / 60L}m ago"
      diff < 86_400L -> "${diff / 3600L}h ago"
      diff < 172_800L -> "Yesterday"
      else -> formatter("MMM d").format(Date(epochSec * 1000L))
    }
  }

  fun earningsDate(epochSec: Long): String {
    if (epochSec <= 0L) return "TBD"
    return formatter("MMM d, yyyy", utcTimeZone).format(Date(epochSec * 1000L))
  }

  fun earningsDateShort(epochSec: Long): String {
    if (epochSec <= 0L) return "TBD"
    return formatter("MMM d", utcTimeZone).format(Date(epochSec * 1000L))
  }

  fun daysUntilLabel(epochSec: Long): String {
    if (epochSec <= 0L) return "TBD"
    val nowSec = System.currentTimeMillis() / 1000L
    val days = ((epochSec - nowSec) / 86_400L).toInt()
    return when {
      days < 0 -> "REPORTED"
      days == 0 -> "TODAY"
      days == 1 -> "TOMORROW"
      else -> "IN ${days}D"
    }
  }

  fun compactCurrency(amount: Long?): String {
    if (amount == null || amount <= 0L) return "--"
    return when {
      amount >= 1_000_000_000_000L -> "$${String.format(Locale.US, "%.2fT", amount / 1_000_000_000_000.0)}"
      amount >= 1_000_000_000L -> "$${String.format(Locale.US, "%.2fB", amount / 1_000_000_000.0)}"
      amount >= 1_000_000L -> "$${String.format(Locale.US, "%.1fM", amount / 1_000_000.0)}"
      else -> "$${compactVolume(amount)}"
    }
  }
}
