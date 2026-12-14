package app.lawnchair.baseline

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Measures the app drawer's open, scroll, and close journey.
 *
 * Run on a physical device to compare frame timing with and without the Baseline Profile.
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class AppDrawerBenchmarks {

    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun appDrawerFrameTimingWithoutBaselineProfile() {
        benchmark(CompilationMode.None())
    }

    @Test
    fun appDrawerFrameTimingWithBaselineProfile() {
        benchmark(CompilationMode.Partial(BaselineProfileMode.Require))
    }

    private fun benchmark(compilationMode: CompilationMode) {
        rule.measureRepeated(
            packageName = Constants.PACKAGE_NAME,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = compilationMode,
            startupMode = StartupMode.COLD,
            iterations = 8,
            setupBlock = {
                pressHome()
            },
            measureBlock = {
                startActivityAndWait()

                val centerX = device.displayWidth / 2
                val openStartY = (device.displayHeight * 0.88f).toInt()
                val openEndY = (device.displayHeight * 0.20f).toInt()

                device.swipe(centerX, openStartY, centerX, openEndY, 30)
                device.waitForIdle()

                device.swipe(
                    centerX,
                    (device.displayHeight * 0.76f).toInt(),
                    centerX,
                    (device.displayHeight * 0.38f).toInt(),
                    24,
                )
                device.waitForIdle()

                device.swipe(centerX, openEndY, centerX, openStartY, 30)
                device.waitForIdle()
            },
        )
    }
}
