package com.mowtiie.spinebound.ui.reader

import com.mowtiie.spinebound.domain.model.ChapterAnchors
import com.mowtiie.spinebound.domain.model.TocEntry
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONTokener

// backwards is for pages that follow one another towards the left.
fun chapterAnchorScript(ids: List<String>, backwards: Boolean): String =
    """
    (function(ids,backwards){
      var before='',shown=[],found=false;
      ids.forEach(function(id){
        var e=document.getElementById(id)||document.getElementsByName(id)[0];
        if(!e)return;
        found=true;
        var r=e.getBoundingClientRect();
        if(r.top<-1||(backwards?r.left>=window.innerWidth-1:r.left<-1))before=id;
        else if(r.top<window.innerHeight-1&&(backwards?r.right>1:r.left<window.innerWidth-1))shown.push(id);
      });
      return found?[before,shown]:null
    })(${JSONArray(ids)},$backwards)
    """.trimIndent()

fun parseChapterAnchors(result: String?): ChapterAnchors? {
    val value = try {
        result?.let { JSONTokener(it).nextValue() } as? JSONArray
    } catch (_: JSONException) {
        null
    } ?: return null
    val shown = value.optJSONArray(1) ?: return null
    return ChapterAnchors(value.optString(0), List(shown.length()) { shown.optString(it) })
}
