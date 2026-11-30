package com.rdxlabs.stonks.android.home.model

import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.model.FileReference

/**
 * Media-service URLs, matching the desktop client: avatar files keep their
 * animation (`original?animated=1`), and users without an avatar fall back
 * to the server-generated default avatar.
 */
object MediaUrls {

    fun avatar(deployment: Deployment, userId: String, file: FileReference?): String =
        file?.let { autumnFile(deployment, it.tag, it.id, animated = true) }
            ?: "${apiBase(deployment)}/users/$userId/default_avatar"

    fun avatarById(deployment: Deployment, userId: String, fileId: String?, tag: String = "avatars"): String =
        fileId?.let { autumnFile(deployment, tag, it, animated = true) }
            ?: "${apiBase(deployment)}/users/$userId/default_avatar"

    fun serverIcon(deployment: Deployment, icon: FileReference?): String? =
        icon?.let { autumnFile(deployment, it.tag.ifEmpty { "icons" }, it.id, animated = false) }

    private fun autumnFile(deployment: Deployment, tag: String, id: String, animated: Boolean): String? {
        val base = deployment.endpoints.autumn?.trimEnd('/') ?: return null
        val suffix = if (animated) "/original?animated=1" else ""
        return "$base/$tag/$id$suffix"
    }

    private fun apiBase(deployment: Deployment): String = deployment.endpoints.api.trimEnd('/')
}
