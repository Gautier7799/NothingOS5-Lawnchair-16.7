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

package app.lawnchair.widgets.studio

import com.android.launcher3.R
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class StudioWidgetSpecTest {

    @Test
    fun defaults_showTheWholeCard() {
        val spec = StudioWidgetSpec()

        assertThat(spec.style).isEqualTo(StudioWidgetSpec.Style.FILLED)
        assertThat(spec.showDate).isTrue()
        assertThat(spec.showWeather).isTrue()
        assertThat(spec.showBattery).isTrue()
        assertThat(spec.weatherLocation).isNull()
    }

    @Test
    fun encodeDecode_roundTripsEveryField() {
        val spec = StudioWidgetSpec(
            style = StudioWidgetSpec.Style.TONAL,
            showDate = false,
            showWeather = true,
            showBattery = false,
            weatherLocation = "24.7136,46.6753,Riyadh, SA",
        )

        assertThat(StudioWidgetSpec.decode(spec.encode())).isEqualTo(spec)
    }

    @Test
    fun decode_emptyOrMissing_returnsDefaults() {
        assertThat(StudioWidgetSpec.decode(null)).isEqualTo(StudioWidgetSpec())
        assertThat(StudioWidgetSpec.decode("")).isEqualTo(StudioWidgetSpec())
        assertThat(StudioWidgetSpec.decode("   ")).isEqualTo(StudioWidgetSpec())
    }

    @Test
    fun decode_unknownStyle_fallsBackToFilled() {
        val raw = "style=NOT_A_STYLE\nshowDate=false"

        val spec = StudioWidgetSpec.decode(raw)

        assertThat(spec.style).isEqualTo(StudioWidgetSpec.Style.FILLED)
        assertThat(spec.showDate).isFalse()
    }

    @Test
    fun decode_blankLocation_becomesNull() {
        val raw = "weatherLocation=   "

        assertThat(StudioWidgetSpec.decode(raw).weatherLocation).isNull()
    }
}

class StudioSizeTest {

    @Test
    fun forOptions_shortInstance_usesBar() {
        assertThat(StudioSize.forOptions(widthDp = 320, heightDp = 40)).isEqualTo(StudioSize.BAR)
    }

    @Test
    fun forOptions_smallInstance_usesCompact() {
        assertThat(StudioSize.forOptions(widthDp = 110, heightDp = 110)).isEqualTo(StudioSize.COMPACT)
    }

    @Test
    fun forOptions_wideInstance_usesWide() {
        assertThat(StudioSize.forOptions(widthDp = 320, heightDp = 110)).isEqualTo(StudioSize.WIDE)
    }

    @Test
    fun forOptions_mediumInstance_usesSquare() {
        assertThat(StudioSize.forOptions(widthDp = 180, heightDp = 180)).isEqualTo(StudioSize.SQUARE)
    }

    @Test
    fun forOptions_unknownSize_usesSquare() {
        assertThat(StudioSize.forOptions(widthDp = 0, heightDp = 0)).isEqualTo(StudioSize.SQUARE)
    }
}

class StudioPaletteTest {

    @Test
    fun eachStyle_hasItsOwnCard() {
        val filled = studioCardBackground(StudioWidgetSpec.Style.FILLED)
        val tonal = studioCardBackground(StudioWidgetSpec.Style.TONAL)
        val transparent = studioCardBackground(StudioWidgetSpec.Style.TRANSPARENT)

        assertThat(filled).isEqualTo(R.drawable.widget_card_background)
        assertThat(tonal).isEqualTo(R.drawable.widget_card_background_tonal)
        assertThat(transparent).isEqualTo(R.drawable.widget_card_background_transparent)
        assertThat(setOf(filled, tonal, transparent)).hasSize(3)
    }
}
