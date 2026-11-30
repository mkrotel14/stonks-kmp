package com.rdxlabs.stonks.feature.settings.profile.domain.model

public sealed interface ProfileImageEdit {
    public data object Unchanged : ProfileImageEdit

    public data class Upload(val source: ProfileImageSource) : ProfileImageEdit

    public data object Clear : ProfileImageEdit
}
