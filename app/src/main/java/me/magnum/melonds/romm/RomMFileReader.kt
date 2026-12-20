package me.magnum.melonds.romm

import androidx.annotation.Keep

/** Opens the games in RomM by their `romm://` path (cpp/romm/RomMFileReader.cpp). */
@Keep
internal object RomMFileReader {
    /** Returns a handle for the other functions, or 0 if the game can't be opened. */
    external fun open(path: String): Long

    external fun size(handle: Long): Long

    /** Returns the number of bytes read, which is lower than [size] at the end of the file or after an error. */
    external fun read(handle: Long, offset: Long, size: Int, data: ByteArray): Int

    external fun close(handle: Long)

    /** Ends the reads that wait for the server, so a game that is loading can be stopped. */
    external fun quitGame()
}
