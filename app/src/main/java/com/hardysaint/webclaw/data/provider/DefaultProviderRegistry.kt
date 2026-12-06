package com.hardysaint.webclaw.data.provider

import com.hardysaint.webclaw.domain.model.ProviderId
import com.hardysaint.webclaw.domain.model.ProviderInfo
import com.hardysaint.webclaw.domain.model.ProviderStatus
import com.hardysaint.webclaw.domain.provider.MediaProvider
import com.hardysaint.webclaw.domain.provider.ProviderRegistry
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultProviderRegistry @Inject constructor(
    private val providers: List<@JvmSuppressWildcards MediaProvider>
) : ProviderRegistry {

    private val byId: Map<ProviderId, MediaProvider> = providers.associateBy { it.id }

    override fun allProviders(): List<MediaProvider> = providers

    override fun getProvider(id: ProviderId): MediaProvider? = byId[id]

    override fun getProviderInfos(enabledIds: Set<ProviderId>): List<ProviderInfo> =
        providers.map { provider ->
            val status = when {
                !provider.isConfigured() -> ProviderStatus.REQUIRES_API_KEY
                provider.id !in enabledIds -> ProviderStatus.DISABLED
                else -> ProviderStatus.AVAILABLE
            }
            provider.info.copy(status = status)
        }

    override fun activeProviders(
        enabledIds: Set<ProviderId>,
        filterIds: Set<ProviderId>
    ): List<MediaProvider> {
        val targetSet = if (filterIds.isNotEmpty()) filterIds else enabledIds
        return providers.filter { it.id in targetSet && it.isConfigured() }
    }

    override fun missingKeyProviders(
        enabledIds: Set<ProviderId>,
        filterIds: Set<ProviderId>
    ): List<ProviderId> {
        val targetSet = if (filterIds.isNotEmpty()) filterIds else enabledIds
        return providers
            .filter { it.id in targetSet && !it.isConfigured() }
            .map { it.id }
    }
}
