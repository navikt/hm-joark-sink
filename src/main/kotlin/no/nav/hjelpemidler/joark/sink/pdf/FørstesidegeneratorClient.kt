package no.nav.hjelpemidler.joark.sink.pdf

import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.accept
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.request
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import no.nav.hjelpemidler.http.correlationId
import no.nav.hjelpemidler.http.createHttpClient
import no.nav.hjelpemidler.http.openid.entraId
import no.nav.hjelpemidler.http.withCorrelationId
import no.nav.hjelpemidler.joark.sink.Configuration
import no.nav.hjelpemidler.joark.sink.førstesidegenerator.models.FoerstesideResponse
import no.nav.hjelpemidler.joark.sink.førstesidegenerator.models.PostFoerstesideRequest
import no.nav.hjelpemidler.joark.sink.førstesidegenerator.models.PostFoerstesideResponse
import java.io.Closeable

typealias OpprettFørstesideRequest = PostFoerstesideRequest
typealias OpprettFørstesideResponse = PostFoerstesideResponse
typealias FørstesideResponse = FoerstesideResponse

private val log = KotlinLogging.logger {}

class FørstesidegeneratorClient(
    engine: HttpClientEngine,
    baseUrl: String = Configuration.FORSTESIDEGENERATOR_BASE_URL,
) : Closeable {
    private val client = createHttpClient(engine) {
        expectSuccess = false
        entraId(Configuration.FORSTESIDEGENERATOR_SCOPE)
        defaultRequest {
            url(baseUrl)
            accept(ContentType.Application.Json)
            contentType(ContentType.Application.Json)
            correlationId()
        }
    }

    suspend fun lagFørsteside(request: OpprettFørstesideRequest): Førsteside = withCorrelationId {
        log.info { "Lager førsteside, brevkode: ${request.navSkjemaId}, tittel: ${request.overskriftstittel}, arkivtittel: ${request.arkivtittel}, enhetsnummer: ${request.enhetsnummer}" }
        val response = client.post("foersteside") { setBody(request) }
        when (response.status) {
            HttpStatusCode.Created -> {
                val body = response.body<OpprettFørstesideResponse>()
                val løpenummer = checkNotNull(body.loepenummer) {
                    "Mangler løpenummer i svaret fra førstesidegenerator!"
                }
                log.info {
                    "Førsteside ble generert med løpenummer: $løpenummer"
                }
                val fysiskDokument = checkNotNull(body.foersteside) {
                    "Mangler førsteside i svaret fra førstesidegenerator!"
                }
                Førsteside(
                    fysiskDokument = fysiskDokument,
                    tittel = request.overskriftstittel,
                    brevkode = request.navSkjemaId,
                    løpenummer = løpenummer,
                )
            }

            else -> response.feilmelding()
        }
    }

    override fun close() {
        client.close()
    }

    private suspend fun HttpResponse.feilmelding(): Nothing {
        val body = runCatching { bodyAsText() }.getOrElse { it.message }
        error("Uventet svar fra førstesidegenerator, kall: '${request.method.value} ${request.url}', status: '${status}', body: '$body'")
    }
}
