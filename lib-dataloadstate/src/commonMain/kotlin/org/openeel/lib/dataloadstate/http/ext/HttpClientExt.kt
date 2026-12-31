package org.openeel.lib.dataloadstate.http.ext

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.http.Url
import io.ktor.util.reflect.TypeInfo
import io.ktor.util.reflect.typeInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.openeel.lib.dataloadstate.DataErrorResult
import org.openeel.lib.dataloadstate.DataLoadMetaInfo
import org.openeel.lib.dataloadstate.DataLoadState
import org.openeel.lib.dataloadstate.DataLoadingState

suspend fun <T : Any> HttpClient.getAsDataLoadState(
    url: Url,
    typeInfo: TypeInfo,
    block: HttpRequestBuilder.() -> Unit = { },
): DataLoadState<T> {
    return getAsDataLoadState(
        url = url,
        bodyAdapter = { it.body(typeInfo = typeInfo) },
        block = block,
    )
}

suspend fun <T : Any> HttpClient.getAsDataLoadState(
    url: Url,
    bodyAdapter: suspend (HttpResponse) -> T,
    block: HttpRequestBuilder.() -> Unit = { },
): DataLoadState<T> {
    return try {
        get(url) {
            block()
        }.toDataLoadState(bodyAdapter = bodyAdapter)
    } catch (throwable: Throwable) {
        DataErrorResult(
            error = throwable,
            metaInfo = DataLoadMetaInfo(url = url)
        )
    }
}

suspend inline fun <reified T : Any> HttpClient.getAsDataLoadState(
    url: Url,
    noinline block: HttpRequestBuilder.() -> Unit = { },
): DataLoadState<T> {
    return getAsDataLoadState(url, typeInfo<T>(), block)
}

inline fun <reified T : Any> HttpClient.getDataLoadResultAsFlow(
    noinline urlFn: suspend () -> Url,
    noinline block: HttpRequestBuilder.() -> Unit = { },
): Flow<DataLoadState<T>> {
    return flow {
        val url = urlFn()
        emit(DataLoadingState(metaInfo = DataLoadMetaInfo(url = url)))
        emit(getAsDataLoadState(url, block = block))
    }
}

fun <T : Any> HttpClient.getDataLoadResultAsFlow(
    urlFn: suspend () -> Url,
    bodyAdapter: suspend (HttpResponse) -> T,
    requestBuilder: HttpRequestBuilder.() -> Unit = { },
): Flow<DataLoadState<T>> {
    return flow {
        val url = urlFn()
        emit(DataLoadingState(metaInfo = DataLoadMetaInfo(url = url)))
        emit(getAsDataLoadState(url, bodyAdapter = bodyAdapter, block = requestBuilder))
    }
}