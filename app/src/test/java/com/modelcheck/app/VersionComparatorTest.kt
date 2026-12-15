package com.modelcheck.app

import com.modelcheck.app.data.VersionComparator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionComparatorTest {

    @Test
    fun betaIncrementsCompareCorrectly() {
        assertTrue(VersionComparator.isNewer("v1.2.0-beta.2", "1.2.0-beta.1"))
        assertTrue(VersionComparator.isNewer("v1.2.0-beta.10", "1.2.0-beta.2"))
        assertFalse(VersionComparator.isNewer("v1.2.0-beta.1", "1.2.0-beta.2"))
        assertFalse(VersionComparator.isNewer("v1.2.0-beta.2", "1.2.0-beta.2"))
    }

    @Test
    fun stableBeatsPrereleaseOfSameVersion() {
        assertTrue(VersionComparator.isNewer("v1.2.0", "1.2.0-beta.2"))
        assertTrue(VersionComparator.isNewer("v1.2.0-rc.1", "1.2.0-beta.9"))
        assertTrue(VersionComparator.isNewer("v1.2.0", "1.2.0-rc.1"))
        assertFalse(VersionComparator.isNewer("v1.2.0-beta.3", "1.2.0"))
    }

    @Test
    fun nextMinorOrPatchBetaBeatsCurrentStable() {
        assertTrue(VersionComparator.isNewer("v1.2.1-beta.1", "1.2.0"))
        assertTrue(VersionComparator.isNewer("v1.3.0-alpha.1", "1.2.9"))
        assertFalse(VersionComparator.isNewer("v1.2.0-beta.2", "1.2.0-beta.2-debug"))
    }
}
