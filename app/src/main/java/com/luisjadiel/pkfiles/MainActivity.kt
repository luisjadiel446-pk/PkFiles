package com.luisjadiel.pkfiles

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File

class MainActivity : Activity() {
    private lateinit var root: File
    private lateinit var repository: FileRepository
    private lateinit var page: LinearLayout
    private lateinit var pathLabel: TextView
    private lateinit var items: LinearLayout
    private lateinit var search: EditText
    private var current: File? = null
    private var selected: File? = null
    private var sortMode = 0
    private val sortLabels = arrayOf("Nombre", "Fecha", "Tamaño")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = Environment.getExternalStorageDirectory().canonicalFile
        repository = FileRepository(root)
        if (hasStorageAccess()) showBrowser() else showPermission()
    }

    override fun onResume() {
        super.onResume()
        if (!::page.isInitialized) return
        if (hasStorageAccess() && current == null) showBrowser()
        else if (!hasStorageAccess() && current != null) {
            current = null
            showPermission()
        }
    }

    private fun hasStorageAccess() = Environment.isExternalStorageManager()

    private fun showPermission() {
        page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(28), dp(48), dp(28), dp(24))
            setBackgroundColor(Color.rgb(247, 248, 245))
        }
        page.addView(label("PkFiles", 30, Color.rgb(24, 57, 47), true))
        page.addView(label("Tus archivos, en orden.", 17, Color.DKGRAY))
        page.addView(space(22))
        page.addView(label(
            "Para explorar carpetas y administrar archivos, Android requiere habilitar “Administrar todos los archivos” para PkFiles. La app no accede a carpetas privadas de otras aplicaciones.",
            16, Color.DKGRAY
        ))
        page.addView(space(20))
        page.addView(button("Abrir ajustes de acceso") {
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:$packageName")))
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        })
        setContentView(page)
    }

    private fun showBrowser() {
        if (!hasStorageAccess()) return showPermission()
        val start = current?.takeIf { it.exists() } ?: root
        current = start
        page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(8))
            setBackgroundColor(Color.rgb(247, 248, 245))
        }
        val heading = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        heading.addView(label("PkFiles", 25, Color.rgb(24, 57, 47), true), LinearLayout.LayoutParams(0, -2, 1f))
        heading.addView(button("Ordenar") { chooseSort() })
        heading.addView(button("+ Carpeta") { createFolder() })
        page.addView(heading)
        search = EditText(this).apply {
            hint = "Buscar en esta carpeta y subcarpetas"
            setSingleLine(true)
            textSize = 15f
            setPadding(dp(14), 0, dp(14), 0)
            setBackgroundColor(Color.WHITE)
        }
        val searchParams = LinearLayout.LayoutParams(-1, dp(48))
        searchParams.topMargin = dp(12)
        page.addView(search, searchParams)
        pathLabel = label("", 13, Color.GRAY)
        pathLabel.setPadding(0, dp(12), 0, dp(12))
        page.addView(pathLabel)
        val scroll = ScrollView(this)
        items = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(items)
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        search.addTextChangedListener(SimpleTextWatcher { refresh() })
        setContentView(page)
        refresh()
    }

    private fun refresh() {
        if (!::items.isInitialized) return
        val folder = current ?: root
        pathLabel.text = folder.absolutePath.removePrefix(root.absolutePath).ifBlank { "Almacenamiento interno" }
        val result = if (search.text.isNullOrBlank()) repository.list(folder) else repository.search(folder, search.text.toString())
        items.removeAllViews()
        result.fold(
            onSuccess = { entries ->
                val sorted = entries.sortedWith(Comparator { first, second ->
                    val directoryOrder = second.isDirectory.compareTo(first.isDirectory)
                    if (directoryOrder != 0) directoryOrder else when (sortMode) {
                        1 -> second.modified.compareTo(first.modified)
                        2 -> second.size.compareTo(first.size)
                        else -> first.name.compareTo(second.name, ignoreCase = true)
                    }
                })
                if (sorted.isEmpty()) items.addView(label("Esta carpeta está vacía", 15, Color.GRAY).apply {
                    setPadding(dp(4), dp(20), 0, dp(20))
                })
                sorted.forEach { entry -> items.addView(fileRow(entry)) }
            },
            onFailure = { showMessage(it.message ?: "No se pudo leer esta carpeta") }
        )
    }

    private fun fileRow(entry: FileEntry): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(8), dp(10))
            setBackgroundColor(Color.WHITE)
            isClickable = true
            isFocusable = true
            setOnClickListener {
                if (entry.isDirectory && search.text.isNullOrBlank()) {
                    current = entry.file
                    refresh()
                } else if (entry.isDirectory) {
                    current = entry.file
                    search.setText("")
                    refresh()
                } else openFile(entry.file)
            }
            setOnLongClickListener { selected = entry.file; showActions(entry.file); true }
        }
        val title = label((if (entry.isDirectory) "▰  " else "▫  ") + entry.name, 16, Color.rgb(35, 43, 40), entry.isDirectory)
        row.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(button("⋮") { selected = entry.file; showActions(entry.file) })
        val params = LinearLayout.LayoutParams(-1, -2)
        params.bottomMargin = dp(5)
        row.layoutParams = params
        return row
    }

    private fun showActions(file: File) {
        val actions = arrayOf("Abrir", "Compartir", "Copiar a esta carpeta", "Mover a esta carpeta", "Renombrar", "Eliminar")
        AlertDialog.Builder(this)
            .setTitle(file.name)
            .setItems(actions) { _, which ->
                when (which) {
                    0 -> if (file.isDirectory) { current = file; refresh() } else openFile(file)
                    1 -> shareFile(file)
                    2 -> chooseDestination(file, moving = false)
                    3 -> chooseDestination(file, moving = true)
                    4 -> rename(file)
                    5 -> AlertDialog.Builder(this).setTitle("¿Eliminar “${file.name}”?")
                        .setMessage("Esta acción no se puede deshacer.")
                        .setNegativeButton("Cancelar", null)
                        .setPositiveButton("Eliminar") { _, _ -> perform { repository.delete(file) } }
                        .show()
                }
            }.show()
    }

    private fun rename(file: File) {
        val input = EditText(this).apply { setText(file.name); setSelection(text.length) }
        AlertDialog.Builder(this).setTitle("Renombrar").setView(input)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Guardar") { _, _ -> perform { repository.rename(file, input.text.toString()) } }
            .show()
    }

    private fun chooseDestination(source: File, moving: Boolean) {
        var folder = current ?: root
        fun showFolders() {
            val children = folder.listFiles()?.filter { it.isDirectory && it.canRead() }.orEmpty()
                .sortedBy { it.name.lowercase() }
            val labels = children.map { "Abrir  ${it.name}" }.toTypedArray()
            AlertDialog.Builder(this)
                .setTitle("Destino: ${folder.name.ifBlank { "Almacenamiento interno" }}")
                .setItems(labels) { _, which ->
                    folder = children[which]
                    showFolders()
                }
                .setNeutralButton("Subir") { _, _ ->
                    folder.parentFile?.takeIf { it.canonicalFile.toPath().startsWith(root.toPath()) }?.let { folder = it }
                    showFolders()
                }
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Elegir esta carpeta") { _, _ ->
                    perform { if (moving) repository.move(source, folder) else repository.copy(source, folder) }
                }
                .show()
        }
        showFolders()
    }

    private fun createFolder() {
        val input = EditText(this).apply { hint = "Nombre de carpeta" }
        AlertDialog.Builder(this).setTitle("Crear carpeta").setView(input)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Crear") { _, _ -> perform { repository.createDirectory(current ?: root, input.text.toString()) } }
            .show()
    }

    private fun chooseSort() {
        AlertDialog.Builder(this).setTitle("Ordenar por")
            .setSingleChoiceItems(sortLabels, sortMode) { dialog, which ->
                sortMode = which
                dialog.dismiss()
                refresh()
            }.setNegativeButton("Cancelar", null).show()
    }

    private fun perform(operation: () -> Result<*>) {
        Thread({
            val result = operation()
            runOnUiThread {
                result.fold({ refresh() }, { showMessage(it.message ?: "No se pudo completar la acción") })
            }
        }, "PkFiles-operation").start()
    }

    private fun openFile(file: File) {
        val uri = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.files", file)
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, contentType(file))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try { startActivity(intent) } catch (_: Exception) { showMessage("No hay una app disponible para abrir este archivo") }
    }

    private fun shareFile(file: File) {
        val uri = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.files", file)
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType(contentType(file))
            .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Compartir archivo"))
    }

    private fun contentType(file: File): String = when (file.extension.lowercase()) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "pdf" -> "application/pdf"
        "mp3" -> "audio/mpeg"
        "mp4" -> "video/mp4"
        "txt", "md", "log" -> "text/plain"
        else -> "*/*"
    }

    private fun button(text: String, action: () -> Unit) = Button(this).apply {
        this.text = text
        textSize = 13f
        setTextColor(Color.rgb(23, 107, 85))
        setOnClickListener { action() }
    }

    private fun label(text: String, size: Int, color: Int, bold: Boolean = false) = TextView(this).apply {
        this.text = text
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    private fun space(height: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(height)) }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun showMessage(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    override fun onBackPressed() {
        val folder = current
        if (folder != null && folder != root) {
            current = folder.parentFile?.takeIf { it.canonicalFile.toPath().startsWith(root.toPath()) } ?: root
            refresh()
        } else super.onBackPressed()
    }
}

private class SimpleTextWatcher(private val changed: () -> Unit) : android.text.TextWatcher {
    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = changed()
    override fun afterTextChanged(s: android.text.Editable?) = Unit
}
