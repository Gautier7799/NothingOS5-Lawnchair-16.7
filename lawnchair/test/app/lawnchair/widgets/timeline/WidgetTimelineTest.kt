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

package app.lawnchair.widgets.timeline

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test

class WidgetTimelineTest {

    private fun timeline(
        policy: TimelineReloadPolicy = TimelineReloadPolicy.AtEnd,
    ) = WidgetTimeline(
        listOf(
            TimelineEntry(1_000L, "first"),
            TimelineEntry(2_000L, "second"),
            TimelineEntry(3_000L, "third"),
        ),
        policy,
    )

    @Test
    fun entryAt_beforeFirstEntry_returnsFirst() {
        assertThat(timeline().entryAt(0L).content).isEqualTo("first")
    }

    @Test
    fun entryAt_betweenEntries_returnsLatestVisibleEntry() {
        assertThat(timeline().entryAt(1_500L).content).isEqualTo("first")
        assertThat(timeline().entryAt(2_000L).content).isEqualTo("second")
    }

    @Test
    fun entryAt_afterLastEntry_returnsLast() {
        assertThat(timeline().entryAt(9_999L).content).isEqualTo("third")
    }

    @Test
    fun nextEntryAfter_returnsFollowingEntry() {
        assertThat(timeline().nextEntryAfter(1_500L)?.content).isEqualTo("second")
        assertThat(timeline().nextEntryAfter(3_000L)).isNull()
    }

    @Test
    fun nextReloadAt_atEnd_usesLastEntryDate() {
        assertThat(timeline().nextReloadAt(0L)).isEqualTo(3_000L)
    }

    @Test
    fun nextReloadAt_after_addsDelayToNow() {
        val after = timeline(TimelineReloadPolicy.After(500L))
        assertThat(after.nextReloadAt(1_200L)).isEqualTo(1_700L)
    }

    @Test
    fun nextReloadAt_never_returnsNull() {
        assertThat(timeline(TimelineReloadPolicy.Never).nextReloadAt(0L)).isNull()
    }

    @Test
    fun nextUpdateAt_prefersNextEntryThenReload() {
        assertThat(timeline().nextUpdateAt(1_500L)).isEqualTo(2_000L)
        assertThat(timeline().nextUpdateAt(3_500L)).isEqualTo(3_000L)
    }

    @Test
    fun emptyTimeline_isRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            WidgetTimeline(emptyList<TimelineEntry<String>>())
        }
    }

    @Test
    fun unorderedEntries_areRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            WidgetTimeline(
                listOf(
                    TimelineEntry(2_000L, "late"),
                    TimelineEntry(1_000L, "early"),
                ),
            )
        }
    }

    @Test
    fun negativeAfterDelay_isRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            TimelineReloadPolicy.After(-1L)
        }
    }
}
