package me.kozakov.orrery.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Frame timing of the year ↔ month zoom (YearMonthTransitionHost, #142) on the sample's Zoom
 * tab: year → tap month → back, without AOT compilation versus with the shipped baseline
 * profile. Needs a device; the numbers are reported in the PR by hand, not gated in CI (ADR 0011).
 *
 * Run with `./gradlew :baselineprofile:pixel6Api34BenchmarkReleaseAndroidTest
 * -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.enabledRules=Macrobenchmark
 * -Pandroid.testInstrumentationRunnerArguments.class=me.kozakov.orrery.baselineprofile.YearMonthZoomBenchmark`.
 */
@RunWith(AndroidJUnit4::class)
class YearMonthZoomBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun zoomCompilationNone() = zoom(CompilationMode.None())

    @Test
    fun zoomBaselineProfile() = zoom(CompilationMode.Partial(BaselineProfileMode.Require))

    private fun zoom(compilationMode: CompilationMode) {
        rule.measureRepeated(
            packageName = TARGET_PACKAGE,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = compilationMode,
            iterations = ITERATIONS,
            setupBlock = {
                // A fresh process per iteration, as in CalendarScrollBenchmark: each one
                // measures the first zooms after launch, including composing the month layer.
                killProcess()
                startActivityAndWait()
                openTab("Zoom")
            },
            measureBlock = { zoomIntoMonthAndBack() },
        )
    }

    private companion object {
        const val ITERATIONS = 10
    }
}
