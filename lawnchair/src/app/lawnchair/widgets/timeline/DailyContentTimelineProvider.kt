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

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Daily content schedule for the quote and fact widgets.
 *
 * Each entry becomes visible at local midnight, so the card changes day without the app being
 * opened. The policy asks for a fresh timeline once the last entry has passed; the widget then
 * rebuilds the next window of days.
 */
class DailyContentTimelineProvider(
    private val offsetDays: Int = 0,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val entryCount: Int = DEFAULT_ENTRY_COUNT,
) : TimelineProvider<LocalDate> {

    init {
        require(entryCount > 0) { "entryCount must be positive" }
    }

    override fun placeholder(): LocalDate = LocalDate.now(zone)

    override fun snapshot(now: Long): LocalDate = dateAt(now)

    override fun timeline(now: Long): WidgetTimeline<LocalDate> {
        val first = dateAt(now)
        val entries = (0 until entryCount).map { day ->
            val date = first.plusDays(day.toLong())
            TimelineEntry(date.atStartOfDay(zone).toInstant().toEpochMilli(), date)
        }
        return WidgetTimeline(entries, TimelineReloadPolicy.AtEnd)
    }

    private fun dateAt(now: Long): LocalDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(offsetDays.toLong())

    companion object {
        const val DEFAULT_ENTRY_COUNT = 7
    }
}
