package com.rdxlabs.stonks.feature.messaging.domain.model

public sealed interface TimelinePhase {
    public data object Idle : TimelinePhase
    public data class LoadingInitial(val owner: TimelineOwner) : TimelinePhase
    public data object Ready : TimelinePhase
    public data class LoadingOlder(val owner: TimelineOwner, val beforeMessageId: String) : TimelinePhase
    public data class Failed(val message: String) : TimelinePhase
}
