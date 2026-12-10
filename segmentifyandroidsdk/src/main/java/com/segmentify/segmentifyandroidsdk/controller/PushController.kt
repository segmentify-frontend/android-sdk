package com.segmentify.segmentifyandroidsdk.controller

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.segmentify.segmentifyandroidsdk.SegmentifyManager
import com.segmentify.segmentifyandroidsdk.model.NotificationModel
import com.segmentify.segmentifyandroidsdk.network.ConnectionManager
import com.segmentify.segmentifyandroidsdk.network.Factories.PushFactory
import com.segmentify.segmentifyandroidsdk.network.NetworkCallback
import com.segmentify.segmentifyandroidsdk.utils.PushResultCallback
import com.segmentify.segmentifyandroidsdk.utils.SegmentifyException
import com.segmentify.segmentifyandroidsdk.utils.SegmentifyLogger
import okhttp3.ResponseBody
import retrofit2.Call


internal object PushController {

    private val gson = Gson()

    /**
     * The notification as the app's model holds it now. A push request that
     * fails is sent again seconds later; sending this copy means the retry is
     * the same request whatever the app does with its model in between.
     */
    private fun snapshot(notificationModel: NotificationModel): JsonObject =
        gson.toJsonTree(notificationModel).asJsonObject

    fun sendNotification(notificationModel: NotificationModel, callback: PushResultCallback? = null) {
        val notification = snapshot(notificationModel)
        send("notification model", "Notification", "Notification Payload", notification, callback) { push, apiKey ->
            push.postSubscription(notification, apiKey)
        }
    }

    fun sendNotificationInteraction(notificationModel: NotificationModel) {
        val notification = snapshot(notificationModel)
        send("notification interaction model", "Notification interaction", "Notification Interaction Payload", notification, null) { push, apiKey ->
            push.postInteraction(notification, apiKey)
        }
    }

    /**
     * A call that cannot be made is logged, reported to [callback] if there is
     * one, and dropped. Push calls can come from a messaging service the system
     * started before the app configured the SDK.
     */
    private fun send(
        what: String,
        label: String,
        payloadLabel: String,
        notification: JsonObject,
        callback: PushResultCallback?,
        call: (PushFactory, String) -> Call<ResponseBody>
    ) {
        val apiKey = SegmentifyManager.configModel.apiKey
        if (SegmentifyManager.clientPreferences == null || apiKey.isNullOrBlank()) {
            SegmentifyLogger.printErrorLog("Could not send $what: " + ConnectionManager.NOT_CONFIGURED)
            callback?.onError("$label not sent: " + ConnectionManager.NOT_CONFIGURED)
            return
        }
        try {
            if (SegmentifyManager.clientPreferences?.isLogVisible() == true) {
                SegmentifyLogger.printSuccessLog("$payloadLabel : $notification")
            }

            call(ConnectionManager.getPushFactory(), apiKey).enqueue(object : NetworkCallback<ResponseBody>() {
                override fun onSuccess(response: ResponseBody) {
                    if (SegmentifyManager.clientPreferences?.isLogVisible() == true) {
                        SegmentifyLogger.printSuccessLog("$label sent successfully")
                    }
                    response.close()
                    callback?.onSuccess()
                }

                override fun onGiveUp(error: SegmentifyException) {
                    val message = error.message ?: "Request failed"
                    SegmentifyLogger.printErrorLog("$label failed: $message")
                    callback?.onError(message)
                }
            })
        } catch (e: Exception) {
            SegmentifyLogger.printErrorLog("Error occurred when sending $what, error: $e")
            callback?.onError("$label not sent: $e")
        }
    }
}
