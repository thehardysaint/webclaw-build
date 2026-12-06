package com.hardysaint.webclaw.data.network

import com.hardysaint.webclaw.BuildConfig
import okhttp3.Interceptor
import okhttp3.Response

class UserAgentInterceptor(
    private val userAgent: String = DEFAULT_USER_AGENT
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val updated = original.newBuilder()
            .header("User-Agent", userAgent)
            .apply {
                if (original.header("Accept") == null) {
                    header("Accept", "application/json, image/*;q=0.9, */*;q=0.8")
                }
            }
            .build()
        return chain.proceed(updated)
    }

    companion object {
        val DEFAULT_USER_AGENT: String =
            "WebClaw/${BuildConfig.VERSION_NAME} (${BuildConfig.REPO_URL}) Android"
    }
}
