package com.hardysaint.webclaw.domain.provider

import com.hardysaint.webclaw.domain.model.MediaFilter
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaSort
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.ProviderPage
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaProviderRegistryTest {
    @Test
    fun `one failing provider does not discard results from another`() = runTest {
        val healthy = FakeProvider("open-catalog")
        val broken = FakeProvider("broken", shouldFail = true)
        val registry = MediaProviderRegistry(setOf(healthy, broken), Json)

        val result = registry.search("mountains", MediaFilter.ALL, MediaSort.RELEVANCE)

        assertEquals(listOf("open-catalog:1"), result.items.map(MediaItem::id))
        assertEquals("broken", result.providerIssues.single().providerId)
    }

    @Test
    fun `aggregates opaque continuation values per provider`() = runTest {
        val provider = FakeProvider("catalog")
        val registry = MediaProviderRegistry(setOf(provider), Json)

        val first = registry.search("ocean", MediaFilter.IMAGES, MediaSort.RECENT)
        val second = registry.search("ocean", MediaFilter.IMAGES, MediaSort.RECENT, first.nextPageToken)

        assertEquals("page-2", provider.receivedToken)
        assertEquals(listOf("catalog:2"), second.items.map(MediaItem::id))
        assertTrue(second.nextPageToken == null)
    }

    private class FakeProvider(
        override val id: String,
        private val shouldFail: Boolean = false,
    ) : MediaProvider {
        override val displayName: String = id
        var receivedToken: String? = null
        private var page = 0

        override suspend fun search(
            query: String,
            filter: MediaFilter,
            sort: MediaSort,
            pageToken: String?,
        ): ProviderPage {
            if (shouldFail) error("service unavailable")
            receivedToken = pageToken
            page += 1
            return ProviderPage(
                items = listOf(testItem(id, page)),
                nextPageToken = if (page == 1) "page-2" else null,
            )
        }

        override suspend fun getById(sourceId: String): MediaItem? = null
    }

    private companion object {
        fun testItem(providerId: String, index: Int) = MediaItem(
            id = "$providerId:$index",
            providerId = providerId,
            sourceId = index.toString(),
            title = "Test media $index",
            thumbnailUrl = "https://example.test/$index-thumb.jpg",
            mediaUrl = "https://example.test/$index.jpg",
            sourceUrl = "https://example.test/item/$index",
            mediaType = MediaType.IMAGE,
        )
    }
}
