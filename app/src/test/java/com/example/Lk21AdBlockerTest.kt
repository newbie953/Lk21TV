package com.example

import com.example.data.Lk21AdBlocker
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Lk21AdBlockerTest {

    @Test
    fun adBlockerBlocksPopupDomains() {
        assertTrue(Lk21AdBlocker.isAdRequest("https://popads.net/click"))
        assertTrue(Lk21AdBlocker.isAdRequest("https://promo-slot-gacor.example/"))
        assertFalse(Lk21AdBlocker.isAdRequest("https://tv13.lk21official.cc/movie-1/"))
    }
}
