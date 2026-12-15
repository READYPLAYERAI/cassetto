package com.readyplayerai.cassetto.data.bookmarks

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BookmarkChangeBusTest {

    @Test
    fun `publishes archived and deleted changes in order`() = runTest {
        val bus = BookmarkChangeBus()
        val received = mutableListOf<BookmarkChange>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            bus.changes.collect { received += it }
        }

        bus.publishArchived("b1", "First")
        bus.publishDeleted("b2")

        assertEquals(2, received.size)
        assertEquals(BookmarkChange.Archived("b1", "First"), received[0])
        assertEquals(BookmarkChange.Deleted("b2"), received[1])
    }

    @Test
    fun `publishArchived sets a pending undo with a fresh token`() = runTest {
        val bus = BookmarkChangeBus()

        bus.publishArchived("b1", "First")
        val first = bus.undo.value
        bus.publishArchived("b1", "First")
        val second = bus.undo.value

        assertEquals("b1", first?.bookmarkId)
        assertEquals("First", first?.title)
        assertNotEquals(first?.token, second?.token)
    }

    @Test
    fun `clearUndo ignores a stale token`() = runTest {
        val bus = BookmarkChangeBus()
        bus.publishArchived("b1", "First")
        val stale = bus.undo.value?.token ?: error("no undo")
        bus.publishArchived("b2", "Second")

        bus.clearUndo(stale)

        assertEquals("b2", bus.undo.value?.bookmarkId)
    }

    @Test
    fun `clearUndo clears the current token`() = runTest {
        val bus = BookmarkChangeBus()
        bus.publishArchived("b1", "First")
        val current = bus.undo.value?.token ?: error("no undo")

        bus.clearUndo(current)

        assertNull(bus.undo.value)
        assertTrue(bus.undo.value == null)
    }
}
