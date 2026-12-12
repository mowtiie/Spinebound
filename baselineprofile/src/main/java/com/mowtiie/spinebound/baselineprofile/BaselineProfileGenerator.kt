package com.mowtiie.spinebound.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import org.junit.Rule
import org.junit.Test

// Walks the paths readers take most, so that what they use is compiled ahead of time.
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = targetPackage, includeInStartupProfile = true) {
        pressHome()
        startActivityAndWait()
        waitForLibrary()
        flingLibrary()
        visitEveryDestination()
        readABook()
    }
}
