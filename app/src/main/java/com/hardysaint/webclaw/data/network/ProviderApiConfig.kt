package com.hardysaint.webclaw.data.network

import com.hardysaint.webclaw.domain.model.ProviderError
import com.hardysaint.webclaw.domain.model.ProviderId
import com.hardysaint.webclaw.domain.model.ServiceCredentials
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException

/**
 * Effective API credentials merged from build-time `local.properties` / env vars and optional
 * user-entered in-app keys/accounts persisted locally via DataStore.
 */
data class ProviderApiCredentials(
    val unsplashAccessKey: String = "",
    val pixabayApiKey: String = "",
    val giphyApiKey: String = "",
    val youtubeApiKey: String = ""
)

/**
 * Thread-safe in-memory snapshot of merged optional credentials so providers read live updates
 * immediately after a user signs in, saves an API key, or changes a Mastodon/Lemmy instance —
 * with zero restarts and zero forced accounts.
 */
class RuntimeCredentialsHolder(
    private val buildDefaults: ProviderApiCredentials = ProviderApiCredentials()
) {
    private val _state = MutableStateFlow(mergeWithDefaults(ServiceCredentials()))
    val state: StateFlow<ServiceCredentials> = _state.asStateFlow()

    val current: ServiceCredentials
        get() = _state.value

    fun updateUserOverrides(overrides: ServiceCredentials) {
        _state.value = mergeWithDefaults(overrides)
    }

    private fun mergeWithDefaults(user: ServiceCredentials): ServiceCredentials = user.copy(
        unsplashAccessKey = user.unsplashAccessKey.trim().ifBlank { buildDefaults.unsplashAccessKey.trim() },
        pixabayApiKey = user.pixabayApiKey.trim().ifBlank { buildDefaults.pixabayApiKey.trim() },
        giphyApiKey = user.giphyApiKey.trim().ifBlank { buildDefaults.giphyApiKey.trim() },
        youtubeApiKey = user.youtubeApiKey.trim().ifBlank { buildDefaults.youtubeApiKey.trim() },
        blueskyIdentifier = user.blueskyIdentifier.trim(),
        blueskyAppPassword = user.blueskyAppPassword.trim(),
        mastodonAccessToken = user.mastodonAccessToken.trim(),
        mastodonInstance = ServiceCredentials.normalizeHost(
            user.mastodonInstance,
            ServiceCredentials.DEFAULT_MASTODON_INSTANCE
        ),
        lemmyInstance = ServiceCredentials.normalizeHost(
            user.lemmyInstance,
            ServiceCredentials.DEFAULT_LEMMY_INSTANCE
        )
    )
}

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
