package com.hardysaint.webclaw.data.provider.wikimedia

import com.hardysaint.webclaw.domain.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WikimediaMapperTest {
    @Test
    fun `maps Commons source and attribution metadata without inventing fields`() {
        val mapped = WikimediaMapper.map(
            WikimediaPage(
                pageId = 891,
                title = "File:Alpine lake.jpg",
                fullurl = "https://commons.wikimedia.org/wiki/File:Alpine_lake.jpg",
                index = 1,
                imageinfo = listOf(
                    WikimediaImageInfo(
                        url = "https://upload.wikimedia.org/alpine-lake.jpg",
                        thumburl = "https://upload.wikimedia.org/thumb/alpine-lake.jpg",
                        mime = "image/jpeg",
                        width = 2400,
                        height = 1600,
                        size = 1_024_000,
                        extmetadata = mapOf(
                            "Artist" to WikimediaMetadataValue("A. Creator"),
                            "Attribution" to WikimediaMetadataValue("A. Creator / CC BY-SA 4.0"),
                            "LicenseShortName" to WikimediaMetadataValue("CC BY-SA 4.0"),
                        ),
                    ),
                ),
            ),
        )

        val item = requireNotNull(mapped)
        assertEquals("wikimedia:891", item.id)
        assertEquals("Alpine lake.jpg", item.title)
        assertEquals(MediaType.IMAGE, item.mediaType)
        assertEquals("A. Creator", item.creator)
        assertEquals("A. Creator / CC BY-SA 4.0", item.attribution)
        assertEquals("CC BY-SA 4.0", item.licenseName)
        assertEquals("https://upload.wikimedia.org/thumb/alpine-lake.jpg", item.thumbnailUrl)
        assertNull(item.description)
        assertNull(item.licenseUrl)
    }

    @Test
    fun `maps GIF and strips markup from available metadata`() {
        val mapped = WikimediaMapper.map(
            WikimediaPage(
                pageId = 12,
                title = "File:loop.gif",
                fullurl = "https://commons.wikimedia.org/wiki/File:loop.gif",
                imageinfo = listOf(
                    WikimediaImageInfo(
                        url = "https://upload.wikimedia.org/loop.gif",
                        mime = "image/gif",
                        extmetadata = mapOf(
                            "ImageDescription" to WikimediaMetadataValue("<p>Blue &amp; gold</p>"),
                        ),
                    ),
                ),
            ),
        )

        val item = requireNotNull(mapped)
        assertEquals(MediaType.GIF, item.mediaType)
        assertEquals("Blue & gold", item.description)
    }

    @Test
    fun `rejects non HTTPS media URLs`() {
        val mapped = WikimediaMapper.map(
            WikimediaPage(
                pageId = 1,
                title = "File:unsafe.jpg",
                fullurl = "https://commons.wikimedia.org/wiki/File:unsafe.jpg",
                imageinfo = listOf(WikimediaImageInfo(url = "http://example.invalid/unsafe.jpg")),
            ),
        )
        assertNull(mapped)
    }
}
