package com.luisjadiel.pkfiles.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RestrictedPathsTest {
    @Test fun allowsDataAndObbOnInternalAndCard() {
        assertTrue(RestrictedPaths.isAllowed("/storage/emulated/0/Android/data"))
        assertTrue(RestrictedPaths.isAllowed("/storage/emulated/0/Android/obb/com.juego/main.obb"))
        assertTrue(RestrictedPaths.isAllowed("/storage/1A2B-3C4D/Android/data/app"))
    }

    @Test fun rejectsEverythingElse() {
        assertFalse(RestrictedPaths.isAllowed("/data/data/com.banco"))
        assertFalse(RestrictedPaths.isAllowed("/storage/emulated/0/Android"))
        assertFalse(RestrictedPaths.isAllowed("/storage/emulated/0/Android/media"))
        assertFalse(RestrictedPaths.isAllowed("/storage/emulated/0/Android/datax"))
        assertFalse(RestrictedPaths.isAllowed("/storage/emulated/0/Android/data/../../DCIM"))
    }

    @Test fun sharedRootAndBaseFolders() {
        assertTrue(RestrictedPaths.isShared("/storage/emulated/0/Download"))
        assertFalse(RestrictedPaths.isShared("/data/data/x"))
        assertTrue(RestrictedPaths.isBase("/storage/emulated/0/Android/obb"))
        assertFalse(RestrictedPaths.isBase("/storage/emulated/0/Android/data/app"))
        assertEquals(java.io.File("/storage/emulated/0"), RestrictedPaths.rootOf(java.io.File("/storage/emulated/0/Android/data/a")))
    }

    @Test fun entryRoundTripKeepsOddNames() {
        val item = RestrictedItem("a\tb c.txt", false, 12L, 34L)
        assertEquals(item, RestrictedPaths.decode(RestrictedPaths.encode(item)))
        assertNull(RestrictedPaths.decode("basura"))
    }
}
