package com.hardysaint.webclaw

import com.hardysaint.webclaw.core.util.FormatUtils
import com.hardysaint.webclaw.core.util.HtmlCleaner
import com.hardysaint.webclaw.core.util.MediaClassifier
import com.hardysaint.webclaw.core.util.RouteIdCodec
import com.hardysaint.webclaw.core.util.UrlValidator
import com.hardysaint.webclaw.domain.model.AspectRatioFilter
import com.hardysaint.webclaw.domain.model.MediaOrientation
import com.hardysaint.webclaw.domain.model.ResolutionFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreUtilsTest {

    @Test
    fun urlValidator_rejectsUnsafeSchemesAndUpgradesHttp() {
        assertTrue(UrlValidator.isSafeExternalUrl("https://commons.wikimedia.org/wiki/File:Test.jpg"))
        assertFalse(UrlValidator.isSafeExternalUrl("javascript:alert(1)"))
        assertFalse(UrlValidator.isSafeExternalUrl("file:///etc/passwd"))
        assertFalse(UrlValidator.isSafeExternalUrl("data:text/html,<h1>x</h1>"))
        assertFalse(UrlValidator.isSafeExternalUrl("   "))
        assertEquals(
            "https://images-assets.nasa.gov/image/PIA00001/orig.jpg",
            UrlValidator.sanitizeHttpsUrl("http://images-assets.nasa.gov/image/PIA00001/orig.jpg")
        )
        assertEquals(
            "https://upload.wikimedia.org/a.jpg",
            UrlValidator.sanitizeHttpsUrl("//upload.wikimedia.org/a.jpg")
        )
        assertNull(UrlValidator.sanitizeHttpsUrl("ftp://example.com/a.jpg"))
    }

    @Test
    fun htmlCleaner_stripsScriptsTagsAndDecodesEntities() {
        val raw = "<p>Hello &amp; <b>welcome</b><script>alert('xss')</script><br/>Line 2 &#8212; &#x27;</p>"
        val cleaned = HtmlCleaner.stripHtml(raw)
        assertEquals("Hello & welcome\nLine 2 — '", cleaned)
        assertNull(HtmlCleaner.stripHtml("   <br/>  "))
    }

    @Test
    fun formatUtils_formatsSizeDurationAndIso8601() {
        assertEquals("512 B", FormatUtils.formatFileSize(512))
        assertEquals("1.5 KB", FormatUtils.formatFileSize(1536))
        assertEquals("2.0 MB", FormatUtils.formatFileSize(2L * 1024L * 1024L))
        assertNull(FormatUtils.formatFileSize(0))
        assertNull(FormatUtils.formatFileSize(-10))

        assertEquals("0:45", FormatUtils.formatDuration(45_000L))
        assertEquals("1:02:05", FormatUtils.formatDuration(3_725_000L))
        assertNull(FormatUtils.formatDuration(null))

        assertEquals(3_730_000L, FormatUtils.parseIso8601DurationMs("PT1H2M10S"))
        assertEquals(45_000L, FormatUtils.parseIso8601DurationMs("PT45S"))
        assertNull(FormatUtils.parseIso8601DurationMs("invalid"))

        assertEquals(125_000L, FormatUtils.parseArchiveLengthToMs("02:05"))
        assertEquals(12_500L, FormatUtils.parseArchiveLengthToMs("12.5"))
        assertEquals("2024-06-15", FormatUtils.formatDateShort("2024-06-15T10:30:00Z"))
        assertEquals("Full HD · 2.1 MP", FormatUtils.formatResolutionLabel(1920, 1080))
        assertEquals("Aurora_Photo.jpg", FormatUtils.sanitizeFileName("File:Aurora / Photo?.png", "jpg"))
    }

    @Test
    fun mediaClassifier_detectsOrientationResolutionAndRatio() {
        assertEquals(MediaOrientation.LANDSCAPE, MediaClassifier.orientationOf(1920, 1080))
        assertEquals(MediaOrientation.PORTRAIT, MediaClassifier.orientationOf(1080, 1920))
        assertEquals(MediaOrientation.SQUARE, MediaClassifier.orientationOf(1000, 1000))
        assertEquals(MediaOrientation.ANY, MediaClassifier.orientationOf(null, null))

        assertTrue(MediaClassifier.matchesResolution(3840, 2160, ResolutionFilter.ULTRA_HD))
        assertFalse(MediaClassifier.matchesResolution(1920, 1080, ResolutionFilter.ULTRA_HD))
        assertFalse(MediaClassifier.matchesResolution(null, null, ResolutionFilter.HD))

        assertTrue(MediaClassifier.matchesAspectRatio(1920, 1080, AspectRatioFilter.WIDE_16_9))
        assertTrue(MediaClassifier.matchesAspectRatio(1000, 1000, AspectRatioFilter.SQUARE_1_1))
        assertTrue(MediaClassifier.matchesAspectRatio(3440, 1440, AspectRatioFilter.ULTRAWIDE))
    }

    @Test
    fun routeIdCodec_roundTripsSpecialCharactersLosslessly() {
        val tricky = "wikimedia:File:C++_100%_logo / café 日本語.svg"
        val encoded = RouteIdCodec.encode(tricky)
        assertFalse(encoded.contains("/"))
        assertFalse(encoded.contains("+"))
        assertFalse(encoded.contains("%"))
        assertEquals(tricky, RouteIdCodec.decode(encoded))
    }
}
