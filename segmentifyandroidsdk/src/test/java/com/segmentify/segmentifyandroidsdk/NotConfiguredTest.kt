package com.segmentify.segmentifyandroidsdk

import com.segmentify.segmentifyandroidsdk.controller.EventController
import com.segmentify.segmentifyandroidsdk.controller.PushController
import com.segmentify.segmentifyandroidsdk.model.ConfigModel
import com.segmentify.segmentifyandroidsdk.model.NotificationModel
import com.segmentify.segmentifyandroidsdk.model.PageModel
import com.segmentify.segmentifyandroidsdk.model.RecommendationModel
import com.segmentify.segmentifyandroidsdk.network.ConnectionManager
import com.segmentify.segmentifyandroidsdk.utils.PushResultCallback
import com.segmentify.segmentifyandroidsdk.utils.SegmentifyCallback
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * CON-6548 review: without an apiKey a request is not sent and the host's callback
 * gets onError(NOT_CONFIGURED), for events as for the push subscription. The key is
 * checked before ConnectionManager is touched, so this runs without config().
 */
class NotConfiguredTest {

    @After
    fun reset() {
        SegmentifyManager.configModel = ConfigModel()
    }

    @Test
    fun eventWithoutApiKeyReportsOnError() {
        val errors = mutableListOf<String>()
        val page = PageModel().apply { userId = "user-1"; sessionId = "session-1" }

        EventController.sendPageView(page, object : SegmentifyCallback<ArrayList<RecommendationModel>> {
            override fun onDataLoaded(data: ArrayList<RecommendationModel>) = throw AssertionError("not sent")
            override fun onError(message: String) { errors.add(message) }
        })

        assertEquals(listOf(ConnectionManager.NOT_CONFIGURED), errors)
    }

    @Test
    fun blankApiKeyCountsAsMissing() {
        SegmentifyManager.configModel.apiKey = "  "
        val errors = mutableListOf<String>()
        val page = PageModel().apply { userId = "user-1"; sessionId = "session-1" }

        EventController.sendPageView(page, object : SegmentifyCallback<ArrayList<RecommendationModel>> {
            override fun onDataLoaded(data: ArrayList<RecommendationModel>) = throw AssertionError("not sent")
            override fun onError(message: String) { errors.add(message) }
        })

        assertEquals(listOf(ConnectionManager.NOT_CONFIGURED), errors)
    }

    @Test
    fun existingCallbacksWithoutOnErrorStillCompile() {
        // A callback written before onError existed only overrides onDataLoaded.
        val page = PageModel().apply { userId = "user-1"; sessionId = "session-1" }
        EventController.sendPageView(page, object : SegmentifyCallback<ArrayList<RecommendationModel>> {
            override fun onDataLoaded(data: ArrayList<RecommendationModel>) = throw AssertionError("not sent")
        })
    }

    @Test
    fun pushSubscriptionWithoutApiKeyReportsOnError() {
        val errors = mutableListOf<String>()
        PushController.sendNotification(NotificationModel(), object : PushResultCallback {
            override fun onSuccess() = throw AssertionError("not sent")
            override fun onError(message: String) { errors.add(message) }
        })

        assertEquals(listOf(ConnectionManager.NOT_CONFIGURED), errors)
    }
}
