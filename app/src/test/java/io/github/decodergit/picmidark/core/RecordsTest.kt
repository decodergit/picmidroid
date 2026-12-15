/*
 * Picmi Dark for Android
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package io.github.decodergit.picmidark.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordsTest {

    @Test fun emptyAndInvalidDataIsIgnored() {
        assertEquals(emptyList<GameRecord>(), RecordsCodec.decode(null))
        assertEquals(emptyList<GameRecord>(), RecordsCodec.decode(""))
        assertEquals(emptyList<GameRecord>(), RecordsCodec.decode("bad;9,11,x,1;0,5,2,1"))
    }

    @Test fun encodeAndDecodeRoundTrip() {
        val records = listOf(
            GameRecord(9, 11, 163, 2),
            GameRecord(5, 5, 41, 1),
        )
        val encoded = RecordsCodec.encode(records)
        val decoded = RecordsCodec.decode(encoded)
        assertEquals(listOf(GameRecord(5, 5, 41, 1), GameRecord(9, 11, 163, 2)), decoded)
        assertEquals("5,5,41,1;9,11,163,2", encoded)
    }

    @Test fun completionKeepsBestTimeAndIncrementsWins() {
        var records = emptyList<GameRecord>()
        records = RecordsCodec.withCompletion(records, 9, 11, 200)
        assertEquals(1, records.single().wins)
        assertEquals(200, records.single().bestSeconds)

        records = RecordsCodec.withCompletion(records, 9, 11, 150)
        assertEquals(2, records.single().wins)
        assertEquals(150, records.single().bestSeconds)

        records = RecordsCodec.withCompletion(records, 9, 11, 300)
        assertEquals(3, records.single().wins)
        assertEquals(150, records.single().bestSeconds)

        records = RecordsCodec.withCompletion(records, 5, 5, 40)
        assertEquals(2, records.size)
        assertTrue(records.first().cols == 5 && records.first().rows == 5)
    }

    @Test fun recordsAreSortedByArea() {
        val records = listOf(
            GameRecord(11, 12, 300, 1),
            GameRecord(5, 5, 41, 1),
            GameRecord(9, 10, 200, 1),
        )
        assertEquals(
            listOf(5, 9, 11),
            RecordsCodec.sorted(records).map { it.cols },
        )
    }
}
