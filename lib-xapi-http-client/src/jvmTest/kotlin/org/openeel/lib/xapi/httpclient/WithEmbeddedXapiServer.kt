package org.openeel.lib.xapi.httpclient

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.ktor.http.ContentType
import io.ktor.http.Url
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.Routing
import io.ktor.server.routing.routing
import kotlinx.serialization.json.Json
import org.openeel.lib.xapi.roomdb.XapiDatabase
import org.openeel.lib.xapi.roomdb.XapiResourceDb
import java.io.File
import java.net.ServerSocket

private val testUids = mutableMapOf<String, Long>()
private var nextTestUid = 1L

private val testUidNumberMapper: (String) -> Long = { uid ->
    synchronized(testUids) {
        testUids.getOrPut(uid) { nextTestUid++ }
    }
}

private val xapiResourceJson = Json {
    encodeDefaults = false
    ignoreUnknownKeys = true
}

data class EmbeddedXapiServerContext(
    val xapiUrl: Url,
    val xapiResource: XapiResourceDb,
)

suspend fun withEmbeddedXapiServer(
    dbDir: File,
    json: Json = Json,
    routingConfig: Routing.(XapiResourceDb) -> Unit,
    block: suspend EmbeddedXapiServerContext.() -> Unit,
) {
    val port = ServerSocket(0).use { it.localPort }
    val xapiDb = Room.databaseBuilder<XapiDatabase>(
        File(dbDir, "xapi.db").absolutePath
    ).setDriver(BundledSQLiteDriver())
        .build()
    val xapiResource = XapiResourceDb(
        xapiDb = xapiDb,
        uidNumberMapper = testUidNumberMapper,
        json = xapiResourceJson,
    )
    val context = EmbeddedXapiServerContext(
        xapiUrl = Url("http://localhost:$port/"),
        xapiResource = xapiResource,
    )

    val server = embeddedServer(Netty, port = port) {
        install(ContentNegotiation) {
            json(json = json, contentType = ContentType.Application.Json)
        }

        routing {
            routingConfig(xapiResource)
        }
    }.start()

    try {
        block(context)
    } finally {
        server.stop(gracePeriodMillis = 100)
    }
}