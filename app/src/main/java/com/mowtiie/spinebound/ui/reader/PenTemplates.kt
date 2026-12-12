package com.mowtiie.spinebound.ui.reader

import android.net.Uri
import android.os.Parcel
import android.os.Parcelable
import androidx.annotation.ColorInt
import org.readium.r2.navigator.Decoration
import org.readium.r2.navigator.html.HtmlDecorationTemplate
import org.readium.r2.navigator.html.toCss

// The sign in the margin that a marked passage has a note. A style of its own, so Readium draws it with the
// template below rather than over the words.
data class NoteMarkStyle(@ColorInt override val tint: Int) :
    Decoration.Style,
    Decoration.Style.Tinted {
    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) = dest.writeInt(tint)

    companion object {
        @JvmField
        val CREATOR = object : Parcelable.Creator<NoteMarkStyle> {
            override fun createFromParcel(source: Parcel) = NoteMarkStyle(source.readInt())

            override fun newArray(size: Int) = arrayOfNulls<NoteMarkStyle>(size)
        }
    }
}

// Lines Readium has no style for, each drawn by its template below.
data class StrikethroughStyle(@ColorInt override val tint: Int) :
    Decoration.Style,
    Decoration.Style.Tinted {
    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) = dest.writeInt(tint)

    companion object {
        @JvmField
        val CREATOR = object : Parcelable.Creator<StrikethroughStyle> {
            override fun createFromParcel(source: Parcel) = StrikethroughStyle(source.readInt())

            override fun newArray(size: Int) = arrayOfNulls<StrikethroughStyle>(size)
        }
    }
}

data class SquigglyStyle(@ColorInt override val tint: Int) :
    Decoration.Style,
    Decoration.Style.Tinted {
    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) = dest.writeInt(tint)

    companion object {
        @JvmField
        val CREATOR = object : Parcelable.Creator<SquigglyStyle> {
            override fun createFromParcel(source: Parcel) = SquigglyStyle(source.readInt())

            override fun newArray(size: Int) = arrayOfNulls<SquigglyStyle>(size)
        }
    }
}

// Material Symbols "sticky note 2", filled.
private const val NOTE_ICON =
    "m560-200 200-200H600q-17 0-28.5 11.5T560-360v160Zm-360 80q-33 0-56.5-23.5T120-200v-560q0-33 23.5-56.5T200-840h560q33 0 56.5 23.5T840-760v367q0 16-6 30.5T817-337L623-143q-11 11-25.5 17t-30.5 6H200Zm120-280h120q17 0 28.5-11.5T480-440q0-17-11.5-28.5T440-480H320q-17 0-28.5 11.5T280-440q0 17 11.5 28.5T320-400Zm0-160h320q17 0 28.5-11.5T680-600q0-17-11.5-28.5T640-640H320q-17 0-28.5 11.5T280-600q0 17 11.5 28.5T320-560Z"

private const val UNDERLINE_WIDTH_PX = 3

// Readium's night and sepia pages force every border and every letter to the page's ink. Colors set on the element
// itself, marked important, are the only ones that survive, so the pens are given that way.
internal fun underlineTemplate(): HtmlDecorationTemplate = HtmlDecorationTemplate(
    layout = HtmlDecorationTemplate.Layout.BOXES,
    element = { decoration ->
        val tint = checkNotNull(decoration.style as? Decoration.Style.Tinted).tint
        """<div class="spinebound-underline" style="border-color: ${tint.toCss()} !important;"/>"""
    },
    stylesheet = """
        .spinebound-underline { box-sizing: border-box; border: 0 solid; border-radius: 2px; }
        [data-writing-mode="horizontal-tb"].spinebound-underline { border-bottom-width: ${UNDERLINE_WIDTH_PX}px; }
        [data-writing-mode="vertical-rl"].spinebound-underline { border-left-width: ${UNDERLINE_WIDTH_PX}px; }
        [data-writing-mode="vertical-lr"].spinebound-underline { border-right-width: ${UNDERLINE_WIDTH_PX}px; }
    """
)

// Strikethrough and squiggle are background pictures rather than colors, which the night and sepia pages would
// clear. Each element holds one for horizontal text and one for vertical, and the stylesheet shows the right one.
private fun drawnLineTemplate(horizontal: (String) -> String, vertical: (String) -> String): HtmlDecorationTemplate =
    HtmlDecorationTemplate(
        layout = HtmlDecorationTemplate.Layout.BOXES,
        element = { decoration ->
            val tint = checkNotNull(decoration.style as? Decoration.Style.Tinted).tint.toCss()
            """<div class="spinebound-line">""" +
                """<div class="spinebound-horizontal" style="${horizontal(tint)}"></div>""" +
                """<div class="spinebound-vertical" style="${vertical(tint)}"></div></div>"""
        },
        stylesheet = """
            .spinebound-line > div { width: 100%; height: 100%; }
            .spinebound-line > .spinebound-vertical { display: none; }
            [data-writing-mode^="vertical"].spinebound-line > .spinebound-horizontal { display: none; }
            [data-writing-mode^="vertical"].spinebound-line > .spinebound-vertical { display: block; }
        """
    )

// A line across the middle of each line of the passage.
internal fun strikethroughTemplate(): HtmlDecorationTemplate = drawnLineTemplate(
    horizontal = { strikeStyle("180deg", "55%", it) },
    vertical = { strikeStyle("90deg", "50%", it) }
)

private fun strikeStyle(direction: String, middle: String, tint: String): String =
    "background-image: linear-gradient($direction, transparent calc($middle - 1px), $tint calc($middle - 1px), " +
        "$tint calc($middle + 1px), transparent calc($middle + 1px)) !important;"

// A wave repeated along the bottom of each line, or down the left side of a vertical one.
internal fun squigglyTemplate(): HtmlDecorationTemplate = drawnLineTemplate(
    horizontal = { waveStyle(8, 6, "M0 3 Q2 0 4 3 T8 3", "repeat-x", "left bottom", it) },
    vertical = { waveStyle(6, 8, "M3 0 Q0 2 3 4 T3 8", "repeat-y", "left top", it) }
)

// The tile is tall enough for both halves of the wave and the width of its line.
private fun waveStyle(width: Int, height: Int, path: String, repeat: String, position: String, tint: String): String {
    val wave = "<svg xmlns='http://www.w3.org/2000/svg' width='$width' height='$height'>" +
        "<path d='$path' fill='none' stroke='$tint' stroke-width='1.5'/></svg>"
    return "background-image: url(&quot;data:image/svg+xml,${Uri.encode(wave)}&quot;) !important; " +
        "background-repeat: $repeat !important; background-position: $position !important;"
}

// An element as wide as the page at the passage's height, with the icon against its outer edge. The book's page
// is XHTML, so the picture names its namespace.
internal fun noteMarkTemplate(): HtmlDecorationTemplate = HtmlDecorationTemplate(
    layout = HtmlDecorationTemplate.Layout.BOUNDS,
    width = HtmlDecorationTemplate.Width.PAGE,
    element = { decoration ->
        val tint = checkNotNull(decoration.style as? Decoration.Style.Tinted).tint
        """<div class="spinebound-note"><div data-activable="1" style="color: ${tint.toCss()} !important;">""" +
            """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 -960 960 960" width="14" height="14" """ +
            """fill="currentColor"><path d="$NOTE_ICON"/></svg></div></div>"""
    },
    stylesheet = """
        .spinebound-note { position: relative; }
        .spinebound-note > div { position: absolute; right: 2px; top: 2px; line-height: 0; pointer-events: auto; }
    """
)
