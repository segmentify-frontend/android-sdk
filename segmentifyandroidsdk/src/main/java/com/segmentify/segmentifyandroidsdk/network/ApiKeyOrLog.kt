package com.segmentify.segmentifyandroidsdk.network

import com.segmentify.segmentifyandroidsdk.SegmentifyManager
import com.segmentify.segmentifyandroidsdk.utils.SegmentifyLogger

/**
 * The configured apiKey, or null (logged) when config() has not set one: the
 * request is then not sent, instead of failing on a null apiKey.
 *
 * A top-level function, not a ConnectionManager member, so that checking the key
 * does not initialise ConnectionManager (which needs config() to have run).
 * Read it before calling ConnectionManager.getEventFactory() / getPushFactory().
 */
internal fun apiKeyOrLog(): String? {
    val apiKey = SegmentifyManager.configModel.apiKey
    if (apiKey.isNullOrBlank()) {
        SegmentifyLogger.printErrorLog(ConnectionManager.NOT_CONFIGURED)
        return null
    }
    return apiKey
}
