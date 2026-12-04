package com.mowtiie.spinebound.data.crash

// What a report says about the app and device, beside the error itself.
data class CrashContext(
    val time: String,
    val packageName: String,
    val version: String,
    val device: String,
    val android: String
)

private const val MAX_REPORT_LENGTH = 60_000

// So that one huge message cannot push the stack trace out of the report.
private const val MAX_MESSAGE_LENGTH = 2_000
private const val REMOVED = "(message removed: it may name a file)"

// Slashes, addresses, storage ids and file names are signs of a path. The whole message goes rather than the
// matched part, since a path with spaces in it cannot be picked out reliably.
private val NAMES_A_FILE = Regex(
    listOf(
        """[/\\]""",
        "%2F",
        "%3A",
        "(content|file|primary|home|raw|msf|document):",
        // The id of an SD card or other removable volume.
        """\b[0-9A-F]{4}-[0-9A-F]{4}:""",
        """\.(epub|kepub|opf|ncx|x?html?|xml|css|jpe?g|png|gif|svg|webp|pdf|zip|cbz|mobi|txt|json|ttf|otf)\b"""
    ).joinToString("|"),
    RegexOption.IGNORE_CASE
)

fun withoutFileNames(message: String): String = if (NAMES_A_FILE.containsMatchIn(message)) REMOVED else message

// Laid out as Throwable.printStackTrace does, which is what retrace reads, but with messages checked.
fun buildCrashReport(context: CrashContext, threadName: String, error: Throwable): String = buildString {
    appendLine("=== Spinebound crash report ===")
    appendLine("Time: ${context.time}")
    appendLine("Package: ${context.packageName}")
    appendLine("Version: ${context.version}")
    appendLine("Device: ${context.device}")
    appendLine("Android: ${context.android}")
    appendLine("Thread: $threadName")
    appendLine()
    appendError(error, prefix = "", indent = "", seen = mutableSetOf())
}.take(MAX_REPORT_LENGTH)

private fun StringBuilder.appendError(error: Throwable, prefix: String, indent: String, seen: MutableSet<Throwable>) {
    // Causes can loop back on one another.
    if (!seen.add(error) || length > MAX_REPORT_LENGTH) return
    append(indent).append(prefix).append(error.javaClass.name)
    error.message?.let { append(": ").append(withoutFileNames(it).take(MAX_MESSAGE_LENGTH)) }
    appendLine()
    error.stackTrace.forEach { appendLine("$indent\tat $it") }
    error.suppressed.forEach { appendError(it, "Suppressed: ", "$indent\t", seen) }
    error.cause?.let { appendError(it, "Caused by: ", indent, seen) }
}
