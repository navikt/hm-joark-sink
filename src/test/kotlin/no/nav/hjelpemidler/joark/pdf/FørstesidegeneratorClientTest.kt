package no.nav.hjelpemidler.joark.pdf

import io.kotest.matchers.shouldBe
import io.ktor.client.engine.mock.MockEngine
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.fullPath
import kotlinx.coroutines.test.runTest
import no.nav.hjelpemidler.joark.sink.pdf.FørstesideResponse
import no.nav.hjelpemidler.joark.sink.pdf.FørstesidegeneratorClient
import no.nav.hjelpemidler.joark.sink.pdf.OpprettFørstesideRequestConfigurer
import no.nav.hjelpemidler.joark.sink.pdf.OpprettFørstesideResponse
import no.nav.hjelpemidler.joark.test.respondJson
import no.nav.hjelpemidler.joark.test.respondToken
import kotlin.test.Test
import kotlin.test.fail

class FørstesidegeneratorClientTest {
    @Test
    fun `lager førsteside`() = runTest {
        val client = FørstesidegeneratorClient(engine = MockEngine { request ->
            if (request.url.encodedPath == "/token") {
                return@MockEngine respondToken()
            }

            when (request.method) {
                HttpMethod.Post -> {
                    request.url.fullPath shouldBe "/api/foerstesidegenerator/v1/foersteside"

                    respondJson(OpprettFørstesideResponse(ByteArray(0), "1"), HttpStatusCode.Created)
                }

                HttpMethod.Get -> {
                    request.url.fullPath shouldBe "/api/foerstesidegenerator/v1/foersteside/1"

                    respondJson(FørstesideResponse())
                }

                else -> {
                    fail()
                }
            }
        })
        val lagRequest = OpprettFørstesideRequestConfigurer("test", "")
        val førsteside = client.lagFørsteside(lagRequest())
        førsteside.løpenummer shouldBe "1"
    }
}
