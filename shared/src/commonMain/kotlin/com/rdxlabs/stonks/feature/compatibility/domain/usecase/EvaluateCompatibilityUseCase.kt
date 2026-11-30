package com.rdxlabs.stonks.feature.compatibility.domain.usecase

import com.rdxlabs.stonks.core.version.SemanticVersion
import com.rdxlabs.stonks.feature.compatibility.domain.model.ClientPlatform
import com.rdxlabs.stonks.feature.compatibility.domain.model.CompatibilityManifest
import com.rdxlabs.stonks.feature.compatibility.domain.model.CompatibilityStatus
import com.rdxlabs.stonks.feature.compatibility.domain.model.InstalledClientVersions
import com.rdxlabs.stonks.feature.compatibility.domain.model.UpdateRequirement

public class EvaluateCompatibilityUseCase {
    public operator fun invoke(
        installed: InstalledClientVersions,
        manifest: CompatibilityManifest,
    ): CompatibilityStatus {
        val minimumAppVersion = when (installed.platform) {
            ClientPlatform.ANDROID -> manifest.minimumAndroidAppVersion
            ClientPlatform.IOS -> manifest.minimumIosAppVersion
            ClientPlatform.LINUX -> manifest.minimumLinuxAppVersion
        }
        val updateRequired = installed.coreMajor < manifest.minimumCoreMajor ||
            SemanticVersion.parse(installed.appVersion) < SemanticVersion.parse(minimumAppVersion)
        val updateRecommended = SemanticVersion.parse(installed.coreVersion) <
            SemanticVersion.parse(manifest.recommendedCoreVersion)

        return CompatibilityStatus(
            requirement = when {
                updateRequired -> UpdateRequirement.REQUIRED
                updateRecommended -> UpdateRequirement.RECOMMENDED
                else -> UpdateRequirement.CURRENT
            },
            minimumAppVersion = minimumAppVersion,
            recommendedCoreVersion = manifest.recommendedCoreVersion,
        )
    }
}
