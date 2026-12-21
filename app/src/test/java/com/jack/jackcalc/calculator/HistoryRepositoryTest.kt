package com.jack.jackcalc.calculator

import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryRepositoryTest {
    @Test fun encodeDecodeRoundTrip() {
        val items = listOf(HistoryItem("a", "(2+3)×4%", "0.2"), HistoryItem("b", "−5+2", "−3"))
        val text = DataStoreHistoryRepository.encode(items)
        assertEquals(items, DataStoreHistoryRepository.decode(text))
    }

    @Test fun decodeEmptyAndMalformed() {
        assertEquals(emptyList<HistoryItem>(), DataStoreHistoryRepository.decode(""))
        assertEquals(listOf(HistoryItem("a", "1+1", "2")), DataStoreHistoryRepository.decode("a\t1+1\t2\nbroken"))
    }
}
