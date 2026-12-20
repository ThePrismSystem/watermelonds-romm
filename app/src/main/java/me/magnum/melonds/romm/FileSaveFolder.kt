package me.magnum.melonds.romm

import java.io.File
import java.io.IOException

/** A plain folder with saves. */
internal class FileSaveFolder(private val directory: File) : SaveFolder {
    override fun list(names: Set<String>): Map<String, SaveFolder.Entry> {
        checkFolder()
        return names.map { File(directory, it) }.filter { it.isFile }.associate { it.name to SaveFolder.Entry(it.length(), it.lastModified()) }
    }

    override fun read(name: String, to: File) {
        File(directory, name).copyTo(to, overwrite = true)
    }

    override fun write(name: String, from: File) {
        checkFolder()
        from.copyTo(File(directory, name), overwrite = true)
    }

    override fun delete(name: String) {
        if (!File(directory, name).delete()) throw IOException("Can't delete $name")
    }

    private fun checkFolder() {
        if (!directory.isDirectory) throw IOException("Can't open the folder with the saves")
    }
}
