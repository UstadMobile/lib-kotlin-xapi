package org.openeel.lib.xapi.httpclient.ext

import io.ktor.client.call.body
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.request
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.etag
import io.ktor.http.fromHttpToGmtDate
import io.ktor.http.isSuccess
import io.ktor.http.lastModified
import io.ktor.util.reflect.TypeInfo
import org.openeel.lib.dataloadstate.DataErrorResult
import org.openeel.lib.dataloadstate.DataLayerHeaders
import org.openeel.lib.dataloadstate.DataLoadMetaInfo
import org.openeel.lib.dataloadstate.DataLoadState
import org.openeel.lib.dataloadstate.DataReadyState
import org.openeel.lib.dataloadstate.NoDataLoadedState
import org.openeel.lib.dataloadstate.throwable.HttpErrorResponseException
import org.openeel.lib.xapi.exceptions.XapiException
import org.openeel.lib.xapi.model.XapiDocument
import org.openeel.lib.xapi.model.XapiDocumentByteArrayImpl
import kotlin.time.Instant

/**
 * Throw a [XapiException] if the response status is not successful.
 */
fun HttpResponse.throwXapiExceptionIfNotSuccessful() {
    if(!status.isSuccess())
        throw XapiException(status.value, status.description)
}


/**
 * Convert the Http Body to a XapiDocument using the bodyAsBytes() function
 */
internal suspend fun HttpResponse.bodyAsXapiDocument(): XapiDocument {
    return XapiDocumentByteArrayImpl(
        type = headers[HttpHeaders.ContentType] ?: "application/octet-stream",
        updated = headers[HttpHeaders.LastModified]?.fromHttpToGmtDate()
            ?: throw IllegalArgumentException("bodyAsXapiDocument: No Last-Modified header found in response"),
        contents = bodyAsBytes()
    )
}
