package com.rdxlabs.stonks.android.home.ui

import com.rdxlabs.stonks.feature.settings.preferences.domain.model.TimeFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TIME_24: DateTimeFormatter = DateTimeFormatter
    .ofPattern("HH:mm")
    .withZone(ZoneId.systemDefault())

private val TIME_12: DateTimeFormatter = DateTimeFormatter
    .ofPattern("h:mm a", Locale.getDefault())
    .withZone(ZoneId.systemDefault())

private val MESSAGE_DATE: DateTimeFormatter = DateTimeFormatter
    .ofPattern("d MMMM", Locale.getDefault())
    .withZone(ZoneId.systemDefault())

/** Clock-only label ("14:32" / "2:32 PM") used by the compact gutter. */
fun messageTimeLabel(timestampMs: Long, timeFormat: TimeFormat): String =
    when (timeFormat) {
        TimeFormat.TWELVE_HOUR -> TIME_12
        TimeFormat.TWENTY_FOUR_HOUR -> TIME_24
    }.format(Instant.ofEpochMilli(timestampMs))

/** Full message timestamp: time today, "Yesterday at …", or date + time. */
fun messageTimestampLabel(timestampMs: Long, timeFormat: TimeFormat): String {
    if (timestampMs <= 0L) return ""
    val date = Instant.ofEpochMilli(timestampMs).atZone(ZoneId.systemDefault()).toLocalDate()
    val today = LocalDate.now()
    val time = messageTimeLabel(timestampMs, timeFormat)
    return when (date) {
        today -> time
        today.minusDays(1) -> "Yesterday at $time"
        else -> "${MESSAGE_DATE.format(Instant.ofEpochMilli(timestampMs))} at $time"
    }
}
