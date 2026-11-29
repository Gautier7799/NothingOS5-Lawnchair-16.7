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

package com.google.android.libraries.launcherclient

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class OverlayClientFlagsTest {

    @Test
    fun enablingSetsTheFeedBitAndKeepsTheRest() {
        assertThat(OverlayClientFlags.withFeedEnabled(2 or 4 or 8, true)).isEqualTo(1 or 2 or 4 or 8)
    }

    @Test
    fun disablingClearsOnlyTheFeedBit() {
        assertThat(OverlayClientFlags.withFeedEnabled(1 or 2 or 4 or 8, false)).isEqualTo(2 or 4 or 8)
    }

    @Test
    fun applyingTheSameValueTwiceIsStable() {
        val once = OverlayClientFlags.withFeedEnabled(8, true)
        assertThat(OverlayClientFlags.withFeedEnabled(once, true)).isEqualTo(once)
    }

    @Test
    fun readsTheFeedBit() {
        assertThat(OverlayClientFlags.isFeedEnabled(1 or 8)).isTrue()
        assertThat(OverlayClientFlags.isFeedEnabled(8)).isFalse()
    }
}
