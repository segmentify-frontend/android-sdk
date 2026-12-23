package com.segmentify.segmentifyandroidsdk

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.segmentify.segmentifyandroidsdk.model.BannerGroupViewModel
import com.segmentify.segmentifyandroidsdk.model.CheckoutModel
import com.segmentify.segmentifyandroidsdk.model.PageModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EventIdSerializationTest {

    private val gson = Gson()

    private val uuidPattern = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")

    private fun toJson(model: Any): JsonObject =
        JsonParser.parseString(gson.toJson(model)).asJsonObject

    @Test
    fun everyEventCarriesLowerCaseUuidEventId() {
        val json = toJson(CheckoutModel())

        assertTrue(json.has("eventId"))
        assertTrue(uuidPattern.matches(json.get("eventId").asString))
    }

    @Test
    fun twoEventsGetDifferentEventIds() {
        val first = toJson(PageModel()).get("eventId").asString
        val second = toJson(PageModel()).get("eventId").asString

        assertNotEquals(first, second)
    }

    @Test
    fun serialisingTheSameEventAgainKeepsItsEventId() {
        val model = CheckoutModel().apply { checkoutStep = "PURCHASE" }

        assertEquals(toJson(model).get("eventId").asString, toJson(model).get("eventId").asString)
    }

    @Test
    fun internalBannerGroupEventGetsItsOwnEventId() {
        val model = BannerGroupViewModel()
        val bannerGroupViewEventId = model.eventId

        SegmentifyManager.toInternalBannerGroupEvent(model)

        assertEquals("INTERNAL_BANNER_GROUP", model.eventName)
        assertNotEquals(bannerGroupViewEventId, model.eventId)
        assertTrue(uuidPattern.matches(model.eventId!!))
    }
}
