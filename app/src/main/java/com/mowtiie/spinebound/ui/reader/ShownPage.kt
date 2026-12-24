package com.mowtiie.spinebound.ui.reader

import com.mowtiie.spinebound.domain.model.Bookmark
import com.mowtiie.spinebound.domain.model.ChapterAnchors
import kotlin.math.abs
import org.json.JSONException
import org.json.JSONTokener
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url

// What the navigator found on screen. metrics is null where the page cannot be measured, and snippet is
// null where there is no text.
data class ShownPage(
    val href: Url,
    val metrics: ViewMetrics?,
    val snippet: String?,
    // The other file on screen, in a spread of a fixed-layout book.
    val facing: Url? = null,
    // Null where no chapter begins partway through the file.
    val anchors: ChapterAnchors? = null
)

private const val SAME_SPOT = 0.002
private const val SNIPPET_LENGTH = 160

// Whether a bookmark is on the screen that shows position. A page measured for another file is out of date
// and says nothing, so the two positions are compared instead.
fun Bookmark.isOn(position: Locator, page: ShownPage?): Boolean {
    if (locator.href != position.href) return page?.href == position.href && locator.href == page.facing
    // Pages drawn by the book have no position within their file: the file is the page.
    val marked = locator.locations.progression ?: return true
    val metrics = page?.takeIf { it.href == position.href }?.metrics
    if (metrics != null) return metrics.contains(marked)
    return abs(marked - (position.locations.progression ?: 0.0)) <= SAME_SPOT
}

// Finds the first text at the top of the screen, from the word that starts there.
val SNIPPET_SCRIPT = snippetScript("r.left<window.innerWidth-1&&r.top<window.innerHeight-1")

// The same, but going on to later pages where this one has no text, as under a full-page picture.
val TEXT_AHEAD_SCRIPT = snippetScript("true")

private fun snippetScript(notBeyond: String) =
    """
    (function(){
      var walker=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT),range=document.createRange(),node,text='',last;
      // Text from separate paragraphs needs a space between; pieces of one paragraph must not get one.
      function block(n){var e=n.parentElement;while(e&&getComputedStyle(e).display==='inline')e=e.parentElement;return e}
      function seen(r){return r.width>0&&r.right>1&&r.bottom>1&&$notBeyond}
      while(text.length<$SNIPPET_LENGTH&&(node=walker.nextNode())){
        var value=node.nodeValue;
        if(text){var own=block(node);text+=(own===last?'':' ')+value;last=own;continue}
        if(!value.trim())continue;
        range.selectNodeContents(node);
        if(!Array.prototype.some.call(range.getClientRects(),seen))continue;
        for(var i=0;i<value.length;i++){
          range.setStart(node,i);range.setEnd(node,i+1);
          if(value[i].trim()&&Array.prototype.some.call(range.getClientRects(),seen)){
            while(i>0&&value[i-1].trim())i--;
            text=value.slice(i);last=block(node);break
          }
        }
      }
      return text.slice(0,${SNIPPET_LENGTH * 2})
    })()
    """.trimIndent()

// The web view returns the script's string as JSON.
fun parseSnippet(result: String?): String? {
    val value = try {
        result?.let { JSONTokener(it).nextValue() } as? String
    } catch (_: JSONException) {
        null
    }
    return value?.let(::tidySnippet)
}

fun tidySnippet(text: String): String? =
    text.replace(Regex("\\s+"), " ").trim().take(SNIPPET_LENGTH).trim().takeIf { it.isNotEmpty() }
