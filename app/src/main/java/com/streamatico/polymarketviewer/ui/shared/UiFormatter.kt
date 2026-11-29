package com.streamatico.polymarketviewer.ui.shared

import android.content.Context
import android.content.res.Configuration
import android.icu.text.DateFormat
import android.os.LocaleList
import android.text.format.DateFormat.is24HourFormat
import android.util.Log
import com.streamatico.polymarketviewer.R
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.Duration
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.Locale
import kotlin.math.absoluteValue

internal object UiFormatter {
    private val MINUTE_IN_SECONDS = Duration.ofMinutes(1).seconds
    private val HOUR_IN_SECONDS = Duration.ofHours(1).seconds
    private val DAY_IN_SECONDS = Duration.ofDays(1).seconds
    private val WEEK_IN_SECONDS = Duration.ofDays(7).seconds

    private const val SKELETON_MONTH_DAY = "MMMd"
    private const val SKELETON_MONTH_DAY_YEAR = "yMMMd"

    fun formatLocalDateTime(dateTime: OffsetDateTime, locale: Locale, use24HourClock: Boolean): String =
        formatDate(dateTime, "${SKELETON_MONTH_DAY_YEAR}${timeSkeleton(use24HourClock)}z", locale)

    fun formatDateOnly(dateTime: OffsetDateTime, locale: Locale): String =
        formatDate(dateTime, SKELETON_MONTH_DAY_YEAR, locale)

    private fun formatDate(dateTime: OffsetDateTime, skeleton: String, locale: Locale): String =
        DateFormat.getInstanceForSkeleton(skeleton, locale).format(Date.from(dateTime.toInstant()))

    fun timeSkeleton(context: Context): String = timeSkeleton(is24HourFormat(context))

    fun timeSkeleton(use24HourClock: Boolean): String = if (use24HourClock) "Hm" else "hm"

    fun localDateFormatter(context: Context, skeleton: String): DateFormat =
        DateFormat.getInstanceForSkeleton(skeleton, preferredLocale(context.resources.configuration))

    fun preferredLocale(configuration: Configuration): Locale {
        // Android can put the UI translation's locale ahead of the user's preferred formatting locale.
        val locales = configuration.locales
        val preferred = LocaleList.getDefault()[0]
        return if (locales.indexOf(preferred) >= 0) preferred else locales[0]
    }

    fun formatCurrency(value: Double): String {
        val format = NumberFormat.getCurrencyInstance(Locale.US)
        return format.format(value)
    }

    // --- Helper function for formatting position size --- //
    fun formatPositionSize(size: String?): String? {
        if (size == null) return null
        return try {
            val number = BigDecimal(size)
            return internalFormatPositionSize(number)
        } catch (e: Exception) {
            Log.w("Formatting", "Failed to format position size: $size", e)
            null // Return null on error
        }
    }

    fun formatPositionSize(size: Double?): String? {
        if (size == null) return null
        return String.format(Locale.getDefault(), "%.1f", size)
    }

    fun formatPriceCents(price: Double): String {
        val cents = NumberFormat.getNumberInstance().apply {
            maximumFractionDigits = 1
            roundingMode = RoundingMode.HALF_UP
        }.format(price * 100)
        return "${cents}¢"
    }

    private fun internalFormatPositionSize(number: BigDecimal): String {
        // Assuming the size represents value in smallest units (e.g., cents/wei)
        // Adjust divisor based on actual currency/token decimals (e.g., 10^6 for USDC, 10^18 for ETH)
        // Using 10^6 (USDC) as a guess
        val divisor = BigDecimal("1000000")
        val value = number.divide(divisor)

        return when {
            value >= BigDecimal(1_000_000) -> String.format(Locale.US, "%.1fM", value.divide(BigDecimal(1_000_000)))
            value >= BigDecimal(1_000) -> String.format(Locale.US, "%.1fK", value.divide(BigDecimal(1_000)))
            else -> String.format(Locale.US, "%.0f", value) // Show whole number if less than 1K
        }
    }

    fun isPriceLow1Percent(price: Double?): Boolean {
        return price != null && price > 0 && price < 0.005
    }

    fun formatPriceAsPercentage(price: Double?): String {
        if (price == null) return "- " // Space instead of percentage sign

        if(isPriceLow1Percent(price)) {
            return "<1%"
        }

        val format = NumberFormat.getPercentInstance(Locale.getDefault())
        format.maximumFractionDigits = 0
        format.minimumFractionDigits = 0
        format.roundingMode = RoundingMode.HALF_UP
        val result = format.format(price)

        return result
    }

    // Function for formatting large numeric values (Volume, Liquidity)
    private fun formatLargeValue(value: Double): String {
        return when {
            value.absoluteValue >= 1_000_000_000 -> String.format(Locale.US, "%.1fB", value / 1_000_000_000)
            value.absoluteValue >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000)
            value.absoluteValue >= 1_000 -> String.format(Locale.US, "%.0fK", value / 1_000)
            else -> String.format(Locale.US, "%.2f", value)
        }.replace(",", " ")
    }

    fun eventCardMetadata(volume: Double?, leagueName: String?, volumeSuffix: String): String =
        listOfNotNull(volume?.let { formatLargeValueUsd(it, volumeSuffix) }, leagueName).joinToString(" · ")

    fun formatLargeValueUsd(value: Double, suffix: String = ""): String {
        return "$${formatLargeValue(value)}$suffix"
    }

    fun getMarketBadgeText(context: Context, badgeState: MarketBadgeState): String {
        return when (badgeState) {
            MarketBadgeState.Resolved -> context.getString(R.string.market_badge_resolved)
            MarketBadgeState.Locked -> context.getString(R.string.market_badge_locked)
            MarketBadgeState.Resolving -> context.getString(R.string.market_badge_resolving)
            is MarketBadgeState.ActiveEndsOnDate -> {
                formatTimeRemainingOrDate(
                    context = context,
                    dateTime = badgeState.endDate,
                )
            }
            MarketBadgeState.Unknown -> context.getString(R.string.market_badge_unknown)
        }
    }

    fun formatRelativePastTime(
        context: Context,
        dateTime: OffsetDateTime,
        now: OffsetDateTime = OffsetDateTime.now(),
    ): String {
        val durationSeconds = ChronoUnit.SECONDS.between(dateTime, now).coerceAtLeast(0)

        return when {
            durationSeconds < MINUTE_IN_SECONDS -> context.getString(
                R.string.relative_time_seconds_ago,
                durationSeconds
            )
            durationSeconds < HOUR_IN_SECONDS -> {
                val minutes = durationSeconds / MINUTE_IN_SECONDS
                context.getString(R.string.relative_time_minutes_ago, minutes)
            }
            durationSeconds < DAY_IN_SECONDS -> {
                val hours = durationSeconds / HOUR_IN_SECONDS
                context.getString(R.string.relative_time_hours_ago, hours)
            }
            durationSeconds < WEEK_IN_SECONDS -> {
                val days = durationSeconds / DAY_IN_SECONDS
                context.getString(R.string.relative_time_days_ago, days)
            }
            else -> formatDateOnly(dateTime, preferredLocale(context.resources.configuration))
        }
    }

    private fun formatTimeRemainingOrDate(
        context: Context,
        dateTime: OffsetDateTime,
        now: OffsetDateTime = OffsetDateTime.now(),
    ): String {
        val durationSeconds = ChronoUnit.SECONDS.between(now, dateTime)
        if (durationSeconds < 0) return context.getString(R.string.market_badge_resolving)

        return when {
            durationSeconds < MINUTE_IN_SECONDS -> context.getString(R.string.market_badge_ends_in_less_than_minute)
            durationSeconds < HOUR_IN_SECONDS -> context.getString(
                R.string.market_badge_ends_in_minutes,
                durationSeconds / MINUTE_IN_SECONDS
            )
            durationSeconds < DAY_IN_SECONDS -> context.getString(
                R.string.market_badge_ends_in_hours,
                durationSeconds / HOUR_IN_SECONDS
            )
            durationSeconds < WEEK_IN_SECONDS -> context.getString(
                R.string.market_badge_ends_in_days,
                durationSeconds / DAY_IN_SECONDS
            )
            else -> {
                val zone = ZoneId.systemDefault()
                val sameYear = dateTime.atZoneSameInstant(zone).year == now.atZoneSameInstant(zone).year
                val skeleton = if (sameYear) SKELETON_MONTH_DAY else SKELETON_MONTH_DAY_YEAR
                val date = formatDate(dateTime, skeleton, preferredLocale(context.resources.configuration))
                context.getString(R.string.market_badge_ends_on_date, date)
            }
        }
    }
}
