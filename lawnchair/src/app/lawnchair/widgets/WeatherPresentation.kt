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

package app.lawnchair.widgets

import android.content.Context
import com.android.launcher3.R

/** Icon and localized label for a [WeatherKind], shared by every weather-aware widget. */
object WeatherPresentation {

    fun iconFor(kind: WeatherKind): Int = when (kind) {
        WeatherKind.CLEAR -> R.drawable.ic_weather_clear
        WeatherKind.PARTLY_CLOUDY -> R.drawable.ic_weather_partly_cloudy
        WeatherKind.CLOUDY -> R.drawable.ic_weather_cloudy
        WeatherKind.FOG -> R.drawable.ic_weather_fog
        WeatherKind.DRIZZLE -> R.drawable.ic_weather_drizzle
        WeatherKind.RAIN -> R.drawable.ic_weather_rain
        WeatherKind.SNOW -> R.drawable.ic_weather_snow
        WeatherKind.THUNDER -> R.drawable.ic_weather_thunder
        WeatherKind.UNKNOWN -> R.drawable.ic_weather_unknown
    }

    fun label(context: Context, kind: WeatherKind): String = context.getString(
        when (kind) {
            WeatherKind.CLEAR -> R.string.widget_weather_condition_clear
            WeatherKind.PARTLY_CLOUDY -> R.string.widget_weather_condition_partly_cloudy
            WeatherKind.CLOUDY -> R.string.widget_weather_condition_cloudy
            WeatherKind.FOG -> R.string.widget_weather_condition_fog
            WeatherKind.DRIZZLE -> R.string.widget_weather_condition_drizzle
            WeatherKind.RAIN -> R.string.widget_weather_condition_rain
            WeatherKind.SNOW -> R.string.widget_weather_condition_snow
            WeatherKind.THUNDER -> R.string.widget_weather_condition_thunder
            WeatherKind.UNKNOWN -> R.string.widget_weather_condition_unknown
        },
    )
}
