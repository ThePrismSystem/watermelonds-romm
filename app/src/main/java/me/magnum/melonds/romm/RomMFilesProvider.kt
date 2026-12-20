package me.magnum.melonds.romm

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.os.ParcelFileDescriptor
import android.os.ProxyFileDescriptorCallback
import android.os.storage.StorageManager
import android.provider.DocumentsContract.Document
import android.system.ErrnoException
import android.system.OsConstants
import java.io.FileNotFoundException

/**
 * Gives the games in RomM addresses that open like those of games on the device, and downloads what
 * is read from them. The processes of a local multiplayer game read them through here too.
 */
class RomMFilesProvider : ContentProvider() {
    private companion object {
        const val MIME_TYPE = "application/octet-stream"
        val COLUMNS = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_SIZE,
            Document.COLUMN_LAST_MODIFIED,
            Document.COLUMN_FLAGS,
        )
    }

    override fun onCreate() = true

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val columns = projection ?: COLUMNS
        val cursor = MatrixCursor(columns)
        val file = RomMLibrary.fileAt(uri) ?: return cursor
        cursor.addRow(columns.map { column ->
            when (column) {
                Document.COLUMN_DOCUMENT_ID -> file.path
                Document.COLUMN_DISPLAY_NAME -> file.filename
                Document.COLUMN_MIME_TYPE -> MIME_TYPE
                Document.COLUMN_SIZE -> file.sizeBytes
                Document.COLUMN_FLAGS -> 0
                else -> null
            }
        })
        return cursor
    }

    override fun getType(uri: Uri) = MIME_TYPE

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw FileNotFoundException("Games in RomM can't be changed")
        val file = RomMLibrary.fileAt(uri) ?: throw FileNotFoundException("RomM doesn't have this game")
        if (!RomMLibrary.connect()) throw FileNotFoundException("RomM can't be reached")
        val handle = RomMFileReader.open(file.path)
        if (handle == 0L) throw FileNotFoundException("RomM can't open this game")

        // Every file has its own thread, so one that waits for the server doesn't hold up the others.
        val thread = HandlerThread("RomM file ${file.fileId}").apply { start() }
        val streamed = StreamedFile(handle, thread)
        return try {
            requireNotNull(context).getSystemService(StorageManager::class.java)
                .openProxyFileDescriptor(ParcelFileDescriptor.MODE_READ_ONLY, streamed, Handler(thread.looper))
        } catch (e: Exception) {
            streamed.onRelease()
            throw FileNotFoundException("Can't open a game in RomM: ${e.message}")
        }
    }

    private class StreamedFile(private val handle: Long, private val thread: HandlerThread) : ProxyFileDescriptorCallback() {
        private val size = RomMFileReader.size(handle)

        override fun onGetSize() = size

        override fun onRead(offset: Long, size: Int, data: ByteArray): Int {
            val expected = (this.size - offset).coerceIn(0, size.toLong()).toInt()
            val read = RomMFileReader.read(handle, offset, expected, data)
            if (read < expected) throw ErrnoException("read", OsConstants.EIO)
            return read
        }

        override fun onRelease() {
            RomMFileReader.close(handle)
            thread.quitSafely()
        }
    }

    override fun insert(uri: Uri, values: ContentValues?) = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}
