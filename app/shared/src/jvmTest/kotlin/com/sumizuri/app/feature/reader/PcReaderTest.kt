package com.sumizuri.app.feature.reader

import com.sumizuri.app.data.model.controls.ReaderControls
import com.sumizuri.app.data.model.controls.readerControlsOf
import com.sumizuri.app.data.model.controls.toJson
import com.sumizuri.app.data.model.reader.ReaderWidth.Companion.nextStripWidth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Suki: the wheel widens the long scroll in steps up to the window, and a computer keeps clicks from turning pages.
class PcReaderTest {
    @Test
    fun theWheelWidensAndNarrowsInSteps() {
        assertEquals(750, nextStripWidth(720, grow = true, window = 1900))
        assertEquals(700, nextStripWidth(720, grow = false, window = 1900))
        assertEquals(650, nextStripWidth(700, grow = false, window = 1900))
    }

    @Test
    fun theWheelStopsAtTheWindowAndAtTheEnds() {
        assertEquals(1200, nextStripWidth(1180, grow = true, window = 1230))
        assertNull(nextStripWidth(1200, grow = true, window = 1230))
        assertNull(nextStripWidth(1600, grow = true, window = 3000))
        assertNull(nextStripWidth(400, grow = false, window = 3000))
        // A full window is as wide as it goes, and narrows from the widest own width.
        assertNull(nextStripWidth(1900, grow = true, window = 1900))
        assertEquals(1550, nextStripWidth(1900, grow = false, window = 1900))
    }

    @Test
    fun aComputerKeepsClicksFromTurningPages() {
        assertFalse(ReaderControls().mouseTaps)
        assertFalse(readerControlsOf(ReaderControls().toJson()).mouseTaps)
        assertTrue(readerControlsOf(ReaderControls().withMouseTaps(true).toJson()).mouseTaps)
    }
}
