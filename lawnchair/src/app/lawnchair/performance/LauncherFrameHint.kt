/*
 * Copyright 2026, Lawnchair
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.lawnchair.performance

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PerformanceHintManager
import android.os.PowerManager
import android.os.Process
import android.view.FrameMetrics
import android.view.Window
import androidx.annotation.RequiresApi

/**
 * Reports measured launcher UI-thread work to Android's Adaptive Performance Hint API.
 *
 * The session is active only while the launcher window is resumed. It is deliberately
 * limited to the UI thread: the launcher does not own the system compositor or GPU driver,
 * so iDroid's multi-process GPU-host thread management cannot be transplanted here.
 */
@RequiresApi(Build.VERSION_CODES.S)
internal class LauncherFrameHint(
    private val window: Window,
) {
    private val callbackHandler = Handler(Looper.getMainLooper())
    private var session: PerformanceHintManager.Session? = null
    private var targetDurationNs = 0L
    private var isListening = false

    private val frameMetricsListener =
        Window.OnFrameMetricsAvailableListener { _, frameMetrics, _ ->
            val actualDuration =
                frameMetrics.getMetric(FrameMetrics.INPUT_HANDLING_DURATION).coerceAtLeast(0L) +
                    frameMetrics.getMetric(FrameMetrics.ANIMATION_DURATION).coerceAtLeast(0L) +
                    frameMetrics.getMetric(FrameMetrics.LAYOUT_MEASURE_DURATION).coerceAtLeast(0L) +
                    frameMetrics.getMetric(FrameMetrics.DRAW_DURATION).coerceAtLeast(0L)
            if (actualDuration > 0L && actualDuration < MAX_FRAME_DURATION_NS) {
                val currentTarget = getTargetDuration()
                if (currentTarget != targetDurationNs) {
                    session?.updateTargetWorkDuration(currentTarget)
                    targetDurationNs = currentTarget
                }
                session?.reportActualWorkDuration(actualDuration)
            }
        }

    fun start() {
        if (isListening || session != null) return

        val powerManager = window.context.getSystemService(PowerManager::class.java)
        if (
            powerManager?.isPowerSaveMode == true ||
            (powerManager != null && powerManager.currentThermalStatus >= PowerManager.THERMAL_STATUS_SEVERE)
        ) {
            return
        }

        val manager = window.context.getSystemService(PerformanceHintManager::class.java) ?: return
        val targetDuration = getTargetDuration()
        val newSession = runCatching {
            manager.createHintSession(intArrayOf(Process.myTid()), targetDuration)
        }.getOrNull() ?: return

        targetDurationNs = targetDuration
        session = newSession
        try {
            window.addOnFrameMetricsAvailableListener(frameMetricsListener, callbackHandler)
            isListening = true
        } catch (_: RuntimeException) {
            newSession.close()
            session = null
        }
    }

    fun stop() {
        if (isListening) {
            window.removeOnFrameMetricsAvailableListener(frameMetricsListener)
            isListening = false
        }
        session?.close()
        session = null
        targetDurationNs = 0L
    }

    private fun getTargetDuration(): Long {
        val refreshRate = window.decorView.display?.refreshRate
            ?.takeIf { it.isFinite() && it > MIN_REFRESH_RATE_HZ }
            ?: DEFAULT_REFRESH_RATE_HZ
        return (NANOS_PER_SECOND / refreshRate).toLong()
    }

    private companion object {
        const val NANOS_PER_SECOND = 1_000_000_000.0
        const val DEFAULT_REFRESH_RATE_HZ = 60f
        const val MIN_REFRESH_RATE_HZ = 1f
        const val MAX_FRAME_DURATION_NS = 1_000_000_000L
    }
}
