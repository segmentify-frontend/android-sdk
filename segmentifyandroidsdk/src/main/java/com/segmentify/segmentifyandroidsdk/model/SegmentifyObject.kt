package com.segmentify.segmentifyandroidsdk.model

import com.google.gson.annotations.SerializedName
import com.segmentify.segmentifyandroidsdk.BuildConfig
import com.segmentify.segmentifyandroidsdk.SegmentifyManager

open class SegmentifyObject{
    // The ids are looked up when they are read, not when the model is created,
    // so a model made before SegmentifyManager.setUserId is sent for that user.
    // An id the app sets on the model stays.
    var userId : String? = null
        get() = field ?: SegmentifyManager.clientPreferences?.getUserId()
        set(value) { field = value }

    var sessionId : String? = null
        get() = field ?: SegmentifyManager.clientPreferences?.getSessionId()
        set(value) { field = value }

    /**
     * Copies userId and sessionId into their backing fields so that Gson
     * (which reads fields, not getters) includes them. For an app that writes
     * a model as JSON itself: the SDK reads the ids into each event it sends
     * (EventSnapshot) and leaves the model as it is.
     */
    fun resolveIds() {
        // The getters fall back to preferences; assigning their values stores them in the fields.
        val currentUserId = userId
        val currentSessionId = sessionId
        userId = currentUserId
        sessionId = currentSessionId
    }

    @SerializedName("name")
    var eventName : String? = null

    var pageUrl : String? = null
    var currency : String? = null
    var lang : String? = null
    var params : Map<String,Object>? = null
    var nextPage : Boolean? = null
    var os : String? = "android"
    var device : String? = "android"
    var osversion : String? = android.os.Build.VERSION.RELEASE
    var advertisingIdentifier : String? = null
    var appVersion : String? = null
    var sdkVersion : String? = BuildConfig.SDK_VERSION
    var testMode:Boolean? = false
    var region : String? = ""
}
