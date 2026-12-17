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

package app.lawnchair.allapps.categories

/**
 * Picks the apps that were installed recently enough to deserve their own card.
 *
 * An app leaves the card on its own once it is older than [WINDOW_DAYS], so nothing has to be
 * cleaned up and an app that was installed long ago never shows up just because the launcher
 * restarted. Apps on the card are not repeated in the automatic categories, so the card behaves
 * like a category rather than a second, overlapping list.
 */
object RecentlyAdded {

    /** Id of the generated card. Not stored, so it can never collide with a user category. */
    const val ID = "builtin:recent"

    /** How many apps the card shows; a longer list would not fit a card preview. */
    const val LIMIT = 6

    /** How long an app stays "recent". */
    const val WINDOW_DAYS = 14

    private const val DAY_MS = 24L * 60L * 60L * 1000L

    /**
     * The [limit] newest apps installed within [windowDays] of [nowMs], newest first.
     *
     * [installed] pairs each app's component key with its first-install time. Apps whose time is
     * unknown (zero or negative) are ignored rather than treated as installed in 1970.
     */
    fun select(
        installed: List<Pair<String, Long>>,
        nowMs: Long,
        limit: Int = LIMIT,
        windowDays: Int = WINDOW_DAYS,
    ): List<String> {
        if (limit <= 0) return emptyList()
        val windowStart = nowMs - windowDays * DAY_MS
        return installed
            .filter { (_, installedAt) -> installedAt > windowStart && installedAt <= nowMs }
            .sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { it.first })
            .take(limit)
            .map { it.first }
    }
}
