package com.luisjadiel.pkfiles.data

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Test

class FileCategoryTest {
    @Test fun classifiesByExtensionIgnoringCase() {
        assertEquals(FileCategory.IMAGES, FileCategory.of(File("A.JPG")))
        assertEquals(FileCategory.VIDEOS, FileCategory.of(File("v.mp4")))
        assertEquals(FileCategory.AUDIO, FileCategory.of(File("s.mp3")))
        assertEquals(FileCategory.DOCUMENTS, FileCategory.of(File("d.pdf")))
        assertEquals(FileCategory.APK, FileCategory.of(File("x.apk")))
        assertEquals(FileCategory.ARCHIVES, FileCategory.of(File("z.zip")))
        assertEquals(FileCategory.OTHER, FileCategory.of(File("noext")))
    }

    @Test fun directoriesAreOther() {
        val dir = Files.createTempDirectory("photos.jpg").toFile()
        try { assertEquals(FileCategory.OTHER, FileCategory.of(dir)) } finally { dir.delete() }
    }
}
