package com.mowtiie.spinebound.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import org.junit.Rule
import org.junit.Test

private const val ITERATIONS = 5
private const val WAIT_AFTER_OPEN_MILLIS = 7_000L
private const val WAIT_FOR_LONG_CHAPTER_MILLIS = 12_000L
private const val SETTLE_BEFORE_OPEN_MILLIS = 1_500L

// The stages traced by the app; see core/Tracing.kt there.
private val SECTIONS = listOf(
    "SB.openBook",
    "SB.open.lookup",
    "SB.open.fileCheck",
    "SB.open.parse",
    "SB.open.positions",
    "SB.open.contents",
    "SB.open.longChapter",
    "SB.open.writes",
    "SB.reader.navigator",
    "SB.reader.firstPage",
    "SB.reader.settle",
    "SB.pictureColors"
)

// The test books, added to the library of the measured app beforehand (see docs/PERFORMANCE.md). "Cold" opens the
// first book of a fresh process; "warm" opens a book that was just open.
@OptIn(ExperimentalMetricApi::class)
class OpenBookBenchmarks {
    @get:Rule
    val rule = MacrobenchmarkRule()

    private fun measure(title: String, isWarm: Boolean, waitMillis: Long = WAIT_AFTER_OPEN_MILLIS) =
        rule.measureRepeated(
            packageName = targetPackage,
            metrics = SECTIONS.map { TraceSectionMetric(it, TraceSectionMetric.Mode.Sum) },
            compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
            iterations = ITERATIONS,
            setupBlock = {
                pressHome()
                if (!isWarm) killProcess()
                startActivityAndWait()
                waitForLibrary()
                if (isWarm) {
                    openBook(title, waitMillis)
                    device.pressBack()
                    waitForLibrary()
                }
                Thread.sleep(SETTLE_BEFORE_OPEN_MILLIS)
            }
        ) {
            openBook(title, waitMillis)
        }

    @Test
    fun coldSmall() = measure("OPEN small", isWarm = false)

    @Test
    fun coldNovel() = measure("OPEN novel", isWarm = false)

    @Test
    fun coldBig() = measure("OPEN big", isWarm = false)

    @Test
    fun coldLongChapter() = measure("OPEN longchapter", isWarm = false, WAIT_FOR_LONG_CHAPTER_MILLIS)

    @Test
    fun warmSmall() = measure("OPEN small", isWarm = true)

    @Test
    fun warmNovel() = measure("OPEN novel", isWarm = true)

    @Test
    fun warmBig() = measure("OPEN big", isWarm = true)

    @Test
    fun warmLongChapter() = measure("OPEN longchapter", isWarm = true, WAIT_FOR_LONG_CHAPTER_MILLIS)
}
