package me.magnum.melonds.romm

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.IOException

/** The folder at [address] in Android's document system, which the player picked for saves. */
internal class DocumentSaveFolder(private val context: Context, private val address: Uri) : SaveFolder {
    private val resolver get() = context.contentResolver
    private val directory: DocumentFile by lazy {
        DocumentFile.fromTreeUri(context, address)?.takeIf { it.isDirectory } ?: throw IOException("Can't open the folder with the saves")
    }
    private val documents = mutableMapOf<String, Uri>()

    override fun list(names: Set<String>): Map<String, SaveFolder.Entry> {
        val parent = directory.uri
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(parent, DocumentsContract.getDocumentId(parent))
        val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED)
        val cursor = resolver.query(children, columns, null, null, null) ?: throw IOException("Can't list the folder with the saves")
        return cursor.use {
            buildMap {
                while (it.moveToNext()) {
                    val name = it.getString(1)?.takeIf { name -> name in names } ?: continue
                    documents[name] = DocumentsContract.buildDocumentUriUsingTree(parent, it.getString(0))
                    put(name, SaveFolder.Entry(it.getLong(2), it.getLong(3)))
                }
            }
        }
    }

    override fun read(name: String, to: File) {
        val source = resolver.openInputStream(documents.getValue(name)) ?: throw IOException("Can't read $name")
        source.use { input -> to.outputStream().use { input.copyTo(it) } }
    }

    override fun write(name: String, from: File) {
        val document = documents[name]
            ?: directory.createFile("application/octet-stream", name)?.uri
            ?: throw IOException("Can't create $name")
        val target = resolver.openOutputStream(document, "wt") ?: throw IOException("Can't write $name")
        target.use { output -> from.inputStream().use { it.copyTo(output) } }
    }

    override fun delete(name: String) {
        val document = documents.remove(name) ?: return
        if (!DocumentsContract.deleteDocument(resolver, document)) throw IOException("Can't delete $name")
    }
}
