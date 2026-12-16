package com.segmentify.segmentifyandroidsdk.controller

import com.google.gson.Gson
import com.segmentify.segmentifyandroidsdk.SegmentifyManager
import com.segmentify.segmentifyandroidsdk.model.NotificationModel
import com.segmentify.segmentifyandroidsdk.network.ConnectionManager
import com.segmentify.segmentifyandroidsdk.network.apiKeyOrLog
import com.segmentify.segmentifyandroidsdk.network.NetworkCallback
import com.segmentify.segmentifyandroidsdk.utils.ClientPreferences
import com.segmentify.segmentifyandroidsdk.utils.PushResultCallback
import com.segmentify.segmentifyandroidsdk.utils.SegmentifyLogger
import okhttp3.ResponseBody
import java.lang.Exception


internal object PushController {

    var clientPreferences: ClientPreferences? = null

    fun sendNotification(notificationModel: NotificationModel, callback: PushResultCallback? = null) {
        val apiKey = apiKeyOrLog() ?: run {
            callback?.onError(ConnectionManager.NOT_CONFIGURED)
            return
        }

        try {
            if (SegmentifyManager.clientPreferences?.isLogVisible() == true) {
                SegmentifyLogger.printSuccessLog("Notification Payload : " + Gson().toJson(notificationModel))
            }

            ConnectionManager.getPushFactory().sendNotification(notificationModel, apiKey)
                    .enqueue(object : NetworkCallback<ResponseBody>() {
                        override fun onSuccess(response: ResponseBody) {
                            if (SegmentifyManager.clientPreferences?.isLogVisible() == true) {
                                SegmentifyLogger.printSuccessLog("Notification sent successfully")
                            }
                            response.close()
                            callback?.onSuccess()
                        }

                        override fun onError(message: String) {
                            SegmentifyLogger.printErrorLog("Notification failed: $message")
                            callback?.onError(message)
                        }
                    })
        } catch (e: Exception) {
            SegmentifyLogger.printErrorLog("Error occurred when sending notification model, error: $e")
            callback?.onError("Notification not sent: $e")
        }
    }

    fun sendNotificationInteraction(notificationModel: NotificationModel) {
        val apiKey = apiKeyOrLog() ?: return

        try {
            if (SegmentifyManager.clientPreferences?.isLogVisible() == true) {
                SegmentifyLogger.printSuccessLog("Notification Interaction Payload : " + Gson().toJson(notificationModel))
            }

            ConnectionManager.getPushFactory().sendNotificationInteraction(notificationModel, apiKey)
                    .enqueue(object : NetworkCallback<ResponseBody>() {
                        override fun onSuccess(response: ResponseBody) {
                            if (SegmentifyManager.clientPreferences?.isLogVisible() == true) {
                                SegmentifyLogger.printSuccessLog("Notification interaction sent successfully")
                            }
                            response.close()
                        }
                    })
        } catch (e: Exception) {
            SegmentifyLogger.printErrorLog("Error occurred when sending notification interaction model, error: $e")
        }
    }
}
