package com.acf.standalone.studio.photo

import com.acf.standalone.v9.engine.NexoraV9AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioM4cTest {

    @Test
    fun historyStackUndoRedoAndBoundWorkCorrectly() {
        val stack = StudioHistoryStack<Int>(maxSteps = 3)
        assertFalse(stack.canUndo)
        assertFalse(stack.canRedo)
        assertNull(stack.undo(0))

        stack.push(1)
        stack.push(2)
        stack.push(3)
        stack.push(4) // evicts 1
        assertTrue(stack.canUndo)

        assertEquals(4, stack.undo(5))
        assertEquals(3, stack.undo(4))
        assertEquals(2, stack.undo(3))
        assertNull(stack.undo(2)) // 1 was evicted

        assertEquals(3, stack.redo(2))
        assertTrue(stack.canRedo)
        stack.push(99) // clears redo
        assertFalse(stack.canRedo)
    }

    @Test
    fun exportResolutionLabelIncludes2kAndAllPresets() {
        assertEquals("480P", NexoraV9AppSettings.exportResolutionLabel(480))
        assertEquals("720P", NexoraV9AppSettings.exportResolutionLabel(720))
        assertEquals("1080P", NexoraV9AppSettings.exportResolutionLabel(1080))
        assertEquals("2K", NexoraV9AppSettings.exportResolutionLabel(1440))
        assertEquals("4K", NexoraV9AppSettings.exportResolutionLabel(2160))
    }
}
