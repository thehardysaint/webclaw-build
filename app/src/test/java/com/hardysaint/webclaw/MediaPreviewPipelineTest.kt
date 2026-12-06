package com.hardysaint.webclaw

import com.hardysaint.webclaw.core.util.UrlValidator
import com.hardysaint.webclaw.core.util.WikimediaUrlHelper
import com.hardysaint.webclaw.data.mapper.InternetArchiveMapper
import com.hardysaint.webclaw.data.mapper.NasaMapper
import com.hardysaint.webclaw.data.mapper.OpenverseMapper
import com.hardysaint.webclaw.data.mapper.WikimediaMapper
import com.hardysaint.webclaw.data.network.HttpsRedirectInterceptor
import com.hardysaint.webclaw.data.network.TransientRetryInterceptor
import com.hardysaint.webclaw.data.network.UserAgentInterceptor
import com.hardysaint.webclaw.data.network.api.ArchiveDocDto
import com.hardysaint.webclaw.data.network.api.ArchiveFileDto
import com.hardysaint.webclaw.data.network.api.ArchiveMetadataResponseDto
import com.hardysaint.webclaw.data.network.api.NasaItemDataDto
import com.hardysaint.webclaw.data.network.api.NasaItemDto
import com.hardysaint.webclaw.data.network.api.NasaLinkDto
import com.hardysaint.webclaw.data.network.api.OpenverseImageDto
import com.hardysaint.webclaw.data.network.api.WikimediaImageInfoDto
import com.hardysaint.webclaw.data.network.api.WikimediaPageDto
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.PlaybackMode
import com.hardysaint.webclaw.domain.model.ProviderId
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaPreviewPipelineTest {

    @Test
    fun urlValidator_encodesUnsafeSpacesPreservesPercentAndStripsUtm() {
        val raw = "http://images-assets.nasa.gov/image/Apollo 11/photo [1].jpg"
        assertEquals(
            "https://images-assets.nasa.gov/image/Apollo%2011/photo%20%5B1%5D.jpg",
            UrlValidator.sanitizeHttpsUrl(raw)
        )

        // Never double-encode already encoded sequences
        val encoded = "https://upload.wikimedia.org/wikipedia/commons/a/ab/Caf%C3%A9%20photo.jpg"
        assertEquals(encoded, UrlValidator.sanitizeHttpsUrl(encoded))

        val tracked = "https://thumb.wikimedia.org/a.jpg?utm_source=api&width=500&utm_medium=referral#top"
        assertEquals(
            "https://thumb.wikimedia.org/a.jpg?width=500#top",
            UrlValidator.stripTrackingParams(tracked)
        )
        assertEquals(
            "https://thumb.wikimedia.org/a.jpg",
            UrlValidator.stripTrackingParams("https://thumb.wikimedia.org/a.jpg?utm_source=api")
        )

        assertTrue(UrlValidator.isLikelyVideoFileUrl("https://cdn.example.org/clip.mp4?token=abc"))
        assertTrue(UrlValidator.isLikelyVideoFileUrl("https://archive.org/download/id/film.WEBM"))
        assertFalse(UrlValidator.isLikelyVideoFileUrl("https://cdn.example.org/poster.jpg?src=clip.mp4"))
    }

    @Test
    fun wikimediaUrlHelper_snapsToStandardStepsAndBuildsDirectThumbs() {
        assertEquals(500, WikimediaUrlHelper.nearestStandardWidth(400))
        assertEquals(500, WikimediaUrlHelper.nearestStandardWidth(500))
        assertEquals(960, WikimediaUrlHelper.nearestStandardWidth(600))
        assertEquals(960, WikimediaUrlHelper.nearestStandardWidth(640))
        assertEquals(960, WikimediaUrlHelper.nearestStandardWidth(800))
        assertEquals(1280, WikimediaUrlHelper.nearestStandardWidth(1024))
        assertEquals(3840, WikimediaUrlHelper.nearestStandardWidth(5000))

        val nonStandard = "https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Galaxy.jpg/640px-Galaxy.jpg?utm_source=mediawiki"
        assertEquals(
            "https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Galaxy.jpg/960px-Galaxy.jpg",
            WikimediaUrlHelper.normalizeUrl(nonStandard)
        )

        val thumbHost = "https://thumb.wikimedia.org/wikipedia/commons/thumb/a/ab/Galaxy.jpg/600px-Galaxy.jpg?utm_source=foo"
        assertEquals(
            "https://thumb.wikimedia.org/wikipedia/commons/thumb/a/ab/Galaxy.jpg/960px-Galaxy.jpg",
            WikimediaUrlHelper.normalizeUrl(thumbHost)
        )

        val directJpg = WikimediaUrlHelper.buildDirectThumbnailUrl(
            "https://upload.wikimedia.org/wikipedia/commons/a/ab/Nebula.jpg",
            targetWidth = 500,
            originalWidth = 4000
        )
        assertEquals(
            "https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Nebula.jpg/500px-Nebula.jpg",
            directJpg
        )

        val directSvg = WikimediaUrlHelper.buildDirectThumbnailUrl(
            "https://upload.wikimedia.org/wikipedia/commons/c/cd/Diagram.svg",
            targetWidth = 500
        )
        assertEquals(
            "https://upload.wikimedia.org/wikipedia/commons/thumb/c/cd/Diagram.svg/500px-Diagram.svg.png",
            directSvg
        )

        val smallJpg = WikimediaUrlHelper.buildDirectThumbnailUrl(
            "https://upload.wikimedia.org/wikipedia/commons/e/ef/Small.jpg",
            targetWidth = 500,
            originalWidth = 320
        )
        assertEquals(
            "https://upload.wikimedia.org/wikipedia/commons/e/ef/Small.jpg",
            smallJpg
        )

        assertNull(
            WikimediaUrlHelper.buildDirectThumbnailUrl(
                "https://upload.wikimedia.org/wikipedia/commons/e/ef/Scan.tiff",
                targetWidth = 500
            )
        )
    }

    @Test
    fun openverseMapper_bypassesOpenverseThumbProxyForWikimediaCommons() {
        val dto = OpenverseImageDto(
            id = "ov-wiki-1",
            title = "Milky Way over Alps",
            url = "https://upload.wikimedia.org/wikipedia/commons/a/ab/Milky_Way.jpg",
            thumbnail = "https://api.openverse.org/v1/images/ov-wiki-1/thumb/",
            foreignLandingUrl = "https://commons.wikimedia.org/wiki/File:Milky_Way.jpg",
            license = "cc0",
            licenseVersion = "1.0",
            width = 3600,
            height = 2400
        )
        val item = OpenverseMapper.mapImage(dto)
        assertNotNull(item)
        item!!
        assertEquals(
            "https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Milky_Way.jpg/500px-Milky_Way.jpg",
            item.thumbnailUrl
        )
        assertEquals(
            "https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Milky_Way.jpg/1280px-Milky_Way.jpg",
            item.previewUrl
        )
        assertEquals(
            "https://upload.wikimedia.org/wikipedia/commons/a/ab/Milky_Way.jpg",
            item.fullUrl
        )
    }

    @Test
    fun wikimediaMapper_routesOggTheoraVideoToExternalOnly() {
        val ogv = WikimediaPageDto(
            title = "File:Historical_Clip.ogv",
            imageinfo = listOf(
                WikimediaImageInfoDto(
                    mime = "video/ogg",
                    duration = 15.0,
                    url = "https://upload.wikimedia.org/wikipedia/commons/1/12/Historical_Clip.ogv",
                    thumburl = "https://upload.wikimedia.org/wikipedia/commons/thumb/1/12/Historical_Clip.ogv/500px--Historical_Clip.ogv.jpg",
                    descriptionurl = "https://commons.wikimedia.org/wiki/File:Historical_Clip.ogv"
                )
            )
        )
        val mapped = WikimediaMapper.mapPage(ogv)!!
        assertEquals(MediaType.VIDEO, mapped.mediaType)
        assertEquals(PlaybackMode.EXTERNAL_ONLY, mapped.playbackMode)
        assertNull(mapped.streamUrl)
    }

    @Test
    fun nasaMapper_handlesSpacesAndQueryStringsInAssetManifest() {
        val base = NasaMapper.mapItem(
            NasaItemDto(
                data = listOf(
                    NasaItemDataDto(
                        nasaId = "ARTEMIS_1",
                        title = "Artemis Launch",
                        mediaType = "video"
                    )
                ),
                links = listOf(
                    NasaLinkDto(
                        href = "http://images-assets.nasa.gov/video/ARTEMIS 1/ARTEMIS 1~thumb.jpg",
                        rel = "preview",
                        render = "image"
                    )
                )
            )
        )!!
        assertEquals(
            "https://images-assets.nasa.gov/video/ARTEMIS%201/ARTEMIS%201~thumb.jpg",
            base.thumbnailUrl
        )

        val enriched = NasaMapper.enrichWithAssetUrls(
            base,
            listOf(
                "http://images-assets.nasa.gov/video/ARTEMIS 1/ARTEMIS 1~medium.mp4?sig=1",
                "http://images-assets.nasa.gov/video/ARTEMIS 1/ARTEMIS 1~large.jpg?sig=2"
            )
        )
        assertEquals(
            "https://images-assets.nasa.gov/video/ARTEMIS%201/ARTEMIS%201~medium.mp4?sig=1",
            enriched.streamUrl
        )
        assertEquals(
            "https://images-assets.nasa.gov/video/ARTEMIS%201/ARTEMIS%201~large.jpg?sig=2",
            enriched.previewUrl
        )
    }

    @Test
    fun internetArchiveMapper_prefersCleanMp4AndFindsPoster() {
        val base = InternetArchiveMapper.mapDoc(
            ArchiveDocDto(
                identifier = "vintage_flight",
                title = JsonPrimitive("Vintage Flight"),
                mediatype = "movies"
            )
        )!!

        val enriched = InternetArchiveMapper.enrichWithMetadata(
            base,
            "vintage_flight",
            ArchiveMetadataResponseDto(
                files = listOf(
                    ArchiveFileDto(name = "vintage_flight.ogv", format = "Ogg Video"),
                    ArchiveFileDto(name = "vintage_flight.ia.mp4", format = "h.264 IA"),
                    ArchiveFileDto(name = "vintage_flight.mp4", format = "h.264", width = JsonPrimitive("1280"), height = JsonPrimitive("720")),
                    ArchiveFileDto(name = "vintage_flight.thumbs/frame_001.jpg", format = "Thumbnail")
                )
            )
        )!!

        assertEquals("https://archive.org/download/vintage_flight/vintage_flight.mp4", enriched.streamUrl)
        assertEquals(PlaybackMode.IN_APP_VIDEO, enriched.playbackMode)
    }

    @Test
    fun mediaItem_candidateUrlsDeduplicateAndExcludeVideoFiles() {
        val videoItem = MediaItem(
            id = "nasa:v1",
            providerId = ProviderId.NASA,
            externalId = "v1",
            title = "Spacewalk",
            mediaType = MediaType.VIDEO,
            thumbnailUrl = "https://cdn.example.org/thumb.jpg",
            previewUrl = "https://cdn.example.org/large.jpg",
            fullUrl = "https://cdn.example.org/video.mp4",
            sourceUrl = "https://example.org/v1"
        )
        assertEquals(
            listOf("https://cdn.example.org/thumb.jpg", "https://cdn.example.org/large.jpg"),
            videoItem.imageCandidateUrls()
        )

        val svgItem = MediaItem(
            id = "wikimedia:s1",
            providerId = ProviderId.WIKIMEDIA,
            externalId = "s1",
            title = "Vector Icon",
            mediaType = MediaType.ILLUSTRATION,
            mimeType = "image/svg+xml",
            thumbnailUrl = "https://upload.wikimedia.org/thumb/500px-icon.svg.png",
            previewUrl = "https://upload.wikimedia.org/thumb/1280px-icon.svg.png",
            fullUrl = "https://upload.wikimedia.org/icon.svg",
            sourceUrl = "https://commons.wikimedia.org/wiki/File:Icon.svg"
        )
        assertEquals(
            listOf(
                "https://upload.wikimedia.org/thumb/1280px-icon.svg.png",
                "https://upload.wikimedia.org/thumb/500px-icon.svg.png",
                "https://upload.wikimedia.org/icon.svg"
            ),
            svgItem.viewerImageCandidateUrls()
        )
    }

    @Test
    fun interceptors_setImageAcceptHeaderRetryTransient503AndFollowRedirects() {
        val server = MockWebServer()
        server.start()
        try {
            // 1. UserAgentInterceptor with ACCEPT_IMAGE + TransientRetryInterceptor on 503 -> 200
            server.enqueue(MockResponse().setResponseCode(503))
            server.enqueue(MockResponse().setResponseCode(200).setBody("ok-image"))

            val mediaClient = OkHttpClient.Builder()
                .followRedirects(false)
                .followSslRedirects(false)
                .addInterceptor(UserAgentInterceptor("WebClaw-Test/0.1.1", UserAgentInterceptor.ACCEPT_IMAGE))
                .addInterceptor(HttpsRedirectInterceptor(upgradeToHttps = false))
                .addInterceptor(TransientRetryInterceptor(maxRetries = 2, sleeper = {}))
                .build()

            val resp = mediaClient.newCall(Request.Builder().url(server.url("/img.jpg")).build()).execute()
            assertEquals(200, resp.code)
            assertEquals("ok-image", resp.body?.string())
            resp.close()

            val firstReq = server.takeRequest()
            assertEquals(UserAgentInterceptor.ACCEPT_IMAGE, firstReq.getHeader("Accept"))
            assertEquals("WebClaw-Test/0.1.1", firstReq.getHeader("User-Agent"))
            server.takeRequest() // second retried request

            // 2. Redirect chain followed cleanly
            server.enqueue(
                MockResponse()
                    .setResponseCode(302)
                    .addHeader("Location", "/final-poster.jpg")
            )
            server.enqueue(MockResponse().setResponseCode(200).setBody("poster-bytes"))

            val redirectResp = mediaClient.newCall(Request.Builder().url(server.url("/redirect")).build()).execute()
            assertEquals(200, redirectResp.code)
            assertEquals("poster-bytes", redirectResp.body?.string())
            redirectResp.close()
        } finally {
            server.shutdown()
        }
    }
}
