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

class WidgetFamilyTest {

    @Test
    fun forSize_smallWidget_returnsSystemSmall() {
        assertThat(WidgetFamily.forSize(140, 140)).isEqualTo(WidgetFamily.SYSTEM_SMALL)
    }

    @Test
    fun forSize_wideShortWidget_returnsSystemMedium() {
        assertThat(WidgetFamily.forSize(300, 140)).isEqualTo(WidgetFamily.SYSTEM_MEDIUM)
    }

    @Test
    fun forSize_wideTallWidget_returnsSystemLarge() {
        assertThat(WidgetFamily.forSize(300, 300)).isEqualTo(WidgetFamily.SYSTEM_LARGE)
    }

    @Test
    fun forSize_extraLargeWidget_returnsSystemExtraLarge() {
        assertThat(WidgetFamily.forSize(440, 300)).isEqualTo(WidgetFamily.SYSTEM_EXTRA_LARGE)
    }

    @Test
    fun forSize_unknownSize_returnsSystemSmall() {
        assertThat(WidgetFamily.forSize(0, 0)).isEqualTo(WidgetFamily.SYSTEM_SMALL)
    }

    @Test
    fun isAtLeast_comparesHomeScreenFamilies() {
        assertThat(WidgetFamily.SYSTEM_LARGE.isAtLeast(WidgetFamily.SYSTEM_MEDIUM)).isTrue()
        assertThat(WidgetFamily.SYSTEM_MEDIUM.isAtLeast(WidgetFamily.SYSTEM_LARGE)).isFalse()
        assertThat(WidgetFamily.SYSTEM_MEDIUM.isAtLeast(WidgetFamily.SYSTEM_SMALL)).isTrue()
    }

    @Test
    fun isAtLeast_accessoryFamiliesAreNotComparable() {
        assertThat(WidgetFamily.SYSTEM_LARGE.isAtLeast(WidgetFamily.ACCESSORY_INLINE)).isFalse()
        assertThat(WidgetFamily.ACCESSORY_INLINE.isAtLeast(WidgetFamily.SYSTEM_SMALL)).isFalse()
    }

    @Test
    fun isAccessory_onlyTrueForAccessoryFamilies() {
        assertThat(WidgetFamily.ACCESSORY_CIRCULAR.isAccessory).isTrue()
        assertThat(WidgetFamily.ACCESSORY_RECTANGULAR.isAccessory).isTrue()
        assertThat(WidgetFamily.SYSTEM_SMALL.isAccessory).isFalse()
    }
}
