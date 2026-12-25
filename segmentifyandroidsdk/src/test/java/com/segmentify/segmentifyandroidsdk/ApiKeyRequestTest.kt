package com.segmentify.segmentifyandroidsdk

import com.google.gson.JsonObject
import com.segmentify.segmentifyandroidsdk.model.ConfigModel
import com.segmentify.segmentifyandroidsdk.network.ConnectionManager
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

/**
 * CON-6548: the SDK authenticates with the apiKey only. Events and both push
 * calls carry `?apiKey=` exactly once; /get/key carries none; no request has
 * an Authorization header. The requests go through the SDK's own services and
 * HTTP client, so the Origin and JSON headers are checked too.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ApiKeyRequestTest {
    @get:Rule
    val isolation = SdkIsolation()

    private val server = MockWebServer()
    private val configModel = SegmentifyManager.configModel

    @Before
    fun start() {
        server.start()
        // The key request config() itself makes.
        server.enqueue(MockResponse().setBody("[\"user-1\",\"session-1\"]"))
        val url = server.url("/").toString()
        SegmentifyManager.configModel = ConfigModel()
        SegmentifyManager.setPushConfig(url)
        SegmentifyManager.config(RuntimeEnvironment.getApplication(), "key-1", url, "shop.example.test")
    }

    @After
    fun stop() {
        SegmentifyManager.configModel = configModel
        server.shutdown()
    }

    private fun next(): RecordedRequest = server.takeRequest(5, TimeUnit.SECONDS)!!

    private fun assertApiKeyOnce(request: RecordedRequest) {
        assertEquals(listOf("key-1"), request.requestUrl!!.queryParameterValues("apiKey"))
        assertCommonHeaders(request)
    }

    private fun assertCommonHeaders(request: RecordedRequest) {
        assertNull(request.getHeader("Authorization"))
        assertEquals("shop.example.test", request.getHeader("Origin"))
        assertEquals("application/json", request.getHeader("Accept"))
        assertEquals(true, request.getHeader("Content-Type")?.startsWith("application/json"))
    }

    @Test
    fun onlyTheKeyRequestGoesOutWithoutTheApiKey() {
        val key = next()
        assertEquals("/get/key", key.requestUrl!!.encodedPath)
        assertEquals("2", key.requestUrl!!.queryParameter("count"))
        assertEquals(emptyList<String?>(), key.requestUrl!!.queryParameterValues("apiKey"))
        assertCommonHeaders(key)

        server.enqueue(MockResponse().setBody("{}"))
        ConnectionManager.getEventFactory().post(JsonObject(), "key-1").execute()
        val event = next()
        assertEquals("/add/events/v1.json", event.requestUrl!!.encodedPath)
        assertApiKeyOnce(event)

        server.enqueue(MockResponse().setBody("ok"))
        ConnectionManager.getPushFactory().postSubscription(JsonObject(), "key-1").execute()
        assertApiKeyOnce(next())

        server.enqueue(MockResponse().setBody("ok"))
        ConnectionManager.getPushFactory().postInteraction(JsonObject(), "key-1").execute()
        assertApiKeyOnce(next())
    }
}
