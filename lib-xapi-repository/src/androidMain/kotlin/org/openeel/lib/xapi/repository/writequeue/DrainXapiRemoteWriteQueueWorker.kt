package org.openeel.lib.xapi.repository.writequeue

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import io.github.aakira.napier.Napier
import io.ktor.http.Url
import org.openeel.lib.xapi.XapiResourceFactory
import org.openeel.lib.xapi.remotewritequeue.DrainXapiRemoteWriteQueueUseCase
import org.openeel.lib.xapi.repository.XapiResourceRepository

class DrainXapiRemoteWriteQueueWorker(
    context: Context,
    params: WorkerParameters
): CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val endpointUrl = inputData.getString(KEY_ENDPOINT_URL)?.let { Url(it) }
            ?: return Result.failure().also {
                Log.e("DrainXapiRemoteWriteQueueWorker", "Worker received no endpoint")
            }

        val auth = inputData.getString(KEY_AUTH)

        val xapiResourceRepository = (applicationContext as? XapiResourceFactory)?.getXapiResource(
            endpoint = endpointUrl,
            authentication = auth,
        ) as? XapiResourceRepository ?: return Result.failure().also {
            Log.e("DrainXapiRemoteWriteQueueWorker", "Worker could not get repository")
        }

        val drainXapiRemoteWriteQueueUseCase = DrainXapiRemoteWriteQueueUseCase(
            xapiRemoteWriteQueue = xapiResourceRepository.remoteWriteQueue,
            remoteDataSource = xapiResourceRepository.remote,
            localDataSource = xapiResourceRepository.local,
            json = xapiResourceRepository.json,
        )


        val logPrefix = "DrainXapiRemoteWriteQueueWorker"

        return try {
            drainXapiRemoteWriteQueueUseCase()
            Napier.d("$logPrefix completed successfully")
            Result.success()
        }catch(e: Throwable) {
            Napier.w("$logPrefix error", e)
            Result.failure()
        }
    }

    companion object {
        const val KEY_ENDPOINT_URL = "endpointUrl"

        const val KEY_AUTH = "auth"
    }

}
