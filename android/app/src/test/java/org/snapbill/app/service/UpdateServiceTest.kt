package org.snapbill.app.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateServiceTest {
    @Test
    fun detectsNewerVersion() {
        assertTrue(UpdateService.compareVersions("1.0.8", "1.0.7") > 0)
    }

    @Test
    fun treatsEqualAndPrefixedVersionsAsSame() {
        assertEquals(0, UpdateService.compareVersions("1.0.8", "v1.0.8"))
    }

    @Test
    fun comparesVersionSegmentsNumerically() {
        assertTrue(UpdateService.compareVersions("1.0.10", "1.0.9") > 0)
    }
}
