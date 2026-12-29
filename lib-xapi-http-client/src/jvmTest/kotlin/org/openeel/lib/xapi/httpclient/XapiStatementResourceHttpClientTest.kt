package org.openeel.lib.xapi.httpclient

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.openeel.lib.xapi.ktorserver.XapiStatementsResourceRoute
import org.openeel.libxapi.test.AbstractXapiStatementResourceTest
import org.openeel.libxapi.test.res.SampleXapiStatement
import org.openeel.libxapi.test.res.xapiSampleStatements
import org.openeel.lib.xapi.resources.XapiStatementsResource
import kotlin.test.Test

class XapiStatementResourceHttpClientTest : AbstractXapiStatementResourceTest() {

    @Rule
    @JvmField
    val temporaryFolder: TemporaryFolder = TemporaryFolder()

    private val httpClient = HttpClient(OkHttp) {
        install(ContentNegotiation) {
            json(json = json)
        }
    }

    override fun loadXapiSampleStatements(): List<SampleXapiStatement> = xapiSampleStatements()

    override suspend fun withXapiStatementResource(block: suspend (XapiStatementsResource) -> Unit) {
        withEmbeddedXapiServer(
            dbDir = temporaryFolder.newFolder(),
            routingConfig = { xapiResource ->
                XapiStatementsResourceRoute(
                    statementResource = { xapiResource.statements },
                    json = json,
                )
            },
        ) {
            block(
                XapiStatementsResourceHttpClient(
                    xapiUrl = xapiUrl,
                    httpClient = httpClient,
                    configureRequest = {},
                    json = json,
                )
            )
        }
    }

    @Test
    fun thisIsATestClass() {}
}