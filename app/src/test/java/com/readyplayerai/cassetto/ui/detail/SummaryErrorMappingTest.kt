package com.readyplayerai.cassetto.ui.detail

import com.readyplayerai.cassetto.R
import com.readyplayerai.cassetto.data.remote.ApiException
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Test

class SummaryErrorMappingTest {

    @Test
    fun `missing inference provider maps to its own message`() {
        val error = ApiException.BadRequest("""{"message":"No inference client configured"}""")
        assertEquals(R.string.detail_summary_not_configured, error.toSummaryErrorRes())
    }

    @Test
    fun `other bad requests map to the generic message`() {
        assertEquals(
            R.string.detail_summary_error,
            ApiException.BadRequest("bad").toSummaryErrorRes(),
        )
    }

    @Test
    fun `network failures map to the generic message`() {
        assertEquals(
            R.string.detail_summary_error,
            ApiException.Network(IOException()).toSummaryErrorRes(),
        )
    }
}
