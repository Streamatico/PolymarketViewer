package com.streamatico.polymarketviewer.ui.shared

import android.text.format.DateFormat.is24HourFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.time.OffsetDateTime

@Composable
internal fun localDateTimeText(dateTime: OffsetDateTime): String = UiFormatter.formatLocalDateTime(
    dateTime = dateTime,
    locale = UiFormatter.preferredLocale(LocalConfiguration.current),
    use24HourClock = uses24HourClock(),
)

@Composable
@ReadOnlyComposable
internal fun localDateText(dateTime: OffsetDateTime): String =
    UiFormatter.formatDateOnly(dateTime, UiFormatter.preferredLocale(LocalConfiguration.current))

@Composable
internal fun uses24HourClock(): Boolean {
    val context = LocalContext.current
    var use24HourClock by remember(context, LocalConfiguration.current.locales) {
        mutableStateOf(is24HourFormat(context))
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        use24HourClock = is24HourFormat(context)
    }
    return use24HourClock
}
