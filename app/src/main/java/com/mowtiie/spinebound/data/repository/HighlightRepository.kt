package com.mowtiie.spinebound.data.repository

import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.data.db.Converters
import com.mowtiie.spinebound.data.db.dao.HighlightDao
import com.mowtiie.spinebound.data.db.entity.HighlightEntity
import com.mowtiie.spinebound.domain.model.Highlight
import com.mowtiie.spinebound.domain.model.HighlightColor
import com.mowtiie.spinebound.domain.model.HighlightStyle
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.readium.r2.shared.publication.Locator

interface HighlightRepository {
    // In reading order.
    fun observe(bookId: Long): Flow<List<Highlight>>

    // Every book's, in no set order.
    fun observeAll(): Flow<List<Highlight>>

    suspend fun add(
        bookId: Long,
        locator: Locator,
        text: String,
        color: HighlightColor,
        note: String? = null,
        style: HighlightStyle = HighlightStyle.HIGHLIGHT
    ): AddedHighlight

    suspend fun setColor(id: Long, color: HighlightColor)

    suspend fun setStyle(id: Long, style: HighlightStyle)

    // A blank note takes the note away.
    suspend fun setNote(id: Long, note: String?)

    suspend fun delete(highlights: List<Highlight>)

    // Puts deleted highlights back as they were.
    suspend fun restore(highlights: List<Highlight>)
}

// isNew is false when this exact passage was already marked: the id is then the one that was there.
data class AddedHighlight(val id: Long, val isNew: Boolean)

class DefaultHighlightRepository @Inject constructor(private val highlightDao: HighlightDao, private val clock: Clock) :
    HighlightRepository {
    private val converters = Converters()

    override fun observe(bookId: Long): Flow<List<Highlight>> =
        // One whose position cannot be read cannot be gone to or drawn, so it is left out.
        highlightDao.observeForBook(bookId).map { entities -> entities.mapNotNull { it.toHighlight() } }

    override fun observeAll(): Flow<List<Highlight>> =
        highlightDao.observeAll().map { entities -> entities.mapNotNull { it.toHighlight() } }

    override suspend fun add(
        bookId: Long,
        locator: Locator,
        text: String,
        color: HighlightColor,
        note: String?,
        style: HighlightStyle
    ): AddedHighlight {
        val json = checkNotNull(converters.locatorToJson(locator))
        // Selecting the same words again must not stack a second mark on them.
        highlightDao.findByLocator(bookId, json)?.let { return AddedHighlight(it.id, isNew = false) }
        val id = highlightDao.insert(
            HighlightEntity(
                bookId = bookId,
                locatorJson = json,
                text = text,
                color = color.name,
                note = note?.takeIf { it.isNotBlank() },
                progression = locator.locations.totalProgression?.toFloat()?.coerceIn(0f, 1f) ?: 0f,
                createdAt = clock.now(),
                style = style.name
            )
        )
        return AddedHighlight(id, isNew = true)
    }

    override suspend fun setColor(id: Long, color: HighlightColor) = highlightDao.setColor(id, color.name)

    override suspend fun setStyle(id: Long, style: HighlightStyle) = highlightDao.setStyle(id, style.name)

    override suspend fun setNote(id: Long, note: String?) = highlightDao.setNote(id, note?.trim()?.ifEmpty { null })

    override suspend fun delete(highlights: List<Highlight>) = highlightDao.deleteByIds(highlights.map { it.id })

    override suspend fun restore(highlights: List<Highlight>) = highlightDao.insertAll(
        highlights.map {
            HighlightEntity(
                id = it.id,
                bookId = it.bookId,
                locatorJson = checkNotNull(converters.locatorToJson(it.locator)),
                text = it.text,
                color = it.color.name,
                note = it.note,
                progression = it.progression,
                createdAt = it.createdAt,
                style = it.style.name
            )
        }
    )

    private fun HighlightEntity.toHighlight(): Highlight? {
        val locator = converters.jsonToLocator(locatorJson) ?: return null
        // A color this version does not know is shown in the first one, not a reason to lose the highlight.
        val color = HighlightColor.entries.firstOrNull { it.name == color } ?: HighlightColor.YELLOW
        val style = HighlightStyle.entries.firstOrNull { it.name == style } ?: HighlightStyle.HIGHLIGHT
        return Highlight(id, bookId, locator, text, color, note, progression, createdAt, style)
    }
}
