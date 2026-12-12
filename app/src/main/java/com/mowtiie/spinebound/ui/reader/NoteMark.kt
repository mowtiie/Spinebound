package com.mowtiie.spinebound.ui.reader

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
