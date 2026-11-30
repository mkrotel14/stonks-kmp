package com.rdxlabs.stonks.feature.settings.sync.domain.model

public object SynchronizedSettingsLimits {
    public const val MAX_KEYS_PER_REQUEST: Int = 100
    public const val MAX_KEY_LENGTH: Int = 128
    public const val MAX_VALUE_LENGTH: Int = 1_048_576
    public const val MAX_TOTAL_VALUE_LENGTH: Int = 2_097_152
}
