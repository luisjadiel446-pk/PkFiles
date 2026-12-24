package com.luisjadiel.pkfiles.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Format {
    private val es = Locale("es", "ES")

    fun size(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        if (bytes < 1024) return "$bytes B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var value = bytes / 1024.0
        var i = 0
        while (value >= 1024 && i < units.lastIndex) { value /= 1024; i++ }
        return String.format(es, "%.1f %s", value, units[i])
    }

    fun date(millis: Long, now: Long = System.currentTimeMillis()): String {
        fun day(t: Long) = Calendar.getInstance().apply { timeInMillis = t; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
        val diffDays = Math.round((day(now) - day(millis)) / 86_400_000.0)
        return when (diffDays) {
            0L -> "Hoy"
            1L -> "Ayer"
            else -> SimpleDateFormat("d MMM yyyy", es).format(Date(millis)).replace(".", "")
        }
    }
}
