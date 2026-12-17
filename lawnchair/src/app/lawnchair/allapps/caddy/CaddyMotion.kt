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

package app.lawnchair.allapps.caddy

import android.content.Context
import android.provider.Settings
import android.view.View
import android.view.animation.DecelerateInterpolator

/**
 * The small amount of motion the App Library uses.
 *
 * Every animation is short, runs on the view's own animator and is skipped when the system
 * animation scale is zero, which is what the accessibility "remove animations" setting writes.
 * Nothing here allocates per frame or touches a list that the drawer recycles.
 */
object CaddyMotion {

    private const val REVEAL_DURATION_MS = 170L
    private const val REVEAL_STAGGER_MS = 18L
    private const val REVEAL_MAX_DELAY_MS = 180L
    private const val REVEAL_OFFSET_DP = 10f

    /** False when the user asked the system to remove animations. */
    fun enabled(context: Context): Boolean = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) > 0f
    }.getOrDefault(true)

    /**
     * Fades [view] up from slightly below, [index] steps into a list.
     *
     * The delay is capped so a long list never takes longer than a scroll to appear.
     */
    fun reveal(view: View, index: Int) {
        if (!enabled(view.context)) return
        val offset = REVEAL_OFFSET_DP * view.resources.displayMetrics.density
        view.alpha = 0f
        view.translationY = offset
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setStartDelay((index * REVEAL_STAGGER_MS).coerceAtMost(REVEAL_MAX_DELAY_MS))
            .setDuration(REVEAL_DURATION_MS)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    /** Grows [view] into place, for surfaces that appear over the drawer. */
    fun grow(view: View) {
        if (!enabled(view.context)) return
        view.alpha = 0f
        view.scaleX = 0.94f
        view.scaleY = 0.94f
        view.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(REVEAL_DURATION_MS + 40L)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }
}
