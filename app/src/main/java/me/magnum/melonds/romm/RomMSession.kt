package me.magnum.melonds.romm

import io.github.theprismsystem.romm.RomMNative
import io.github.theprismsystem.romm.sync.RomMGameSession
import me.magnum.melonds.domain.model.rom.Rom

/** RomM around a game. */
object RomMSession {
    /** Returns when the game can load. */
    suspend fun prepare(rom: Rom) {
        if (rom.isInstalledDsiWareShortcut) return
        RomMLibrary.onGameStarted(rom)
        RomMGameSession.prepare(RomMLibrary.pathOf(rom))
    }

    /** The game runs, so its loading bar can go. */
    fun running() {
        if (RomMGameSession.isPlaying) RomMNative.frameShown()
    }

    /** Call before the emulator stops, which it can't while the game waits for RomM. */
    fun stopping() {
        if (RomMGameSession.isPlaying) RomMNative.quitGame()
    }
}
