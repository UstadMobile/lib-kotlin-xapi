package org.openeel.lib.xapi.repository.writequeue

import io.ktor.http.Url
import org.openeel.lib.xapi.resources.XapiResource

/**
 * Like [org.openeel.lib.xapi.XapiResourceFactory], but a different interface. The
 * [DrainXapiRemoteWriteQueueWorker] is internal to the app, so it can be provided with access to a
 * [XapiResource] without requiring the security checks that are needed when communicating with
 * external apps (e.g. when using an embedded Http server or IPC service).
 *
 * This interface must be
 */
fun interface WorkerXapiResourceFactory {

    fun getWorkerXapiResource(
        endpoint: Url,
        authentication: String?
    ): XapiResource

}