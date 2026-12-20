package me.magnum.melonds.romm

import java.io.File

/** A folder with saves, which the player may have picked through Android's document system. */
internal interface SaveFolder {
    data class Entry(val size: Long, val modified: Long)

    /** Those of the files with these [names] that exist. */
    fun list(names: Set<String>): Map<String, Entry>

    fun read(name: String, to: File)

    fun write(name: String, from: File)

    fun delete(name: String)
}

/**
 * Keeps copies of some files of [folder] in [directory], where the RomM kit can work on them. [names]
 * has the name in the folder for each name in the directory.
 */
internal class SaveStage(private val directory: File, private val folder: SaveFolder, private val names: Map<String, String>) {
    /** Makes the copies match the folder. A file that can't be read ends this with an exception. */
    fun load() {
        directory.mkdirs()
        val found = folder.list(names.values.toSet())
        for ((name, original) in names) {
            val copy = File(directory, name)
            val entry = found[original]
            if (entry == null) {
                copy.delete()
            } else if (!isCopyOf(copy, entry)) {
                folder.read(original, copy)
                copy.setLastModified(entry.modified)
            }
        }
    }

    /** Makes the folder match the copies. */
    fun store() {
        val found = folder.list(names.values.toSet())
        for ((name, original) in names) {
            val copy = File(directory, name)
            val entry = found[original]
            if (!copy.isFile) {
                if (entry != null) folder.delete(original)
            } else if (entry == null || !isCopyOf(copy, entry)) {
                folder.write(original, copy)
                folder.list(setOf(original))[original]?.let { copy.setLastModified(it.modified) }
            }
        }
    }

    private fun isCopyOf(copy: File, entry: SaveFolder.Entry) =
        copy.isFile && copy.length() == entry.size && copy.lastModified() == entry.modified
}
