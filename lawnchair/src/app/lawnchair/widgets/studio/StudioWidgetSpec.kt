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

import java.io.StringReader
import java.io.StringWriter
import java.util.Properties

/**
 * The stored configuration of one Widget Studio instance.
 *
 * The spec is what the config screen edits and what the renderer reads, so the two can never drift
 * apart. It is encoded with [Properties] rather than JSON because the unit tests run on the JVM,
 * where Android's `org.json` is only a stub.
 */
data class StudioWidgetSpec(
    val style: Style = Style.FILLED,
    val showDate: Boolean = true,
    val showWeather: Boolean = true,
    val showBattery: Boolean = true,
    val weatherLocation: String? = null,
) {

    enum class Style { FILLED, TONAL, TRANSPARENT }

    fun encode(): String {
        val properties = Properties().apply {
            setProperty(KEY_VERSION, VERSION.toString())
            setProperty(KEY_STYLE, style.name)
            setProperty(KEY_SHOW_DATE, showDate.toString())
            setProperty(KEY_SHOW_WEATHER, showWeather.toString())
            setProperty(KEY_SHOW_BATTERY, showBattery.toString())
            weatherLocation?.let { setProperty(KEY_WEATHER_LOCATION, it) }
        }
        return StringWriter().also { properties.store(it, null) }.toString()
    }

    companion object {
        const val VERSION = 1

        private const val KEY_VERSION = "version"
        private const val KEY_STYLE = "style"
        private const val KEY_SHOW_DATE = "showDate"
        private const val KEY_SHOW_WEATHER = "showWeather"
        private const val KEY_SHOW_BATTERY = "showBattery"
        private const val KEY_WEATHER_LOCATION = "weatherLocation"

        fun decode(raw: String?): StudioWidgetSpec {
            if (raw.isNullOrBlank()) return StudioWidgetSpec()
            return runCatching {
                val properties = Properties().apply { load(StringReader(raw)) }
                StudioWidgetSpec(
                    style = runCatching {
                        Style.valueOf(properties.getProperty(KEY_STYLE).orEmpty())
                    }.getOrDefault(Style.FILLED),
                    showDate = properties.getProperty(KEY_SHOW_DATE)?.toBooleanStrictOrNull() ?: true,
                    showWeather = properties.getProperty(KEY_SHOW_WEATHER)?.toBooleanStrictOrNull() ?: true,
                    showBattery = properties.getProperty(KEY_SHOW_BATTERY)?.toBooleanStrictOrNull() ?: true,
                    weatherLocation = properties.getProperty(KEY_WEATHER_LOCATION)?.takeIf { it.isNotBlank() },
                )
            }.getOrDefault(StudioWidgetSpec())
        }
    }
}
