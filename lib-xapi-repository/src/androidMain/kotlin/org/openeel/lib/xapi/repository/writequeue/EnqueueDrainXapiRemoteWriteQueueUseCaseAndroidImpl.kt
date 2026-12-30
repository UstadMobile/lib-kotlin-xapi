package org.openeel.lib.xapi.repository.writequeue

import android.content.Context
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import io.ktor.http.Url
import org.openeel.lib.xapi.remotewritequeue.EnqueueDrainXapiRemoteWriteQueueUseCase

/**
 * Enqueue a [WorkManager] work item to drain the Xapi Remote Write Queue. The ApplicationContext
 * must implement [org.openeel.lib.xapi.XapiResourceFactory] to enable the Worker to retrieve a
 * [org.openeel.lib.xapi.repository.XapiResourceRepository].
 */
class EnqueueDrainXapiRemoteWriteQueueUseCaseAndroidImpl(
    private val context: Context,
    private val endpointUrl: Url,
    private val accountUid: String,
    private val authorization: () -> String? = { null },
): EnqueueDrainXapiRemoteWriteQueueUseCase {

    override suspend fun invoke() {
        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueWorkName = "$UNIQUE_NAME_PREFIX-$endpointUrl-$accountUid",
            existingWorkPolicy = ExistingWorkPolicy.KEEP,
            request = OneTimeWorkRequestBuilder<DrainXapiRemoteWriteQueueWorker>()
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .setInputData(
                    Data.Builder()
                        .putString(
                            DrainXapiRemoteWriteQueueWorker.KEY_ENDPOINT_URL, endpointUrl.toString()
                        )
                        .also { builder ->
                            authorization()?.also {
                                builder.putString(DrainXapiRemoteWriteQueueWorker.KEY_AUTH, it)
                            }
                        }
                        .build()
                )
                .build()
        )
    }

    companion object {

        const val UNIQUE_NAME_PREFIX = "drainxapiremotewrite"

    }

}
