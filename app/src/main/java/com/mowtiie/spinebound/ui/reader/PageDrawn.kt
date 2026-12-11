package com.mowtiie.spinebound.ui.reader

// Tells when a web view has really laid out its first text. Asking for a text rectangle forces layout, so
// for a huge chapter the answer arrives only once the layout is finished; a chapter with no text, such as a
// lone picture, counts once the document has loaded.
object PageDrawn {
    const val SCRIPT = "(function(){if(document.readyState!=='complete'||!document.body)return 'no';" +
        "var walker=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT,null);var node;" +
        "while(node=walker.nextNode()){if(!node.textContent.trim())continue;var range=document.createRange();" +
        "range.selectNodeContents(node);return range.getClientRects().length>0?'yes':'no'}return 'yes'})()"

    fun isDrawn(result: String?): Boolean = result?.trim('"') == "yes"
}
