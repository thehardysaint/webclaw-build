package com.hardysaint.webclaw.data.network

import com.hardysaint.webclaw.domain.model.ProviderError
import com.hardysaint.webclaw.domain.model.ProviderId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException

data class ProviderApiCredentials(
    val unsplashAccessKey: String = "",
    val pixabayApiKey: String = "",
    val giphyApiKey: String = "",
    val youtubeApiKey: String = ""
)

object ProviderErrorMapper {
    fun fromThrowable(providerId: ProviderId, throwable: Throwable): ProviderError {
        if (throwable is CancellationException && throwable !is TimeoutCancellationException) {
            throw throwable
        }
        return when (throwable) {
            is TimeoutCancellationException,
            is SocketTimeoutException -> ProviderError.Timeout(providerId)

            is HttpException -> when (val code = throwable.code()) {
                401, 403 -> ProviderError.Http(
                    providerId,
                    code,
                    if (providerId.requiresApiKey) {
                        "${providerId.displayName} rejected the configured API key (HTTP $code)."
                    } else {
                        "${providerId.displayName} temporarily denied access (HTTP $code)."
                    }
                )
                429 -> ProviderError.RateLimited(providerId)
                else -> ProviderError.Http(providerId, code)
            }

            is SerializationException -> ProviderError.Parsing(providerId, throwable.message)
            is IOException -> ProviderError.Network(providerId, throwable.message)
            else -> ProviderError.Network(providerId, throwable.message)
        }
    }
}
