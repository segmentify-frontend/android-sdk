package com.segmentify.segmentifyandroidsdk

import android.os.Looper
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.segmentify.segmentifyandroidsdk.controller.EventSnapshot
import com.segmentify.segmentifyandroidsdk.model.ConfigModel
import com.segmentify.segmentifyandroidsdk.model.NotificationModel
import com.segmentify.segmentifyandroidsdk.model.NotificationType
import com.segmentify.segmentifyandroidsdk.model.PageModel
import com.segmentify.segmentifyandroidsdk.model.RecommendationModel
import com.segmentify.segmentifyandroidsdk.model.SegmentifyPushPayload
import com.segmentify.segmentifyandroidsdk.network.NetworkCallback
import com.segmentify.segmentifyandroidsdk.utils.PushResultCallback
import com.segmentify.segmentifyandroidsdk.utils.SegmentifyCallback
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * What the unifonic branch adds to the SDK, checked on the requests the server
 * receives: the app's own user id, the reference ids of a push, and the result
 * of a push subscription.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UnifonicFeaturesTest {
    @get:Rule
    val isolation = SdkIsolation()

    private val server = MockWebServer()
    private val events = CopyOnWriteArrayList<JsonObject>()
    private val pushes = CopyOnWriteArrayList<JsonObject>()
    private val pushAnswers = CopyOnWriteArrayList<MockResponse>()
    private val retryDelays = NetworkCallback.retryDelaysMillis
    private val configModel = SegmentifyManager.configModel

    /** Holds the key request's answer back until the test lets it go. */
    private var keyAnswer = CountDownLatch(0)

    @Before
    fun start() {
        NetworkCallback.retryDelaysMillis = retryDelays.map { 1L }
        SegmentifyManager.configModel = ConfigModel()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path ?: ""
                if (path.startsWith("/get/key")) {
                    keyAnswer.await(5, TimeUnit.SECONDS)
                    return MockResponse().setBody(if (path.contains("count=2")) "[\"server-user\",\"session-1\"]" else "[\"session-1\"]")
                }
                val body = JsonParser.parseString(request.body.readUtf8()).asJsonObject
                if (path.startsWith("/add/events")) {
                    events.add(body)
                    return MockResponse().setBody("{\"statusCode\":\"SUCCESS\",\"responses\":[[]]}")
                }
                pushes.add(body)
                return if (pushAnswers.isEmpty()) MockResponse().setBody("ok") else pushAnswers.removeAt(0)
            }
        }
        server.start()
    }

    @After
    fun stop() {
        keyAnswer.countDown()
        NetworkCallback.retryDelaysMillis = retryDelays
        SegmentifyManager.clientPreferences?.clearIdentity()
        SegmentifyManager.configModel = configModel
        server.shutdown()
    }

    private fun configure() {
        val url = server.url("/").toString()
        SegmentifyManager.setPushConfig(url)
        SegmentifyManager.config(RuntimeEnvironment.getApplication(), "key-1", url, "shop.example.test")
    }

    private fun await(what: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (!condition() && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertTrue("timed out waiting for $what; events: $events pushes: $pushes", condition())
    }

    private val ignored = object : SegmentifyCallback<ArrayList<RecommendationModel>> {
        override fun onDataLoaded(data: ArrayList<RecommendationModel>) {}
    }

    private fun page(name: String) = PageModel().apply { category = name }

    private fun sentPage(page: PageModel): JsonObject {
        SegmentifyManager.sendPageView(page, ignored)
        await(page.category!!) { events.any { it.text("category") == page.category } }
        return events.last { it.text("category") == page.category }
    }

    private fun JsonObject.text(key: String): String? = get(key)?.takeIf { it.isJsonPrimitive }?.asString

    // The app's own user id

    @Test
    fun theAppsUserIdSurvivesAKeyRequestThatWasOnItsWay() {
        keyAnswer = CountDownLatch(1)
        configure()
        SegmentifyManager.sendPageView(page("Waiting"), ignored)

        SegmentifyManager.setUserId("app-user")
        keyAnswer.countDown()

        await("the waiting event") { events.isNotEmpty() }
        assertEquals("app-user", events.single().text("userId"))
        assertEquals("session-1", events.single().text("sessionId"))
        assertEquals("app-user", SegmentifyManager.clientPreferences?.getUserId())
    }

    @Test
    fun aModelCreatedBeforeSetUserIdIsSentForTheNewUserAndStaysUnchanged() {
        configure()
        assertEquals("server-user", sentPage(page("First")).text("userId"))
        val model = page("Second")
        val before = Gson().toJson(model)

        SegmentifyManager.setUserId("app-user")

        assertEquals("app-user", sentPage(model).text("userId"))
        assertEquals("the app's model was changed", before, Gson().toJson(model))
    }

    /** An event that waits or is retried belongs to the user it was sent for. */
    @Test
    fun anEventKeepsTheUserItWasSentForWhenTheUserChangesAfterwards() {
        configure()
        sentPage(page("First"))

        val event = EventSnapshot.of(page("Second"), PageModel::class.java)
        SegmentifyManager.setUserId("app-user")

        assertEquals("server-user", event.userId)
        assertEquals("app-user", EventSnapshot.of(page("Third"), PageModel::class.java).userId)
    }

    @Test
    fun anIdTheAppSetOnTheModelIsKept() {
        configure()
        SegmentifyManager.setUserId("app-user")

        assertEquals("model-user", sentPage(page("Own Id").apply { userId = "model-user" }).text("userId"))
    }

    // The reference ids of a push

    private val payload = SegmentifyPushPayload.from(
        mapOf(
            "instanceId" to "psh_1", "correlationId" to "corr-1", "mccCampaignId" to "mcc-1",
            "notificationId" to "notif-1", "subscriptionId" to "sub-1", "userId" to "push-user"
        )
    )

    private fun assertReferenceIds(body: JsonObject) {
        assertEquals("corr-1", body.text("correlationId"))
        assertEquals("mcc-1", body.text("mccCampaignId"))
        assertEquals("notif-1", body.text("notificationId"))
        assertEquals("sub-1", body.text("subscriptionId"))
        assertEquals("push-user", body.text("userId"))
    }

    @Test
    fun aReceivedAndATappedPushReportItsReferenceIds() {
        configure()

        SegmentifyManager.handlePushReceived(payload)
        await("the view") { pushes.size == 1 }
        SegmentifyManager.handlePushClicked(payload)
        await("the click") { pushes.size == 2 && events.isNotEmpty() }

        assertEquals("VIEW", pushes[0].text("type"))
        assertReferenceIds(pushes[0])
        assertEquals("CLICK", pushes[1].text("type"))
        assertReferenceIds(pushes[1])
        assertEquals("push", events.single().text("type"))
        assertEquals("corr-1", events.single().text("correlationId"))
    }

    /** master's button taps and unifonic's reference ids belong in the same request. */
    @Test
    fun aTappedButtonReportsItsActionIdAndTheReferenceIds() {
        configure()

        SegmentifyManager.handlePushClicked(payload, "action1")

        await("the click") { pushes.size == 1 }
        assertEquals("action1", pushes.single().getAsJsonObject("params").text("actionId"))
        assertReferenceIds(pushes.single())
    }

    @Test
    fun blankReferenceIdsAreLeftOutAndTheAppsModelStaysUnchanged() {
        configure()
        val model = NotificationModel().apply {
            type = NotificationType.CLICK
            instanceId = "psh_1"
            correlationId = " "
            notificationId = ""
            subscriptionId = "sub-1"
        }

        SegmentifyManager.sendNotificationInteraction(model)

        await("the click") { pushes.size == 1 && events.isNotEmpty() }
        assertFalse(pushes.single().has("correlationId"))
        assertFalse(pushes.single().has("notificationId"))
        assertFalse(events.single().has("correlationId"))
        assertEquals("sub-1", pushes.single().text("subscriptionId"))
        assertEquals(" ", model.correlationId)
    }

    @Test
    fun theInteractionCallsSendTheirCorrelationId() {
        configure()

        SegmentifyManager.sendImpression("i-1", "static", "corr-impression")
        SegmentifyManager.sendWidgetView("i-1", "static", "corr-widget")
        SegmentifyManager.sendClickView("i-1", "p-1", "corr-click")
        SegmentifyManager.sendSearchClickView("i-1", "p-1", "corr-search")
        SegmentifyManager.sendClickView("i-2", "p-1")

        await("five interactions") { events.size == 5 }
        val byType = events.filter { it.text("instanceId") == "i-1" }.associate { it.text("type") to it.text("correlationId") }
        assertEquals(
            mapOf("impression" to "corr-impression", "widget-view" to "corr-widget", "click" to "corr-click", "search" to "corr-search"),
            byType
        )
        assertNull(events.single { it.text("instanceId") == "i-2" }.text("correlationId"))
    }

    // The result of a push subscription

    private class Results : PushResultCallback {
        val all = CopyOnWriteArrayList<String>()
        override fun onSuccess() { all.add("ok") }
        override fun onError(message: String) { all.add(message) }
    }

    private fun subscribe(token: String? = "token-1"): Results {
        val results = Results()
        val model = NotificationModel().apply { type = NotificationType.PERMISSION_INFO; deviceToken = token }
        SegmentifyManager.sendNotification(model, results)
        return results
    }

    @Test
    fun anAcceptedSubscriptionIsReportedOnce() {
        configure()

        val results = subscribe()

        await("the result") { results.all.isNotEmpty() }
        assertEquals(listOf("ok"), results.all)
        assertEquals("token-1", pushes.single().text("deviceToken"))
        assertEquals(BuildConfig.SDK_VERSION, pushes.single().text("sdkVersion"))
    }

    @Test
    fun aSubscriptionThatWorksOnARetryIsASuccess() {
        configure()
        pushAnswers.add(MockResponse().setResponseCode(503).setBody("busy"))

        val results = subscribe()

        await("the result") { results.all.isNotEmpty() }
        assertEquals(listOf("ok"), results.all)
        assertEquals(2, pushes.size)
    }

    @Test
    fun aRefusedSubscriptionReportsTheServersReason() {
        configure()
        pushAnswers.add(MockResponse().setResponseCode(400).setBody("unknown device"))

        val results = subscribe()

        await("the result") { results.all.isNotEmpty() }
        assertEquals(1, results.all.size)
        assertTrue(results.all.single(), results.all.single().contains("400") && results.all.single().contains("unknown device"))
    }

    @Test
    fun aSubscriptionWithoutATokenIsReportedAndNotSent() {
        configure()

        val results = subscribe(token = "")

        assertEquals(1, results.all.size)
        assertTrue(results.all.single(), results.all.single().contains("deviceToken"))
        assertTrue(pushes.isEmpty())
    }
}
