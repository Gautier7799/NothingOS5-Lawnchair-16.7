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

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import app.lawnchair.widgets.timeline.WidgetFamily
import app.lawnchair.widgets.timeline.WidgetTimeline
import app.lawnchair.widgets.timeline.WidgetTimelineScheduler

/**
 * Base class for the native Lawnchair widget library.
 *
 * Each widget is a plain [AppWidgetProvider] that renders a [RemoteViews] layout. Text and
 * progress views are backed by Lawnchair's `system_*` color resources, which
 * [app.lawnchair.AccentColorExtractor] rewrites from the wallpaper, so the widgets follow the
 * user's dynamic color without any per-widget theming code.
 */
abstract class LawnchairWidgetProvider : AppWidgetProvider() {

    final override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { appWidgetId ->
            val views = runCatching { buildRemoteViews(context, appWidgetId) }.getOrNull() ?: return@forEach
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
        scheduleNextTimelineUpdate(context, appWidgetIds)
    }

    final override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        // Re-render on resize so the responsive layout (compact vs wide) is picked up.
        val views = runCatching { buildRemoteViews(context, appWidgetId) }.getOrNull() ?: return
        appWidgetManager.updateAppWidget(appWidgetId, views)
        scheduleNextTimelineUpdate(context, intArrayOf(appWidgetId))
    }

    final override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach {
            NativeWidgetPreferences.delete(context, it)
            onWidgetDeleted(context, it)
        }
        scheduleNextTimelineUpdate(context, intArrayOf())
    }

    /** Called once per deleted instance, after the shared preferences have been cleared. */
    protected open fun onWidgetDeleted(context: Context, appWidgetId: Int) = Unit

    /**
     * Handles the shared refresh broadcasts. Subclasses that need extra actions override this and
     * call `super` first so the shared handling still runs.
     */
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH -> refreshAll(context)

            WidgetTimelineScheduler.ACTION_TIMELINE_TICK -> refreshAll(context)

            // Sent by the platform when the next scheduled alarm changes.
            AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED -> refreshAll(context)
        }
    }

    /** Renders the widget for [appWidgetId]. Must never return null. */
    abstract fun buildRemoteViews(context: Context, appWidgetId: Int): RemoteViews

    /**
     * The timeline of content changes for [appWidgetId], or null when the widget has no predicted
     * updates. The base provider uses it to wake the widget exactly when the next entry is due.
     */
    protected open fun timeline(context: Context, appWidgetId: Int): WidgetTimeline<*>? = null

    private fun scheduleNextTimelineUpdate(context: Context, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) {
            // No instance left: drop the pending alarm for this provider.
            WidgetTimelineScheduler.schedule(context, javaClass, null)
            return
        }
        val now = System.currentTimeMillis()
        val nextUpdateAt = appWidgetIds
            .map { appWidgetId -> runCatching { timeline(context, appWidgetId)?.nextUpdateAt(now) }.getOrNull() }
            .filterNotNull()
            .minOrNull()
        WidgetTimelineScheduler.schedule(context, javaClass, nextUpdateAt)
    }

    /**
     * The horizontal span of a placed widget, derived from its current options.
     *
     * Widgets use this to switch between a compact and a wide layout instead of relying on a
     * single layout that merely stretches.
     */
    protected fun widgetWidth(context: Context, appWidgetId: Int): Int {
        val manager = AppWidgetManager.getInstance(context) ?: return 0
        val options = runCatching { manager.getAppWidgetOptions(appWidgetId) }.getOrNull() ?: return 0
        return options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
    }

    /** The size family of a placed widget, derived from its current options. */
    protected fun widgetFamily(context: Context, appWidgetId: Int): WidgetFamily {
        val manager = AppWidgetManager.getInstance(context) ?: return WidgetFamily.SYSTEM_SMALL
        val options = runCatching { manager.getAppWidgetOptions(appWidgetId) }.getOrNull()
            ?: return WidgetFamily.SYSTEM_SMALL
        return WidgetFamily.forSize(
            options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH),
            options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT),
        )
    }

    /**
     * Rebuilds every placed instance of this widget. Used for content that the platform does not
     * refresh on its own (for example a reconfiguration or an explicit refresh broadcast).
     */
    protected fun refreshAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val ids = manager.getAppWidgetIds(android.content.ComponentName(context, javaClass))
        if (ids.isEmpty()) return
        onUpdate(context, manager, ids)
    }

    companion object {
        /** Explicit refresh request handled by [onReceive]. */
        const val ACTION_REFRESH = "app.lawnchair.widgets.action.REFRESH"

        /** Below this width (dp) a widget renders its compact layout. */
        const val WIDE_WIDTH_DP = 200
    }
}
