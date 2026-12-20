package me.magnum.melonds.romm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class FileSaveFolderTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val directory by lazy { temp.newFolder("saves") }
    private val folder by lazy { FileSaveFolder(directory) }
    private val copy by lazy { File(temp.root, "copy") }

    @Test
    fun listsOnlyTheFilesAskedFor() {
        File(directory, "Game.sav").writeText("save")
        File(directory, "Other.sav").writeText("other")
        File(directory, "Game.ml1").mkdir()
        val found = folder.list(setOf("Game.sav", "Game.ml1", "Game.ml2"))
        assertEquals(setOf("Game.sav"), found.keys)
        assertEquals(SaveFolder.Entry(4, File(directory, "Game.sav").lastModified()), found["Game.sav"])
    }

    @Test
    fun readsAFile() {
        File(directory, "Game.sav").writeText("save")
        folder.read("Game.sav", copy)
        assertEquals("save", copy.readText())
    }

    @Test
    fun keepsTheNameOfANewFile() {
        copy.writeText("state")
        folder.write("Game (US) 0366.ml1", copy)
        assertEquals(listOf("Game (US) 0366.ml1"), directory.list()!!.toList())
        assertEquals("state", File(directory, "Game (US) 0366.ml1").readText())
    }

    @Test
    fun replacesAFile() {
        File(directory, "Game.sav").writeText("a longer save")
        copy.writeText("save")
        folder.write("Game.sav", copy)
        assertEquals("save", File(directory, "Game.sav").readText())
    }

    @Test
    fun deletesAFile() {
        File(directory, "Game.sav").writeText("save")
        folder.delete("Game.sav")
        assertFalse(File(directory, "Game.sav").exists())
    }

    @Test
    fun failsWithoutTheFolder() {
        directory.delete()
        copy.writeText("save")
        assertThrows(IOException::class.java) { folder.list(setOf("Game.sav")) }
        assertThrows(IOException::class.java) { folder.write("Game.sav", copy) }
    }
}
