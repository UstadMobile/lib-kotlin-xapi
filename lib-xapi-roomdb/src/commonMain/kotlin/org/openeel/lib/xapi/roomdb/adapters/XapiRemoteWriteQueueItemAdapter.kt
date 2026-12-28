package org.openeel.lib.xapi.roomdb.adapters

import org.openeel.lib.xapi.roomdb.entities.XapiRemoteWriteQueueItemEntity
import org.openeel.lib.xapi.remotewritequeue.XapiRemoteWriteQueueItem
import kotlin.time.Clock

fun XapiRemoteWriteQueueItemEntity.asModel(): XapiRemoteWriteQueueItem {
    return XapiRemoteWriteQueueItem(
        xrqItemId = xrqItemId,
        method = xrqMethod,
        resource = xrqResource,
        itemId = xrqEntityItemId,
    )
}

fun XapiRemoteWriteQueueItem.asEntity(
    accountGuid: String,
    timeQueued: Long = Clock.System.now().toEpochMilliseconds(),
    attemptCount: Int = 0,
    timeWritten: Long = 0,
): XapiRemoteWriteQueueItemEntity {
    return XapiRemoteWriteQueueItemEntity(
        xrqItemId = xrqItemId,
        xrqMethod = method,
        xrqResource = resource,
        xrqEntityItemId = itemId,
        xrqTimeQueued = timeQueued,
        xrqAttemptCount = attemptCount,
        xrqTimeWritten = timeWritten,
        xrqAccountGuid = accountGuid,
    )
}
