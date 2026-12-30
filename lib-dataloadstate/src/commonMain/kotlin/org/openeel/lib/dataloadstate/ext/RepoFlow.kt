package org.openeel.lib.dataloadstate.ext

import io.ktor.http.Headers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch
import org.openeel.lib.dataloadstate.DataLoadParams
import org.openeel.lib.dataloadstate.DataLoadState
import org.openeel.lib.dataloadstate.DataLoadingState
import org.openeel.lib.dataloadstate.DataReadyState

internal const val LOADED_DEQUE_SIZE = 4

/**
 * Create an offline-first repository flow that will:
 *
 * a) Immediately emit the local data, if available.
 * b) Asynchronously collects the remote data. The ETag and Last-Modified headers (if provided) from
 *    the local data are used to set the request headers on the DataLoadParams passed to the remote.
 * c) Invokes onRemoteUpdated when new remote data is ready. This should generally then be used to
 *    update the local data source (e.g. using the updateLocal function).
 *
 * @receiver A Flow from a local datasource
 * @param dataLoadParams the base DataLoadParams to use when requesting remote data.
 * @param remoteFlow a function that returns a flow of the remote data for the given [DataLoadParams].
 *        The [DataLoadParams] will include If-Modified-Since and If-None-Match headers from the
 *        local data where available. Recent duplicate emissions from the receiver local flow (as per
 *        ETag/LastModified headers) will be filtered so that remoteFlow will only be invoked once
 *        per distinct local data emission.
 * @param onEachAfterSend a function that runs after the local and remote data are combined and
 *        emitted. This can be used to run a check for remote deletion in the background without
 *        making the user wait. This function will be canceled if newer data is emitted.
 *
 * @return A combined flow of the local and remote data.
 */
fun <T: Any, R: Any> Flow<DataLoadState<T>>.asRepoFlow(
    dataLoadParams: DataLoadParams,
    remoteFlow: (DataLoadParams) -> Flow<DataLoadState<R>>,
    onRemoteUpdated: suspend (DataReadyState<R>) -> Unit,
    onEachAfterSend: (suspend (DataLoadState<T>) -> Unit)? = null,
): Flow<DataLoadState<T>> {
    return channelFlow {
        val remoteFlowState = MutableStateFlow<DataLoadState<R>>(DataLoadingState())

        val sharedLocal = this@asRepoFlow.shareIn(
            scope = this, started = SharingStarted.Lazily
        ).distinctUntilChanged { old, new ->
            old.metaInfo.headers.responseETagAndLastModified().isStillValid(
                other = new.metaInfo.headers.responseETagAndLastModified()
            )
        }

        launch {
            sharedLocal.combine(remoteFlowState) { localState, remoteState ->
                localState.combineWithRemote(remoteState)
            }.collectLatest {
                send(it)
                onEachAfterSend?.invoke(it)
            }
        }

        launch {
            val remoteLoadedDeque = ArrayDeque<Headers>(LOADED_DEQUE_SIZE)
            sharedLocal.filter { newLocalState ->
                val newLocalStateEtagAndLastModified = newLocalState.metaInfo.headers
                    .responseETagAndLastModified()

                !remoteLoadedDeque.any { prevRemoteHeaders ->
                    prevRemoteHeaders.responseETagAndLastModified().isStillValid(
                        other = newLocalStateEtagAndLastModified
                    )
                }
            }.collectLatest { localState ->
                remoteFlow(
                    dataLoadParams.copyToValidateOnRemote(localState.metaInfo)
                ).collect { remoteState ->
                    remoteFlowState.value = remoteState

                    remoteState.takeIfShouldUpdateLocal(localState)?.also {
                        onRemoteUpdated(it)
                        if(remoteLoadedDeque.size > LOADED_DEQUE_SIZE) {
                            remoteLoadedDeque.removeLast()
                        }
                        remoteLoadedDeque.addFirst(remoteState.metaInfo.headers)
                    }
                }
            }
        }
    }
}