package com.segmentify.segmentifyandroidsdk

import com.segmentify.segmentifyandroidsdk.model.ConfigModel
import com.segmentify.segmentifyandroidsdk.model.NotificationModel
import com.segmentify.segmentifyandroidsdk.model.NotificationType
import com.segmentify.segmentifyandroidsdk.model.PageModel
import com.segmentify.segmentifyandroidsdk.model.RecommendationModel
import com.segmentify.segmentifyandroidsdk.network.ConnectionManager
import com.segmentify.segmentifyandroidsdk.utils.PushResultCallback
import com.segmentify.segmentifyandroidsdk.utils.SegmentifyCallback
import com.segmentify.segmentifyandroidsdk.utils.SegmentifyException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/**
 * CON-6548 review: before config() a request is not sent and the app's callback
 * hears NOT_CONFIGURED, for events as for the push subscription.
 */
class NotConfiguredTest {
    private val configModel = SegmentifyManager.configModel
    private val clientPreferences = SegmentifyManager.clientPreferences

    @Before
    fun forgetConfig() {
        SegmentifyManager.configModel = ConfigModel()
        SegmentifyManager.clientPreferences = null
    }

    @After
    fun reset() {
        SegmentifyManager.configModel = configModel
        SegmentifyManager.clientPreferences = clientPreferences
    }

    private fun page() = PageModel().apply { category = "Home Page"; userId = "user-1"; sessionId = "session-1" }

    /** A callback written against the earlier unifonic builds: it hears the reason as text. */
    @Test
    fun aCallbackWithTheTextOnErrorHearsTheReason() {
        val errors = mutableListOf<String>()

        SegmentifyManager.sendPageView(page(), object : SegmentifyCallback<ArrayList<RecommendationModel>> {
            override fun onDataLoaded(data: ArrayList<RecommendationModel>) = throw AssertionError("not sent")
            override fun onError(message: String) { errors.add(message) }
        })

        assertEquals(listOf(ConnectionManager.NOT_CONFIGURED), errors)
    }

    @Test
    fun aCallbackWithTheExceptionOnErrorHearsTheSameReasonOnce() {
        val errors = mutableListOf<String?>()

        SegmentifyManager.sendPageView(page(), object : SegmentifyCallback<ArrayList<RecommendationModel>> {
            override fun onDataLoaded(data: ArrayList<RecommendationModel>) = throw AssertionError("not sent")
            override fun onError(error: SegmentifyException) { errors.add(error.message) }
        })

        assertEquals(listOf(ConnectionManager.NOT_CONFIGURED), errors)
    }

    @Test
    fun aCallbackWithoutOnErrorStillWorks() {
        SegmentifyManager.sendPageView(page(), object : SegmentifyCallback<ArrayList<RecommendationModel>> {
            override fun onDataLoaded(data: ArrayList<RecommendationModel>) = throw AssertionError("not sent")
        })
    }

    @Test
    fun aPushSubscriptionReportsItToItsCallback() {
        val errors = mutableListOf<String>()
        val subscription = NotificationModel().apply { type = NotificationType.PERMISSION_INFO; deviceToken = "token-1" }

        SegmentifyManager.sendNotification(subscription, object : PushResultCallback {
            override fun onSuccess() = throw AssertionError("not sent")
            override fun onError(message: String) { errors.add(message) }
        })

        assertEquals(listOf(ConnectionManager.NOT_CONFIGURED), errors)
    }
}
