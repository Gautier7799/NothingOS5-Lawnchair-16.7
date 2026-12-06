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
 * Size families a widget can be placed in, mirroring WidgetKit's `WidgetFamily`.
 *
 * Android reports a widget's placement as a width/height in dp rather than as a named family, so
 * [forSize] maps the reported size onto the closest family. The home-screen families describe the
 * grid the widget occupies; the accessory families are the compact lock-screen presentations.
 */
enum class WidgetFamily(val columns: Int, val rows: Int) {
    SYSTEM_SMALL(2, 2),
    SYSTEM_MEDIUM(4, 2),
    SYSTEM_LARGE(4, 4),
    SYSTEM_EXTRA_LARGE(6, 4),
    ACCESSORY_INLINE(0, 0),
    ACCESSORY_CIRCULAR(0, 0),
    ACCESSORY_RECTANGULAR(0, 0),
    ;

    /** True for the compact lock-screen families. */
    val isAccessory: Boolean
        get() = this == ACCESSORY_INLINE || this == ACCESSORY_CIRCULAR || this == ACCESSORY_RECTANGULAR

    /** True when this family is at least as large as [other] on the home-screen grid. */
    fun isAtLeast(other: WidgetFamily): Boolean = !isAccessory && !other.isAccessory && cells >= other.cells

    private val cells: Int
        get() = columns * rows

    companion object {
        /** One launcher grid cell, used to translate a dp size into a family. */
        private const val CELL_DP = 70

        /** Maps a reported widget size in dp onto the closest home-screen family. */
        fun forSize(minWidthDp: Int, minHeightDp: Int): WidgetFamily {
            if (minWidthDp <= 0 || minHeightDp <= 0) return SYSTEM_SMALL
            val columns = (minWidthDp + CELL_DP / 2) / CELL_DP
            val rows = (minHeightDp + CELL_DP / 2) / CELL_DP
            return when {
                columns >= 6 && rows >= 4 -> SYSTEM_EXTRA_LARGE
                columns >= 4 && rows >= 4 -> SYSTEM_LARGE
                columns >= 4 -> SYSTEM_MEDIUM
                else -> SYSTEM_SMALL
            }
        }
    }
}
