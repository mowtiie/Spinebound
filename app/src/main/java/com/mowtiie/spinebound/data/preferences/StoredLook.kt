package com.mowtiie.spinebound.data.preferences

import com.mowtiie.spinebound.domain.model.LookStyle
import com.mowtiie.spinebound.domain.model.MAX_FONT_SIZE
import com.mowtiie.spinebound.domain.model.MIN_FONT_SIZE
import com.mowtiie.spinebound.domain.model.ReaderFont
import com.mowtiie.spinebound.domain.model.ReaderValue
import com.mowtiie.spinebound.domain.model.SavedLook
import com.mowtiie.spinebound.domain.model.TextAlignment
import kotlinx.serialization.Serializable

// A saved look as settings and backups hold it. Only the name and the colors must be there.
@Serializable
data class StoredLook(
    val name: String,
    val textColor: Int,
    val pageColor: Int,
    val font: String? = null,
    val fontSize: Float? = null,
    val fontWeight: Float? = null,
    val lineSpacing: Float? = null,
    val letterSpacing: Float? = null,
    val paragraphSpacing: Float? = null,
    val paragraphIndent: Float? = null,
    val hyphenation: Boolean? = null,
    val textAlignment: String? = null,
    val publisherStyles: Boolean? = null,
    val sideMargin: Float? = null,
    val verticalMargin: Float? = null
)

// A page cannot be seen through, whatever a file says.
fun Int.asOpaque(): Int = this or 0xFF000000.toInt()

fun SavedLook.toStored() = StoredLook(
    name = name,
    textColor = style.textColor,
    pageColor = style.pageColor,
    font = style.font.name,
    fontSize = style.fontSize,
    fontWeight = style.fontWeight,
    lineSpacing = style.lineSpacing,
    letterSpacing = style.letterSpacing,
    paragraphSpacing = style.paragraphSpacing,
    paragraphIndent = style.paragraphIndent,
    hyphenation = style.hyphenation,
    textAlignment = style.textAlignment.name,
    publisherStyles = style.publisherStyles,
    sideMargin = style.sideMargin,
    verticalMargin = style.verticalMargin
)

// Null without a name. Everything else is put where it can be drawn.
fun StoredLook.toLook(): SavedLook? {
    if (name.isBlank()) return null
    fun number(value: ReaderValue, stored: Float?) = value.snap(stored ?: value.default)
    val defaults = LookStyle(textColor.asOpaque(), pageColor.asOpaque())
    return SavedLook(
        name,
        defaults.copy(
            font = ReaderFont.entries.firstOrNull { it.name == font } ?: defaults.font,
            fontSize = fontSize?.takeIf { it.isFinite() }?.coerceIn(MIN_FONT_SIZE, MAX_FONT_SIZE) ?: defaults.fontSize,
            fontWeight = number(ReaderValue.FONT_WEIGHT, fontWeight),
            lineSpacing = number(ReaderValue.LINE_SPACING, lineSpacing),
            letterSpacing = number(ReaderValue.LETTER_SPACING, letterSpacing),
            paragraphSpacing = number(ReaderValue.PARAGRAPH_SPACING, paragraphSpacing),
            paragraphIndent = number(ReaderValue.PARAGRAPH_INDENT, paragraphIndent),
            hyphenation = hyphenation,
            textAlignment = TextAlignment.entries.firstOrNull { it.name == textAlignment } ?: defaults.textAlignment,
            publisherStyles = publisherStyles ?: defaults.publisherStyles,
            sideMargin = number(ReaderValue.SIDE_MARGIN, sideMargin),
            verticalMargin = number(ReaderValue.VERTICAL_MARGIN, verticalMargin)
        )
    )
}
