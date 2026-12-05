package com.hardysaint.webclaw.ui.screens.viewer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewerActionsTest {
    @Test
    fun `only HTTPS source links are accepted`() {
        assertTrue(isAllowedSourceUrl("https://commons.wikimedia.org/wiki/File:Picture.jpg"))
        assertFalse(isAllowedSourceUrl("http://commons.wikimedia.org/wiki/File:Picture.jpg"))
        assertFalse(isAllowedSourceUrl("javascript:alert(1)"))
    }
}
