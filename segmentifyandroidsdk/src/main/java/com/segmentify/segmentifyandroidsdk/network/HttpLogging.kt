package com.segmentify.segmentifyandroidsdk.network

import com.segmentify.segmentifyandroidsdk.SegmentifyManager
import com.segmentify.segmentifyandroidsdk.utils.LogSanitizer
import okhttp3.logging.HttpLoggingInterceptor

/**
 * Holds the HTTP logging interceptor separately from ConnectionManager, so the
 * log level can be changed (e.g. by SegmentifyManager.logStatus) before config()
 * without initialising ConnectionManager, which needs the API URL.
 */
internal object HttpLogging {

    // LogSanitizer masks the apiKey, tokens and user/device ids in every logged line
    // (URL, headers, body). The SDK sends no Authorization header; it is redacted
    // anyway in case one is ever added.
    val interceptor: HttpLoggingInterceptor = HttpLoggingInterceptor(object : HttpLoggingInterceptor.Logger {
        override fun log(message: String) {
            HttpLoggingInterceptor.Logger.DEFAULT.log(LogSanitizer.sanitize(message))
        }
    }).apply {
        redactHeader("Authorization")
    }

    fun update() {
        interceptor.level = if (SegmentifyManager.clientPreferences?.isLogVisible() == true) {
            HttpLoggingInterceptor.Level.BODY
        } else {
            HttpLoggingInterceptor.Level.NONE
        }
    }
}
