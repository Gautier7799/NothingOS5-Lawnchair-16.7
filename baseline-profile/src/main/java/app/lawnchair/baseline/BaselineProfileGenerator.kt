package app.lawnchair.baseline

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * This test class generates a basic startup baseline profile for the target package.
 *
 * We recommend you start with this but add important user flows to the profile to improve their performance.
 * Refer to the [baseline profile documentation](https://d.android.com/topic/performance/baselineprofiles)
 * for more information.
 *
 * You can run the generator with the Generate Baseline Profile run configuration,
 * or directly with `generateBaselineProfile` Gradle task:
 * ```
 * ./gradlew :lawnchair:generateReleaseBaselineProfile -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.enabledRules=BaselineProfile
 * ```
 * The run configuration runs the Gradle task and applies filtering to run only the generators.
 *
 * Check [documentation](https://d.android.com/topic/performance/benchmarking/macrobenchmark-instrumentation-args)
 * for more information about available instrumentation arguments.
 *
 * After you run the generator, you can verify the improvements running the [StartupBenchmarks] benchmark.
 *
 * When using this class to generate a baseline profile, only API 33+ or rooted API 26+ are supported.
 **/
@RunWith(AndroidJUnit4::class)
@LargeTest
class BaselineProfileGenerator {

    @get:Rule
    @RequiresApi(Build.VERSION_CODES.P)
    val rule = BaselineProfileRule()

    @Test
    @RequiresApi(Build.VERSION_CODES.P)
    fun generate() {
        rule.collect(Constants.PACKAGE_NAME) {
            // This block defines the app's critical user journey. Here we are interested in
            // optimizing for app startup. But you can also navigate and scroll
            // through your most important UI.

            // Start default activity for your app
            pressHome()
            startActivityAndWait()

            // Exercise the launcher app drawer after startup so its frequently used
            // transition and scrolling paths are included in the generated profile.
            // Use display-relative coordinates to work across supported phone sizes.
            val centerX = device.displayWidth / 2
            val drawerOpenStartY = (device.displayHeight * 0.88f).toInt()
            val drawerOpenEndY = (device.displayHeight * 0.20f).toInt()
            device.swipe(centerX, drawerOpenStartY, centerX, drawerOpenEndY, 30)
            device.waitForIdle()

            // Scroll the app list once to cover its binding and recycling path.
            device.swipe(
                centerX,
                (device.displayHeight * 0.78f).toInt(),
                (device.displayWidth * 0.48f).toInt(),
                (device.displayHeight * 0.36f).toInt(),
                24,
            )
            device.waitForIdle()

            // Return to the workspace to cover the reverse transition as well.
            device.swipe(centerX, drawerOpenEndY, centerX, drawerOpenStartY, 30)
            device.waitForIdle()

            // Check UiAutomator documentation for more information how to interact with the app.
            // https://d.android.com/training/testing/other-components/ui-automator
        }
    }
}
