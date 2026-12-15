package com.prati.meugasto.domain.nfce

import com.prati.meugasto.domain.nfce.parser.NfceHtmlParsers
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.charset
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.URI
import java.util.concurrent.TimeUnit

sealed class NfceScrapeException(
    message: String,
    cause: Throwable? = null
) : Exception(message, cause) {
    class InvalidUrl(
        message: String = "QR Code inválido ou fora do padrão de portal NFC-e."
    ) : NfceScrapeException(message)

    class UnsupportedState(
        val detectedUf: String?,
        val supportedUfs: List<String>
    ) : NfceScrapeException(
        buildString {
            if (detectedUf != null) {
                append("Estado $detectedUf ainda não suportado.")
            } else {
                append("Estado desta NFC-e ainda não suportado.")
            }
            if (supportedUfs.isNotEmpty()) {
                append(" Estados disponiveis: ${supportedUfs.joinToString(", ")}.")
            }
        }
    )

    class NetworkFailure(
        message: String,
        cause: Throwable? = null
    ) : NfceScrapeException(message, cause)

    class ParseFailure(
        message: String,
        cause: Throwable? = null
    ) : NfceScrapeException(message, cause)

    class VerificationRequired(
        val url: String,
        val stateUf: String,
        val allowedHosts: List<String>,
        message: String = "O portal da SEFAZ ($stateUf) exige verificação humana."
    ) : NfceScrapeException(message)
}

interface NfceScraper {
    suspend fun scrapeUrl(url: String): Result<NfceScrapedData>
    fun parseHtml(html: String, url: String): Result<NfceScrapedData>
    fun parseHtmlForAccessKey(
        html: String,
        url: String,
        accessKey: String
    ): Result<NfceScrapedData> = parseHtml(html, url)
}

/**
 * Busca a NFC-e no portal da UF e converte o DANFE simplificado em dados.
 *
 * A UF vem da chave de acesso; o host da URL só precisa pertencer à mesma UF.
 * Portais marcados como `WEBVIEW` nunca são buscados por GET: o chamador recebe
 * `VerificationRequired` e conduz a leitura assistida.
 */
class NfceScraperEngine(
    httpClient: HttpClient? = null
) : NfceScraper {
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

    private data class Target(
        val qr: NfceQrCode,
        val spec: NfcePortalSpec,
        val url: String
    )

    private data class FetchedPage(
        val html: String,
        val finalUrl: String
    )

    override suspend fun scrapeUrl(url: String): Result<NfceScrapedData> = withContext(Dispatchers.IO) {
        try {
            val target = resolve(url)
            if (target.spec.fetchMode == NfceFetchMode.WEBVIEW) {
                throw verificationRequired(target.url, target.spec)
            }

            val fetched = fetchWithFallback(target)
            val scrapedData = try {
                parseWith(target.spec, fetched.html, target.qr)
            } catch (e: NfceScrapeException.ParseFailure) {
                if (NfceChallengeDetector.isChallengeHtml(fetched.html)) {
                    throw verificationRequired(fetched.finalUrl, target.spec)
                }
                throw e
            }
            Result.success(scrapedData)
        } catch (e: CancellationException) {
            throw e
        } catch (e: NfceScrapeException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(
                NfceScrapeException.NetworkFailure(
                    "Falha de comunicação com o portal da SEFAZ.",
                    e
                )
            )
        }
    }

    override fun parseHtml(html: String, url: String): Result<NfceScrapedData> {
        return parseHtmlInternal(html, url, knownAccessKey = null)
    }

    override fun parseHtmlForAccessKey(
        html: String,
        url: String,
        accessKey: String
    ): Result<NfceScrapedData> {
        return parseHtmlInternal(html, url, knownAccessKey = accessKey)
    }

    private fun parseHtmlInternal(
        html: String,
        url: String,
        knownAccessKey: String?
    ): Result<NfceScrapedData> {
        return try {
            val target = try {
                resolve(url)
            } catch (e: NfceScrapeException.InvalidUrl) {
                resolveFromCapturedHtml(html, knownAccessKey) ?: throw e
            }
            Result.success(parseWith(target.spec, html, target.qr))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseWith(
        spec: NfcePortalSpec,
        html: String,
        qr: NfceQrCode
    ): NfceScrapedData = try {
        NfceHtmlParsers.forLayout(spec.layout).parse(html, qr)
    } catch (e: NfceScrapeException) {
        throw e
    } catch (e: Exception) {
        throw NfceScrapeException.ParseFailure(
            e.message ?: "Não foi possível extrair os itens da nota fiscal.",
            e
        )
    }

    private fun verificationRequired(
        url: String,
        spec: NfcePortalSpec
    ): NfceScrapeException.VerificationRequired = NfceScrapeException.VerificationRequired(
        url = url,
        stateUf = spec.uf,
        allowedHosts = NfcePortalCatalog.allowedHosts(spec)
    )

    private fun resolve(rawUrl: String): Target {
        val qr = NfceQrCodeParser.parse(rawUrl)
        val spec = NfcePortalCatalog.byUf(qr.uf)
            ?: throw NfceScrapeException.UnsupportedState(qr.uf, NfcePortalCatalog.supportedUfs())

        if (!NfcePortalCatalog.accepts(spec, rawUrl)) {
            throw NfceScrapeException.InvalidUrl(
                "QR Code aponta para um portal que não pertence ao estado ${qr.uf}."
            )
        }

        return Target(qr, spec, NfcePortalCatalog.promoteToHttps(rawUrl, spec))
    }

    /**
     * O WebView pode terminar em URL sem o parâmetro `p`. Quando o usuário já
     * forneceu uma chave validada (`knownAccessKey`), ela tem precedência para
     * evitar que outro número de 44 dígitos no HTML sobrescreva a compra.
     */
    private fun resolveFromCapturedHtml(html: String, knownAccessKey: String? = null): Target? {
        val compact = html.replace(Regex("""[\s.]"""), "")
        val resolvedKey = knownAccessKey?.let(NfceAccessKey::sanitize)?.takeIf { it.length == NfceAccessKey.LENGTH }
            ?: NfceAccessKey.extractFromText(html)
            ?: ACCESS_KEY_PATTERN.find(compact)?.value
            ?: return null
        val uf = NfceUf.fromAccessKey(resolvedKey) ?: return null
        val spec = NfcePortalCatalog.byUf(uf) ?: return null
        val qr = NfceQrCode(resolvedKey, uf = uf, rawUrl = "", version = null)
        return Target(qr, spec, "")
    }

    private suspend fun fetchWithFallback(target: Target): FetchedPage {
        val candidates = NfcePortalCatalog.fetchUrls(target.spec, target.url)
        var lastFailure: Exception? = null
        for (candidate in candidates) {
            try {
                return fetchPortalHtml(candidate, target.spec)
            } catch (e: CancellationException) {
                throw e
            } catch (e: NfceScrapeException.VerificationRequired) {
                throw e
            } catch (e: Exception) {
                lastFailure = e
            }
        }
        throw when (val failure = lastFailure) {
            is NfceScrapeException -> failure
            else -> NfceScrapeException.NetworkFailure(
                "Falha de comunicação com o portal da SEFAZ.",
                failure
            )
        }
    }

    private suspend fun fetchPortalHtml(initialUrl: String, spec: NfcePortalSpec): FetchedPage {
        var currentUrl = initialUrl
        var redirectCount = 0

        while (true) {
            if (!NfcePortalCatalog.accepts(spec, currentUrl)) {
                throw NfceScrapeException.NetworkFailure("Portal de destino não autorizado para consulta NFC-e.")
            }

            var nextUrl: String? = null
            var fetchedPage: FetchedPage? = null

            client.prepareGet(currentUrl) {
                header(HttpHeaders.UserAgent, MOBILE_USER_AGENT)
                header(
                    HttpHeaders.Accept,
                    "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"
                )
            }.execute { response ->
                val status = response.status.value
                when (status) {
                    in 300..399 -> {
                        if (redirectCount >= MAX_REDIRECTS) {
                            throw NfceScrapeException.NetworkFailure("Excesso de redirecionamentos no portal da SEFAZ.")
                        }
                        val location = response.headers[HttpHeaders.Location]
                            ?: throw NfceScrapeException.NetworkFailure("Redirecionamento sem destino no portal da SEFAZ.")
                        val normalizedLocation = NfceStateRegistry.normalizeQrUrl(location)
                        val resolved = runCatching { URI(currentUrl).resolve(normalizedLocation).toString() }.getOrNull()
                            ?: throw NfceScrapeException.NetworkFailure("URL de redirecionamento inválida.")
                        nextUrl = NfcePortalCatalog.promoteToHttps(resolved, spec)
                        redirectCount++
                    }

                    in 200..299 -> {
                        fetchedPage = FetchedPage(
                            html = readResponseBody(response),
                            finalUrl = currentUrl
                        )
                    }

                    403, 429, 503 -> {
                        val body = readResponseBody(response)
                        if (NfceChallengeDetector.isChallengeResponse(status, body)) {
                            throw verificationRequired(currentUrl, spec)
                        }
                        throw NfceScrapeException.NetworkFailure("Portal da SEFAZ retornou erro HTTP $status.")
                    }

                    else -> {
                        throw NfceScrapeException.NetworkFailure("Portal da SEFAZ retornou erro HTTP $status.")
                    }
                }
            }

            if (fetchedPage != null) {
                return fetchedPage!!
            }
            currentUrl = nextUrl ?: throw NfceScrapeException.NetworkFailure("Resposta vazia do portal da SEFAZ.")
        }
    }

    private suspend fun readResponseBody(response: HttpResponse): String {
        val channel = response.bodyAsChannel()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        val out = ByteArrayOutputStream()
        var totalBytes = 0
        while (!channel.isClosedForRead) {
            val read = channel.readAvailable(buffer, 0, buffer.size)
            if (read < 0) break
            if (read == 0) continue
            totalBytes += read
            if (totalBytes > MAX_HTML_BYTES) {
                throw NfceScrapeException.NetworkFailure("Resposta do portal da SEFAZ excedeu o limite seguro.")
            }
            out.write(buffer, 0, read)
        }
        val charset = response.charset() ?: Charsets.UTF_8
        return out.toByteArray().toString(charset)
    }

    companion object {
        const val MOBILE_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"
        private const val MAX_REDIRECTS = 5
        const val MAX_HTML_BYTES = 2 * 1024 * 1024
        private val ACCESS_KEY_PATTERN = Regex("""\b\d{44}\b""")
    }
}
