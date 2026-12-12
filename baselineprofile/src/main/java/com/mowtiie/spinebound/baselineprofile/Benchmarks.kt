package com.mowtiie.spinebound.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import org.junit.Rule
import org.junit.Test

private const val ITERATIONS = 8

// Each measurement is made without the profile and with it, so the gain is plain to see.
class Benchmarks {
    @get:Rule
    val rule = MacrobenchmarkRule()

    private fun startup(compilation: CompilationMode) = rule.measureRepeated(
        packageName = targetPackage,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = compilation,
        startupMode = StartupMode.COLD,
        iterations = ITERATIONS
    ) {
        pressHome()
        startActivityAndWait()
        waitForLibrary()
    }

    private fun scrolling(compilation: CompilationMode) = rule.measureRepeated(
        packageName = targetPackage,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = compilation,
        startupMode = StartupMode.WARM,
        iterations = ITERATIONS,
        setupBlock = {
            pressHome()
            startActivityAndWait()
            waitForLibrary()
        }
    ) {
        flingLibrary()
    }

    private fun navigating(compilation: CompilationMode) = rule.measureRepeated(
        packageName = targetPackage,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = compilation,
        startupMode = StartupMode.WARM,
        iterations = ITERATIONS,
        setupBlock = {
            pressHome()
            startActivityAndWait()
            waitForLibrary()
        }
    ) {
        visitEveryDestination()
    }

    @Test
    fun startupNoProfile() = startup(CompilationMode.None())

    @Test
    fun startupWithProfile() = startup(CompilationMode.Partial(BaselineProfileMode.Require))

    @Test
    fun scrollNoProfile() = scrolling(CompilationMode.None())

    @Test
    fun scrollWithProfile() = scrolling(CompilationMode.Partial(BaselineProfileMode.Require))

    @Test
    fun drawerNoProfile() = navigating(CompilationMode.None())

    @Test
    fun drawerWithProfile() = navigating(CompilationMode.Partial(BaselineProfileMode.Require))
}
