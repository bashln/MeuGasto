package com.prati.meugasto.domain.nfce

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.charset
import io.ktor.utils.io.readAvailable
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit

/** Página obtida do portal, ainda sem julgamento de bloqueio ou parse. */
data class NfceFetchedPage(val status: Int, val body: String)

interface NfceFetcher {
    suspend fun fetch(url: String, spec: NfcePortalSpec): NfceFetchedPage
}

/**
 * GET direto no portal, com redirect manual limitado à allowlist da UF.
 */
class HttpNfceFetcher(
    httpClient: HttpClient? = null
) : NfceFetcher {
    private val client: HttpClient by lazy {
        httpClient ?: HttpClient(OkHttp) {
            followRedirects = false
            engine {
                config {
                    followRedirects(false)
                    followSslRedirects(false)
                    connectTimeout(15, TimeUnit.SECONDS)
                    readTimeout(15, TimeUnit.SECONDS)
                }
            }
        }
    }

    override suspend fun fetch(url: String, spec: NfcePortalSpec): NfceFetchedPage {
        var currentUrl = url
        var redirectCount = 0

        while (true) {
            if (!NfcePortalCatalog.accepts(spec, currentUrl)) {
                throw NfceScrapeException.NetworkFailure("Portal de destino não autorizado para consulta NFC-e.")
            }

            val response = requestWithRetry(currentUrl)

            if (response.status in 300..399) {
                if (redirectCount >= MAX_REDIRECTS) {
                    throw NfceScrapeException.NetworkFailure("Excesso de redirecionamentos no portal da SEFAZ.")
                }
                val location = response.location
                    ?: throw NfceScrapeException.NetworkFailure("Redirecionamento sem destino no portal da SEFAZ.")
                val normalized = NfceStateRegistryUrls.normalize(location)
                currentUrl = runCatching { URI(currentUrl).resolve(normalized).toString() }.getOrNull()
                    ?: throw NfceScrapeException.NetworkFailure("URL de redirecionamento inválida.")
                currentUrl = NfcePortalCatalog.promoteToHttps(currentUrl, spec)
                redirectCount++
                continue
            }

            if (response.status !in 200..299) {
                return NfceFetchedPage(response.status, response.body)
            }

            if (response.body.length > MAX_HTML_BYTES) {
                throw NfceScrapeException.NetworkFailure("Resposta do portal da SEFAZ excedeu o limite seguro.")
            }

            return NfceFetchedPage(response.status, response.body)
        }
    }

    private suspend fun requestWithRetry(url: String): RawResponse {
        var lastError: Throwable? = null
        repeat(2) { attempt ->
            try {
                return request(url)
            } catch (e: IOException) {
                lastError = e
                if (attempt == 0) return@repeat
            }
        }
        throw NfceScrapeException.NetworkFailure(
            "Falha de comunicação com o portal da SEFAZ.",
            lastError
        )
    }

    private suspend fun request(url: String): RawResponse {
        var status = 0
        var body = ""
        var location: String? = null

        client.prepareGet(url) {
            header(HttpHeaders.UserAgent, USER_AGENT)
            header(HttpHeaders.Accept, "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
        }.execute { response ->
            status = response.status.value
            location = response.headers[HttpHeaders.Location]
            val channel = response.bodyAsChannel()
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            val out = ByteArrayOutputStream()
            while (!channel.isClosedForRead) {
                val read = channel.readAvailable(buffer, 0, buffer.size)
                if (read < 0) break
                if (read == 0) continue
                out.write(buffer, 0, read)
                if (out.size() > MAX_HTML_BYTES) break
            }
            val charset = response.charset() ?: Charsets.UTF_8
            body = out.toByteArray().toString(charset)
        }

        return RawResponse(status, body, location)
    }

    private data class RawResponse(val status: Int, val body: String, val location: String?)

    private companion object {
        const val MAX_REDIRECTS = 5
        const val MAX_HTML_BYTES = 2 * 1024 * 1024
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"
    }
}

/** Normalização de URL que o QR Code imprime com pipes crus. */
internal object NfceStateRegistryUrls {
    fun normalize(rawUrl: String): String = rawUrl.trim().replace("|", "%7C")
}
