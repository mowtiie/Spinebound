package com.mowtiie.spinebound.ui.reader

import org.json.JSONTokener
import org.readium.r2.shared.publication.Locator

// Names the element the selection is in. Readium's selection carries only the words around it, so a passage
// that repeats would be found at its first copy. Ids are used where the book has them; otherwise the path
// counts siblings, which the elements Readium appends at the end of the body do not disturb.
internal val SELECTION_SELECTOR_SCRIPT = """
    (function() {
        var selection = window.getSelection();
        if (!selection || selection.rangeCount === 0) return null;
        var node = selection.getRangeAt(0).commonAncestorContainer;
        if (node.nodeType !== 1) node = node.parentElement;
        var path = [];
        while (node && node !== document.body && node !== document.documentElement) {
            if (node.id) {
                path.unshift('#' + CSS.escape(node.id));
                return path.join(' > ');
            }
            var index = 1;
            for (var before = node.previousElementSibling; before; before = before.previousElementSibling) {
                if (before.localName === node.localName) index++;
            }
            path.unshift(CSS.escape(node.localName) + ':nth-of-type(' + index + ')');
            node = node.parentElement;
        }
        path.unshift('body');
        return path.join(' > ');
    })();
""".trimIndent()

// The script's answer arrives as JSON: a quoted string, or null.
internal fun parseSelector(answer: String?): String? =
    answer?.let { (runCatching { JSONTokener(it).nextValue() }.getOrNull() as? String)?.ifEmpty { null } }

// Readium looks for the passage's words inside this element.
internal fun Locator.within(selector: String?): Locator = if (selector == null) {
    this
} else {
    copyWithLocations(
        fragments = locations.fragments,
        progression = locations.progression,
        position = locations.position,
        totalProgression = locations.totalProgression,
        otherLocations = locations.otherLocations + ("cssSelector" to selector)
    )
}
