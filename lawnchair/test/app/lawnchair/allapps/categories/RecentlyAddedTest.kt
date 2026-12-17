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

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** The card must appear for new installs and disappear again without any cleanup step. */
class RecentlyAddedTest {

    private val now = 1_800_000_000_000L
    private val day = 24L * 60L * 60L * 1000L

    @Test
    fun keepsOnlyAppsInsideTheWindow() {
        val installed = listOf(
            "fresh#0" to now - day,
            "old#0" to now - 30 * day,
            "edge#0" to now - RecentlyAdded.WINDOW_DAYS * day + 1,
        )

        assertThat(RecentlyAdded.select(installed, now)).containsExactly("fresh#0", "edge#0")
    }

    @Test
    fun newestFirstAndCapped() {
        val installed = (1..10).map { "app$it#0" to now - it * 60_000L }

        val selected = RecentlyAdded.select(installed, now, limit = 3)

        assertThat(selected).containsExactly("app1#0", "app2#0", "app3#0").inOrder()
    }

    @Test
    fun unknownInstallTimesAreIgnored() {
        val installed = listOf("unknown#0" to 0L, "future#0" to now + day, "known#0" to now - 1)

        assertThat(RecentlyAdded.select(installed, now)).containsExactly("known#0")
    }

    @Test
    fun zeroLimitSelectsNothing() {
        assertThat(RecentlyAdded.select(listOf("a#0" to now), now, limit = 0)).isEmpty()
    }
}
