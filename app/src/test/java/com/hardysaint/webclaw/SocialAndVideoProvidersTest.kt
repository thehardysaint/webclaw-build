package com.hardysaint.webclaw

import com.hardysaint.webclaw.data.mapper.BlueskyMapper
import com.hardysaint.webclaw.data.mapper.DailymotionMapper
import com.hardysaint.webclaw.data.mapper.LemmyMapper
import com.hardysaint.webclaw.data.mapper.MastodonMapper
import com.hardysaint.webclaw.data.mapper.PeerTubeMapper
import com.hardysaint.webclaw.data.mapper.YouTubeFeedParser
import com.hardysaint.webclaw.data.network.ProviderApiCredentials
import com.hardysaint.webclaw.data.network.RuntimeCredentialsHolder
import com.hardysaint.webclaw.data.network.api.BlueskyAuthorDto
import com.hardysaint.webclaw.data.network.api.BlueskyLabelDto
import com.hardysaint.webclaw.data.network.api.BlueskyPostDto
import com.hardysaint.webclaw.data.network.api.BlueskyRecordDto
import com.hardysaint.webclaw.data.network.api.DailymotionVideoDto
import com.hardysaint.webclaw.data.network.api.LemmyCommunityDto
import com.hardysaint.webclaw.data.network.api.LemmyCreatorDto
import com.hardysaint.webclaw.data.network.api.LemmyPostDto
import com.hardysaint.webclaw.data.network.api.LemmyPostViewDto
import com.hardysaint.webclaw.data.network.api.MastodonAccountDto
import com.hardysaint.webclaw.data.network.api.MastodonDimensionsDto
import com.hardysaint.webclaw.data.network.api.MastodonMediaDto
import com.hardysaint.webclaw.data.network.api.MastodonMediaMetaDto
import com.hardysaint.webclaw.data.network.api.MastodonStatusDto
import com.hardysaint.webclaw.data.network.api.MastodonTagDto
import com.hardysaint.webclaw.data.network.api.PeerTubeActorDto
import com.hardysaint.webclaw.data.network.api.PeerTubeApi
import com.hardysaint.webclaw.data.network.api.PeerTubeLabelDto
import com.hardysaint.webclaw.data.network.api.PeerTubeVideoDto
import com.hardysaint.webclaw.data.provider.MastodonProvider
import com.hardysaint.webclaw.data.provider.PeerTubeProvider
import com.hardysaint.webclaw.domain.model.DownloadPermission
import com.hardysaint.webclaw.domain.model.ExternalPlatform
import com.hardysaint.webclaw.domain.model.ExternalPlatformCatalog
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.PlaybackMode
import com.hardysaint.webclaw.domain.model.ProviderId
import com.hardysaint.webclaw.domain.model.ProviderResult
import com.hardysaint.webclaw.domain.model.SearchFilters
import com.hardysaint.webclaw.domain.model.ServiceCredentials
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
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

class SocialAndVideoProvidersTest {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }

    @Test
    fun youTubeFeedParser_parsesOfficialAtomXmlWithoutApiKey() {
        val sampleXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns:yt="http://www.youtube.com/xml/schemas/2015"
                  xmlns:media="http://search.yahoo.com/mrss/"
                  xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <id>yt:video:abc123XYZ90</id>
                <yt:videoId>abc123XYZ90</yt:videoId>
                <title>James Webb Deep Field Tour</title>
                <link rel="alternate" href="https://www.youtube.com/watch?v=abc123XYZ90"/>
                <author>
                  <name>NASA</name>
                  <uri>https://www.youtube.com/channel/UCLA_DiR1FfKNvjuUpBHmylQ</uri>
                </author>
                <published>2026-11-20T14:00:00+00:00</published>
                <media:group>
                  <media:title>James Webb Deep Field Tour</media:title>
                  <media:thumbnail url="https://i2.ytimg.com/vi/abc123XYZ90/hqdefault.jpg" width="480" height="360"/>
                  <media:description>Exploring distant galaxies in infrared.</media:description>
                </media:group>
              </entry>
            </feed>
        """.trimIndent()

        val items = YouTubeFeedParser.parseAtomFeed(sampleXml)
        assertEquals(1, items.size)
        val item = items.first()
        assertEquals("youtube:abc123XYZ90", item.id)
        assertEquals(ProviderId.YOUTUBE, item.providerId)
        assertEquals("James Webb Deep Field Tour", item.title)
        assertEquals("NASA", item.author)
        assertEquals("https://i2.ytimg.com/vi/abc123XYZ90/hqdefault.jpg", item.thumbnailUrl)
        assertEquals("https://www.youtube.com/watch?v=abc123XYZ90", item.sourceUrl)
        assertEquals("Exploring distant galaxies in infrared.", item.description)
        assertEquals(PlaybackMode.EXTERNAL_ONLY, item.playbackMode)
        assertEquals(DownloadPermission.OPEN_SOURCE_REQUIRED, item.downloadPermission)
        assertNull(item.streamUrl)
    }

    @Test
    fun peerTubeMapperAndProvider_filterNsfwResolveRelativePathsAndPaginate() = runTest {
        val nsfw = PeerTubeVideoDto(uuid = "bad", name = "Skip", nsfw = true, thumbnailUrl = "https://ex.org/a.jpg")
        assertNull(PeerTubeMapper.mapVideo(nsfw))

        val rel = PeerTubeMapper.mapVideo(
            PeerTubeVideoDto(
                uuid = "u-1",
                shortUUID = "s1",
                name = "Blender Open Movie",
                duration = 125,
                thumbnailPath = "/static/thumbnails/u1.jpg",
                channel = PeerTubeActorDto(displayName = "Blender Studio", host = "video.blender.org"),
                licence = PeerTubeLabelDto("Attribution")
            )
        )
        assertNotNull(rel)
        assertEquals("https://video.blender.org/static/thumbnails/u1.jpg", rel!!.thumbnailUrl)
        assertEquals("https://video.blender.org/w/s1", rel.sourceUrl)
        assertEquals(125_000L, rel.durationMs)
        assertEquals("Attribution", rel.license?.shortName)

        val server = MockWebServer()
        server.start()
        try {
            val api = Retrofit.Builder()
                .baseUrl(server.url("/"))
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(PeerTubeApi::class.java)
            server.enqueue(
                MockResponse().setBody(
                    """{"total": 20, "data": [{"uuid": "v1", "name": "Space Walk", "duration": 90, "thumbnailUrl": "https://cdn.pt/v1.jpg", "url": "https://pt.org/w/v1"}]}"""
                )
            )
            val provider = PeerTubeProvider(api)
            val res = provider.search("space", SearchFilters(), cursor = null, pageSize = 1)
            assertTrue(res is ProviderResult.Success)
            val page = (res as ProviderResult.Success).data
            assertEquals(1, page.items.size)
            assertEquals("1", page.nextCursor)
            val reqPath = server.takeRequest().path.orEmpty()
            assertTrue(reqPath.contains("nsfw=false"))
            assertTrue(reqPath.contains("search=space"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun dailymotionMapper_mapsPublicVideoDto() {
        val item = DailymotionMapper.mapVideo(
            DailymotionVideoDto(
                id = "x9abc12",
                title = "Ocean Bioluminescence",
                description = "<p>Glowing waves at night.</p>",
                duration = 210,
                thumbnail480Url = "https://s1.dmcdn.net/v/1/x480",
                thumbnail720Url = "https://s1.dmcdn.net/v/1/x720",
                ownerScreenname = "ScienceNow",
                createdTime = 1_760_000_000L,
                channel = "tech",
                tags = listOf("ocean", "nature")
            )
        )
        assertNotNull(item)
        item!!
        assertEquals("dailymotion:x9abc12", item.id)
        assertEquals("https://www.dailymotion.com/video/x9abc12", item.sourceUrl)
        assertEquals("https://s1.dmcdn.net/v/1/x480", item.thumbnailUrl)
        assertEquals("https://s1.dmcdn.net/v/1/x720", item.previewUrl)
        assertEquals(210_000L, item.durationMs)
        assertEquals("Glowing waves at night.", item.description)
        assertEquals(PlaybackMode.EXTERNAL_ONLY, item.playbackMode)
    }

    @Test
    fun blueskyMapper_handlesImagesInvalidHandleFallbackRecordWithMediaAndLabels() {
        val imageEmbed = json.parseToJsonElement(
            """
            {
              "${'$'}type": "app.bsky.embed.recordWithMedia#view",
              "media": {
                "${'$'}type": "app.bsky.embed.images#view",
                "images": [{
                  "thumb": "https://cdn.bsky.app/img/feed_thumbnail/plain/did/1@jpeg",
                  "fullsize": "https://cdn.bsky.app/img/feed_fullsize/plain/did/1@jpeg",
                  "alt": "Alpine sunset",
                  "aspectRatio": {"width": 1600, "height": 1000}
                }]
              }
            }
            """.trimIndent()
        ) as JsonObject

        val post = BlueskyPostDto(
            uri = "at://did:plc:abc123/app.bsky.feed.post/3kxyz",
            cid = "bafy123",
            author = BlueskyAuthorDto(did = "did:plc:abc123", handle = "handle.invalid", displayName = "Alpine Lens"),
            record = BlueskyRecordDto(text = "Golden hour in the peaks #photography #mountains"),
            embed = imageEmbed
        )
        val mapped = BlueskyMapper.mapPost(post)
        assertNotNull(mapped)
        mapped!!
        assertEquals("https://bsky.app/profile/did:plc:abc123/post/3kxyz", mapped.sourceUrl)
        assertEquals(1600, mapped.width)
        assertEquals(1000, mapped.height)
        assertTrue("photography" in mapped.tags)
        assertEquals(PlaybackMode.IMAGE_VIEWER, mapped.playbackMode)

        val nsfwPost = post.copy(labels = listOf(BlueskyLabelDto(value = "nsfw")))
        assertNull(BlueskyMapper.mapPost(nsfwPost))
    }

    @Test
    fun mastodonMapper_handlesGifvAndFiltersSensitiveAndSpoilers() {
        val gifv = MastodonMapper.mapStatus(
            MastodonStatusDto(
                id = "112233",
                url = "https://mastodon.social/@artist/112233",
                content = "<p>Smooth loop animation</p>",
                account = MastodonAccountDto(acct = "artist", displayName = "Artist"),
                tags = listOf(MastodonTagDto("animation")),
                mediaAttachments = listOf(
                    MastodonMediaDto(
                        id = "m1",
                        type = "gifv",
                        url = "https://files.mastodon.social/m1.mp4",
                        previewUrl = "https://files.mastodon.social/m1.png",
                        meta = MastodonMediaMetaDto(original = MastodonDimensionsDto(720, 720, 4.5))
                    )
                )
            ),
            instanceHost = "mastodon.social"
        )
        assertNotNull(gifv)
        assertEquals(MediaType.ANIMATION, gifv!!.mediaType)
        assertEquals(PlaybackMode.IN_APP_VIDEO, gifv.playbackMode)
        assertEquals("https://files.mastodon.social/m1.mp4", gifv.streamUrl)
        assertEquals(4500L, gifv.durationMs)

        val sensitive = MastodonMapper.mapStatus(
            MastodonStatusDto(id = "2", sensitive = true),
            "mastodon.social"
        )
        assertNull(sensitive)
        assertEquals("aurora", MastodonProvider.toHashtag("#Aurora Borealis!"))
    }

    @Test
    fun lemmyMapper_mapsDirectImageAndFiltersNsfw() {
        val img = LemmyMapper.mapPost(
            LemmyPostViewDto(
                post = LemmyPostDto(
                    id = 777,
                    name = "Milky Way over desert",
                    url = "https://pictrs.lemmy.world/image/abc.webp",
                    thumbnailUrl = "https://pictrs.lemmy.world/thumb/abc.webp",
                    apId = "https://lemmy.world/post/777"
                ),
                creator = LemmyCreatorDto(name = "stargazer"),
                community = LemmyCommunityDto(name = "astronomy", title = "Astronomy")
            ),
            instanceHost = "lemmy.world"
        )
        assertNotNull(img)
        assertEquals(MediaType.IMAGE, img!!.mediaType)
        assertTrue(img.author!!.contains("!astronomy"))
        assertEquals("https://lemmy.world/post/777", img.sourceUrl)

        val nsfw = LemmyMapper.mapPost(
            LemmyPostViewDto(
                post = LemmyPostDto(id = 778, name = "Hidden", url = "https://a.org/x.jpg", nsfw = true)
            ),
            instanceHost = "lemmy.world"
        )
        assertNull(nsfw)
    }

    @Test
    fun externalPlatformsAndServiceCredentials_validateHttpsAndMergeDefaults() {
        val xPlatform = ExternalPlatformCatalog.all.first { it.id == "x" }
        assertEquals(
            "https://x.com/search?q=space+art&f=media",
            xPlatform.buildSearchUrl("space art")
        )
        assertEquals(
            "https://frontend.example.org/search?q=space+art",
            xPlatform.buildSearchUrl("space art", "https://frontend.example.org/")
        )
        // Cleartext http:// frontend is rejected and falls back to official HTTPS URL
        assertNull(ExternalPlatform.normalizeCustomBase("http://insecure.example.org"))
        assertEquals(
            "https://x.com/search?q=cats&f=media",
            xPlatform.buildSearchUrl("cats", "http://insecure.example.org")
        )

        assertEquals("fosstodon.org", ServiceCredentials.normalizeHost("https://Fosstodon.org/explore", "mastodon.social"))
        assertEquals("mastodon.social", ServiceCredentials.normalizeHost("not a host!!", "mastodon.social"))

        val holder = RuntimeCredentialsHolder(
            ProviderApiCredentials(unsplashAccessKey = "build-default-key")
        )
        assertEquals("build-default-key", holder.current.unsplashAccessKey)
        assertFalse(holder.current.hasBlueskySignIn)
        holder.updateUserOverrides(
            ServiceCredentials(
                unsplashAccessKey = "user-override-key",
                blueskyIdentifier = "alice.bsky.social",
                blueskyAppPassword = "abcd-efgh-ijkl-mnop",
                youtubeChannelIds = "UCBJycsmduvYEL83R_U4JriQ, invalid_id"
            )
        )
        assertEquals("user-override-key", holder.current.unsplashAccessKey)
        assertTrue(holder.current.hasBlueskySignIn)
        assertEquals(listOf("UCBJycsmduvYEL83R_U4JriQ"), holder.current.parsedYouTubeChannelIds)
    }
}
