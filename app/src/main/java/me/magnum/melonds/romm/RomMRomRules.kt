package me.magnum.melonds.romm

import io.github.theprismsystem.romm.RomMPaths

internal object RomMRomRules {
    private val EXTENSIONS = setOf("nds", "dsi", "ids", "ndz", "zip", "7z")

    fun isSupportedFileName(name: String) = RomMPaths.hasExtension(name, EXTENSIONS)
}
