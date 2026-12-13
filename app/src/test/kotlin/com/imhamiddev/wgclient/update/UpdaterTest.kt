package com.imhamiddev.wgclient.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {
    @Test fun versionComparisonIsNumericPerSegment() {
        assertTrue(Updater.isNewer("1.10.0", "1.9.2"))
        assertTrue(Updater.isNewer("v1.1.0", "1.0.9"))
        assertTrue(Updater.isNewer("2", "1.9.9"))
        assertFalse(Updater.isNewer("1.1.0", "1.1.0"))
        assertFalse(Updater.isNewer("v1.1.0", "1.1.0"))
        assertFalse(Updater.isNewer("1.0.9", "1.1.0"))
    }

    @Test fun checksumParsingMatchesByFileName() {
        val listing = "AAAA1111  dist/other.apk\nBBBB2222  dist/wireguard-android-client-universal.apk\n"
        assertEquals("bbbb2222", Updater.parseChecksum(listing, "wireguard-android-client-universal.apk"))
        assertNull(Updater.parseChecksum(listing, "missing.apk"))
    }
}
