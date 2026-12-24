package com.luisjadiel.pkfiles.data

/** Decide cuándo avisar; el aviso en sí lo muestra el servicio en segundo plano. */
object Alerts {
    data class LowSpace(val notify: Boolean, val warned: Boolean)

    /** Avisa por debajo del 10 % libre y no repite hasta que se recupere por encima del 12 %. */
    fun lowSpace(free: Long, total: Long, alreadyWarned: Boolean): LowSpace {
        if (total <= 0) return LowSpace(false, alreadyWarned)
        val ratio = free.toDouble() / total
        return when {
            ratio < 0.10 -> LowSpace(!alreadyWarned, true)
            ratio > 0.12 -> LowSpace(false, false)
            else -> LowSpace(false, alreadyWarned)
        }
    }

    private val partial = listOf(".crdownload", ".part", ".tmp", ".download")

    fun newDownloads(current: Set<String>, seen: Set<String>): List<String> = (current - seen)
        .filter { name -> !name.startsWith(".") && partial.none { name.endsWith(it, ignoreCase = true) } }
        .sorted()
}
