package com.luisjadiel.pkfiles.restricted

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.ParcelFileDescriptor
import com.luisjadiel.pkfiles.data.RestrictedItem
import com.luisjadiel.pkfiles.data.RestrictedPaths
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import rikka.shizuku.Shizuku

/** Estado de la conexión con Shizuku y lectura de las carpetas protegidas. */
class ShizukuAccess(private val context: Context) {
    enum class State { NOT_INSTALLED, NOT_RUNNING, NO_PERMISSION, CONNECTING, READY }

    private val _state = MutableStateFlow(State.NOT_RUNNING)
    val state: StateFlow<State> = _state
    private var service: IRestrictedFiles? = null
    private var binding = false

    private val args = Shizuku.UserServiceArgs(
        ComponentName(context.packageName, RestrictedFilesService::class.java.name)
    ).daemon(false).processNameSuffix("files").version(SERVICE_VERSION)

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            binding = false
            service = IRestrictedFiles.Stub.asInterface(binder)
            _state.value = State.READY
        }

        override fun onServiceDisconnected(name: ComponentName) {
            binding = false
            service = null
            refresh()
        }
    }

    init {
        Shizuku.addBinderReceivedListenerSticky { refresh() }
        Shizuku.addBinderDeadListener { service = null; binding = false; refresh() }
        Shizuku.addRequestPermissionResultListener { _, _ -> refresh() }
    }

    fun refresh() {
        _state.value = when {
            !Shizuku.pingBinder() -> if (isInstalled()) State.NOT_RUNNING else State.NOT_INSTALLED
            !granted() -> State.NO_PERMISSION
            service != null -> State.READY
            else -> {
                bind()
                State.CONNECTING
            }
        }
    }

    private fun granted() = runCatching { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }.getOrDefault(false)

    private fun isInstalled() = runCatching { context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0) }.isSuccess

    private fun bind() {
        if (binding) return
        binding = runCatching { Shizuku.bindUserService(args, connection) }.isSuccess
    }

    fun requestPermission() {
        runCatching { Shizuku.requestPermission(1) }
    }

    /** Llamar fuera del hilo principal. */
    fun list(folder: File): Result<List<RestrictedItem>> = runCatching {
        val files = checkNotNull(service) { "Shizuku no está conectado" }
        val total = files.count(folder.path)
        (0 until total step PAGE).flatMap { offset -> files.list(folder.path, offset, PAGE).toList() }
            .mapNotNull(RestrictedPaths::decode)
    }

    /** Copia el archivo a la caché para verlo. El original no se toca. Llamar fuera del hilo principal. */
    fun copyForViewing(file: File): Result<File> = runCatching {
        val files = checkNotNull(service) { "Shizuku no está conectado" }
        val folder = File(context.cacheDir, "restricted/${file.path.hashCode()}").apply { mkdirs() }
        val target = File(folder, file.name)
        ParcelFileDescriptor.AutoCloseInputStream(files.open(file.path)).use { input ->
            check(input.channel.size() < context.cacheDir.usableSpace) { "No hay espacio para abrirlo" }
            target.outputStream().use { input.copyTo(it) }
        }
        target
    }

    private companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        const val SERVICE_VERSION = 1
        const val PAGE = 500
    }
}
