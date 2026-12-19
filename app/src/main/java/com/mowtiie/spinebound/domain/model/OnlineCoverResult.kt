package com.mowtiie.spinebound.domain.model

sealed interface OnlineCoverResult {
    // The picture, kept as a file the editor can show and save like one the reader chose; a content URI.
    data class Found(val source: String) : OnlineCoverResult

    data object NotFound : OnlineCoverResult

    // The service could not be reached, or answered with something that is not a cover.
    data object Failed : OnlineCoverResult
}
