package com.hardysaint.webclaw.domain.provider

import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaPage
import com.hardysaint.webclaw.domain.model.ProviderId
import com.hardysaint.webclaw.domain.model.ProviderInfo
import com.hardysaint.webclaw.domain.model.ProviderResult
import com.hardysaint.webclaw.domain.model.SearchFilters

interface MediaProvider {
    val id: ProviderId
    val info: ProviderInfo

    fun isConfigured(): Boolean

    suspend fun search(
        query: String,
        filters: SearchFilters,
        cursor: String? = null,
        pageSize: Int = 20
    ): ProviderResult<MediaPage>

    suspend fun discover(
        filters: SearchFilters,
        cursor: String? = null,
        pageSize: Int = 20
    ): ProviderResult<MediaPage>

    suspend fun getMediaDetails(externalId: String, existing: MediaItem? = null): ProviderResult<MediaItem>
}

interface ProviderRegistry {
    fun allProviders(): List<MediaProvider>
    fun getProvider(id: ProviderId): MediaProvider?
    fun getProviderInfos(enabledIds: Set<ProviderId>): List<ProviderInfo>
    fun activeProviders(enabledIds: Set<ProviderId>, filterIds: Set<ProviderId> = emptySet()): List<MediaProvider>
    fun missingKeyProviders(enabledIds: Set<ProviderId>, filterIds: Set<ProviderId> = emptySet()): List<ProviderId>
}
