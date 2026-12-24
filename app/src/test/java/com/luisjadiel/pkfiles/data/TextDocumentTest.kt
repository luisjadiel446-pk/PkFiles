package com.luisjadiel.pkfiles.data

import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class TextDocumentTest {
    private lateinit var dir: File
    @Before fun setUp() { dir = Files.createTempDirectory("pkfiles-txt").toFile() }
    @After fun tearDown() { dir.deleteRecursively() }
    private fun file(name: String, bytes: ByteArray) = File(dir, name).apply { writeBytes(bytes) }

    @Test fun readsUtf8AndLatin1() {
        assertEquals(listOf("año", "dos"), TextDocument.read(file("a.txt", "año\r\ndos\n".toByteArray())).lines)
        assertEquals(listOf("año"), TextDocument.read(file("b.txt", "año".toByteArray(Charsets.ISO_8859_1))).lines)
    }

    @Test fun truncatesLargeFilesWithoutBreakingUtf8() {
        val doc = TextDocument.read(file("c.txt", "ñññ".toByteArray()), maxBytes = 3)
        assertTrue(doc.truncated)
        assertEquals(listOf("ñ"), doc.lines)
    }

    @Test fun detectsBinaryAndSplitsVeryLongLines() {
        assertTrue(TextDocument.read(file("d.bin", byteArrayOf(1, 0, 2))).binary)
        assertEquals(listOf(2000, 2000, 500), TextDocument.read(file("e.txt", "a".repeat(4500).toByteArray())).lines.map { it.length })
    }

    @Test fun recognisesKinds() {
        assertEquals(ViewerKind.IMAGE, ViewerKind.of(File("a.JPG")))
        assertEquals(ViewerKind.MEDIA, ViewerKind.of(File("a.mp4")))
        assertEquals(ViewerKind.MEDIA, ViewerKind.of(File("a.mp3")))
        assertEquals(ViewerKind.TEXT, ViewerKind.of(File("Main.kt")))
        assertEquals(ViewerKind.TEXT, ViewerKind.of(File(".gitignore")))
        assertEquals(ViewerKind.ZIP, ViewerKind.of(File("a.zip")))
        assertEquals(ViewerKind.PDF, ViewerKind.of(File("a.pdf")))
        assertEquals(ViewerKind.EXTERNAL, ViewerKind.of(File("a.docx")))
    }

    private fun kinds(lines: List<String>, ext: String) =
        SyntaxHighlighter.highlight(lines, ext).mapIndexed { i, spans -> spans.map { it.kind to lines[i].substring(it.start, it.end) } }

    @Test fun highlightsKeywordsStringsNumbersAndComments() {
        assertEquals(
            listOf(listOf(TokenKind.KEYWORD to "val", TokenKind.STRING to "\"a // b\"", TokenKind.NUMBER to "12", TokenKind.COMMENT to "// fin")),
            kinds(listOf("val x = \"a // b\" + 12 // fin"), "kt")
        )
        assertEquals(listOf(listOf(TokenKind.COMMENT to "# nota")), kinds(listOf("x # nota"), "py"))
    }

    @Test fun blockCommentsSpanLines() {
        assertEquals(
            listOf(listOf(TokenKind.COMMENT to "/* uno"), listOf(TokenKind.COMMENT to "dos */", TokenKind.KEYWORD to "val")),
            kinds(listOf("/* uno", "dos */ val"), "java")
        )
        assertEquals(listOf(emptyList<Pair<TokenKind, String>>()), kinds(listOf("val x // 1"), "txt"))
    }
}
