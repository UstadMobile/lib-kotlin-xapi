package org.openeel.lib.xapi.repository

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.http.ContentType
import io.ktor.http.Url
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.Routing
import io.ktor.server.routing.routing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import org.openeel.lib.xapi.httpclient.XapiResourceHttpClient
import org.openeel.lib.xapi.remotewritequeue.DrainXapiRemoteWriteQueueUseCase
import org.openeel.lib.xapi.remotewritequeue.EnqueueDrainXapiRemoteWriteQueueUseCase
import org.openeel.lib.xapi.roomdb.XapiDatabase
import org.openeel.lib.xapi.roomdb.XapiResourceDb
import org.openeel.lib.xapi.roomdb.writequeue.XapiRemoteWriteQueueDbImpl
import org.openeel.lib.xapi.resources.XapiResource
import org.openeel.lib.xapi.resources.local.XapiResourceLocal
import java.io.File
import java.net.ServerSocket
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation as ContentNegotiationClient

private val xapiResourceJson = Json {
    encodeDefaults = false
    ignoreUnknownKeys = true
}

class RepositoryTestClient(
    val dir: File,
    val xapiDb: XapiDatabase,
    val localDataSource: XapiResourceLocal,
    val remoteDataSource: XapiResource,
    private val json: Json = Json,
) {
    private val drainRemoteWriteQueueChannel = Channel<Boolean>(capacity = Channel.UNLIMITED)

    private val enqueueDrainRemoteWriteQueueUseCase: EnqueueDrainXapiRemoteWriteQueueUseCase = {
        drainRemoteWriteQueueChannel.send(true)
    }

    private val xapiRemoteWriteQueue = XapiRemoteWriteQueueDbImpl(
        xapiDb = xapiDb,
        accountGuid = "test",
        enqueueDrainRemoteWriteQueueUseCase = enqueueDrainRemoteWriteQueueUseCase,
    )

    private val drainRemoteWriteQueueUseCase = DrainXapiRemoteWriteQueueUseCase(
        remoteDataSource = remoteDataSource,
        localDataSource = localDataSource,
        xapiRemoteWriteQueue = xapiRemoteWriteQueue,
        json = json,
    )

    val datasource = XapiResourceRepository(
        local = localDataSource,
        remote = remoteDataSource,
        remoteWriteQueue = xapiRemoteWriteQueue,
        json = json,
    )

    private val clientScope = CoroutineScope(Dispatchers.Default + Job())

    init {
        clientScope.launch {
            while(true) {
                drainRemoteWriteQueueChannel.receive()
                drainRemoteWriteQueueUseCase()
            }
        }
    }

    fun close() {
        clientScope.cancel()
    }
}

data class EmbeddedRepositoryServerContext(
    val xapiUrl: Url,
    val xapiResource: XapiResourceDb,
)

data class RepositoryTestContext(
    val serverContext: EmbeddedRepositoryServerContext,
    val clients: List<RepositoryTestClient>,
)

suspend fun withEmbeddedServerAndRepositoryClients(
    workDir: File,
    start: Boolean = true,
    routingConfig: Routing.(EmbeddedRepositoryServerContext) -> Unit,
    numClients: Int = 1,
    json: Json = Json,
    httpClient: HttpClient = HttpClient(OkHttp) {
        install(ContentNegotiationClient) {
            json(json = json)
        }
    },
    block: suspend RepositoryTestContext.() -> Unit,
) {
    val serverDir = File(workDir, "server").apply { mkdirs() }
    val serverDb = Room.databaseBuilder<XapiDatabase>(
        File(serverDir, "xapi.db").absolutePath
    ).setDriver(BundledSQLiteDriver())
        .build()

    val uidNumbers = mutableMapOf<String, Long>()
    var nextUidNumber = 1L
    val uidNumberMapper: (String) -> Long = { uid ->
        synchronized(uidNumbers) {
            uidNumbers.getOrPut(uid) { nextUidNumber++ }
        }
    }

    val serverResource = XapiResourceDb(
        xapiDb = serverDb,
        uidNumberMapper = uidNumberMapper,
        json = xapiResourceJson,
    )
    val port = ServerSocket(0).use { it.localPort }
    val serverContext = EmbeddedRepositoryServerContext(
        xapiUrl = Url("http://localhost:$port/"),
        xapiResource = serverResource,
    )
    val server = embeddedServer(Netty, port = port) {
        install(ContentNegotiation) {
            json(json = json, contentType = ContentType.Application.Json)
        }
        routing {
            routingConfig(serverContext)
        }
    }

    if(start) {
        server.start()
    }

    val clients = (1 .. numClients).map { index ->
        val clientDir = File(workDir, "client-$index").apply { mkdirs() }
        val xapiDb = Room.databaseBuilder<XapiDatabase>(
            File(clientDir, "xapi.db").absolutePath
        ).setDriver(BundledSQLiteDriver())
            .build()
        val localDataSource = XapiResourceDb(
            xapiDb = xapiDb,
            uidNumberMapper = uidNumberMapper,
            json = xapiResourceJson,
        )

        RepositoryTestClient(
            dir = clientDir,
            xapiDb = xapiDb,
            localDataSource = localDataSource,
            remoteDataSource = XapiResourceHttpClient(
                xapiUrl = serverContext.xapiUrl,
                httpClient = httpClient,
                configureRequest = {},
                json = json,
            ),
            json = json,
        )
    }

    try {
        block(
            RepositoryTestContext(
                serverContext = serverContext,
                clients = clients,
            )
        )
    } finally {
        clients.forEach { it.close() }
        server.stop(gracePeriodMillis = 100)
    }
}