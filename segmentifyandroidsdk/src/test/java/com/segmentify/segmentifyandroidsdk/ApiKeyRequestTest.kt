package com.segmentify.segmentifyandroidsdk

import com.segmentify.segmentifyandroidsdk.model.NotificationModel
import com.segmentify.segmentifyandroidsdk.model.PageModel
import com.segmentify.segmentifyandroidsdk.network.Factories.EventFactory
import com.segmentify.segmentifyandroidsdk.network.Factories.PushFactory
import com.segmentify.segmentifyandroidsdk.network.Factories.UserSessionFactory
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * CON-6548: the SDK authenticates with the apiKey only, as on master. Events and
 * both push calls carry `?apiKey=` exactly once; /get/key carries none; no
 * request has an Authorization header.
 */
class ApiKeyRequestTest {

    private val server = MockWebServer()
    private lateinit var retrofit: Retrofit

    @Before
    fun start() {
        server.start()
        retrofit = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    @After
    fun stop() {
        server.shutdown()
    }

    private fun recorded(body: String): RecordedRequest {
        server.enqueue(MockResponse().setBody(body))
        return server.takeRequest()
    }

    private fun assertApiKeyOnce(request: RecordedRequest) {
        val url = request.requestUrl
        assertEquals(listOf("key-1"), url.queryParameterValues("apiKey"))
        assertNull(request.getHeader("Authorization"))
    }

    @Test
    fun eventCarriesTheApiKeyOnce() {
        server.enqueue(MockResponse().setBody("{}"))
        retrofit.create(EventFactory::class.java).sendPageView(PageModel(), "key-1").execute()
        val request = server.takeRequest()

        assertEquals("/add/events/v1.json", request.requestUrl.encodedPath())
        assertApiKeyOnce(request)
    }

    @Test
    fun pushSubscriptionAndInteractionCarryTheApiKeyOnce() {
        val push = retrofit.create(PushFactory::class.java)

        server.enqueue(MockResponse().setBody("ok"))
        push.sendNotification(NotificationModel(), "key-1").execute()
        assertApiKeyOnce(server.takeRequest())

        server.enqueue(MockResponse().setBody("ok"))
        push.sendNotificationInteraction(NotificationModel(), "key-1").execute()
        assertApiKeyOnce(server.takeRequest())
    }

    @Test
    fun keyRequestHasNoApiKey() {
        server.enqueue(MockResponse().setBody("[\"user-1\",\"session-1\"]"))
        retrofit.create(UserSessionFactory::class.java).getUserIdAndSession(2).execute()
        val request = server.takeRequest()

        assertEquals("2", request.requestUrl.queryParameter("count"))
        assertEquals(emptyList<String>(), request.requestUrl.queryParameterValues("apiKey"))
        assertNull(request.getHeader("Authorization"))
    }
}
