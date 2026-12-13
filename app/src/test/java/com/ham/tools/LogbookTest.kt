package com.ham.tools

import com.ham.tools.data.logbook.AdifCodec
import com.ham.tools.data.logbook.Bands
import com.ham.tools.data.logbook.CallsignPrefix
import com.ham.tools.data.logbook.CsvCodec
import com.ham.tools.data.logbook.LogbookCodec
import com.ham.tools.data.logbook.LogbookData
import com.ham.tools.data.logbook.LogbookIds
import com.ham.tools.data.logbook.LogbookMerge
import com.ham.tools.data.logbook.LogbookStatsBuilder
import com.ham.tools.data.logbook.LogbookTime
import com.ham.tools.data.logbook.LogbookValidation
import com.ham.tools.data.logbook.Modes
import com.ham.tools.data.logbook.QsoRecord
import com.ham.tools.data.logbook.QslFlag
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 通联日志的纯 JVM 测试：编解码往返、云合并、统计与校验。 */
class LogbookTest {

    private fun sample(
        id: String = "rec-1",
        call: String = "BA4IGG",
        updatedAt: Long = 100L,
        deleted: Boolean = false
    ) = QsoRecord(
        id = id,
        call = call,
        qsoDate = "2026-11-26",
        timeOn = "1146",
        timeOff = "1152",
        band = "20m",
        freqMhz = "14.074",
        mode = "FT8",
        rstSent = "59",
        rstRcvd = "59",
        myCall = "BA4IGG",
        myGrid = "OM92",
        theirGrid = "PM95",
        qth = "上海",
        name = "测试",
        txPower = "100W",
        rig = "IC-7300",
        antenna = "DP",
        comment = "中文备注，含逗号和\"引号\"\n第二行",
        qslSent = QslFlag.REQUESTED,
        qslRcvd = QslFlag.NONE,
        createdAt = 10L,
        updatedAt = updatedAt,
        deleted = deleted
    )

    @Test
    fun jsonRoundTripKeepsAllFields() {
        val data = LogbookData(records = listOf(sample()))
        val decoded = LogbookCodec.decode(LogbookCodec.encode(data))
        assertEquals(1, decoded.records.size)
        assertEquals(sample(), decoded.records.first())
    }

    @Test
    fun adifRoundTripKeepsCoreFields() {
        val record = sample()
        val text = AdifCodec.export(listOf(record), programVersion = "2.0")
        assertTrue(text.contains("<CALL:6>BA4IGG"))
        assertTrue(text.contains("<QSO_DATE:8>20261126"))
        assertTrue(text.contains("<TIME_ON:6>114600"))
        assertTrue(text.contains("<BAND:3>20m"))
        assertTrue(text.contains("<EOR>"))

        val parsed = AdifCodec.parse(text)
        assertEquals(1, parsed.size)
        val back = parsed.first()
        assertEquals(record.id, back.id)
        assertEquals(record.call, back.call)
        assertEquals(record.qsoDate, back.qsoDate)
        assertEquals(record.timeOn, back.timeOn)
        assertEquals(record.timeOff, back.timeOff)
        assertEquals(record.band, back.band)
        assertEquals(record.mode, back.mode)
        assertEquals(record.comment, back.comment)
        assertEquals(QslFlag.REQUESTED, back.qslSent)
    }

    @Test
    fun adifWithoutIdIsStableAcrossImports() {
        val text = """
            <ADIF_VER:5>3.1.4<EOH>
            <CALL:6>BA4IGG<QSO_DATE:8>20261126<TIME_ON:4>1146<BAND:3>20m<MODE:3>SSB<EOR>
        """.trimIndent()
        val first = AdifCodec.parse(text).single()
        val second = AdifCodec.parse(text).single()
        assertEquals(first.id, second.id)
        assertTrue(first.id.isNotBlank())
    }

    @Test
    fun adifIgnoresUnknownFieldsAndDerivesBand() {
        val text = """
            <CALL:5>K1ABC<QSO_DATE:8>20260101<TIME_ON:4>0100<FREQ:6>14.074
            <MODE:3>FT8<APP_SOMETHING:5>hello<QSL_RCVD:1>Y<EOR>
        """.trimIndent()
        val record = AdifCodec.parse(text).single()
        assertEquals("20m", record.band)
        assertEquals(QslFlag.CONFIRMED, record.qslRcvd)
    }

    @Test
    fun csvRoundTripHandlesQuotesAndNewlines() {
        val record = sample()
        val text = CsvCodec.export(listOf(record))
        assertTrue(text.startsWith("\uFEFF"))
        val parsed = CsvCodec.parse(text)
        assertEquals(1, parsed.size)
        val back = parsed.single()
        assertEquals(record.call, back.call)
        assertEquals(record.comment, back.comment)
        assertEquals(record.qslSent, back.qslSent)
    }

    @Test
    fun csvAcceptsEnglishHeaderAndDifferentColumnOrder() {
        val text = "Call,Date,Time On,Band,Mode,Comment\nK1ABC,2026-01-02,0304,40m,CW,hello\n"
        val record = CsvCodec.parse(text).single()
        assertEquals("K1ABC", record.call)
        assertEquals("2026-01-02", record.qsoDate)
        assertEquals("0304", record.timeOn)
        assertEquals("40m", record.band)
        assertEquals("CW", record.mode)
        assertEquals("599", record.rstSent)
    }

    @Test
    fun csvMissingRequiredHeaderReturnsEmpty() {
        assertTrue(CsvCodec.parse("Foo,Bar\n1,2\n").isEmpty())
    }

    @Test
    fun mergePrefersNewerUpdatedAt() {
        val local = LogbookData(records = listOf(sample(updatedAt = 100L)))
        val remote = LogbookData(records = listOf(sample(updatedAt = 200L, call = "K1ABC")))
        val merged = LogbookMerge.merge(local, remote)
        assertEquals(1, merged.records.size)
        assertEquals("K1ABC", merged.records.single().call)
    }

    @Test
    fun mergeKeepsLocalWhenRemoteIsOlder() {
        val local = LogbookData(records = listOf(sample(updatedAt = 300L, call = "LOCAL")))
        val remote = LogbookData(records = listOf(sample(updatedAt = 100L, call = "REMOTE")))
        assertEquals("LOCAL", LogbookMerge.merge(local, remote).records.single().call)
    }

    @Test
    fun deletedTombstoneIsNotResurrectedByOlderRemote() {
        val tombstone = LogbookData(records = listOf(sample(updatedAt = 500L, deleted = true)))
        val oldRemote = LogbookData(records = listOf(sample(updatedAt = 100L, deleted = false)))
        val merged = LogbookMerge.merge(tombstone, oldRemote)
        assertTrue(merged.records.single().deleted)
        assertEquals(0, merged.liveCount)
    }

    @Test
    fun upsertDoesNotDuplicateSameId() {
        var data = LogbookData()
        data = LogbookMerge.upsert(data, sample(id = "a"))
        data = LogbookMerge.upsert(data, sample(id = "a", call = "K9XYZ"))
        assertEquals(1, data.records.size)
        assertEquals("K9XYZ", data.records.single().call)
    }

    @Test
    fun statsCountsBandsModesYearsAndPrefixes() {
        val records = listOf(
            sample(id = "1", call = "BA4IGG").copy(qsoDate = "2026-11-26", band = "20m", mode = "FT8"),
            sample(id = "2", call = "K1ABC").copy(qsoDate = "2025-01-01", band = "20m", mode = "SSB"),
            sample(id = "3", call = "JA1XYZ").copy(qsoDate = "2025-02-02", band = "40m", mode = "CW")
        )
        val stats = LogbookStatsBuilder.build(LogbookData(records = records))
        assertEquals(3, stats.total)
        assertEquals(3, stats.dxccPrefixes)
        assertEquals("20m", stats.byBand.first().key)
        assertEquals(2, stats.byBand.first().count)
        assertEquals("2025", stats.byYear.first().key)
        assertEquals("2025-01-01", stats.firstDate)
        assertEquals("2026-11-26", stats.lastDate)
    }

    @Test
    fun validationRejectsBadCallDateAndTime() {
        assertFalse(LogbookValidation.isValidCallsign(""))
        assertFalse(LogbookValidation.isValidCallsign("HELLO"))
        assertTrue(LogbookValidation.isValidCallsign("ba4igg/p"))
        assertTrue(LogbookTime.isValidDate("2026-11-26"))
        assertFalse(LogbookTime.isValidDate("2026-02-30"))
        assertTrue(LogbookTime.isValidTime("2359"))
        assertFalse(LogbookTime.isValidTime("2400"))
    }

    @Test
    fun bandDerivationCoversCommonRanges() {
        assertEquals("20m", Bands.fromFrequency("14.074"))
        assertEquals("2m", Bands.fromFrequency(145.5))
        assertEquals("70cm", Bands.fromFrequency("439.5"))
        assertEquals(null, Bands.fromFrequency("100.0"))
        assertEquals("599", Modes.defaultRst("CW"))
        assertEquals("59", Modes.defaultRst("SSB"))
    }

    @Test
    fun callsignPrefixIsRoughButStable() {
        assertEquals("BA", CallsignPrefix.of("BA4IGG"))
        assertEquals("BA", CallsignPrefix.of("ba4igg/p"))
        assertEquals("9A", CallsignPrefix.of("9A1A"))
    }

    @Test
    fun stableIdIsDeterministic() {
        val a = LogbookIds.stableId("BA4IGG", "2026-11-26", "1146", "20m", "FT8")
        val b = LogbookIds.stableId("ba4igg", "2026-11-26", "1146", "20m", "FT8")
        assertEquals(a, b)
        assertNotNull(JSONObject().put("id", a))
    }
}
