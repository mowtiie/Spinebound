package com.mowtiie.spinebound.ui.reader

// Tells when a web view has really laid out its first text. Asking for a text rectangle forces layout, so
// for a huge chapter the answer arrives only once the layout is finished. Text that is never drawn, such as
// in a style element or a hidden block, is passed over; a chapter with no text at all counts once loaded.
object PageDrawn {
    const val SCRIPT = "(function(){if(document.readyState!=='complete'||!document.body)return 'no';" +
        "var walker=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT,null);var node;" +
        "while(node=walker.nextNode()){if(!node.textContent.trim())continue;var parent=node.parentElement;" +
        "if(parent&&/^(SCRIPT|STYLE|NOSCRIPT|TITLE|DESC)$/i.test(parent.tagName))continue;" +
        "var range=document.createRange();range.selectNodeContents(node);" +
        "if(range.getClientRects().length>0)return 'yes'}return 'yes'})()"

    fun isDrawn(result: String?): Boolean = result?.trim('"') == "yes"
}
