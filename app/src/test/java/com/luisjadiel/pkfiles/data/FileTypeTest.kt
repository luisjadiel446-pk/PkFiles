package com.luisjadiel.pkfiles.data

import org.junit.Assert.assertEquals
import org.junit.Test

class FileTypeTest {
    @Test fun mapsExtensionsIgnoringCase() {
        assertEquals(FileType.PDF, FileType.ofExtension("PDF"))
        assertEquals(FileType.SHEET, FileType.ofExtension("xlsx"))
        assertEquals(FileType.SLIDES, FileType.ofExtension("pptx"))
        assertEquals(FileType.CODE, FileType.ofExtension("kt"))
        assertEquals(FileType.EBOOK, FileType.ofExtension("epub"))
        assertEquals(FileType.GIF, FileType.ofExtension("gif"))
        assertEquals(FileType.OTHER, FileType.ofExtension("xyz"))
        assertEquals(FileType.OTHER, FileType.ofExtension(""))
    }
}
