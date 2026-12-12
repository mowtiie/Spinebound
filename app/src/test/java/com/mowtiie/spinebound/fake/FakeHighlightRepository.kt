package com.mowtiie.spinebound.fake

import com.mowtiie.spinebound.data.repository.AddedHighlight
import com.mowtiie.spinebound.data.repository.HighlightRepository
import com.mowtiie.spinebound.domain.model.Highlight
import com.mowtiie.spinebound.domain.model.HighlightColor
import com.mowtiie.spinebound.domain.model.HighlightStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import org.readium.r2.shared.publication.Locator

class FakeHighlightRepository : HighlightRepository {
    val highlights = MutableStateFlow(emptyList<Highlight>())
    private var lastId = 0L

    override fun observe(bookId: Long): Flow<List<Highlight>> =
        highlights.map { all -> all.filter { it.bookId == bookId }.sortedBy { it.progression } }

    override fun observeAll(): Flow<List<Highlight>> = highlights

    override suspend fun add(
        bookId: Long,
        locator: Locator,
        text: String,
        color: HighlightColor,
        note: String?,
        style: HighlightStyle
    ): AddedHighlight {
        highlights.value.firstOrNull {
            it.bookId == bookId && it.locator == locator
        }?.let { return AddedHighlight(it.id, isNew = false) }
        val progression = locator.locations.totalProgression?.toFloat() ?: 0f
        val added = Highlight(++lastId, bookId, locator, text, color, note, progression, createdAt = 1, style = style)
        highlights.update { it + added }
        return AddedHighlight(added.id, isNew = true)
    }

    override suspend fun setColor(id: Long, color: HighlightColor) =
        highlights.update { all -> all.map { if (it.id == id) it.copy(color = color) else it } }

    override suspend fun setStyle(id: Long, style: HighlightStyle) =
        highlights.update { all -> all.map { if (it.id == id) it.copy(style = style) else it } }

    override suspend fun setNote(id: Long, note: String?) = highlights.update { all ->
        all.map { if (it.id == id) it.copy(note = note?.trim()?.ifEmpty { null }) else it }
    }

    override suspend fun delete(highlights: List<Highlight>) = this.highlights.update { it - highlights.toSet() }

    override suspend fun restore(highlights: List<Highlight>) = this.highlights.update { it + highlights }
}
