package io.github.ak800i.bodybuildinglog.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsScreenTest {
    @Test
    fun customCutoffAcceptsHoursAndMinutes() {
        for (text in listOf("4.5", "4,5", "4:30", " 4.5h ")) {
            assertEquals(text, 270, parseHours(text))
        }
        assertEquals(30, parseHours("0:30"))
        assertEquals(2_880, parseHours("48:00"))
    }

    @Test
    fun invalidOrOversizedCustomCutoffsAreRejected() {
        for (text in listOf("", "-1", "NaN", "Infinity", "4:60", "0:29", "48:01", "49", "71582791:00", "71582791", "2147483647:59")) {
            assertNull(text, parseHours(text))
        }
    }
}
