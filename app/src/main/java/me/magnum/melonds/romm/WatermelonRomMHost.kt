package me.magnum.melonds.romm

import android.content.Context
import io.github.theprismsystem.romm.RomMHost
import io.github.theprismsystem.romm.StreamingStatsSetting
import io.github.theprismsystem.romm.ui.StreamingStatsPreference
import java.io.File

/** What the RomM kit needs from WatermelonDS. */
internal class WatermelonRomMHost(private val context: Context) : RomMHost {
    companion object {
        const val DS = "ds"
        const val DSI = "dsi"
    }

    override val tabsBySlug = mapOf("nds" to DS, "nintendo-dsi" to DSI)

    override val platformsJson = tabsBySlug.keys.joinToString(",", "[", "]") { "\"$it\"" }

    /** A game is read from start to end when it launches, so as much as possible is asked for ahead. */
    override val engineTuningJson = """{"cache":{"block_size_mib":0.25,"foreground_slots":8,""" +
        """"background_workers":4,"read_ahead":{"maximum_blocks":128},""" +
        """"progressive":{"minimum_open_seconds":5.0,"minimum_read_calls":64}}}"""

    override val supportsSaveStates = true

    override val streamingStats: StreamingStatsSetting = StreamingStatsPreference(context)

    override fun userDirectory(): File = context.filesDir

    override fun requestLibraryRescan() = RomMLibrary.onLibraryChanged()

    override fun onCoversChanged() = RomMLibrary.onCoversChanged()

    override fun isSupportedFileName(name: String) = RomMRomRules.isSupportedFileName(name)
}
