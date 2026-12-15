package com.readyplayerai.cassetto.data.remote

import com.readyplayerai.cassetto.data.remote.dto.BookmarkDto
import com.readyplayerai.cassetto.data.remote.dto.SummarizeResponseDto
import com.readyplayerai.cassetto.data.remote.dto.isFailure
import com.readyplayerai.cassetto.data.remote.dto.isPending
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Karakeep's summarize endpoint answers with the tRPC payload
 * `{"summary":"…"}` even though the OpenAPI spec documents a bookmark, so both
 * shapes have to decode and "no summary yet" must be told apart from failure.
 */
class SummarizeResponseTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    private fun decode(body: String): SummarizeResponseDto =
        json.decodeFromString(SummarizeResponseDto.serializer(), body)

    @Test
    fun `tRPC payload with summary decodes`() {
        val dto = decode("""{"summary":"A short overview."}""")
        assertEquals("A short overview.", dto.summary)
        assertFalse(dto.isPending)
        assertFalse(dto.isFailure)
    }

    @Test
    fun `tRPC payload with bookmark id decodes`() {
        val dto = decode("""{"bookmarkId":"bm_1","summary":"A short overview."}""")
        assertEquals("bm_1", dto.bookmarkId)
        assertEquals("A short overview.", dto.summary)
    }

    @Test
    fun `bookmark shaped pending response is pending`() {
        val dto = decode(
            """{"id":"bm_1","summarizationStatus":"pending","summary":null}""",
        )
        assertEquals("bm_1", dto.id)
        assertTrue(dto.isPending)
        assertFalse(dto.isFailure)
    }

    @Test
    fun `empty summary without status is pending`() {
        assertTrue(decode("""{"summary":""}""").isPending)
    }

    @Test
    fun `failure status is not pending`() {
        val dto = decode("""{"summary":null,"summarizationStatus":"failure"}""")
        assertTrue(dto.isFailure)
        assertFalse(dto.isPending)
    }

    @Test
    fun `bookmark with summarization status decodes`() {
        val body =
            """{"id":"bm_1","createdAt":"2026-10-26T22:19:34.000Z","summarizationStatus":"success","summary":"Done."}"""
        val dto = json.decodeFromString(BookmarkDto.serializer(), body)
        assertEquals("success", dto.summarizationStatus)
        assertEquals("Done.", dto.summary)
    }
}
