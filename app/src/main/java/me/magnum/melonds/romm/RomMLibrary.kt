package me.magnum.melonds.romm

import android.content.Context
import android.net.Uri
import androidx.fragment.app.FragmentManager
import io.github.theprismsystem.romm.RomMCovers
import io.github.theprismsystem.romm.RomMFile
import io.github.theprismsystem.romm.RomMGameNames
import io.github.theprismsystem.romm.RomMManager
import io.github.theprismsystem.romm.RomMPaths
import io.github.theprismsystem.romm.sync.RomMSaveSync
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import me.magnum.melonds.domain.model.rom.Rom
import me.magnum.melonds.domain.model.rom.config.RomConfig
import me.magnum.melonds.domain.repositories.SettingsRepository
import java.io.File

/** Whether the game is in RomM rather than on the device. */
val Rom.isInRomM: Boolean get() = RomMLibrary.isGame(uri)

/** WatermelonDS's side of the RomM library. */
object RomMLibrary {
    /** Where the list shows RomM's games, like the document ID of a folder on the device. */
    const val FOLDER_ID = "romm:"

    private const val SCHEME = "romm"
    private const val AUTHORITY_SUFFIX = ".romm"
    private const val CONNECT_TIMEOUT_MS = 15_000L

    private fun events() = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    private val _changes = events()
    private val _coverChanges = events()

    /** Emits when the list should be put together again. */
    val changes: SharedFlow<Unit> = _changes

    /** Emits when covers that weren't there before may be now. */
    val coverChanges: SharedFlow<Unit> = _coverChanges

    val signedIn: Flow<Boolean> = RomMManager.status.map { isSignedIn() }.distinctUntilChanged()

    /** The games on the device by their address. */
    @Volatile private var onDevice: Map<String, Rom> = emptyMap()

    /** The game that was started last. It isn't in the list if another app started it. */
    @Volatile private var started: Rom? = null

    /** Starts RomM. Only for the app's main process, as the others read games through its provider. */
    fun initialize(context: Context, settingsRepository: SettingsRepository) {
        RomMSaveSync.install(WatermelonSaveAdapter(context, settingsRepository))
        RomMManager.initialize(context, WatermelonRomMHost(context))
        RomMManager.scope.launch { signedIn.collect { _changes.emit(Unit) } }
    }

    fun onLibraryChanged() {
        _changes.tryEmit(Unit)
    }

    fun onCoversChanged() {
        _coverChanges.tryEmit(Unit)
    }

    private fun isSignedIn() = RomMManager.isInitialized && RomMManager.prefs.hasCredentials

    /** Whether this is the address of a game in RomM, here or as other apps give it (`romm://<file ID>/<name>`). */
    fun isGame(uri: Uri) = uri.scheme == SCHEME || uri.authority?.endsWith(AUTHORITY_SUFFIX) == true

    fun fileAt(uri: Uri): RomMFile? {
        if (!RomMManager.isInitialized) return null
        return RomMManager.fileForPath(if (uri.scheme == SCHEME) uri.toString() else "${RomMPaths.PREFIX}${uri.pathSegments.firstOrNull()}/")
    }

    /** Whether RomM can be reached, but doesn't have the game at this address. */
    fun isUnknown(uri: Uri) = fileAt(uri) == null && RomMManager.isInitialized && RomMManager.isConnected()

    /** The path the RomM kit knows a game by. */
    fun pathOf(rom: Rom): String = if (rom.isInRomM) fileAt(rom.uri)?.path ?: rom.uri.toString() else rom.uri.toString()

    private fun romOf(file: RomMFile, name: String) = Rom(
        name = name,
        developerName = "",
        fileName = file.filename,
        uri = Uri.Builder().scheme("content").authority(RomMManager.context.packageName + AUTHORITY_SUFFIX)
            .appendPath(file.fileId.toString()).appendPath(file.filename).build(),
        parentTreeUri = null,
        config = RomConfig.default(),
        isDsiWareTitle = RomMManager.tabOf(file) == WatermelonRomMHost.DSI,
        retroAchievementsHash = "",
        metadataPending = true,
    )

    /** RomM's games for the list, given those found [onDevice]. Nothing of them has been read yet. */
    fun games(onDevice: List<Rom>): List<Rom> {
        this.onDevice = onDevice.associateBy { it.uri.toString() }
        if (!isSignedIn()) return emptyList()
        RomMManager.gamePaths() // reads the stored list if that hasn't happened yet
        val catalog = RomMManager.catalog
        val names = onDevice.map { it.fileName }
        RomMManager.onGamesScanned(catalog.mapTo(HashSet()) { it.path }, RomMGameNames.links(names, catalog))
        RomMManager.onScanStarted() // ends at once, because the list doesn't read games
        val namesInRomM = RomMGameNames.names(catalog)
        return RomMGameNames.remoteGames(names, catalog).map { romOf(it, namesInRomM.getValue(it.fileId)) }
    }

    /** The game at an address from another app. Gets RomM's list again if the game isn't in it. */
    suspend fun findGame(uri: Uri): Rom? {
        if (!isSignedIn()) return null
        val file = fileAt(uri) ?: run {
            if (RomMManager.ensureConnected()) RomMManager.refreshLibrary()
            fileAt(uri)
        } ?: return null
        return romOf(file, RomMGameNames.names(RomMManager.catalog)[file.fileId] ?: RomMGameNames.baseName(file.filename))
    }

    internal fun romAt(path: String): Rom? {
        started?.let { if (pathOf(it) == path) return it }
        if (!RomMPaths.isRomMPath(path)) return onDevice[path]
        return RomMManager.fileForPath(path)?.let { romOf(it, it.romName ?: RomMGameNames.baseName(it.filename)) }
    }

    internal fun onGameStarted(rom: Rom) {
        started = rom
    }

    /** Blocking. */
    fun connect(): Boolean {
        if (!RomMManager.isInitialized) return false
        return runBlocking { withTimeoutOrNull(CONNECT_TIMEOUT_MS) { RomMManager.ensureConnected() } } == true
    }

    /** RomM's cover for one of its games; null if it has none. Blocking. */
    fun cover(rom: Rom): File? = fileAt(rom.uri)?.let { RomMCovers.coverFile(it.romId) }

    /** Whether the game's menu offers the saves in RomM. */
    fun canPickSaves(rom: Rom) = RomMManager.isInitialized && RomMSaveSync.canPick(pathOf(rom))

    fun pickSaves(rom: Rom, fragmentManager: () -> FragmentManager?) = RomMSaveSync.openPicker(pathOf(rom)) { fragmentManager() }
}
