package com.hardysaint.webclaw

import com.hardysaint.webclaw.data.mapper.GiphyMapper
import com.hardysaint.webclaw.data.mapper.InternetArchiveMapper
import com.hardysaint.webclaw.data.mapper.NasaMapper
import com.hardysaint.webclaw.data.mapper.OpenverseMapper
import com.hardysaint.webclaw.data.mapper.PixabayMapper
import com.hardysaint.webclaw.data.mapper.UnsplashMapper
import com.hardysaint.webclaw.data.mapper.WikimediaMapper
import com.hardysaint.webclaw.data.mapper.YouTubeMapper
import com.hardysaint.webclaw.data.network.api.ArchiveDocDto
import com.hardysaint.webclaw.data.network.api.ArchiveFileDto
import com.hardysaint.webclaw.data.network.api.ArchiveMetadataResponseDto
import com.hardysaint.webclaw.data.network.api.GiphyGifDto
import com.hardysaint.webclaw.data.network.api.GiphyImagesDto
import com.hardysaint.webclaw.data.network.api.GiphyVariantDto
import com.hardysaint.webclaw.data.network.api.NasaItemDataDto
import com.hardysaint.webclaw.data.network.api.NasaItemDto
import com.hardysaint.webclaw.data.network.api.NasaLinkDto
import com.hardysaint.webclaw.data.network.api.OpenverseImageDto
import com.hardysaint.webclaw.data.network.api.OpenverseTagDto
import com.hardysaint.webclaw.data.network.api.PixabayImageHitDto
import com.hardysaint.webclaw.data.network.api.PixabayVideoFileDto
import com.hardysaint.webclaw.data.network.api.PixabayVideoHitDto
import com.hardysaint.webclaw.data.network.api.PixabayVideoVariantsDto
import com.hardysaint.webclaw.data.network.api.UnsplashLinksDto
import com.hardysaint.webclaw.data.network.api.UnsplashPhotoDto
import com.hardysaint.webclaw.data.network.api.UnsplashUrlsDto
import com.hardysaint.webclaw.data.network.api.UnsplashUserDto
import com.hardysaint.webclaw.data.network.api.WikimediaCategoryDto
import com.hardysaint.webclaw.data.network.api.WikimediaImageInfoDto
import com.hardysaint.webclaw.data.network.api.WikimediaMetadataEntryDto
import com.hardysaint.webclaw.data.network.api.WikimediaPageDto
import com.hardysaint.webclaw.data.network.api.YouTubeContentDetailsDto
import com.hardysaint.webclaw.data.network.api.YouTubeSnippetDto
import com.hardysaint.webclaw.data.network.api.YouTubeThumbDto
import com.hardysaint.webclaw.data.network.api.YouTubeThumbnailsDto
import com.hardysaint.webclaw.data.network.api.YouTubeVideoItemDto
import com.hardysaint.webclaw.domain.model.DownloadPermission
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.PlaybackMode
import com.hardysaint.webclaw.domain.model.ProviderId
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderMappersTest {

    @Test
    fun wikimediaMapper_mapsImageWithCleanedHtmlAndLicense() {
        val page = WikimediaPageDto(
            pageid = 42,
            title = "File:Aurora_Over_Tromso.jpg",
            imageinfo = listOf(
                WikimediaImageInfoDto(
                    width = 4000,
                    height = 2667,
                    size = 3_200_000L,
                    mime = "image/jpeg",
                    thumburl = "https://upload.wikimedia.org/thumb/aurora.jpg",
                    url = "https://upload.wikimedia.org/aurora.jpg",
                    descriptionurl = "https://commons.wikimedia.org/wiki/File:Aurora_Over_Tromso.jpg",
                    timestamp = "2024-01-10T12:00:00Z",
                    extmetadata = mapOf(
                        "ObjectName" to WikimediaMetadataEntryDto(JsonPrimitive("Aurora over Tromsø")),
                        "ImageDescription" to WikimediaMetadataEntryDto(JsonPrimitive("<div>Green <b>aurora</b> borealis</div>")),
                        "Artist" to WikimediaMetadataEntryDto(JsonPrimitive("<a href='#'>Jane Photographer</a>")),
                        "LicenseShortName" to WikimediaMetadataEntryDto(JsonPrimitive("CC BY-SA 4.0")),
                        "LicenseUrl" to WikimediaMetadataEntryDto(JsonPrimitive("https://creativecommons.org/licenses/by-sa/4.0"))
                    )
                )
            ),
            categories = listOf(WikimediaCategoryDto("Category:Aurora borealis"))
        )

        val item = WikimediaMapper.mapPage(page)
        assertNotNull(item)
        item!!
        assertEquals("wikimedia:File:Aurora_Over_Tromso.jpg", item.id)
        assertEquals("Aurora over Tromsø", item.title)
        assertEquals("Green aurora borealis", item.description)
        assertEquals("Jane Photographer", item.author)
        assertEquals("CC BY-SA 4.0", item.license?.shortName)
        assertTrue(item.license?.requiresAttribution == true)
        assertEquals(MediaType.IMAGE, item.mediaType)
        assertEquals(PlaybackMode.IMAGE_VIEWER, item.playbackMode)
        assertEquals("2024-01-10", item.publishedAt)
        assertEquals(listOf("Aurora borealis"), item.tags)
    }

    @Test
    fun wikimediaMapper_skipsAudioAndMapsVideoAndGif() {
        val audio = WikimediaPageDto(
            title = "File:Sound.ogg",
            imageinfo = listOf(WikimediaImageInfoDto(mime = "audio/ogg", url = "https://upload.wikimedia.org/s.ogg"))
        )
        assertNull(WikimediaMapper.mapPage(audio))

        val gif = WikimediaPageDto(
            title = "File:Orbit.gif",
            imageinfo = listOf(
                WikimediaImageInfoDto(
                    mime = "image/gif",
                    url = "https://upload.wikimedia.org/orbit.gif",
                    thumburl = "https://upload.wikimedia.org/thumb/orbit.gif",
                    descriptionurl = "https://commons.wikimedia.org/wiki/File:Orbit.gif"
                )
            )
        )
        val mappedGif = WikimediaMapper.mapPage(gif)!!
        assertEquals(MediaType.GIF, mappedGif.mediaType)
        assertEquals(PlaybackMode.ANIMATED_IMAGE, mappedGif.playbackMode)
        assertNull(mappedGif.description) // never fabricated

        val video = WikimediaPageDto(
            title = "File:Earth.webm",
            imageinfo = listOf(
                WikimediaImageInfoDto(
                    mime = "video/webm",
                    duration = 28.4,
                    url = "https://upload.wikimedia.org/earth.webm",
                    thumburl = "https://upload.wikimedia.org/thumb/earth.jpg",
                    descriptionurl = "https://commons.wikimedia.org/wiki/File:Earth.webm"
                )
            )
        )
        val mappedVideo = WikimediaMapper.mapPage(video)!!
        assertEquals(MediaType.VIDEO, mappedVideo.mediaType)
        assertEquals(PlaybackMode.IN_APP_VIDEO, mappedVideo.playbackMode)
        assertEquals("https://upload.wikimedia.org/earth.webm", mappedVideo.streamUrl)
        assertEquals(28_400L, mappedVideo.durationMs)
    }

    @Test
    fun nasaMapper_mapsVideoAndEnrichesAssetManifest() {
        val dto = NasaItemDto(
            data = listOf(
                NasaItemDataDto(
                    nasaId = "NHQ_2025_01",
                    title = "Earth Orbit Flyover",
                    description = "ISS camera capture",
                    mediaType = "video",
                    dateCreated = "2025-02-14T00:00:00Z",
                    center = "JSC",
                    keywords = listOf("Earth", "ISS")
                )
            ),
            links = listOf(
                NasaLinkDto(href = "http://images-assets.nasa.gov/video/NHQ_2025_01/thumb.jpg", rel = "preview", render = "image")
            )
        )
        val base = NasaMapper.mapItem(dto)!!
        assertEquals(ProviderId.NASA, base.providerId)
        assertEquals(MediaType.VIDEO, base.mediaType)
        assertEquals("https://images-assets.nasa.gov/video/NHQ_2025_01/thumb.jpg", base.thumbnailUrl)
        assertFalse(base.detailsResolved)

        val enriched = NasaMapper.enrichWithAssetUrls(
            base,
            listOf(
                "http://images-assets.nasa.gov/video/NHQ_2025_01/NHQ_2025_01~orig.mov",
                "http://images-assets.nasa.gov/video/NHQ_2025_01/NHQ_2025_01~medium.mp4",
                "http://images-assets.nasa.gov/video/NHQ_2025_01/NHQ_2025_01~large.jpg"
            )
        )
        assertTrue(enriched.detailsResolved)
        assertEquals("https://images-assets.nasa.gov/video/NHQ_2025_01/NHQ_2025_01~medium.mp4", enriched.streamUrl)
        assertEquals(PlaybackMode.IN_APP_VIDEO, enriched.playbackMode)
    }

    @Test
    fun internetArchiveMapper_handlesArrayAndStringJsonFieldsAndEnrichesVideo() {
        val doc = ArchiveDocDto(
            identifier = "apollo_11_film",
            title = JsonPrimitive("Apollo 11 Highlights"),
            creator = JsonArray(listOf(JsonPrimitive("NASA"), JsonPrimitive("NARA"))),
            subject = JsonArray(listOf(JsonPrimitive("space;moon"), JsonPrimitive("history"))),
            mediatype = "movies",
            date = "1969-07-20",
            licenseurl = "https://creativecommons.org/publicdomain/mark/1.0/"
        )
        val base = InternetArchiveMapper.mapDoc(doc)!!
        assertEquals("NASA, NARA", base.author)
        assertEquals(listOf("space", "moon", "history"), base.tags)
        assertEquals("Public Domain Mark", base.license?.shortName)
        assertFalse(base.license?.requiresAttribution == true)

        val enriched = InternetArchiveMapper.enrichWithMetadata(
            base,
            "apollo_11_film",
            ArchiveMetadataResponseDto(
                files = listOf(
                    ArchiveFileDto(name = "apollo_11.mp4", format = "h.264", size = JsonPrimitive("10485760"), length = JsonPrimitive("03:15"), width = JsonPrimitive("1280"), height = JsonPrimitive("720"))
                )
            )
        )!!
        assertEquals("https://archive.org/download/apollo_11_film/apollo_11.mp4", enriched.streamUrl)
        assertEquals(195_000L, enriched.durationMs)
        assertEquals(1280, enriched.width)
        assertEquals(10_485_760L, enriched.fileSizeBytes)
    }

    @Test
    fun openverseMapper_normalizesLicenseAndCategory() {
        val dto = OpenverseImageDto(
            id = "ov-123",
            title = "Botanical Fern Sketch",
            url = "https://example.org/fern.png",
            thumbnail = "https://api.openverse.org/thumb/ov-123.jpg",
            foreignLandingUrl = "https://museum.example.org/item/1",
            creator = "Alice Artist",
            license = "by",
            licenseVersion = "4.0",
            category = "illustration",
            filetype = "png",
            width = 1600,
            height = 2200,
            tags = listOf(OpenverseTagDto("fern"), OpenverseTagDto("botany"))
        )
        val item = OpenverseMapper.mapImage(dto)!!
        assertEquals(MediaType.ILLUSTRATION, item.mediaType)
        assertEquals("CC BY 4.0", item.license?.shortName)
        assertTrue(item.license?.requiresAttribution == true)
        assertEquals("PNG", item.formatLabel)
    }

    @Test
    fun apiKeyMappers_preserveAttributionAndYoutubeExternalOnlyPolicy() {
        val unsplash = UnsplashMapper.mapPhoto(
            UnsplashPhotoDto(
                id = "u1",
                altDescription = "snowy peak at dawn",
                width = 4000,
                height = 3000,
                urls = UnsplashUrlsDto(small = "https://images.unsplash.com/small.jpg", full = "https://images.unsplash.com/full.jpg"),
                links = UnsplashLinksDto(html = "https://unsplash.com/photos/u1"),
                user = UnsplashUserDto(name = "John Doe")
            )
        )!!
        assertEquals("Photo by John Doe on Unsplash", unsplash.license?.attributionText)
        assertEquals("Snowy peak at dawn", unsplash.title)

        val pixabayImg = PixabayMapper.mapImage(
            PixabayImageHitDto(
                id = 77,
                type = "illustration",
                tags = "dragon, fantasy, castle",
                webformatURL = "https://pixabay.com/w.jpg",
                largeImageURL = "https://pixabay.com/l.jpg",
                pageURL = "https://pixabay.com/illustrations/77"
            )
        )!!
        assertEquals(MediaType.ILLUSTRATION, pixabayImg.mediaType)

        val pixabayVid = PixabayMapper.mapVideo(
            PixabayVideoHitDto(
                id = 88,
                duration = 15,
                tags = "waves, ocean",
                videos = PixabayVideoVariantsDto(
                    medium = PixabayVideoFileDto(url = "https://cdn.pixabay.com/v.mp4", thumbnail = "https://cdn.pixabay.com/t.jpg", width = 1280, height = 720)
                )
            )
        )!!
        assertEquals(PlaybackMode.IN_APP_VIDEO, pixabayVid.playbackMode)
        assertEquals(15_000L, pixabayVid.durationMs)

        val giphy = GiphyMapper.mapGif(
            GiphyGifDto(
                id = "g1",
                title = "Excited Cat",
                images = GiphyImagesDto(
                    fixedWidth = GiphyVariantDto(webp = "https://media.giphy.com/g1.webp", width = "200", height = "150"),
                    original = GiphyVariantDto(url = "https://media.giphy.com/g1.gif", width = "480", height = "360", size = "900000")
                )
            )
        )!!
        assertEquals(MediaType.GIF, giphy.mediaType)
        assertEquals(DownloadPermission.OPEN_SOURCE_REQUIRED, giphy.downloadPermission)

        val yt = YouTubeMapper.mapVideoItem(
            YouTubeVideoItemDto(
                id = "dQw4w9WgXcQ",
                snippet = YouTubeSnippetDto(
                    title = "Space &amp; Science Documentary",
                    channelTitle = "AstroChannel",
                    thumbnails = YouTubeThumbnailsDto(high = YouTubeThumbDto("https://i.ytimg.com/vi/x/hqdefault.jpg", 480, 360))
                ),
                contentDetails = YouTubeContentDetailsDto(duration = "PT12M34S")
            )
        )!!
        assertEquals("Space & Science Documentary", yt.title)
        assertEquals(PlaybackMode.EXTERNAL_ONLY, yt.playbackMode)
        assertEquals(DownloadPermission.OPEN_SOURCE_REQUIRED, yt.downloadPermission)
        assertNull(yt.streamUrl)
        assertEquals(754_000L, yt.durationMs)
    }
}
