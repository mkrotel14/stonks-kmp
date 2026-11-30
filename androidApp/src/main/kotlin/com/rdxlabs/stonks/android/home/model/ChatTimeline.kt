package com.rdxlabs.stonks.android.home.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A row in the rendered conversation: a day divider or a message. */
sealed interface ChatTimelineItem {
    val key: String

    data class DateSeparator(val label: String, override val key: String) : ChatTimelineItem

    data class Entry(
        val message: UiChatMessage,
        /** True when the previous message has the same author shortly before. */
        val grouped: Boolean,
    ) : ChatTimelineItem {
        override val key: String get() = message.id
    }
}

private const val GROUP_GAP_MS: Long = 5 * 60 * 1000

private val DAY_FORMAT: DateTimeFormatter = DateTimeFormatter
    .ofPattern("EEEE, d MMMM", Locale.getDefault())
    .withZone(ZoneId.systemDefault())

/** Splits a chronological message list into day-separated, grouped rows. */
fun buildChatTimeline(messages: List<UiChatMessage>): List<ChatTimelineItem> {
    val items = ArrayList<ChatTimelineItem>(messages.size)
    var previousDate: LocalDate? = null
    var previous: UiChatMessage? = null
    for (message in messages) {
        val date = Instant.ofEpochMilli(message.timestampMs)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        val newDay = date != previousDate
        if (newDay) {
            items += ChatTimelineItem.DateSeparator(
                label = DAY_FORMAT.format(Instant.ofEpochMilli(message.timestampMs)),
                key = "day-$date",
            )
        }
        val grouped = !newDay &&
            previous != null &&
            previous.authorId == message.authorId &&
            message.timestampMs - previous.timestampMs < GROUP_GAP_MS
        items += ChatTimelineItem.Entry(message = message, grouped = grouped)
        previousDate = date
        previous = message
    }
    return items
}
