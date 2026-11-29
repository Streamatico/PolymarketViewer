package com.streamatico.polymarketviewer.ui.shared

import android.content.res.Configuration
import android.icu.text.DateFormat as IcuDateFormat
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Date
import java.util.Locale

class LocalDateTimeTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun showsTheLocalDayAndTimeWhenTheApiOffsetFallsOnAnotherDay() {
        val midnight = LocalDateTime.of(2026, 11, 30, 0, 15).atZone(ZoneId.systemDefault())
        val apiTime = midnight.toOffsetDateTime().withOffsetSameInstant(ZoneOffset.MIN)

        val day = UiFormatter.formatDateOnly(apiTime, Locale.US)
        val time12 = UiFormatter.formatLocalDateTime(apiTime, Locale.US, use24HourClock = false)
        val time24 = UiFormatter.formatLocalDateTime(apiTime, Locale.US, use24HourClock = true)
        assertEquals("Nov 30, 2026", day)
        assertTrue(time12, time12.contains(day) && time12.contains("12:15"))
        assertTrue(time24, time24.contains(day) && time24.contains("00:15"))
    }

    @Test
    fun tokiPonaFormatsLocalDatesInDetailsCommentsAndBadges() {
        val locale = Locale.forLanguageTag("tok")
        val context = localizedContext(locale)
        val local = LocalDateTime.of(2025, 12, 7, 5, 0).atZone(ZoneId.systemDefault())
        val apiTime = local.toOffsetDateTime().withOffsetSameInstant(ZoneOffset.MIN)

        val day = UiFormatter.formatDateOnly(apiTime, locale)
        val detail = UiFormatter.formatLocalDateTime(apiTime, locale, DateFormat.is24HourFormat(context))
        val expectedDay = IcuDateFormat.getInstanceForSkeleton("yMMMd", locale)
            .format(Date.from(local.toInstant()))
        assertEquals(expectedDay, day)
        assertTrue(detail, detail.contains(day))
        assertEquals(day, UiFormatter.formatRelativePastTime(context, apiTime, apiTime.plusWeeks(2)))

        val future = OffsetDateTime.now().plusYears(2).withOffsetSameInstant(ZoneOffset.MIN)
        val badge = UiFormatter.getMarketBadgeText(context, MarketBadgeState.ActiveEndsOnDate(future))
        assertTrue(badge, badge.contains(UiFormatter.formatDateOnly(future, locale)))
    }

    @Test
    fun dateLabelsFollowTheCompositionLocale() {
        val timestamp = OffsetDateTime.parse("2025-12-07T17:00:00Z")
        val locale = mutableStateOf(Locale.US)
        compose.setContent {
            val config = Configuration(LocalConfiguration.current).apply { setLocale(locale.value) }
            CompositionLocalProvider(LocalConfiguration provides config) {
                Column {
                    Text(localDateText(timestamp))
                    Text(localDateTimeText(timestamp))
                }
            }
        }

        fun assertLabels(expectedLocale: Locale) {
            val clock24 = DateFormat.is24HourFormat(compose.activity)
            compose.onNodeWithText(UiFormatter.formatDateOnly(timestamp, expectedLocale)).assertIsDisplayed()
            compose.onNodeWithText(UiFormatter.formatLocalDateTime(timestamp, expectedLocale, clock24)).assertIsDisplayed()
        }

        assertLabels(Locale.US)
        val tokiPona = Locale.forLanguageTag("tok")
        compose.runOnIdle { locale.value = tokiPona }
        assertLabels(tokiPona)
    }

    private fun localizedContext(locale: Locale) = InstrumentationRegistry.getInstrumentation().targetContext.let { app ->
        app.createConfigurationContext(Configuration(app.resources.configuration).apply { setLocale(locale) })
    }
}
