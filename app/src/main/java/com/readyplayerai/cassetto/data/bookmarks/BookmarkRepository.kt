package com.readyplayerai.cassetto.data.bookmarks

import com.readyplayerai.cassetto.data.remote.ApiException
import com.readyplayerai.cassetto.data.remote.KarakeepApi
import com.readyplayerai.cassetto.data.remote.dto.BookmarkDto
import com.readyplayerai.cassetto.data.remote.dto.UpdateBookmarkRequest
import com.readyplayerai.cassetto.data.remote.dto.isFailure
import com.readyplayerai.cassetto.data.settings.SettingsRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

@Singleton
class BookmarkRepository @Inject constructor(
    private val settings: SettingsRepository,
    private val api: KarakeepApi,
) {

    suspend fun list(cursor: String? = null): BookmarksPage {
        val (serverAddress, apiKey) = credentials()
        return api.listBookmarks(
            serverAddress = serverAddress,
            apiKey = apiKey,
            cursor = cursor,
            archived = false,
        ).toPage()
    }

    suspend fun listInList(listId: String, cursor: String? = null): BookmarksPage {
        val (serverAddress, apiKey) = credentials()
        return api.getListBookmarks(
            serverAddress = serverAddress,
            apiKey = apiKey,
            listId = listId,
            cursor = cursor,
            archived = false,
        ).toPage()
    }

    suspend fun search(
        query: String,
        cursor: String? = null,
        sortOrder: String = "desc",
    ): BookmarksPage {
        val (serverAddress, apiKey) = credentials()
        val page = api.searchBookmarks(
            serverAddress = serverAddress,
            apiKey = apiKey,
            query = query,
            cursor = cursor,
            sortOrder = sortOrder,
        ).toPage()
        // Karakeep's search endpoint has no archived filter, so it is applied here.
        return page.copy(bookmarks = page.bookmarks.excludingArchived())
    }

    suspend fun detail(bookmarkId: String): BookmarkDetail {
        val (serverAddress, apiKey) = credentials()
        val dto = api.getBookmark(
            serverAddress = serverAddress,
            apiKey = apiKey,
            bookmarkId = bookmarkId,
        )
        val content = dto.content
        val html = content?.htmlContent
        val text = content?.text
        val baseUrl = content?.url?.takeIf { it.isNotBlank() }
            ?: content?.sourceUrl?.takeIf { it.isNotBlank() }

        val parsed = when {
            content?.type == "link" && !html.isNullOrBlank() ->
                parseReader { ReaderParser.parseHtml(html, baseUrl, dto.title) }
            content?.type == "text" && !text.isNullOrBlank() ->
                parseReader { ReaderParser.parseMarkdown(text) }
            else -> null
        }

        val reader = if (parsed != null && !parsed.isEmpty) {
            parsed
        } else {
            val fallback = readableText(serverAddress, apiKey, bookmarkId, dto)
            parseReader { ReaderParser.parsePlainText(fallback) }
        }
        return dto.toBookmarkDetail(reader)
    }

    private suspend fun readableText(
        serverAddress: String,
        apiKey: String,
        bookmarkId: String,
        dto: BookmarkDto,
    ): String = try {
        api.getReadableContent(
            serverAddress = serverAddress,
            apiKey = apiKey,
            bookmarkId = bookmarkId,
        ).content
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        // Reader text is optional; show the rest of the bookmark without it.
        dto.content?.text.orEmpty()
    }

    private suspend fun parseReader(block: () -> ReaderDocument): ReaderDocument =
        withContext(Dispatchers.Default) {
            runCatching(block).getOrElse { ReaderDocument.Empty }
        }

    suspend fun setFavourite(bookmarkId: String, favourited: Boolean): Boolean {
        val (serverAddress, apiKey) = credentials()
        return api.updateBookmark(
            serverAddress = serverAddress,
            apiKey = apiKey,
            bookmarkId = bookmarkId,
            request = UpdateBookmarkRequest(favourited = favourited),
        ).favourited
    }

    suspend fun updateNote(bookmarkId: String, note: String): String? {
        val (serverAddress, apiKey) = credentials()
        return api.updateBookmark(
            serverAddress = serverAddress,
            apiKey = apiKey,
            bookmarkId = bookmarkId,
            request = UpdateBookmarkRequest(note = note),
        ).note
    }

    suspend fun setArchived(bookmarkId: String, archived: Boolean): Boolean {
        val (serverAddress, apiKey) = credentials()
        return api.updateBookmark(
            serverAddress = serverAddress,
            apiKey = apiKey,
            bookmarkId = bookmarkId,
            request = UpdateBookmarkRequest(archived = archived),
        ).archived
    }

    suspend fun delete(bookmarkId: String) {
        val (serverAddress, apiKey) = credentials()
        api.deleteBookmark(
            serverAddress = serverAddress,
            apiKey = apiKey,
            bookmarkId = bookmarkId,
        )
    }

    /**
     * Requests a summary. Karakeep answers with `{"summary":"…"}` when it ran
     * inference synchronously; servers that attach summaries asynchronously
     * (as the published API description says) answer without one, so the
     * bookmark is polled until the summary lands or the server reports failure.
     */
    suspend fun summarize(bookmarkId: String): String? {
        val (serverAddress, apiKey) = credentials()
        val response = api.summarizeBookmark(
            serverAddress = serverAddress,
            apiKey = apiKey,
            bookmarkId = bookmarkId,
        )
        response.summary?.takeIf { it.isNotBlank() }?.let { return it }
        if (response.isFailure) return null

        repeat(SUMMARY_POLL_ATTEMPTS) {
            delay(SUMMARY_POLL_DELAY_MS)
            val dto = api.getBookmark(
                serverAddress = serverAddress,
                apiKey = apiKey,
                bookmarkId = bookmarkId,
                includeContent = false,
            )
            dto.summary?.takeIf { it.isNotBlank() }?.let { return it }
            if (dto.summarizationStatus == "failure") return null
        }
        return null
    }

    private suspend fun credentials(): Pair<String, String> {
        val serverAddress = settings.serverAddress.first()
        val apiKey = settings.apiKey.first()
        if (apiKey.isNullOrBlank()) throw ApiException.Unauthorized
        return serverAddress to apiKey
    }

    companion object {
        const val SUMMARY_POLL_ATTEMPTS = 20
        const val SUMMARY_POLL_DELAY_MS = 1_500L
    }
}
