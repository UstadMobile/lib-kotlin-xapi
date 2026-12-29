package org.openeel.lib.xapi.httpclient

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.routing.route
import kotlinx.serialization.json.Json
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.openeel.lib.xapi.ktorserver.XapiActivityProfileResourceRoute
import org.openeel.libxapi.test.AbstractXapiActivityProfileResourceTest
import org.openeel.lib.xapi.auth.GetAuthenticatedXapiAgentsUseCase
import org.openeel.lib.xapi.resources.XapiActivityProfileResource

class XapiActivityProfileResourceHttpClientTest : AbstractXapiActivityProfileResourceTest() {

    @Rule
    @JvmField
    val temporaryFolder: TemporaryFolder = TemporaryFolder()

    private val json = Json
    private val httpClient = HttpClient(OkHttp) {
        install(ContentNegotiation) {
            json(json = json)
        }
    }

    override suspend fun withXapiDocumentResource(
        authenticatedAgents: GetAuthenticatedXapiAgentsUseCase,
        block: suspend (XapiActivityProfileResource) -> Unit,
    ) {
        withEmbeddedXapiServer(
            dbDir = temporaryFolder.newFolder(),
            routingConfig = { xapiResource ->
                route("activities") {
                    XapiActivityProfileResourceRoute(
                        activityProfileResource = { xapiResource.activityProfile },
                    )
                }
            },
        ) {
            block(
                XapiActivityProfileResourceHttpClient(
                    xapiUrl = xapiUrl,
                    httpClient = httpClient,
                    configureRequest = {},
                )
            )
        }
    }
}