package org.openeel.lib.xapi.httpclient

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.routing.route
import kotlinx.serialization.json.Json
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.openeel.lib.xapi.ktorserver.XapiAgentProfileResourceRoute
import org.openeel.libxapi.test.AbstractXapiAgentProfileResourceTest
import org.openeel.lib.xapi.auth.GetAuthenticatedXapiAgentsUseCase
import org.openeel.lib.xapi.resources.XapiAgentProfileResource

class XapiAgentProfileResourceHttpClientTest : AbstractXapiAgentProfileResourceTest() {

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
        block: suspend (XapiAgentProfileResource) -> Unit,
    ) {
        withEmbeddedXapiServer(
            dbDir = temporaryFolder.newFolder(),
            routingConfig = { xapiResource ->
                route("agents") {
                    XapiAgentProfileResourceRoute(
                        agentProfileResource = { xapiResource.agentProfile },
                        json = json,
                    )
                }
            },
        ) {
            block(
                XapiAgentProfileResourceHttpClient(
                    xapiUrl = xapiUrl,
                    httpClient = httpClient,
                    configureRequest = {},
                    json = json,
                )
            )
        }
    }
}