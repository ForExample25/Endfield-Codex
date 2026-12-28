package com.fem.endfield_codex

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionAndSearchTest {
    @Test fun releaseStages() {
        assertTrue(AppUpdateRepository.isNewer("v0.1.0", "0.1.0-beta"))
        assertTrue(AppUpdateRepository.isNewer("v0.1.0-beta.2", "0.1.0-beta"))
        assertFalse(AppUpdateRepository.isNewer("v0.1.0-beta", "0.1.0"))
        assertFalse(AppUpdateRepository.isNewer("Endfield-Codex-Beta-0.1.0.apk", "0.1.0-beta"))
    }

    @Test fun persianSearch() {
        assertEquals(searchKey("تیم‌سازی"), searchKey("تيم سازي"))
    }
}
