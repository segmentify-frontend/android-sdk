package com.segmentify.demo

import com.segmentify.segmentifysdk.BuildConfig

/**
 * The account both demo apps (Android and iOS) run against: the Segmentify
 * Playground web shop, Vela Market. Its catalog is the demo's catalog.
 * These are production endpoints of an account that exists for playground use.
 * To run the demo against another account, override the segmentify.* keys in
 * local.properties (see app/build.gradle).
 */
object DemoConfig {
    const val API_KEY = BuildConfig.API_KEY
    const val DOMAIN = BuildConfig.SUBDOMAIN
    const val EVENT_URL = BuildConfig.DATA_CENTER_URL
    const val PUSH_URL = BuildConfig.PUSH_API_URL

    /** The catalog's top categories. The SDK has no call that lists them. */
    val CATEGORIES = listOf("Clothing", "Accessories", "Home")
}
