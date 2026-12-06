package com.hardysaint.webclaw.core.util

import java.util.Base64

object RouteIdCodec {
    fun encode(rawId: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(rawId.toByteArray(Charsets.UTF_8))

    fun decode(encoded: String): String = runCatching {
        String(Base64.getUrlDecoder().decode(encoded), Charsets.UTF_8)
    }.getOrDefault(encoded)
}
