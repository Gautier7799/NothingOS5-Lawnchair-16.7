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
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class DailyContentTimelineProviderTest {

    private val zone = ZoneId.of("UTC")
    private val noon = LocalDateTime.of(2026, 12, 6, 12, 0).atZone(zone).toInstant().toEpochMilli()
    private val midnight = LocalDateTime.of(2026, 12, 6, 0, 0).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun timeline_buildsOneEntryPerDayAtLocalMidnight() {
        val timeline = DailyContentTimelineProvider(zone = zone, entryCount = 3).timeline(noon)

        assertThat(timeline.entries.map { it.content }).containsExactly(
            LocalDate.of(2026, 12, 6),
            LocalDate.of(2026, 12, 7),
            LocalDate.of(2026, 12, 8),
        ).inOrder()
        assertThat(timeline.entries.first().date).isEqualTo(midnight)
    }

    @Test
    fun contentAt_midday_returnsTodaysEntry() {
        val timeline = DailyContentTimelineProvider(zone = zone).timeline(noon)

        assertThat(timeline.contentAt(noon)).isEqualTo(LocalDate.of(2026, 12, 6))
    }

    @Test
    fun nextUpdateAt_midday_returnsNextMidnight() {
        val timeline = DailyContentTimelineProvider(zone = zone).timeline(noon)

        assertThat(timeline.nextUpdateAt(noon)).isEqualTo(
            LocalDateTime.of(2026, 12, 7, 0, 0).atZone(zone).toInstant().toEpochMilli(),
        )
    }

    @Test
    fun timeline_atMidnight_skipsTheEntryThatJustStarted() {
        val timeline = DailyContentTimelineProvider(zone = zone).timeline(midnight)

        assertThat(timeline.contentAt(midnight)).isEqualTo(LocalDate.of(2026, 12, 6))
        assertThat(timeline.nextUpdateAt(midnight)).isEqualTo(
            LocalDateTime.of(2026, 12, 7, 0, 0).atZone(zone).toInstant().toEpochMilli(),
        )
    }

    @Test
    fun offset_shiftsEveryEntry() {
        val timeline = DailyContentTimelineProvider(offsetDays = 2, zone = zone, entryCount = 2).timeline(noon)

        assertThat(timeline.contentAt(noon)).isEqualTo(LocalDate.of(2026, 12, 8))
        assertThat(timeline.entries.last().content).isEqualTo(LocalDate.of(2026, 12, 9))
    }

    @Test
    fun snapshot_matchesTheVisibleEntry() {
        val provider = DailyContentTimelineProvider(zone = zone)

        assertThat(provider.snapshot(noon)).isEqualTo(provider.timeline(noon).contentAt(noon))
    }
}
