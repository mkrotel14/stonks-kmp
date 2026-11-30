package com.rdxlabs.stonks.feature.messaging.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.messaging.domain.model.AttachmentUploadProgress
import com.rdxlabs.stonks.feature.messaging.domain.model.AttachmentUploadResult
import com.rdxlabs.stonks.feature.messaging.domain.model.AttachmentUploadSource
import com.rdxlabs.stonks.feature.messaging.domain.repository.AttachmentRepository

public class UploadMessageAttachmentUseCase(
    private val repository: AttachmentRepository,
    private val authorization: MessagingAuthorizationPolicy = MessagingAuthorizationPolicy(),
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        snapshot: GatewaySnapshot,
        channelId: String,
        source: AttachmentUploadSource,
        onProgress: (AttachmentUploadProgress) -> Unit = {},
    ): OperationResult<AttachmentUploadResult> {
        authorization.requireUpload(snapshot, channelId)?.let { return OperationResult.Failure(it) }
        return repository.uploadMessageAttachment(deployment, source, onProgress)
    }
}
