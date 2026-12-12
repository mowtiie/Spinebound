package com.mowtiie.spinebound.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until

const val DEFAULT_TARGET_PACKAGE = "com.mowtiie.spinebound"
private const val WAIT_MILLIS = 8_000L

// The app being measured, which the Gradle plugin names; the release id when it does not.
val targetPackage: String
    get() = InstrumentationRegistry.getArguments().getString("targetAppId") ?: DEFAULT_TARGET_PACKAGE

// Until the library has drawn its first frame: the menu button is part of its app bar.
fun MacrobenchmarkScope.waitForLibrary() {
    device.wait(Until.hasObject(By.desc("Open navigation")), WAIT_MILLIS)
}

fun MacrobenchmarkScope.flingLibrary() {
    val list = device.findObject(By.scrollable(true)) ?: return
    // Away from the edges, where the system's own gestures are.
    list.setGestureMargin(device.displayWidth / 5)
    repeat(3) {
        list.fling(Direction.DOWN)
        device.waitForIdle()
    }
    repeat(3) {
        list.fling(Direction.UP)
        device.waitForIdle()
    }
}

fun MacrobenchmarkScope.openDrawerAndGoTo(destination: String) {
    device.findObject(By.desc("Open navigation"))?.click()
    device.wait(Until.hasObject(By.text(destination)), WAIT_MILLIS)
    device.findObject(By.text(destination))?.click()
    device.waitForIdle()
}

fun MacrobenchmarkScope.visitEveryDestination() {
    openDrawerAndGoTo("Bookmarks")
    openDrawerAndGoTo("History")
    openDrawerAndGoTo("Settings")
    openDrawerAndGoTo("Library")
    waitForLibrary()
}

// Taps the book with this title, then waits long enough for its first page and the settling after it.
fun MacrobenchmarkScope.openBook(title: String, waitMillis: Long) {
    device.wait(Until.hasObject(By.text(title)), WAIT_MILLIS)
    device.findObject(By.text(title))?.click()
    Thread.sleep(waitMillis)
}

// The test book the profile reads, if the library has it (see docs/PERFORMANCE.md).
private const val PROFILE_BOOK = "OPEN novel"

// Opens a book, turns a few pages, comes back and opens it again, so that opening and reading are compiled too.
fun MacrobenchmarkScope.readABook() {
    if (!device.hasObject(By.text(PROFILE_BOOK))) return
    repeat(2) {
        openBook(PROFILE_BOOK, waitMillis = 4_000)
        repeat(3) {
            device.click(device.displayWidth * 9 / 10, device.displayHeight / 2)
            device.waitForIdle()
        }
        device.pressBack()
        waitForLibrary()
    }
}
