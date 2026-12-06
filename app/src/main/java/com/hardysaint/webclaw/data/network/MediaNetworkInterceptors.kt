package com.hardysaint.webclaw.data.network

import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import java.io.IOException

/**
 * Follows HTTP 301/302/303/307/308 redirects while automatically upgrading any `http://` redirect
 * `Location` header to `https://`.
 *
 * This preserves WebClaw's strict HTTPS-only `network_security_config.xml` (`cleartextTrafficPermitted="false"`)
 * while preventing `CLEARTEXT communication not permitted` failures when public archives (such as
 * Internet Archive, NASA, or Openverse upstream hosts) return `302 Location: http://...`.
 *
 * Sensitive headers (`Authorization`, `Cookie`) are stripped whenever a redirect crosses hosts.
 */
class HttpsRedirectInterceptor(
    private val maxRedirects: Int = 6,
    private val upgradeToHttps: Boolean = true
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        var request = chain.request()
        var response = chain.proceed(request)
        var redirectCount = 0

        while (isRedirect(response.code) && redirectCount < maxRedirects) {
            val location = response.header("Location")?.trim()
            if (location.isNullOrEmpty()) return response

            val resolved = request.url.resolve(location) ?: return response
            val safeTarget: HttpUrl = if (upgradeToHttps && resolved.scheme.equals("http", ignoreCase = true)) {
                resolved.newBuilder().scheme("https").port(443).build()
            } else {
                resolved
            }

            val crossHost = !safeTarget.host.equals(request.url.host, ignoreCase = true)
            val method = when (response.code) {
                303 -> "GET"
                301, 302 -> if (request.method == "POST") "GET" else request.method
                else -> request.method
            }
            val body = if (method == "GET" || method == "HEAD") null else request.body

            val nextBuilder: Request.Builder = request.newBuilder()
                .url(safeTarget)
                .method(method, body)
                .removeHeader("Host")

            if (crossHost) {
                nextBuilder.removeHeader("Authorization")
                nextBuilder.removeHeader("Cookie")
            }

            response.close()
            request = nextBuilder.build()
            response = chain.proceed(request)
            redirectCount++
        }

        return response
    }

    private fun isRedirect(code: Int): Boolean = code in setOf(301, 302, 303, 307, 308)
}

/**
 * Performs bounded backoff retries for idempotent GET/HEAD requests on transient HTTP errors
 * (429 rate-limit bursts, 502/503/504 gateway blips). Honors `Retry-After` up to [maxDelayMs].
 */
class TransientRetryInterceptor(
    private val maxRetries: Int = 2,
    private val baseDelayMs: Long = 350L,
    private val maxDelayMs: Long = 1_500L,
    private val sleeper: (Long) -> Unit = { Thread.sleep(it) }
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.method != "GET" && request.method != "HEAD") {
            return chain.proceed(request)
        }

        var attempt = 0
        var lastException: IOException? = null

        while (attempt <= maxRetries) {
            try {
                val response = chain.proceed(request)
                if (response.code !in RETRYABLE_CODES || attempt == maxRetries) {
                    return response
                }
                val delayMs = computeDelayMs(response.header("Retry-After"), attempt)
                response.close()
                sleepSafely(delayMs)
            } catch (e: IOException) {
                lastException = e
                if (attempt == maxRetries || chain.call().isCanceled()) {
                    throw e
                }
                sleepSafely((baseDelayMs * (attempt + 1)).coerceAtMost(maxDelayMs))
            }
            attempt++
        }

        throw lastException ?: IOException("Request failed after retries")
    }

    private fun computeDelayMs(retryAfterHeader: String?, attempt: Int): Long {
        val headerSeconds = retryAfterHeader?.trim()?.toLongOrNull()
        if (headerSeconds != null && headerSeconds in 0..10) {
            return (headerSeconds * 1000L).coerceIn(150L, maxDelayMs)
        }
        return (baseDelayMs shl attempt).coerceAtMost(maxDelayMs)
    }

    private fun sleepSafely(ms: Long) {
        try {
            sleeper(ms)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    private companion object {
        val RETRYABLE_CODES = setOf(429, 502, 503, 504)
    }
}
