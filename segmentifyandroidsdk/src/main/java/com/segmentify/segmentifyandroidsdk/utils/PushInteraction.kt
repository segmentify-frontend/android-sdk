package com.segmentify.segmentifyandroidsdk.utils

import com.segmentify.segmentifyandroidsdk.BuildConfig
import com.segmentify.segmentifyandroidsdk.model.NotificationModel
import com.segmentify.segmentifyandroidsdk.model.NotificationType
import com.segmentify.segmentifyandroidsdk.model.SegmentifyPushPayload

object PushInteraction {

    /** The key of the tapped button's id in a CLICK's `params` (SFY-24754). */
    const val ACTION_ID_PARAM = "actionId"

    /**
     * What `supportsActions` the next registrations send: set by
     * `SegmentifyManager.enablePushActions`, not stored on the device.
     * `null` (never set) leaves the field out of the request.
     */
    @Volatile
    internal var pushActionsEnabled: Boolean? = null

    /** Key push-sender uses for the send request's correlationId in the push data. */
    const val CORRELATION_ID_KEY = "correlationId"

    /** Keys push-sender uses for the Unifonic reference ids in the push data. */
    const val USER_ID_KEY = "userId"
    const val MCC_CAMPAIGN_ID_KEY = "mccCampaignId"
    const val NOTIFICATION_ID_KEY = "notificationId"
    const val SUBSCRIPTION_ID_KEY = "subscriptionId"

    /** The ids a VIEW/CLICK reports only when the push had them. */
    internal val REFERENCE_ID_KEYS =
        listOf(CORRELATION_ID_KEY, MCC_CAMPAIGN_ID_KEY, NOTIFICATION_ID_KEY, SUBSCRIPTION_ID_KEY)

    /** Reads the correlationId from a Segmentify push's data map (RemoteMessage.getData()). */
    @JvmStatic
    fun correlationIdFrom(data: Map<String, String?>?): String? = normalizeCorrelationId(data?.get(CORRELATION_ID_KEY))

    /** push-sender sends "" when a push has no correlationId; treat blank as absent so it is not reported. */
    @JvmStatic
    fun normalizeCorrelationId(value: String?): String? = normalizeId(value)

    /** push-sender leaves out or blanks the reference ids it has no value for; blank is treated as absent. */
    @JvmStatic
    fun normalizeId(value: String?): String? = if (value.isNullOrBlank()) null else value

    /**
     * Copies the reference ids of the push (correlationId, mccCampaignId, notificationId, subscriptionId and the
     * userId the push was sent to) onto a VIEW/CLICK model, so the shown/clicked report rows can be tied to the
     * send request and the device. The userId stays the stored SDK user when the push has none.
     */
    @JvmStatic
    fun applyReferenceIds(model: NotificationModel, payload: SegmentifyPushPayload) {
        model.correlationId = normalizeId(payload.correlationId)
        model.mccCampaignId = normalizeId(payload.mccCampaignId)
        model.notificationId = normalizeId(payload.notificationId)
        model.subscriptionId = normalizeId(payload.subscriptionId)
        normalizeId(payload.userId)?.let { model.userId = it }
    }

    /**
     * Same as [applyReferenceIds] for a raw push data map (RemoteMessage.getData()). Parses the map with
     * [SegmentifyPushPayload.from], so the payload is the only place that knows the push data keys.
     */
    @JvmStatic
    fun applyReferenceIds(model: NotificationModel, data: Map<String, String?>?) {
        applyReferenceIds(model, SegmentifyPushPayload.from(data ?: emptyMap()))
    }

    /** Drops blank reference ids an app may have set by hand, so they are not reported. */
    @JvmStatic
    fun normalizeReferenceIds(model: NotificationModel) {
        model.correlationId = normalizeId(model.correlationId)
        model.mccCampaignId = normalizeId(model.mccCampaignId)
        model.notificationId = normalizeId(model.notificationId)
        model.subscriptionId = normalizeId(model.subscriptionId)
    }

    fun resolveInteractionId(instanceId: String, interactionId: String?): String {
        if (interactionId.isNullOrBlank()) return instanceId
        return interactionId
    }

    fun registrationSdkVersion(type: NotificationType?): String? {
        if (type != NotificationType.PERMISSION_INFO) return null
        return BuildConfig.SDK_VERSION
    }

    fun registrationSupportsActions(type: NotificationType?): Boolean? {
        if (type != NotificationType.PERMISSION_INFO) return null
        return pushActionsEnabled
    }

    /**
     * A tap on the push: on a button when [actionId] is a button id
     * (`SegmentifyPushPayload.ACTION_IDS`, `action0`/`action1`), otherwise on
     * the notification itself. The id is not checked against the payload's
     * `actions`: a payload rebuilt from `instanceId` alone has none, and iOS
     * checks only the id too. Sends nothing without an `instanceId`.
     */
    fun onPushClicked(payload: SegmentifyPushPayload, actionId: String?, send: (NotificationType, String, String?) -> Unit) {
        val instanceId = payload.instanceId ?: return
        val button = actionId?.takeIf { it in SegmentifyPushPayload.ACTION_IDS }
        send(NotificationType.CLICK, instanceId, button)
    }

    fun onPushReceived(payload: SegmentifyPushPayload, send: (NotificationType, String) -> Unit) {
        sendWithInstanceId(payload, NotificationType.VIEW, send)
    }

    fun onPushClicked(payload: SegmentifyPushPayload, send: (NotificationType, String) -> Unit) {
        sendWithInstanceId(payload, NotificationType.CLICK, send)
    }

    private fun sendWithInstanceId(payload: SegmentifyPushPayload, type: NotificationType, send: (NotificationType, String) -> Unit) {
        val instanceId = payload.instanceId ?: return
        send(type, instanceId)
    }
}
