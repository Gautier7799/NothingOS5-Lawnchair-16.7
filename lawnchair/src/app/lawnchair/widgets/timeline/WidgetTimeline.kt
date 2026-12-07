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

/** A piece of content that becomes visible at [date] (epoch milliseconds). */
data class TimelineEntry<T>(val date: Long, val content: T)

/**
 * When a widget should ask its provider for a fresh timeline, mirroring WidgetKit's
 * `TimelineReloadPolicy`.
 */
sealed interface TimelineReloadPolicy {
    /** Request a new timeline after the last entry has passed. */
    data object AtEnd : TimelineReloadPolicy

    /** Request a new timeline [delayMillis] after the current one was built. */
    data class After(val delayMillis: Long) : TimelineReloadPolicy {
        init {
            require(delayMillis >= 0) { "delayMillis must not be negative" }
        }
    }

    /** Keep showing the timeline until something else triggers a refresh. */
    data object Never : TimelineReloadPolicy
}

/**
 * A schedule of content changes plus the policy for building the next schedule.
 *
 * WidgetKit hands this structure to the system so a widget can advance through predicted states
 * (a new day, a new hour) without the app waking up for each one. [entries] must be non-empty and
 * ordered by date; the first entry may be in the past, which represents the state that is already
 * visible.
 */
class WidgetTimeline<T>(
    val entries: List<TimelineEntry<T>>,
    val policy: TimelineReloadPolicy = TimelineReloadPolicy.AtEnd,
) {
    init {
        require(entries.isNotEmpty()) { "A timeline needs at least one entry" }
        entries.zipWithNext().forEach { (previous, next) ->
            require(previous.date < next.date) { "Timeline entries must be ordered by date" }
        }
    }

    /** The entry that is visible at [now]: the latest one whose date has arrived. */
    fun entryAt(now: Long): TimelineEntry<T> = entries.lastOrNull { it.date <= now } ?: entries.first()

    /** The next entry that has not been shown yet, if any. */
    fun nextEntryAfter(now: Long): TimelineEntry<T>? = entries.firstOrNull { it.date > now }

    /** When the provider should be asked for a new timeline, or null for [TimelineReloadPolicy.Never]. */
    fun nextReloadAt(now: Long): Long? = when (val current = policy) {
        TimelineReloadPolicy.AtEnd -> entries.last().date
        is TimelineReloadPolicy.After -> now + current.delayMillis
        TimelineReloadPolicy.Never -> null
    }

    /**
     * The next moment the widget has to re-render: either the next entry or, when the timeline is
     * exhausted, the moment a new timeline is due. Null means no scheduled update.
     */
    fun nextUpdateAt(now: Long): Long? = nextEntryAfter(now)?.date ?: nextReloadAt(now)

    /** The content that is visible at [now]. */
    fun contentAt(now: Long): T = entryAt(now).content
}
