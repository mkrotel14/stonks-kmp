package com.rdxlabs.stonks.feature.messaging.domain.repository

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.messaging.domain.model.AttachmentUploadProgress
import com.rdxlabs.stonks.feature.messaging.domain.model.AttachmentUploadResult
import com.rdxlabs.stonks.feature.messaging.domain.model.AttachmentUploadSource

public interface AttachmentRepository {
    public suspend fun uploadMessageAttachment(
        deployment: Deployment,
        source: AttachmentUploadSource,
        onProgress: (AttachmentUploadProgress) -> Unit = {},
    ): OperationResult<AttachmentUploadResult>
}
