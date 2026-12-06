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

/**
 * Builds a widget's content over time, mirroring WidgetKit's `TimelineProvider`.
 *
 * [placeholder] is the neutral content shown before real data is available, [snapshot] is a single
 * current view used for previews, and [timeline] is the schedule the widget advances through.
 */
interface TimelineProvider<T> {
    /** Neutral content for the initial render, when no data has been loaded yet. */
    fun placeholder(): T

    /** A single-entry view of the content at [now], used for previews. */
    fun snapshot(now: Long): T

    /** The schedule of content changes starting at [now]. */
    fun timeline(now: Long): WidgetTimeline<T>
}
