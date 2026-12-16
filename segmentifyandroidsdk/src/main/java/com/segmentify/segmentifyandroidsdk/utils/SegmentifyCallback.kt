package com.segmentify.segmentifyandroidsdk.utils

interface SegmentifyCallback<T> {
    fun onDataLoaded(data: T)

    /**
     * Called when the request is not sent, for example before config() has set an
     * apiKey. Optional: the default does nothing, so existing callbacks (and Java
     * lambdas) keep working.
     */
    fun onError(message: String) {}
}