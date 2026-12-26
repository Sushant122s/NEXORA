package com.acf.standalone.v9.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoraProjectPersistenceKeyTest {

    @Test
    fun testSafeProjectFileNameIsDeterministicAndCollisionResistant() {
        val key1 = "content://media/external/video/media/101"
        val key2 = "content://media/external/video/media/102"
        val f1a = NexoraProjectPersistence.safeProjectFileName(key1)
        val f1b = NexoraProjectPersistence.safeProjectFileName(key1)
        val f2 = NexoraProjectPersistence.safeProjectFileName(key2)

        assertEquals(f1a, f1b)
        assertNotEquals(f1a, f2)
        assertTrue(f1a.startsWith("proj_") && f1a.endsWith(".json"))
        assertFalse(f1a.contains("-"))
    }

    @Test
    fun testLegacyProjectFileNameNeverNegative() {
        val minHash = "polygenelubricants"
        assertEquals(Int.MIN_VALUE, minHash.hashCode())
        val legacy = NexoraProjectPersistence.legacyProjectFileName(minHash)
        assertFalse("Legacy filename must not contain negative sign: $legacy", legacy.contains("-"))
        assertTrue(legacy.startsWith("proj_") && legacy.endsWith(".json"))
    }
}
