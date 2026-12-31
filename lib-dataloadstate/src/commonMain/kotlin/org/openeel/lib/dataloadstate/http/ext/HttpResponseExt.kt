package org.openeel.lib.dataloadstate.http.ext

import io.ktor.client.call.body
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.request
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.etag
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
import kotlin.time.Instant


suspend fun <T : Any> HttpResponse.toDataLoadState(
    typeInfo: TypeInfo,
): DataLoadState<T> {
    return toDataLoadState { body(typeInfo) }
}

fun HttpResponse.consistentThrough(): Instant? {
    return headers[DataLayerHeaders.XConsistentThrough]?.let(Instant::parse)
}


internal fun HttpResponse.permissionsLastModified(): Instant? {
    return headers[DataLayerHeaders.XPermissionsLastModified]?.let(Instant::parse)
}

fun HttpResponse.dataLoadMetaInfo(): DataLoadMetaInfo {
    val varyHeader = headers.getAll(HttpHeaders.Vary)
        ?.joinToString(separator = ",")

    return DataLoadMetaInfo(
        url = request.url,
        lastModified = lastModifiedAsLong(),
        etag = etag(),
        consistentThrough = consistentThrough(),
        varyHeader = varyHeader,
        permissionsLastModified = permissionsLastModified(),
        headers = headers,
    )
}


suspend fun <T : Any> HttpResponse.toDataLoadState(
    bodyAdapter: suspend (HttpResponse) -> T
): DataLoadState<T> {
    val metaInfo = dataLoadMetaInfo()
    return when {
        status == HttpStatusCode.NotModified -> {
            NoDataLoadedState.notModified(metaInfo = metaInfo)
        }

        status == HttpStatusCode.NotFound -> {
            NoDataLoadedState.notFound(metaInfo = metaInfo)
        }

        status.isSuccess() -> {
            DataReadyState(
                data = bodyAdapter(this),
                metaInfo = metaInfo
            )
        }

        else -> {
            DataErrorResult(
                error = HttpErrorResponseException(status.value, status.description),
                metaInfo = metaInfo,
            )
        }
    }
}

internal fun HttpResponse.lastModifiedAsLong(): Long {
    return lastModified()?.time ?: -1
}
