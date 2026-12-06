package com.hardysaint.webclaw.data.network

import com.hardysaint.webclaw.BuildConfig
import okhttp3.Interceptor
import okhttp3.Response

class UserAgentInterceptor(
    private val userAgent: String = DEFAULT_USER_AGENT,
    private val defaultAccept: String = ACCEPT_JSON
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val updated = original.newBuilder()
            .header("User-Agent", userAgent)
            .apply {
                if (original.header("Accept") == null) {
                    header("Accept", defaultAccept)
                }
            }
            .build()
        return chain.proceed(updated)
    }

    companion object {
        const val ACCEPT_JSON = "application/json"

        // Openverse /v1/images/{id}/thumb/ returns HTTP 406 if Accept contains application/json
        // or a strict browser list; image/*,*/*;q=0.5 is universally accepted across all CDNs.
        const val ACCEPT_IMAGE = "image/*,*/*;q=0.5"

        const val ACCEPT_ANY = "*/*"

        val DEFAULT_USER_AGENT: String =
            "WebClaw/${BuildConfig.VERSION_NAME} (${BuildConfig.REPO_URL}) Android"
    }
}
