package com.segmentify.segmentifyandroidsdk.controller

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.segmentify.segmentifyandroidsdk.SegmentifyManager
import com.segmentify.segmentifyandroidsdk.model.NotificationModel
import com.segmentify.segmentifyandroidsdk.model.NotificationType
import com.segmentify.segmentifyandroidsdk.network.ConnectionManager
import com.segmentify.segmentifyandroidsdk.network.Factories.PushFactory
import com.segmentify.segmentifyandroidsdk.network.NetworkCallback
import com.segmentify.segmentifyandroidsdk.utils.PushInteraction
import com.segmentify.segmentifyandroidsdk.utils.PushResultCallback
import com.segmentify.segmentifyandroidsdk.utils.SegmentifyException
import com.segmentify.segmentifyandroidsdk.utils.SegmentifyLogger
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.Response
import java.io.IOException


internal object PushController {

    private val gson = Gson()

    private const val SDK_VERSION = "sdkVersion"
    private const val SUPPORTS_ACTIONS = "supportsActions"
    private const val PARAMS = "params"

    /**
     * The notification as the app's model holds it now. A push request that
     * fails is sent again seconds later; sending this copy means the retry is
     * the same request whatever the app does with its model in between.
     *
     * A blank reference id is left out, so that the reports do not get it.
     */
    private fun snapshot(notificationModel: NotificationModel): JsonObject {
        val notification = gson.toJsonTree(notificationModel).asJsonObject
        PushInteraction.REFERENCE_ID_KEYS.forEach { key ->
            if (notification.get(key)?.asString.isNullOrBlank()) {
                notification.remove(key)
            }
        }
        return notification
    }

    /** [callback], when the app gave one, hears how the request ended. */
    fun sendNotification(notificationModel: NotificationModel, callback: PushResultCallback? = null) {
        val notification = snapshot(notificationModel)
        // The SDK version goes only on a registration (SFY-24751), and on what is
        // sent: the app's model is not written to (SFY-28805).
        val sdkVersion = PushInteraction.registrationSdkVersion(notificationModel.type)
        if (sdkVersion == null) {
            notification.remove(SDK_VERSION)
        } else {
            notification.addProperty(SDK_VERSION, sdkVersion)
        }
        // Whether the app shows push buttons (SFY-24754): only on a registration,
        // and only once the app has said so; the backend stores a missing value as false.
        val supportsActions = PushInteraction.registrationSupportsActions(notificationModel.type)
        if (supportsActions == null) {
            notification.remove(SUPPORTS_ACTIONS)
        } else {
            notification.addProperty(SUPPORTS_ACTIONS, supportsActions)
        }
        send("notification model", notification, callback) { push, apiKey -> push.postSubscription(notification, apiKey) }
    }

    /** [actionId]: the tapped button of a CLICK, sent as `params.actionId` (SFY-24754). */
    fun sendNotificationInteraction(notificationModel: NotificationModel, actionId: String? = null) {
        val notification = snapshot(notificationModel)
        if (actionId != null && notificationModel.type == NotificationType.CLICK) {
            val params = JsonObject()
            params.addProperty(PushInteraction.ACTION_ID_PARAM, actionId)
            notification.add(PARAMS, params)
        }
        send("notification interaction model", notification) { push, apiKey -> push.postInteraction(notification, apiKey) }
    }

    /**
     * A call that cannot be made is logged, handed to [callback] and dropped.
     * It can come from a messaging service the system started before the app
     * configured the SDK.
     */
    private fun send(
        what: String,
        notification: JsonObject,
        callback: PushResultCallback? = null,
        call: (PushFactory, String) -> Call<ResponseBody>
    ) {
        val apiKey = SegmentifyManager.configModel.apiKey
        if (SegmentifyManager.clientPreferences == null || apiKey.isNullOrBlank()) {
            SegmentifyLogger.printErrorLog("Could not send $what: " + ConnectionManager.NOT_CONFIGURED)
            callback?.onError(ConnectionManager.NOT_CONFIGURED)
            return
        }
        SegmentifyLogger.printWhenLogVisible { "Sending $what: $notification" }
        try {
            call(ConnectionManager.getPushFactory(), apiKey).enqueue(PushAnswer(what, callback))
        } catch (e: Exception) {
            SegmentifyLogger.printErrorLog("Error occurred when sending $what, error: $e")
            callback?.onError("Notification not sent: " + e.message)
        }
    }

    /** Hands the end of a push request to the app's callback, with the server's own reason when it refused. */
    private class PushAnswer(private val what: String, private val callback: PushResultCallback?) : NetworkCallback<ResponseBody>() {

        /** What the server said with its last error answer; a later attempt replaces it. */
        private var reason: String? = null

        override fun onResponse(call: Call<ResponseBody>?, response: Response<ResponseBody>?) {
            reason = try {
                response?.errorBody()?.string()?.takeIf { it.isNotBlank() }
            } catch (e: IOException) {
                null
            }
            super.onResponse(call, response)
        }

        override fun onFailure(call: Call<ResponseBody>, t: Throwable) {
            reason = null
            super.onFailure(call, t)
        }

        override fun onSuccess(response: ResponseBody) {
            response.close()
            accepted()
        }

        /** The server took the request; it has nothing more to say. */
        override fun onEmptySuccess(error: SegmentifyException) = accepted()

        override fun onGiveUp(error: SegmentifyException) {
            callback?.onError(error.message + (reason?.let { ": $it" } ?: ""))
        }

        private fun accepted() {
            SegmentifyLogger.printWhenLogVisible { "Sent $what" }
            callback?.onSuccess()
        }
    }
}
