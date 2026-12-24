package com.luisjadiel.pkfiles

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.os.Environment
import com.luisjadiel.pkfiles.data.FavoritesStore
import com.luisjadiel.pkfiles.data.FileRepository
import com.luisjadiel.pkfiles.data.IndexRepository
import com.luisjadiel.pkfiles.data.ListingCache
import com.luisjadiel.pkfiles.ui.components.ThumbnailCache
import com.luisjadiel.pkfiles.data.KeyValueStore
import com.luisjadiel.pkfiles.data.SettingsStore
import com.luisjadiel.pkfiles.data.TrashRepository
import com.luisjadiel.pkfiles.data.UndoStack
import com.luisjadiel.pkfiles.data.ZipTools
import com.luisjadiel.pkfiles.ops.OperationsManager
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import com.luisjadiel.pkfiles.ops.OperationService
import com.luisjadiel.pkfiles.alerts.AlertsJob
import com.luisjadiel.pkfiles.restricted.ShizukuAccess

/** Guarda en SharedPreferences los favoritos y los ajustes. */
class SharedPrefsStore(context: Context) : KeyValueStore {
    private val prefs: SharedPreferences = context.getSharedPreferences("pkfiles", Context.MODE_PRIVATE)
    override fun getStrings(key: String): Set<String> = prefs.getStringSet(key, emptySet())?.toSet() ?: emptySet()
    override fun putStrings(key: String, value: Set<String>) { prefs.edit().putStringSet(key, HashSet(value)).apply() }
    override fun getString(key: String, default: String): String = prefs.getString(key, default) ?: default
    override fun putString(key: String, value: String) { prefs.edit().putString(key, value).apply() }
}

/** Contenedor sencillo con las piezas compartidas de la app. */
class PkFilesApp : Application() {
    val root: File by lazy { Environment.getExternalStorageDirectory().canonicalFile }
    val volumes: Volumes by lazy { Volumes(this) { index.refresh() } }
    private fun extraRoots(): List<File> = volumes.roots()

    /** Raíz (memoria interna, SD o USB) que contiene `file`, o null si está fuera. */
    fun volumeOf(file: File): File? {
        val path = file.canonicalFile.toPath()
        return (listOf(root) + extraRoots()).firstOrNull { path.startsWith(it.toPath()) }
    }

    val files: FileRepository by lazy { FileRepository(root, ::extraRoots) }
    val trash: TrashRepository by lazy { TrashRepository(root, extraRoots = ::extraRoots) }
    val undo: UndoStack by lazy { UndoStack(files, trash) }
    val zip: ZipTools by lazy { ZipTools(root, ::extraRoots) }
    val listings = ListingCache()
    val shizuku: ShizukuAccess by lazy { ShizukuAccess(this) }
    val index: IndexRepository by lazy { IndexRepository(root, File(cacheDir, "index.bin"), appScope, extraRoots = ::extraRoots) }
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val ops: OperationsManager by lazy { OperationsManager(appScope) }
    private val prefs: SharedPrefsStore by lazy { SharedPrefsStore(this) }
    val favorites: FavoritesStore by lazy { FavoritesStore(prefs) }
    val settings: SettingsStore by lazy { SettingsStore(prefs) }

    override fun onCreate() {
        super.onCreate()
        ThumbnailCache.init(File(cacheDir, "thumbs"))
        appScope.launch(Dispatchers.IO) {
            // Solo lo de días anteriores: ahora mismo se puede estar abriendo un archivo.
            val yesterday = System.currentTimeMillis() - 24 * 3600 * 1000
            listOf("zip", "incoming", "restricted").forEach { name ->
                File(cacheDir, name).listFiles()?.filter { it.lastModified() < yesterday }?.forEach { it.deleteRecursively() }
            }
            ThumbnailCache.trimDisk()
            // En el proceso de Shizuku no hay nada que programar.
            runCatching { AlertsJob.schedule(this@PkFilesApp) }
        }
        // Al terminar una operación, las listas se actualizan solas.
        appScope.launch { ops.state.map { it?.finished == true }.distinctUntilChanged().collect { if (it) index.refresh() } }
        // Al empezar una operación larga, se muestra la notificación de progreso (servicio en primer plano).
        CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
            ops.state.map { it != null && !it.finished }.distinctUntilChanged().collect { running ->
                if (running) OperationService.start(this@PkFilesApp)
            }
        }
    }
}
