package com.segmentify.segmentifyandroidsdk

import android.os.Looper
import com.segmentify.segmentifyandroidsdk.model.CustomEventModel
import com.segmentify.segmentifyandroidsdk.model.NotificationModel
import com.segmentify.segmentifyandroidsdk.model.NotificationType
import com.segmentify.segmentifyandroidsdk.model.PageModel
import com.segmentify.segmentifyandroidsdk.model.RecommendationModel
import com.segmentify.segmentifyandroidsdk.network.ConnectionManager
import com.segmentify.segmentifyandroidsdk.utils.SegmentifyCallback
import com.segmentify.segmentifyandroidsdk.utils.SegmentifyException
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList

/**
 * CON-6548: the SDK authenticates with the apiKey only. Requests go through the
 * real EventFactory / PushFactory / UserSessionFactory and ConnectionManager's
 * client: events and push calls carry `?apiKey=` once, /get/key carries none,
 * the subDomain is sent as Origin and there is no Authorization header.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ApiKeyAuthenticationTest {

    companion object {
        private const val API_KEY = "test-api-key"
        private const val SUB_DOMAIN = "segmentify-sdk.test"

        private val server = MockWebServer()
        private val requests = CopyOnWriteArrayList<RecordedRequest>()

        @BeforeClass
        @JvmStatic
        fun startServer() {
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    requests.add(request)
                    val path = request.path ?: ""
                    if (path.startsWith("/get/key")) {
                        val keys = if (path.contains("count=2")) "[\"user-1\",\"session-1\"]" else "[\"session-1\"]"
                        return MockResponse().setBody(keys)
                    }
                    if (path.startsWith("/native/")) {
                        return MockResponse().setBody("ok")
                    }
                    return MockResponse().setBody("{\"statusCode\":\"SUCCESS\",\"responses\":[[]]}")
                }
            }
            server.start()
        }

        @AfterClass
        @JvmStatic
        fun stopServer() {
            server.shutdown()
        }
    }

    private val dataCenterUrl get() = server.url("/").toString().removeSuffix("/")

    @Before
    fun configure() {
        SegmentifyManager.clientPreferences = null
        SegmentifyManager.config(RuntimeEnvironment.getApplication(), API_KEY, dataCenterUrl, SUB_DOMAIN)
        SegmentifyManager.setPushConfig(dataCenterUrl)
        requests.clear()
    }

    @After
    fun restoreApiKey() {
        SegmentifyManager.configModel.apiKey = API_KEY
    }

    private fun await(what: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 15_000
        while (!condition() && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        assertTrue("timed out waiting for $what", condition())
    }

    private fun settle() {
        val until = System.currentTimeMillis() + 500
        while (System.currentTimeMillis() < until) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
    }

    private fun only(pathPrefix: String): RecordedRequest {
        val matching = requests.filter { (it.path ?: "").startsWith(pathPrefix) }
        assertEquals("requests to $pathPrefix: ${requests.map { it.path }}", 1, matching.size)
        return matching[0]
    }

    private fun assertApiKeyAuthentication(recorded: RecordedRequest) {
        val url = recorded.requestUrl!!
        assertEquals("apiKey parameters in ${recorded.path}", listOf(API_KEY), url.queryParameterValues("apiKey"))
        assertEquals(SUB_DOMAIN, recorded.getHeader("Origin"))
        assertNull("Authorization header on ${recorded.path}", recorded.getHeader("Authorization"))
    }

    private fun page(): PageModel {
        val page = PageModel()
        page.category = "Home Page"
        page.userId = "host-user"
        page.sessionId = "host-session"
        return page
    }

    private fun notification(type: NotificationType): NotificationModel {
        val notification = NotificationModel()
        notification.type = type
        notification.deviceToken = "device-token"
        return notification
    }

    @Test
    fun eventFactoryCallsCarryTheApiKeyOnce() {
        ConnectionManager.getEventFactory().sendPageView(page(), API_KEY).execute()
        val custom = CustomEventModel()
        custom.type = "test"
        ConnectionManager.getEventFactory().sendCustomEvent(custom, API_KEY).execute()

        val events = requests.filter { (it.path ?: "").startsWith("/add/events/v1.json") }
        assertEquals("event requests: ${requests.map { it.path }}", 2, events.size)
        events.forEach { assertApiKeyAuthentication(it) }
    }

    @Test
    fun pageViewThroughTheSdkCarriesTheConfiguredApiKeyOnce() {
        var loaded = 0
        SegmentifyManager.sendPageView(page(), object : SegmentifyCallback<ArrayList<RecommendationModel>> {
            override fun onDataLoaded(data: ArrayList<RecommendationModel>) {
                loaded++
            }
        })

        await("the page view") { loaded == 1 }
        assertApiKeyAuthentication(only("/add/events/v1.json"))
    }

    @Test
    fun bothPushCallsCarryTheApiKeyOnce() {
        ConnectionManager.getPushFactory().sendNotification(notification(NotificationType.PERMISSION_INFO), API_KEY).execute()
        ConnectionManager.getPushFactory().sendNotificationInteraction(notification(NotificationType.VIEW), API_KEY).execute()

        assertApiKeyAuthentication(only("/native/subscription/push"))
        assertApiKeyAuthentication(only("/native/interaction/notification"))
    }

    @Test
    fun keyRequestCarriesNoApiKey() {
        ConnectionManager.getUserSessionFactory().getUserIdAndSession(2).execute()

        // config() may have asked for ids too; every key request must be without the apiKey.
        val keyRequests = requests.filter { (it.path ?: "").startsWith("/get/key") }
        assertTrue("no key request: ${requests.map { it.path }}", keyRequests.any { it.requestUrl!!.queryParameter("count") == "2" })
        keyRequests.forEach { recorded ->
            assertNull("apiKey on ${recorded.path}", recorded.requestUrl!!.queryParameter("apiKey"))
            assertEquals(SUB_DOMAIN, recorded.getHeader("Origin"))
            assertNull(recorded.getHeader("Authorization"))
        }
    }

    @Test
    fun eventWithoutAnApiKeyIsReportedAndNotSent() {
        SegmentifyManager.configModel.apiKey = null
        val errors = CopyOnWriteArrayList<SegmentifyException>()

        SegmentifyManager.sendPageView(page(), object : SegmentifyCallback<ArrayList<RecommendationModel>> {
            override fun onDataLoaded(data: ArrayList<RecommendationModel>) {}

            override fun onError(error: SegmentifyException) {
                errors.add(error)
            }
        })

        await("the error callback") { errors.size == 1 }
        settle()
        assertEquals(ConnectionManager.NOT_CONFIGURED, errors[0].message)
        assertTrue("sent without an apiKey: ${requests.map { it.path }}", requests.none { (it.path ?: "").startsWith("/add/events") })
    }
}
