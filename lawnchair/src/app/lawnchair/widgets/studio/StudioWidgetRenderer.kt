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

import android.content.Context
import android.view.View
import android.widget.RemoteViews
import app.lawnchair.widgets.BatteryWidgetProvider
import app.lawnchair.widgets.WeatherConditions
import app.lawnchair.widgets.WeatherPresentation
import app.lawnchair.widgets.WidgetFormat
import com.android.launcher3.R

/** The layout family a placed Widget Studio instance is rendered with. */
enum class StudioSize {
    COMPACT,
    BAR,
    SQUARE,
    WIDE,
    ;

    companion object {
        /**
         * Picks a layout from the placed widget's reported dp size.
         *
         * Android reports a size range rather than a cell count, so the thresholds are checked
         * from the most constrained shape to the widest.
         */
        fun forOptions(widthDp: Int, heightDp: Int): StudioSize = when {
            widthDp <= 0 || heightDp <= 0 -> SQUARE
            heightDp < 80 -> BAR
            widthDp >= 250 -> WIDE
            widthDp < 150 && heightDp < 150 -> COMPACT
            else -> SQUARE
        }
    }
}

/**
 * Builds the RemoteViews for a [StudioWidgetSpec].
 *
 * Every color that can follow the wallpaper is a resource reference in the layout, never a
 * resolved color int, so the launcher's `RemoteViews.ColorResources` override still applies.
 * The only programmatic color is the low-battery warning, which is semantic rather than thematic.
 */
object StudioWidgetRenderer {

    fun render(
        context: Context,
        spec: StudioWidgetSpec,
        size: StudioSize,
        weather: WidgetFormat.WeatherSnapshot?,
        battery: BatteryWidgetProvider.BatteryReading,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, layoutFor(size))
        views.setInt(R.id.widget_root, "setBackgroundResource", studioCardBackground(spec.style))
        bindDate(views, spec, size)
        bindWeather(context, views, spec, size, weather)
        bindBattery(context, views, spec, size, battery)
        return views
    }

    private fun layoutFor(size: StudioSize): Int = when (size) {
        StudioSize.COMPACT -> R.layout.widget_studio_compact
        StudioSize.BAR -> R.layout.widget_studio_bar
        StudioSize.SQUARE -> R.layout.widget_studio_square
        StudioSize.WIDE -> R.layout.widget_studio_wide
    }

    private fun bindDate(views: RemoteViews, spec: StudioWidgetSpec, size: StudioSize) {
        val show = spec.showDate && (size == StudioSize.SQUARE || size == StudioSize.WIDE)
        views.setViewVisibility(R.id.studio_date, visibility(show))
    }

    private fun bindWeather(
        context: Context,
        views: RemoteViews,
        spec: StudioWidgetSpec,
        size: StudioSize,
        weather: WidgetFormat.WeatherSnapshot?,
    ) {
        views.setViewVisibility(R.id.studio_temp, visibility(spec.showWeather))
        val showCondition = spec.showWeather && (size == StudioSize.SQUARE || size == StudioSize.WIDE)
        views.setViewVisibility(R.id.studio_condition, visibility(showCondition))
        if (!spec.showWeather) return

        if (weather == null) {
            views.setTextViewText(R.id.studio_temp, context.getString(R.string.widget_weather_unset))
            if (showCondition) {
                views.setTextViewText(R.id.studio_condition, context.getString(R.string.widget_studio_weather_unset))
            }
            return
        }

        views.setTextViewText(R.id.studio_temp, WidgetFormat.formatTemperature(weather.temperatureC))
        if (showCondition) {
            views.setTextViewText(
                R.id.studio_condition,
                WeatherPresentation.label(context, WeatherConditions.kindOf(weather.weatherCode)),
            )
        }
    }

    private fun bindBattery(
        context: Context,
        views: RemoteViews,
        spec: StudioWidgetSpec,
        size: StudioSize,
        battery: BatteryWidgetProvider.BatteryReading,
    ) {
        views.setViewVisibility(R.id.studio_battery_text, visibility(spec.showBattery))
        val showBar = spec.showBattery && size != StudioSize.COMPACT
        views.setViewVisibility(R.id.studio_battery_bar, visibility(showBar))
        if (!spec.showBattery) return

        views.setProgressBar(R.id.studio_battery_bar, 100, battery.percent.coerceIn(0, 100), false)
        views.setTextViewText(R.id.studio_battery_text, WidgetFormat.batteryLevelLabel(battery.percent))

        val tone = WidgetFormat.batteryTone(battery.percent, battery.charging || battery.full)
        val warning = tone == WidgetFormat.BatteryTone.LOW || tone == WidgetFormat.BatteryTone.CRITICAL
        if (warning) {
            views.setTextColor(R.id.studio_battery_text, context.getColor(R.color.widget_warning))
        }
    }

    private fun visibility(visible: Boolean): Int = if (visible) View.VISIBLE else View.GONE
}
