package com.hardysaint.webclaw.domain.provider

import com.hardysaint.webclaw.domain.model.MediaFilter
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaSearchPage
import com.hardysaint.webclaw.domain.model.MediaSort
import com.hardysaint.webclaw.domain.model.ProviderIssue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/** Runs independent provider calls concurrently. A single provider failure never cancels
 * other providers; opaque continuation tokens are tracked separately for each provider. */
@Singleton
class MediaProviderRegistry @Inject constructor(
    providers: Set<@JvmSuppressWildcards MediaProvider>,
    private val json: Json,
) {
    private val providers = providers.sortedBy { it.id }

    suspend fun search(
        query: String,
        filter: MediaFilter,
        sort: MediaSort,
        pageToken: String? = null,
    ): MediaSearchPage {
        if (providers.isEmpty()) throw ProvidersUnavailableException("No media providers are configured.")

        val providerTokens = pageToken?.let {
            runCatching { json.decodeFromString<Map<String, String>>(it) }.getOrDefault(emptyMap())
        }.orEmpty()

        val outcomes = supervisorScope {
            providers.map { provider ->
                async {
                    val result: Result<com.hardysaint.webclaw.domain.model.ProviderPage> = try {
                        Result.success(provider.search(query, filter, sort, providerTokens[provider.id]))
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Result.failure(error)
                    }
                    provider to result
                }
            }.awaitAll()
        }

        val successfulPages = outcomes.mapNotNull { (_, result) -> result.getOrNull() }
        val issues = outcomes.mapNotNull { (provider, result) ->
            result.exceptionOrNull()?.let { error ->
                ProviderIssue(
                    providerId = provider.id,
                    providerName = provider.displayName,
                    message = error.message?.takeIf(String::isNotBlank) ?: "The provider could not be reached.",
                )
            }
        }

        if (successfulPages.isEmpty() && issues.isNotEmpty()) {
            throw ProvidersUnavailableException(
                issues.joinToString(separator = " ") { "${it.providerName}: ${it.message}" },
            )
        }

        val items = successfulPages.flatMap { it.items }.distinctBy(MediaItem::id)
        val nextTokens = outcomes.mapNotNull { (provider, result) ->
            result.getOrNull()?.nextPageToken?.let { provider.id to it }
        }.toMap()

        return MediaSearchPage(
            items = items,
            nextPageToken = nextTokens.takeIf { it.isNotEmpty() }?.let { json.encodeToString(it) },
            providerIssues = issues,
        )
    }

    suspend fun getById(providerId: String, sourceId: String): MediaItem? =
        providers.firstOrNull { it.id == providerId }?.getById(sourceId)
}

class ProvidersUnavailableException(message: String) : Exception(message)
