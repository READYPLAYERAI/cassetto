package com.readyplayerai.cassetto.ui.detail

import androidx.annotation.StringRes
import com.readyplayerai.cassetto.R
import com.readyplayerai.cassetto.data.bookmarks.BookmarkDetail
import com.readyplayerai.cassetto.data.remote.ApiException

enum class DetailError { CONNECTION, UNAUTHORIZED, SERVER, UNKNOWN }

enum class DetailSheet { DETAILS, NOTE, SUMMARY }

enum class NoteSaveStatus { IDLE, SAVING, SAVED, ERROR }

sealed interface SummaryUiState {
    data object Idle : SummaryUiState
    data object Loading : SummaryUiState
    data class Done(val text: String) : SummaryUiState
    data class Error(@StringRes val messageRes: Int) : SummaryUiState
}

data class DetailMessage(@StringRes val resId: Int)

data class BookmarkDetailUiState(
    val isLoading: Boolean = true,
    val error: DetailError? = null,
    val detail: BookmarkDetail? = null,
    val noteDraft: String = "",
    val noteStatus: NoteSaveStatus = NoteSaveStatus.IDLE,
    val isFavouriteUpdating: Boolean = false,
    val isArchiving: Boolean = false,
    val isDeleting: Boolean = false,
    val summary: SummaryUiState = SummaryUiState.Idle,
    val openSheet: DetailSheet? = null,
    val message: DetailMessage? = null,
    val exit: Boolean = false,
)

/**
 * Picks the summary error message. Karakeep answers a summarize request with
 * HTTP 400 and "No inference client configured" when the server has no AI
 * provider, which the user can fix in Karakeep's settings; everything else is
 * a generic failure.
 */
@StringRes
internal fun Throwable.toSummaryErrorRes(): Int = when (this) {
    is ApiException.BadRequest ->
        if (detail?.contains("inference", ignoreCase = true) == true) {
            R.string.detail_summary_not_configured
        } else {
            R.string.detail_summary_error
        }
    else -> R.string.detail_summary_error
}
