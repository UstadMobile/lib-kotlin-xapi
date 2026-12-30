package org.openeel.lib.xapi

import io.ktor.http.Url
import org.openeel.lib.xapi.resources.XapiResource

/**
 * Certain components (e.g. an HttpServer, IPC server service, etc) need to be able to get an
 * instance of [XapiResource] based on the endpoint URL and authentication.
 */
fun interface XapiResourceFactory {

    /**
     * Get an instance of [XapiResource]
     *
     * @param endpoint the URL of the endpoint
     * @param authentication e.g. the value of the Authorization header. Usage varies by
     *        implementation.
     */
    suspend fun getXapiResource(
        endpoint: Url,
        authentication: String?,
    ): XapiResource

}