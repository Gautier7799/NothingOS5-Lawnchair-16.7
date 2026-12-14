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

import android.os.Handler
import android.os.Looper
import android.os.PerformanceHintManager
import android.os.Process
import android.view.FrameMetrics
import android.view.Window

/**
 * Reports measured launcher frame work to Android's Adaptive Performance Hint API.
 *
 * The session is active only while the launcher window is resumed. It is deliberately
 * limited to the UI thread: the launcher does not own the system compositor or GPU driver,
 * so iDroid's multi-process GPU-host thread management cannot be transplanted here.
 */
internal class LauncherFrameHint(
    private val window: Window,
) {
    private val callbackHandler = Handler(Looper.getMainLooper())
    private var session: PerformanceHintManager.Session? = null
    private var isListening = false

    private val frameMetricsListener =
        Window.OnFrameMetricsAvailableListener { _, frameMetrics, _ ->
            val actualDuration = frameMetrics.getMetric(FrameMetrics.TOTAL_DURATION)
            if (actualDuration > 0L && actualDuration < MAX_FRAME_DURATION_NS) {
                session?.reportActualWorkDuration(actualDuration)
            }
        }

    fun start() {
        if (isListening || session != null) return

        val manager = window.context.getSystemService(PerformanceHintManager::class.java) ?: return
        val refreshRate = window.decorView.display?.refreshRate
            ?.takeIf { it.isFinite() && it > MIN_REFRESH_RATE_HZ }
            ?: DEFAULT_REFRESH_RATE_HZ
        val targetDuration = (NANOS_PER_SECOND / refreshRate).toLong()
        val newSession = runCatching {
            manager.createHintSession(intArrayOf(Process.myTid()), targetDuration)
        }.getOrNull() ?: return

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
    }

    private companion object {
        const val NANOS_PER_SECOND = 1_000_000_000.0
        const val DEFAULT_REFRESH_RATE_HZ = 60f
        const val MIN_REFRESH_RATE_HZ = 1f
        const val MAX_FRAME_DURATION_NS = 1_000_000_000L
    }
}
