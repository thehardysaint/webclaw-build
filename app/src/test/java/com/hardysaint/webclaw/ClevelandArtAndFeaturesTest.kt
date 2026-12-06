package com.hardysaint.webclaw

import com.hardysaint.webclaw.core.util.ColorPaletteExtractor
import com.hardysaint.webclaw.data.database.entity.SavedMediaEntity
import com.hardysaint.webclaw.data.database.entity.ViewHistoryEntity
import com.hardysaint.webclaw.data.mapper.ClevelandArtMapper
import com.hardysaint.webclaw.data.network.api.ClevelandArtApi
import com.hardysaint.webclaw.data.network.api.ClevelandArtworkDto
import com.hardysaint.webclaw.data.network.api.ClevelandCreatorDto
import com.hardysaint.webclaw.data.network.api.ClevelandImageVariantDto
import com.hardysaint.webclaw.data.network.api.ClevelandImagesDto
import com.hardysaint.webclaw.data.provider.ClevelandArtProvider
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.PlaybackMode
import com.hardysaint.webclaw.domain.model.PlaybackQuality
import com.hardysaint.webclaw.domain.model.ProviderError
import com.hardysaint.webclaw.domain.model.ProviderId
import com.hardysaint.webclaw.domain.model.ProviderResult
import com.hardysaint.webclaw.domain.model.SearchFilters
import com.hardysaint.webclaw.download.MediaDownloadWorker
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class ClevelandArtAndFeaturesTest {

    @Test
    fun clevelandArtMapper_enforcesCc0AndMapsStringDimensions() {
        val copyrighted = ClevelandArtworkDto(
            id = 100,
            shareLicenseStatus = "Copyrighted",
            title = "Restricted Work",
            images = ClevelandImagesDto(
                web = ClevelandImageVariantDto(url = "https://openaccess-cdn.clevelandart.org/100_web.jpg")
            )
        )
        assertNull(ClevelandArtMapper.mapArtwork(copyrighted))

        val painting = ClevelandArtworkDto(
            id = 92937,
            accessionNumber = "1922.1133",
            shareLicenseStatus = "CC0",
            title = "Stag at Sharkey's",
            creationDate = "1909",
            type = "Painting",
            technique = "Oil on canvas",
            department = "American Painting and Sculpture",
            culture = listOf("America"),
            creators = listOf(ClevelandCreatorDto(description = "George Bellows (American, 1882–1925)")),
            wallDescription = "<p>Dynamic boxing ring scene.</p>",
            url = "https://clevelandart.org/art/1922.1133",
            images = ClevelandImagesDto(
                web = ClevelandImageVariantDto(
                    url = "https://openaccess-cdn.clevelandart.org/1922.1133/1922.1133_web.jpg",
                    width = JsonPrimitive("1263"),
                    height = JsonPrimitive("830"),
                    filesize = JsonPrimitive("724828")
                ),
                print = ClevelandImageVariantDto(
                    url = "https://openaccess-cdn.clevelandart.org/1922.1133/1922.1133_print.jpg",
                    width = JsonPrimitive(3400),
                    height = JsonPrimitive(2234),
                    filesize = JsonPrimitive("6500000")
                )
            )
        )

        val item = ClevelandArtMapper.mapArtwork(painting)
        assertNotNull(item)
        item!!
        assertEquals("cleveland_art:92937", item.id)
        assertEquals(ProviderId.CLEVELAND_ART, item.providerId)
        assertEquals(MediaType.ILLUSTRATION, item.mediaType)
        assertEquals("George Bellows", item.author)
        assertEquals(3400, item.width)
        assertEquals(2234, item.height)
        assertEquals(6_500_000L, item.fileSizeBytes)
        assertEquals("CC0 1.0", item.license?.shortName)
        assertFalse(item.license?.requiresAttribution == true)
        assertTrue(item.description?.contains("Dynamic boxing ring scene.") == true)
        assertTrue(item.description?.contains("Oil on canvas") == true)
        assertEquals("https://openaccess-cdn.clevelandart.org/1922.1133/1922.1133_web.jpg", item.thumbnailUrl)
        assertEquals("https://openaccess-cdn.clevelandart.org/1922.1133/1922.1133_print.jpg", item.fullUrl)
    }

    @Test
    fun clevelandArtProvider_parsesSearchPaginationAndRateLimit() = runTest {
        val server = MockWebServer()
        server.start()
        try {
            val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }
            val api = Retrofit.Builder()
                .baseUrl(server.url("/"))
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(ClevelandArtApi::class.java)
            val provider = ClevelandArtProvider(api)

            server.enqueue(
                MockResponse().setBody(
                    """
                    {
                      "info": {"total": 25},
                      "data": [
                        {
                          "id": 1,
                          "share_license_status": "CC0",
                          "title": "Water Lilies",
                          "type": "Painting",
                          "images": {"web": {"url": "https://openaccess-cdn.clevelandart.org/1_web.jpg", "width": "900", "height": "600"}}
                        },
                        {
                          "id": 2,
                          "share_license_status": "Copyrighted",
                          "title": "Should Be Filtered",
                          "images": {"web": {"url": "https://openaccess-cdn.clevelandart.org/2_web.jpg"}}
                        }
                      ]
                    }
                    """.trimIndent()
                )
            )

            val res = provider.search("monet", SearchFilters(), cursor = null, pageSize = 2)
            assertTrue(res is ProviderResult.Success)
            val page = (res as ProviderResult.Success).data
            assertEquals(1, page.items.size)
            assertEquals("Water Lilies", page.items.first().title)
            assertEquals("2", page.nextCursor)

            val req = server.takeRequest()
            assertTrue(req.path!!.contains("cc0=1"))
            assertTrue(req.path!!.contains("has_image=1"))
            assertTrue(req.path!!.contains("q=monet"))

            server.enqueue(MockResponse().setResponseCode(429))
            val rateLimited = provider.search("monet", SearchFilters(), cursor = "2", pageSize = 2)
            assertTrue(rateLimited is ProviderResult.Failure)
            assertTrue((rateLimited as ProviderResult.Failure).error is ProviderError.RateLimited)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun colorPaletteExtractor_extractsDistinctNamedSwatchesAndSkipsTransparent() {
        val pixels = IntArray(400) { i ->
            when {
                i < 100 -> 0x00FF00FF // transparent — ignored
                i < 220 -> 0xFF1A4FA3.toInt() // deep blue
                i < 320 -> 0xFFE68A1E.toInt() // amber orange
                else -> 0xFF228B44.toInt() // forest/emerald green
            }
        }
        val swatches = ColorPaletteExtractor.extractFromPixels(pixels, maxColors = 5)
        assertEquals(3, swatches.size)
        val keywords = swatches.map { it.searchKeyword }.toSet()
        assertTrue("blue" in keywords)
        assertTrue("orange" in keywords)
        assertTrue("green" in keywords)
        assertTrue(swatches.all { it.hex.startsWith("#") && it.hex.length == 7 })
    }

    @Test
    fun mediaItem_viewerCandidatesRespectPlaybackQuality() {
        val largePhoto = MediaItem(
            id = "cleveland_art:42",
            providerId = ProviderId.CLEVELAND_ART,
            externalId = "42",
            title = "Large Canvas",
            mediaType = MediaType.ILLUSTRATION,
            thumbnailUrl = "https://cdn.example.org/thumb.jpg",
            previewUrl = "https://cdn.example.org/web.jpg",
            fullUrl = "https://cdn.example.org/print_12mb.jpg",
            fileSizeBytes = 12_000_000L,
            sourceUrl = "https://example.org/42"
        )

        assertEquals(
            "https://cdn.example.org/thumb.jpg",
            largePhoto.viewerImageCandidateUrls(PlaybackQuality.DATA_SAVER).first()
        )
        assertEquals(
            "https://cdn.example.org/web.jpg",
            largePhoto.viewerImageCandidateUrls(PlaybackQuality.AUTO).first()
        )
        assertEquals(
            "https://cdn.example.org/print_12mb.jpg",
            largePhoto.viewerImageCandidateUrls(PlaybackQuality.HIGH).first()
        )
    }

    @Test
    fun savedAndHistoryVideoEntities_requireStreamUrlToMarkDetailsResolved() {
        val unresolvedNasaVideo = MediaItem(
            id = "nasa:NHQ_99",
            providerId = ProviderId.NASA,
            externalId = "NHQ_99",
            title = "Rocket Launch",
            mediaType = MediaType.VIDEO,
            thumbnailUrl = "https://images-assets.nasa.gov/video/NHQ_99/thumb.jpg",
            previewUrl = "https://images-assets.nasa.gov/video/NHQ_99/thumb.jpg",
            fullUrl = "https://images-assets.nasa.gov/video/NHQ_99/thumb.jpg",
            streamUrl = null,
            sourceUrl = "https://images.nasa.gov/details/NHQ_99",
            playbackMode = PlaybackMode.IN_APP_VIDEO,
            detailsResolved = false
        )

        val savedRoundTrip = SavedMediaEntity.fromDomain(
            unresolvedNasaVideo,
            isBookmarked = true,
            isFavorite = false
        ).toDomain()
        assertFalse(savedRoundTrip.detailsResolved)

        val historyRoundTrip = ViewHistoryEntity.fromDomain(unresolvedNasaVideo).toMediaItem()
        assertFalse(historyRoundTrip.detailsResolved)

        val resolvedVideo = unresolvedNasaVideo.copy(
            streamUrl = "https://images-assets.nasa.gov/video/NHQ_99/medium.mp4",
            detailsResolved = true
        )
        assertTrue(
            SavedMediaEntity.fromDomain(resolvedVideo, isBookmarked = true, isFavorite = false)
                .toDomain().detailsResolved
        )
    }

    @Test
    fun downloadWorker_parsesContentRangeHeaderTotalBytes() {
        assertEquals(4096L, MediaDownloadWorker.parseContentRangeTotal("bytes 1024-4095/4096"))
        assertEquals(104857600L, MediaDownloadWorker.parseContentRangeTotal("bytes 0-1023/104857600"))
        assertNull(MediaDownloadWorker.parseContentRangeTotal("bytes 0-1023/*"))
        assertNull(MediaDownloadWorker.parseContentRangeTotal(null))
        assertNull(MediaDownloadWorker.parseContentRangeTotal("invalid"))
    }
}
