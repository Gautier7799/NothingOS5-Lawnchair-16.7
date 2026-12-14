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

package app.lawnchair.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Process
import android.widget.RemoteViews
import com.android.launcher3.Launcher
import com.android.launcher3.R

/** Home-screen widget that summarizes the app library by category and opens the drawer. */
class CategoryWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val counts = loadCategoryCounts(context)
        val views = RemoteViews(context.packageName, R.layout.widget_categories)
        views.setTextViewText(R.id.widget_categories_google, "Google · ${counts[0]}")
        views.setTextViewText(R.id.widget_categories_system, "System · ${counts[1]}")
        views.setTextViewText(R.id.widget_categories_apps, "Apps · ${counts[2]}")
        val intent = Intent(Intent.ACTION_ALL_APPS)
            .setComponent(ComponentName(context, Launcher::class.java))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pending = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_categories_root, pending)
        appWidgetManager.updateAppWidget(appWidgetIds, views)
    }

    private fun loadCategoryCounts(context: Context): IntArray {
        val launcherApps = context.getSystemService(android.content.pm.LauncherApps::class.java)
            ?: return intArrayOf(0, 0, 0)
        var google = 0
        var system = 0
        var apps = 0
        launcherApps.getActivityList(null, Process.myUserHandle()).forEach { info ->
            val pkg = info.applicationInfo.packageName
            when {
                pkg.startsWith("com.google.") -> google++
                (info.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0 -> system++
                else -> apps++
            }
        }
        return intArrayOf(google, system, apps)
    }
}
