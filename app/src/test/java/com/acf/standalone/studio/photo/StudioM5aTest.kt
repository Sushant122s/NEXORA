package com.acf.standalone.studio.photo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class StudioM5aTest {

    @Test
    fun duplicatedLayersGetFreshIdAndSlightOffset() {
        val t1 = PhotoTextLayer(text = "Hello", xNorm = 0.5f, yNorm = 0.5f)
        val t2 = t1.copy(
            id = java.util.UUID.randomUUID().toString(),
            xNorm = (t1.xNorm + 0.04f).coerceIn(0.05f, 0.95f),
            yNorm = (t1.yNorm + 0.04f).coerceIn(0.05f, 0.95f)
        )
        assertNotEquals(t1.id, t2.id)
        assertEquals(t1.text, t2.text)
        assertEquals(0.54f, t2.xNorm, 1e-4f)

        val s1 = PhotoShapeLayer(kind = PhotoShapeKind.STAR, xNorm = 0.94f, yNorm = 0.94f)
        val s2 = s1.copy(
            id = java.util.UUID.randomUUID().toString(),
            xNorm = (s1.xNorm + 0.04f).coerceIn(0.05f, 0.95f),
            yNorm = (s1.yNorm + 0.04f).coerceIn(0.05f, 0.95f)
        )
        assertNotEquals(s1.id, s2.id)
        assertEquals(0.95f, s2.xNorm, 1e-4f)
    }
}
