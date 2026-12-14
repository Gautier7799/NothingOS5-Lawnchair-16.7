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

package app.lawnchair.idroid

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Process
import android.util.Log

/**
 * Launches iDroid (github.com/tiann/iDroid), which runs iOS inside an ordinary app.
 *
 * iDroid exposes no API for listing or starting individual iOS apps, so this only
 * reaches its two public entry points: the main activity and its "settings" shortcut.
 */
object IdroidLauncher {
    const val PACKAGE = "dev.idroid.panel"
    const val MAIN_ACTIVITY = "dev.idroid.panel.MainActivity"
    private const val SETTINGS_SHORTCUT_ID = "settings"
    private const val TAG = "IdroidLauncher"

    fun isInstalled(context: Context): Boolean =
        context.packageManager.getLaunchIntentForPackage(PACKAGE) != null

    fun open(context: Context): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(PACKAGE, MAIN_ACTIVITY)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    /**
     * SettingsActivity is not exported, so it can only be reached through the manifest
     * shortcut. LauncherApps.startShortcut needs the launcher role, which Lawnchair has.
     */
    fun openSettings(context: Context): Boolean {
        val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return false
        val query = LauncherApps.ShortcutQuery().apply {
            setPackage(PACKAGE)
            setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC,
            )
        }
        return try {
            val shortcut = launcherApps
                .getShortcuts(query, Process.myUserHandle())
                ?.firstOrNull { it.id == SETTINGS_SHORTCUT_ID }
                ?: return false
            launcherApps.startShortcut(
                PACKAGE,
                shortcut.id,
                null,
                null,
                Process.myUserHandle(),
            )
            true
        } catch (exception: RuntimeException) {
            Log.w(TAG, "Unable to open iDroid settings", exception)
            false
        }
    }
}
