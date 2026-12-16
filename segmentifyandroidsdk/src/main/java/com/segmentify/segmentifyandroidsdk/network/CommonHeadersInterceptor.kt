package com.segmentify.segmentifyandroidsdk.network

import com.segmentify.segmentifyandroidsdk.SegmentifyManager
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Headers every request carries, as on master: JSON content type and accept, and
 * the configured subDomain as Origin. The apiKey is a query parameter of each call
 * (EventFactory, PushFactory), never a header.
 */
internal object CommonHeadersInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val builder = chain.request().newBuilder()
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
        SegmentifyManager.configModel.subDomain?.let { builder.header("Origin", it) }
        return chain.proceed(builder.build())
    }
}
