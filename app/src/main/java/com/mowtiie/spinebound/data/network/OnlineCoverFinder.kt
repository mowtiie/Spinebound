package com.mowtiie.spinebound.data.network

import com.mowtiie.spinebound.domain.model.CoverProvider
import com.mowtiie.spinebound.domain.model.CoverQuery
import javax.inject.Inject

// The places the app can go online to, and only when the reader asks for a cover.
interface OnlineCoverFinder {
    // Looks the book up at one provider. Only what is in the query is sent, and only to that provider.
    suspend fun find(provider: CoverProvider, query: CoverQuery): FetchedCover

    // A picture at an address the reader typed.
    suspend fun fetch(link: String): FetchedCover
}

class DefaultOnlineCoverFinder @Inject constructor(
    private val http: CoverHttpClient,
    private val openLibrary: OpenLibraryCoverSource,
    private val appleBooks: AppleBooksCoverSource
) : OnlineCoverFinder {
    override suspend fun find(provider: CoverProvider, query: CoverQuery): FetchedCover = when (provider) {
        CoverProvider.OPEN_LIBRARY -> openLibrary.find(query)
        CoverProvider.APPLE_BOOKS -> appleBooks.find(query)
    }

    override suspend fun fetch(link: String): FetchedCover = http.image(link.trim())
}
