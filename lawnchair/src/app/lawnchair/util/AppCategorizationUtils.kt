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

package app.lawnchair.util

import android.content.Context
import app.lawnchair.allapps.categories.AppCategories
import app.lawnchair.flowerpot.Flowerpot
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.util.ApplicationInfoWrapper
import java.util.Locale

/**
 * Groups [apps] under stable category ids: system, Google, Flowerpot pots, then everything else.
 *
 * The id, not the title, is the grouping key, so translating a category name can never split a
 * category or move an app into another one. Each app is included at most once, and apps inside a
 * category are ordered consistently so the drawer does not jump between refreshes.
 */
fun categorizeAppsById(
    apps: List<AppInfo>,
    context: Context,
): LinkedHashMap<String, List<AppInfo>> {
    val systemApps = mutableListOf<AppInfo>()
    val googleApps = mutableListOf<AppInfo>()
    val otherApps = mutableListOf<AppInfo>()
    val seenKeys = mutableSetOf<String>()

    apps.forEach { app ->
        val packageName = app.targetPackage ?: return@forEach
        val componentKey = app.toComponentKey().toString()
        if (!seenKeys.add(componentKey)) return@forEach

        // Check Google apps first because some are also preinstalled system apps.
        when {
            packageName.startsWith("com.google.") -> googleApps.add(app)
            app.isSystemApp(context) -> systemApps.add(app)
            else -> otherApps.add(app)
        }
    }

    val result = linkedMapOf<String, List<AppInfo>>()

    fun add(id: String, categoryApps: List<AppInfo>) {
        if (categoryApps.isNotEmpty()) {
            result[id] = categoryApps.sortedBy { it.title.toString().lowercase(Locale.ROOT) }
        }
    }

    add(AppCategories.SYSTEM, systemApps)
    add(AppCategories.GOOGLE, googleApps)

    // Categorize remaining apps using Lawnchair's existing Flowerpot rules.
    // The manager mutates one map per pot, and the drawer may now group on a background thread
    // while the Deck groups on the main thread, so the two must not interleave.
    val flowerpot = Flowerpot.Manager.getInstance(context)
    val categorizedApps = synchronized(flowerpot) { flowerpot.categorizeApps(otherApps) }
    val categorizedKeys = (systemApps + googleApps)
        .mapTo(mutableSetOf()) { it.toComponentKey().toString() }

    categorizedApps.toSortedMap(String.CASE_INSENSITIVE_ORDER).forEach { (potName, categoryApps) ->
        val uniqueApps = categoryApps.filter { app ->
            categorizedKeys.add(app.toComponentKey().toString())
        }
        add(AppCategories.flowerpot(potName), uniqueApps)
    }

    // Keep any app that no rule recognized accessible in a catch-all category.
    val categorizedOtherKeys = categorizedApps.values.flatten()
        .mapTo(mutableSetOf()) { it.toComponentKey().toString() }
    val uncategorized = otherApps.filter { it.toComponentKey().toString() !in categorizedOtherKeys }
    add(AppCategories.OTHER, uncategorized)

    return result
}

private fun AppInfo.isSystemApp(context: Context): Boolean {
    return intent?.let { ApplicationInfoWrapper(context, it).isSystem() } == true
}

/**
 * The same grouping as [categorizeAppsById], keyed by the untranslated English title.
 *
 * The Deck names workspace folders after a category and matches them by that name, so these keys
 * must not move with the UI language. Anything that displays or stores a category should use
 * [categorizeAppsById] and translate the id at the point of display.
 */
fun categorizeAppsWithSystemAndGoogle(
    apps: List<AppInfo>,
    context: Context,
): Map<String, List<AppInfo>> = categorizeAppsById(apps, context)
    .entries
    .associateTo(linkedMapOf()) { (id, categoryApps) ->
        AppCategories.englishTitle(id) to categoryApps
    }
