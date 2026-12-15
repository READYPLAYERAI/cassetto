package com.readyplayerai.cassetto.data.bookmarks

import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** A bookmark that left the feed because it was archived or deleted. */
sealed interface BookmarkChange {
    val bookmarkId: String

    data class Archived(
        override val bookmarkId: String,
        val title: String,
    ) : BookmarkChange

    data class Deleted(override val bookmarkId: String) : BookmarkChange
}

/**
 * A pending archive that can still be undone. [token] is unique per archive so
 * a dismissal for an older archive cannot clear a newer one.
 */
data class ArchiveUndo(
    val bookmarkId: String,
    val title: String,
    val token: Long,
)

/**
 * In-memory, app-wide bus for bookmarks that left a feed. The reader publishes;
 * the feed view models consume and drop the row without waiting for a refetch.
 */
@Singleton
class BookmarkChangeBus @Inject constructor() {

    private val _changes = MutableSharedFlow<BookmarkChange>(
        extraBufferCapacity = 32,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val changes: SharedFlow<BookmarkChange> = _changes.asSharedFlow()

    private val _undo = MutableStateFlow<ArchiveUndo?>(null)
    val undo: StateFlow<ArchiveUndo?> = _undo.asStateFlow()

    private val tokens = AtomicLong(0)

    fun publishArchived(bookmarkId: String, title: String) {
        _changes.tryEmit(BookmarkChange.Archived(bookmarkId, title))
        _undo.value = ArchiveUndo(bookmarkId, title, tokens.incrementAndGet())
    }

    fun publishDeleted(bookmarkId: String) {
        _changes.tryEmit(BookmarkChange.Deleted(bookmarkId))
    }

    fun clearUndo(token: Long) {
        _undo.update { current -> if (current?.token == token) null else current }
    }
}
