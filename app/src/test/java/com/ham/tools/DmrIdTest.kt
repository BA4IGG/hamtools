package com.ham.tools

import com.ham.tools.data.dmrid.DmrFailure
import com.ham.tools.data.dmrid.DmrIdCache
import com.ham.tools.data.dmrid.DmrIdParser
import com.ham.tools.data.dmrid.DmrLookup
import com.ham.tools.data.dmrid.DmrQueryKind
import com.ham.tools.data.dmrid.DmrUser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DmrIdTest {

    private val sample = """
        {"count":1,"page":1,"pages":1,"per_page":200,"results":[
          {"id":3101234,"callsign":"W1AW","fname":"Hiram","lname":"Percy",
           "country":"United States","state":"Connecticut","city":"Newington",
           "remarks":"ARRL HQ"}
        ]}
    """.trimIndent()

    @Test
    fun input_detects_id_and_callsign() {
        assertEquals(DmrQueryKind.ID to "4606666", DmrIdParser.normalizeInput("4606666"))
        assertEquals(DmrQueryKind.ID to "3101234", DmrIdParser.normalizeInput(" 3-101-234 "))
        assertEquals(DmrQueryKind.CALLSIGN to "BA4IGG", DmrIdParser.normalizeInput("ba4igg"))
        assertEquals(DmrQueryKind.CALLSIGN to "BA4IGG", DmrIdParser.normalizeInput("BA4IGG-7"))
        assertEquals(DmrQueryKind.CALLSIGN to "W1AW", DmrIdParser.normalizeInput("W1AW/P"))
        assertNull(DmrIdParser.normalizeInput("!!!"))
        assertNull(DmrIdParser.normalizeInput("12345678"))
    }

    @Test
    fun query_param_matches_official_api() {
        assertEquals("id", DmrIdParser.queryParam(DmrQueryKind.ID))
        assertEquals("callsign", DmrIdParser.queryParam(DmrQueryKind.CALLSIGN))
    }

    @Test
    fun parses_official_response_with_all_fields() {
        val result = DmrIdParser.parse(sample, "3101234", "RadioID.net 官方 API（直连）")
        val found = result as? DmrLookup.Found ?: error("应解析出记录：$result")
        assertEquals("3101234", found.user.id)
        assertEquals("W1AW", found.user.callsign)
        assertEquals("Hiram Percy", found.user.fullName)
        assertEquals("Newington · Connecticut · United States", found.user.region)
        assertEquals("ARRL HQ", found.user.remarks)
        assertEquals("RadioID.net 官方 API（直连）", found.source)
        assertFalse(found.fromCache)
    }

    @Test
    fun empty_results_is_not_found_not_failure() {
        val result = DmrIdParser.parse("""{"count":0,"results":[]}""", "9999999", "官方")
        assertTrue(result is DmrLookup.NotFound)
    }

    @Test
    fun broken_json_and_missing_callsign_are_parse_failures() {
        val broken = DmrIdParser.parse("not json", "1", "官方")
        assertTrue((broken as? DmrLookup.Failed)?.reason == DmrFailure.PARSE)

        val missing = DmrIdParser.parse("""{"results":[{"id":123}]}""", "123", "官方")
        assertTrue((missing as? DmrLookup.Failed)?.reason == DmrFailure.PARSE)
    }

    @Test
    fun server_error_envelope_is_not_mistaken_for_not_found() {
        val result = DmrIdParser.parse(
            """{"error":"UPSTREAM","detail":"HTTP 502"}""", "3101234", "服务端代理"
        )
        val failed = result as? DmrLookup.Failed ?: error("应识别为失败：$result")
        assertEquals(DmrFailure.UPSTREAM, failed.reason)
        assertEquals("HTTP 502", failed.detail)
    }

    @Test
    fun blank_body_is_network_failure() {
        val result = DmrIdParser.parse(null, "3101234", "官方")
        assertTrue((result as? DmrLookup.Failed)?.reason == DmrFailure.NETWORK)
    }

    @Test
    fun cache_roundtrip_keeps_all_fields() {
        val user = DmrUser(
            id = "4606666", callsign = "BH1ABC", firstName = "Jun", lastName = "Li",
            country = "China", state = "Beijing", city = "Beijing", remarks = "DMR",
            source = "服务端代理 · RadioID.net", cachedAt = 1_700_000_000_000L
        )
        val restored = DmrIdCache.parse(DmrIdCache.serialize(listOf(user))).single()
        assertEquals(user, restored)
        assertEquals("Jun Li", restored.fullName)
        assertEquals("Beijing · China", restored.region)
    }

    @Test
    fun cache_upsert_dedupes_and_caps_at_50() {
        var entries = (1..55).map { DmrUser(id = "$it", callsign = "C$it") }
        entries = DmrIdCache.upsert(entries, DmrUser(id = "1", callsign = "NEW"), now = 1_000L)
        assertEquals(DmrIdCache.MAX_ENTRIES, entries.size)
        assertEquals("1", entries.first().id)
        assertEquals("NEW", entries.first().callsign)
        assertEquals(1_000L, entries.first().cachedAt)
        assertEquals(1, entries.count { it.id == "1" })
    }

    @Test
    fun cache_find_and_staleness() {
        val fresh = DmrUser(id = "1", callsign = "A1", cachedAt = 1_000L)
        val old = DmrUser(id = "2", callsign = "B2", cachedAt = 100L)
        val now = 100L + DmrUser.CACHE_TTL_MS + 1
        assertFalse(fresh.isStale(now))
        assertTrue(old.isStale(now))
        assertEquals("1", DmrIdCache.find(listOf(fresh, old), DmrQueryKind.ID, "1")?.id)
        assertEquals("2", DmrIdCache.find(listOf(fresh, old), DmrQueryKind.CALLSIGN, "b2")?.id)
        assertNull(DmrIdCache.find(listOf(fresh, old), DmrQueryKind.ID, "999"))
    }
}
