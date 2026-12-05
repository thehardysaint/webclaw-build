package com.hardysaint.webclaw.ui.screens.viewer

/** Small pure helper retained separately so external-link policy can be tested without UI. */
internal fun isAllowedSourceUrl(value: String): Boolean =
    value.startsWith("https://", ignoreCase = true)
