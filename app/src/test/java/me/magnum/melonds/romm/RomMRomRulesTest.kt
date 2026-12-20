package me.magnum.melonds.romm

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RomMRomRulesTest {
    @Test
    fun knowsTheFilesWatermelonDSOpens() {
        for (name in listOf("a.nds", "a.NDS", "a.dsi", "a.ids", "a.ndz", "a.zip", "a.7z")) {
            assertTrue(name, RomMRomRules.isSupportedFileName(name))
        }
        for (name in listOf("a.txt", "a.sav", "nds", "a.nds.txt")) {
            assertFalse(name, RomMRomRules.isSupportedFileName(name))
        }
    }
}
