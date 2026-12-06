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

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent

/**
 * Wakes a widget provider when its timeline advances.
 *
 * WidgetKit advances a widget through its timeline itself; on Android the app owns that clock, so
 * the next entry (or the next reload) is handed to [AlarmManager]. The alarm is inexact on purpose:
 * the platform may batch it with other wakeups, which matches WidgetKit's coalesced reloads and
 * avoids the `SCHEDULE_EXACT_ALARM` permission.
 */
object WidgetTimelineScheduler {

    /** Broadcast that asks a provider to rebuild its views and timeline. */
    const val ACTION_TIMELINE_TICK = "app.lawnchair.widgets.action.TIMELINE_TICK"

    /** Never schedule closer than this, so a stale timeline cannot cause an alarm loop. */
    private const val MIN_DELAY_MILLIS = 1_000L

    /** Schedules the next timeline update for [provider], or cancels it when [updateAt] is null. */
    fun schedule(context: Context, provider: Class<out AppWidgetProvider>, updateAt: Long?) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = pendingIntent(context, provider)
        if (updateAt == null) {
            alarmManager.cancel(pendingIntent)
            return
        }
        val triggerAt = maxOf(updateAt, System.currentTimeMillis() + MIN_DELAY_MILLIS)
        alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
    }

    private fun pendingIntent(context: Context, provider: Class<out AppWidgetProvider>) = PendingIntent.getBroadcast(
        context,
        provider.name.hashCode(),
        Intent(context, provider).setAction(ACTION_TIMELINE_TICK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
