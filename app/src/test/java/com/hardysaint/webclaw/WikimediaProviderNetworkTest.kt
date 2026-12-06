package com.hardysaint.webclaw

import com.hardysaint.webclaw.data.network.UserAgentInterceptor
import com.hardysaint.webclaw.data.network.api.WikimediaApi
import com.hardysaint.webclaw.data.provider.WikimediaProvider
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.ProviderError
import com.hardysaint.webclaw.domain.model.ProviderResult
import com.hardysaint.webclaw.domain.model.SearchFilters
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class WikimediaProviderNetworkTest {

    private lateinit var server: MockWebServer
    private lateinit var provider: WikimediaProvider

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
            explicitNulls = false
        }
        val client = OkHttpClient.Builder()
            .addInterceptor(UserAgentInterceptor("WebClaw-Test/0.1.0"))
            .build()
        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json; charset=UTF-8".toMediaType()))
            .build()
            .create(WikimediaApi::class.java)
        provider = WikimediaProvider(api)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun search_sendsUserAgentAndParsesPaginationCursor() = runTest {
        val body = """
            {
              "continue": { "gsroffset": 20, "continue": "gsroffset||" },
              "query": {
                "searchinfo": { "totalhits": 150 },
                "pages": [
                  {
                    "pageid": 101,
                    "title": "File:Milky_Way_Arch.jpg",
                    "imageinfo": [
                      {
                        "width": 3000,
                        "height": 1500,
                        "size": 2500000,
                        "mime": "image/jpeg",
                        "thumburl": "https://upload.wikimedia.org/thumb/mw.jpg",
                        "url": "https://upload.wikimedia.org/mw.jpg",
                        "descriptionurl": "https://commons.wikimedia.org/wiki/File:Milky_Way_Arch.jpg"
                      }
                    ]
                  }
                ]
              }
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(body))

        val result = provider.search("milky way", SearchFilters(mediaType = MediaType.IMAGE), cursor = null, pageSize = 20)
        assertTrue(result is ProviderResult.Success)
        val page = (result as ProviderResult.Success).data
        assertEquals(1, page.items.size)
        assertEquals("Milky Way Arch", page.items.first().title)
        assertEquals("20", page.nextCursor)
        assertEquals(150, page.totalCount)

        val recorded = server.takeRequest()
        assertEquals("WebClaw-Test/0.1.0", recorded.getHeader("User-Agent"))
        assertTrue(recorded.path!!.contains("filetype%3Abitmap"))
    }

    @Test
    fun search_mapsHttp429ToRateLimitedError() = runTest {
        server.enqueue(MockResponse().setResponseCode(429).setBody("Too many requests"))

        val result = provider.search("cats", SearchFilters())
        assertTrue(result is ProviderResult.Failure)
        val error = (result as ProviderResult.Failure).error
        assertTrue(error is ProviderError.RateLimited)
        assertTrue(error.isRetryable)
    }

    @Test
    fun search_mapsMalformedJsonToParsingError() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("{not-valid-json"))

        val result = provider.search("cats", SearchFilters())
        assertTrue(result is ProviderResult.Failure)
        assertTrue((result as ProviderResult.Failure).error is ProviderError.Parsing)
    }
}
