package com.rdxlabs.stonks.feature.messaging.domain.model

public data class SendableEmbed(
    val iconUrl: String? = null,
    val url: String? = null,
    val title: String? = null,
    val description: String? = null,
    val mediaFileId: String? = null,
    val colour: String? = null,
)
