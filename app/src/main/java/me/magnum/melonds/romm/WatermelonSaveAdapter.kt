package me.magnum.melonds.romm

import android.content.ContentResolver
import android.content.Context
import androidx.core.net.toFile
import androidx.core.net.toUri
import io.github.theprismsystem.romm.RomMGameNames
import io.github.theprismsystem.romm.RomMManager
import io.github.theprismsystem.romm.sync.SaveAdapter
import io.github.theprismsystem.romm.sync.SaveMember
import io.github.theprismsystem.romm.sync.SaveTarget
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import me.magnum.melonds.domain.repositories.SettingsRepository
import java.io.File

/**
 * WatermelonDS's saves for the RomM kit: the save file and save states of each game. They can be in
 * folders that Android only opens by address, so the kit works on copies in the app's own folder.
 */
internal class WatermelonSaveAdapter(
    private val context: Context,
    private val settingsRepository: SettingsRepository,
) : SaveAdapter {
    /** Where a game's files are. Kept with saves that wait to upload. */
    @Serializable
    private data class Places(val saves: String, val states: String, val extension: String)

    /** Not "melonds", which is the emulator in RomM's web player. It can't use these. */
    override val emulator = "watermelonds"

    /** Slot 0 is the quick save, which stays on the device. */
    override val stateSlots = 8

    override fun target(path: String): SaveTarget? {
        val rom = RomMLibrary.romAt(path) ?: return null
        if (rom.isInstalledDsiWareShortcut) return null
        val key = RomMGameNames.baseName(rom.fileName)
        val romId = RomMManager.romIdFor(path, key) ?: return null
        val nameInRomM = RomMManager.fileForPath(path)?.filename ?: RomMManager.linkFor(path, key)?.fileName.orEmpty()
        val saves = settingsRepository.getSaveFileDirectory(rom)
        val places = Places(
            saves = saves.toString(),
            states = (settingsRepository.getSaveStateDirectory(rom) ?: saves).toString(),
            extension = if (settingsRepository.useSrmExtensionForSaveFiles()) "srm" else "sav",
        )
        return SaveTarget(
            key = key,
            romId = romId,
            title = rom.config.customName ?: rom.name,
            baseName = RomMGameNames.baseName(nameInRomM).ifEmpty { key },
            detail = Json.encodeToString(Places.serializer(), places),
        )
    }

    override fun saveRoot(target: SaveTarget) = File(copies(target), "saves")

    private fun statesRoot(target: SaveTarget) = File(copies(target), "states")

    private fun copies(target: SaveTarget) = File(RomMManager.rommDirectory(), "save-copies/${target.key}")

    private fun saveName(target: SaveTarget) = "${target.key}.sav"

    /** A new game gets an empty save file before it has saved anything. */
    override fun saveMembers(target: SaveTarget): List<SaveMember> =
        listOf(File(saveRoot(target), saveName(target))).filter { it.length() > 0 }.map { SaveMember(it.name, it) }

    override fun accepts(target: SaveTarget, entryName: String) = entryName == saveName(target)

    override fun stateFile(target: SaveTarget, slot: Int) = File(statesRoot(target), "${target.key}.ml$slot")

    override fun stateName(target: SaveTarget, slot: Int) = "%s.s%02d".format(target.key, slot)

    override fun load(target: SaveTarget) = stages(target).forEach { it.load() }

    override fun store(target: SaveTarget) = stages(target).forEach { it.store() }

    private fun stages(target: SaveTarget): List<SaveStage> {
        val places = Json.decodeFromString(Places.serializer(), target.detail)
        val states = slotNumbers.map { stateFile(target, it).name }
        return listOf(
            SaveStage(saveRoot(target), folder(places.saves), mapOf(saveName(target) to "${target.key}.${places.extension}")),
            SaveStage(statesRoot(target), folder(places.states), states.associateWith { it }),
        )
    }

    private fun folder(address: String): SaveFolder {
        val uri = address.toUri()
        return if (uri.scheme == ContentResolver.SCHEME_FILE) FileSaveFolder(uri.toFile()) else DocumentSaveFolder(context, uri)
    }
}
