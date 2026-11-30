package com.rdxlabs.stonks.feature.compatibility.domain.usecase

import com.rdxlabs.stonks.feature.compatibility.domain.model.ClientPlatform
import com.rdxlabs.stonks.feature.compatibility.domain.model.CompatibilityManifest
import com.rdxlabs.stonks.feature.compatibility.domain.model.InstalledClientVersions
import com.rdxlabs.stonks.feature.compatibility.domain.model.UpdateRequirement
import kotlin.test.Test
import kotlin.test.assertEquals

class EvaluateCompatibilityUseCaseTest {
    private val manifest = CompatibilityManifest(
        minimumAndroidAppVersion = "1.2.0",
        minimumIosAppVersion = "1.1.0",
        minimumLinuxAppVersion = "3.2.2",
        minimumCoreMajor = 1,
        recommendedCoreVersion = "1.1.0",
    )
    private val useCase = EvaluateCompatibilityUseCase()

    @Test
    fun requiresAnAppBelowItsPlatformMinimum() {
        val status = useCase(InstalledClientVersions(ClientPlatform.ANDROID, "1.1.9", "1.1.0", 1), manifest)
        assertEquals(UpdateRequirement.REQUIRED, status.requirement)
    }

    @Test
    fun recommendsANewerCompatibleCore() {
        val status = useCase(InstalledClientVersions(ClientPlatform.IOS, "1.1.0", "1.0.4", 1), manifest)
        assertEquals(UpdateRequirement.RECOMMENDED, status.requirement)
    }

    @Test
    fun acceptsCurrentVersions() {
        val status = useCase(InstalledClientVersions(ClientPlatform.LINUX, "3.2.2", "1.1.0", 1), manifest)
        assertEquals(UpdateRequirement.CURRENT, status.requirement)
    }
}
