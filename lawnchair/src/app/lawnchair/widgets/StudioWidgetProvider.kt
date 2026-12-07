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

import android.appwidget.AppWidgetManager
import android.content.Context
import android.widget.RemoteViews
import app.lawnchair.widgets.studio.StudioSize
import app.lawnchair.widgets.studio.StudioWidgetPreferences
import app.lawnchair.widgets.studio.StudioWidgetRenderer
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

/**
 * Widget Studio: one card that combines the clock, the date, the current weather and the battery.
 *
 * Unlike the single-purpose widgets, everything here is optional, so one placed instance can be as
 * minimal as a clock or as dense as a small dashboard. The renderer is shared with the config
 * screen, which is why the preview and the placed widget cannot diverge.
 */
class StudioWidgetProvider : LawnchairWidgetProvider() {

    override fun buildRemoteViews(context: Context, appWidgetId: Int): RemoteViews {
        val views = render(context, appWidgetId)
        refreshWeather(context, appWidgetId)
        return views
    }

    override fun onWidgetDeleted(context: Context, appWidgetId: Int) {
        StudioWidgetPreferences.delete(context, appWidgetId)
        lastFetchAt.remove(appWidgetId)
    }

    private fun render(context: Context, appWidgetId: Int): RemoteViews {
        val spec = StudioWidgetPreferences.get(context, appWidgetId)
        val size = StudioSize.forOptions(widgetWidth(context, appWidgetId), widgetHeight(context, appWidgetId))
        val weather = WidgetFormat.parseWeatherSnapshot(NativeWidgetPreferences.getWeatherCache(context, appWidgetId))
        val battery = BatteryWidgetProvider.BatteryReading.from(context)
        return StudioWidgetRenderer.render(context, spec, size, weather, battery)
    }

    private fun widgetHeight(context: Context, appWidgetId: Int): Int {
        val manager = AppWidgetManager.getInstance(context) ?: return 0
        val options = runCatching { manager.getAppWidgetOptions(appWidgetId) }.getOrNull() ?: return 0
        return options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
    }

    /**
     * Refreshes the cached forecast at most once per [MIN_REFRESH_MS].
     *
     * The callback repaints through [render] rather than [buildRemoteViews], so a successful fetch
     * cannot start another fetch and spin the network in a loop.
     */
    private fun refreshWeather(context: Context, appWidgetId: Int) {
        val spec = StudioWidgetPreferences.get(context, appWidgetId)
        if (!spec.showWeather) return
        val location = WidgetFormat.parseWeatherLocation(spec.weatherLocation) ?: return

        val now = System.currentTimeMillis()
        val previous = lastFetchAt[appWidgetId]
        if (previous != null && now - previous < MIN_REFRESH_MS) return
        if (!inFlight.add(appWidgetId)) return
        lastFetchAt[appWidgetId] = now

        val appContext = context.applicationContext
        WeatherClient.fetchAsync {
            try {
                val result = WeatherClient.forecast(location.latitude, location.longitude)
                val snapshot = WidgetFormat.WeatherSnapshot(
                    temperatureC = result.temperatureC,
                    weatherCode = result.weatherCode,
                    highC = result.highC,
                    lowC = result.lowC,
                )
                NativeWidgetPreferences.setWeatherCache(appContext, appWidgetId, WidgetFormat.encodeWeatherSnapshot(snapshot))
                AppWidgetManager.getInstance(appContext)?.updateAppWidget(appWidgetId, render(appContext, appWidgetId))
            } finally {
                inFlight.remove(appWidgetId)
            }
        }
    }

    companion object {
        /** Minimum delay between two network refreshes for the same placed widget. */
        private const val MIN_REFRESH_MS = 10 * 60 * 1000L

        private val inFlight: MutableSet<Int> = Collections.synchronizedSet(mutableSetOf())
        private val lastFetchAt = ConcurrentHashMap<Int, Long>()
    }
}
