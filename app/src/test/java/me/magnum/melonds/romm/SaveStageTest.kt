package me.magnum.melonds.romm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class SaveStageTest {
    @get:Rule
    val temp = TemporaryFolder()

    private class Document(var text: String, var modified: Long)

    /** A folder like those of Android's document system, which gives files their own times. */
    private class Folder : SaveFolder {
        val documents = mutableMapOf<String, Document>()
        val reads = mutableListOf<String>()
        val writes = mutableListOf<String>()
        var readable = true
        var clock = 1_000_000_000_000L

        fun put(name: String, text: String) {
            clock += 5_000
            documents[name] = Document(text, clock)
        }

        override fun list(names: Set<String>) = documents.filterKeys { it in names }
            .mapValues { (_, it) -> SaveFolder.Entry(it.text.length.toLong(), it.modified) }

        override fun read(name: String, to: File) {
            if (!readable) throw IOException("No access")
            reads += name
            to.writeText(documents.getValue(name).text)
        }

        override fun write(name: String, from: File) {
            writes += name
            put(name, from.readText())
        }

        override fun delete(name: String) {
            documents.remove(name)
        }
    }

    private val folder = Folder()
    private val directory by lazy { File(temp.root, "stage") }
    private lateinit var stage: SaveStage

    @Before
    fun createStage() {
        stage = SaveStage(directory, folder, mapOf("Game.sav" to "Game.srm", "Game.ml1" to "Game.ml1"))
    }

    private fun staged(name: String) = File(directory, name)

    @Test
    fun copiesTheFilesUnderTheirNamesInRomM() {
        folder.put("Game.srm", "save")
        folder.put("Other.srm", "other")
        stage.load()
        assertEquals("save", staged("Game.sav").readText())
        assertEquals(listOf("Game.sav"), directory.list()!!.toList())
    }

    @Test
    fun forgetsFilesThatAreGone() {
        folder.put("Game.ml1", "state")
        stage.load()
        folder.delete("Game.ml1")
        stage.load()
        assertFalse(staged("Game.ml1").exists())
    }

    @Test
    fun readsAFileAgainOnlyWhenItChanged() {
        folder.put("Game.ml1", "state 1")
        stage.load()
        stage.load()
        assertEquals(listOf("Game.ml1"), folder.reads)
        folder.put("Game.ml1", "state 2")
        stage.load()
        assertEquals("state 2", staged("Game.ml1").readText())
    }

    @Test
    fun writesBackWhatChanged() {
        folder.put("Game.srm", "save")
        folder.put("Game.ml1", "state")
        stage.load()
        staged("Game.sav").writeText("SAVE")
        stage.store()
        assertEquals("SAVE", folder.documents.getValue("Game.srm").text)
        assertEquals(listOf("Game.srm"), folder.writes)

        stage.store()
        assertEquals(listOf("Game.srm"), folder.writes)
    }

    @Test
    fun addsAndRemovesFiles() {
        folder.put("Game.srm", "save")
        stage.load()
        staged("Game.sav").delete()
        staged("Game.ml1").writeText("state")
        stage.store()
        assertEquals(setOf("Game.ml1"), folder.documents.keys)
    }

    @Test
    fun failsWhenAFileCannotBeRead() {
        folder.put("Game.srm", "save")
        folder.readable = false
        assertThrows(IOException::class.java) { stage.load() }
        assertTrue("Game.srm" in folder.documents)
    }
}
