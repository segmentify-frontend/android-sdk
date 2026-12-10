package com.segmentify.demo

import com.segmentify.segmentifysdk.BuildConfig

/**
 * The account both demo apps (Android and iOS) run against: the Segmentify
 * Playground web shop, Vela Market. Its catalog is the demo's catalog.
 * These are production endpoints of an account that exists for playground use.
 *
 * Each value can be overridden locally with a segmentify.* key in
 * local.properties (see app/build.gradle), e.g. to test another environment.
 */
object DemoConfig {
    val API_KEY: String = BuildConfig.API_KEY
    val DOMAIN: String = BuildConfig.SUBDOMAIN
    val EVENT_URL: String = BuildConfig.DATA_CENTER_URL
    val PUSH_URL: String = BuildConfig.PUSH_API_URL

    /** The catalog's top categories. The SDK has no call that lists them. */
    val CATEGORIES = listOf("Clothing", "Accessories", "Home")
}
