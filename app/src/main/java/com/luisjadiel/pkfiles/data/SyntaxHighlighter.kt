package com.luisjadiel.pkfiles.data

enum class TokenKind { KEYWORD, STRING, NUMBER, COMMENT }

/** `end` no está incluido. */
data class TokenSpan(val start: Int, val end: Int, val kind: TokenKind)

/** Resaltado sencillo, línea a línea, de los lenguajes más comunes. */
object SyntaxHighlighter {
    private class Language(val line: List<String>, val blockStart: String?, val blockEnd: String?, val keywords: Boolean)

    private val cLike = Language(listOf("//"), "/*", "*/", true)
    private val hash = Language(listOf("#"), null, null, true)
    private val markup = Language(emptyList(), "<!--", "-->", false)
    private val sql = Language(listOf("--"), "/*", "*/", true)
    private val data = Language(emptyList(), null, null, true)

    private val languages: Map<String, Language> = buildMap {
        "kt kts java js mjs ts tsx jsx c h cpp hpp cs go rs swift dart php gradle vue".split(' ').forEach { put(it, cLike) }
        "py sh yaml yml toml properties rb ps1 gitignore conf".split(' ').forEach { put(it, hash) }
        "xml html htm".split(' ').forEach { put(it, markup) }
        put("css", Language(emptyList(), "/*", "*/", false))
        put("sql", sql)
        put("json", data)
    }

    private val keywords = ("abstract as async await break by case catch class const continue data def default do elif else enum " +
        "export extends false final finally fn for from fun func function if implements import in interface internal is let match " +
        "new nil not null object of or and override package private protected public pub return select self static struct super " +
        "suspend switch this throw throws trait true try type typeof val var void when where while with yield None True False " +
        "SELECT FROM WHERE INSERT UPDATE DELETE CREATE TABLE JOIN ON INTO VALUES int float double long boolean char string").split(' ').toSet()

    fun highlight(lines: List<String>, extension: String): List<List<TokenSpan>> {
        val language = languages[extension.lowercase()] ?: return lines.map { emptyList() }
        var inBlock = false
        return lines.map { line ->
            val spans = ArrayList<TokenSpan>()
            var i = 0
            if (inBlock) {
                val end = line.indexOf(language.blockEnd!!)
                i = if (end < 0) line.length else end + language.blockEnd.length
                inBlock = end < 0
                if (i > 0) spans += TokenSpan(0, i, TokenKind.COMMENT)
            }
            while (i < line.length) {
                val c = line[i]
                if (language.blockStart != null && line.startsWith(language.blockStart, i)) {
                    val end = line.indexOf(language.blockEnd!!, i + language.blockStart.length)
                    val stop = if (end < 0) line.length else end + language.blockEnd.length
                    inBlock = end < 0
                    spans += TokenSpan(i, stop, TokenKind.COMMENT); i = stop
                } else if (language.line.any { line.startsWith(it, i) }) {
                    spans += TokenSpan(i, line.length, TokenKind.COMMENT); i = line.length
                } else if (c == '"' || c == '\'' || c == '`') {
                    var j = i + 1
                    while (j < line.length && line[j] != c) j += if (line[j] == '\\') 2 else 1
                    val stop = minOf(j + 1, line.length)
                    spans += TokenSpan(i, stop, TokenKind.STRING); i = stop
                } else if (c.isLetter() || c == '_') {
                    var j = i
                    while (j < line.length && (line[j].isLetterOrDigit() || line[j] == '_')) j++
                    if (language.keywords && line.substring(i, j) in keywords) spans += TokenSpan(i, j, TokenKind.KEYWORD)
                    i = j
                } else if (c.isDigit()) {
                    var j = i
                    while (j < line.length && (line[j].isLetterOrDigit() || line[j] == '.')) j++
                    spans += TokenSpan(i, j, TokenKind.NUMBER); i = j
                } else i++
            }
            spans
        }
    }
}
