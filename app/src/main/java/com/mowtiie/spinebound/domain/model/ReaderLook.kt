package com.mowtiie.spinebound.domain.model

// Everything a look sets: the page's colors and how the text is laid on it. Colors are opaque ARGB.
data class LookStyle(
    val textColor: Int,
    val pageColor: Int,
    val font: ReaderFont = ReaderFont.PUBLISHER_DEFAULT,
    val fontSize: Float = 1f,
    val fontWeight: Float = ReaderValue.FONT_WEIGHT.default,
    val lineSpacing: Float = ReaderValue.LINE_SPACING.default,
    val letterSpacing: Float = ReaderValue.LETTER_SPACING.default,
    val paragraphSpacing: Float = ReaderValue.PARAGRAPH_SPACING.default,
    val paragraphIndent: Float = ReaderValue.PARAGRAPH_INDENT.default,
    val hyphenation: Boolean? = null,
    val textAlignment: TextAlignment = TextAlignment.START,
    val publisherStyles: Boolean = true,
    val sideMargin: Float = ReaderValue.SIDE_MARGIN.default,
    val verticalMargin: Float = ReaderValue.VERTICAL_MARGIN.default
)

data class SavedLook(val name: String, val style: LookStyle)

// The looks that come with the app. They cannot be changed, so they are not stored.
enum class BuiltInLook(val style: LookStyle) {
    PAPERBACK(
        LookStyle(
            textColor = 0xFF3A2F26.toInt(),
            pageColor = 0xFFF3E9D2.toInt(),
            font = ReaderFont.SERIF,
            paragraphIndent = 1.2f,
            hyphenation = true,
            textAlignment = TextAlignment.JUSTIFIED,
            publisherStyles = false
        )
    ),
    MIDNIGHT(
        LookStyle(
            textColor = 0xFFB8B0A4.toInt(),
            pageColor = 0xFF000000.toInt(),
            font = ReaderFont.SERIF,
            lineSpacing = 1.6f,
            paragraphSpacing = 0.6f,
            publisherStyles = false,
            sideMargin = 1.2f
        )
    ),
    LARGE_PRINT(
        LookStyle(
            textColor = 0xFF000000.toInt(),
            pageColor = 0xFFFFFFFF.toInt(),
            font = ReaderFont.SANS_SERIF,
            fontSize = 1.5f,
            fontWeight = 500f,
            lineSpacing = 1.6f,
            letterSpacing = 0.05f,
            paragraphSpacing = 0.8f,
            publisherStyles = false,
            sideMargin = 0.8f
        )
    ),
    SLATE(
        LookStyle(
            textColor = 0xFFD5DAE1.toInt(),
            pageColor = 0xFF1E252E.toInt(),
            font = ReaderFont.SANS_SERIF,
            fontSize = 1.1f,
            lineSpacing = 1.5f,
            paragraphSpacing = 0.6f,
            publisherStyles = false,
            sideMargin = 1.3f
        )
    )
}

// The settings as a look, with the colors the page has at the moment.
fun ReaderSettings.style(textColor: Int, pageColor: Int) = LookStyle(
    textColor = textColor,
    pageColor = pageColor,
    font = font,
    fontSize = fontSize,
    fontWeight = fontWeight,
    lineSpacing = lineSpacing,
    letterSpacing = letterSpacing,
    paragraphSpacing = paragraphSpacing,
    paragraphIndent = paragraphIndent,
    hyphenation = hyphenation,
    textAlignment = textAlignment,
    publisherStyles = publisherStyles,
    sideMargin = sideMargin,
    verticalMargin = verticalMargin
)

fun ReaderSettings.with(style: LookStyle, theme: ReaderTheme = ReaderTheme.CUSTOM) = copy(
    theme = theme,
    textColor = style.textColor,
    pageColor = style.pageColor,
    font = style.font,
    fontSize = style.fontSize,
    fontWeight = style.fontWeight,
    lineSpacing = style.lineSpacing,
    letterSpacing = style.letterSpacing,
    paragraphSpacing = style.paragraphSpacing,
    paragraphIndent = style.paragraphIndent,
    hyphenation = style.hyphenation,
    textAlignment = style.textAlignment,
    publisherStyles = style.publisherStyles,
    sideMargin = style.sideMargin,
    verticalMargin = style.verticalMargin
)

fun ReaderSettings.isShowing(style: LookStyle): Boolean =
    theme == ReaderTheme.CUSTOM && style(textColor, pageColor) == style

// Adds the look, or puts it where the one of the same name is.
fun List<SavedLook>.withLook(look: SavedLook): List<SavedLook> =
    if (any { it.name == look.name }) map { if (it.name == look.name) look else it } else this + look
