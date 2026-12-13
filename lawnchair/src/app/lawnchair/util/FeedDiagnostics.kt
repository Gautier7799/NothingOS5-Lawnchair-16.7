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
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import app.lawnchair.FeedBridge
import app.lawnchair.nexuslauncher.OverlayCallbackImpl
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.preferences2.PreferenceManager2
import com.google.android.libraries.launcherclient.FeedLog
import com.google.android.libraries.launcherclient.LauncherClientService
import com.patrykmichalik.opto.core.firstBlocking

/**
 * Collects the state that decides whether the minus-one feed can work. The launcher has no log
 * export, so this is the only way to get a report out of a device without adb.
 */
object FeedDiagnostics {

    private const val LAWNFEED = "app.lawnchair.lawnfeed"
    private const val AIDL_BRIDGE = "amirz.aidlbridge"
    private const val GOOGLE_APP = "com.google.android.googlequicksearchbox"
    private const val PIXEL_LAUNCHER = "com.google.android.apps.nexuslauncher"
    private const val OVERLAY_ACTION = "com.android.launcher3.WINDOW_OVERLAY"

    fun collect(context: Context): String = buildString {
        appendLine("Lawnchair: ${context.packageName} debuggable=${isDebuggable(context)}")
        appendLine()
        appendLine("Lawnfeed: ${describePackage(context, LAWNFEED)}")
        appendLine("  signature hash: ${signatureHash(context, LAWNFEED)} (expected 0x60e8fb7d)")
        appendLine("  overlay service: ${overlayService(context, LAWNFEED)}")
        appendLine("Google app: ${describePackage(context, GOOGLE_APP)}")
        appendLine("Pixel launcher: ${describePackage(context, PIXEL_LAUNCHER)}")
        appendLine("AIDLBridge: ${describePackage(context, AIDL_BRIDGE)}")
        appendLine()
        val providers = FeedBridge.getAvailableProviders(context)
            .map { it.packageName }
            .toList()
            .sorted()
        appendLine("providers: ${if (providers.isEmpty()) "(none)" else providers.joinToString()}")
        appendLine()
        val bridge = FeedBridge.getInstance(context).resolveBridge()
        appendLine("resolveBridge(): ${bridge?.packageName ?: "null"}")
        appendLine("useBridge: ${FeedBridge.useBridge(context)}")
        appendLine("minusOneAvailable: ${OverlayCallbackImpl.minusOneAvailable(context)}")
        appendLine("feedProvider pref: '${PreferenceManager.getInstance(context).feedProvider.get()}'")
        appendLine("enableFeed pref: ${PreferenceManager2.getInstance(context).enableFeed.firstBlocking()}")
        val client = LauncherClientService.sInstance?.client
        appendLine(
            if (client == null) {
                "LauncherClient: null"
            } else {
                "LauncherClient: feedEnabled=${client.isFeedEnabled} " +
                    "serviceState=${client.serviceState} overlay=${client.hasOverlay()}"
            },
        )
        appendLine()
        appendLine("Lifecycle log:")
        append(FeedLog.dump().ifEmpty { "(empty)\n" })
    }

    fun share(context: Context) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Lawnchair feed diagnostics")
            putExtra(Intent.EXTRA_TEXT, collect(context))
        }
        context.startActivity(
            Intent.createChooser(intent, "Share feed diagnostics")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    private fun describePackage(context: Context, packageName: String): String = try {
        val info = context.packageManager.getPackageInfo(packageName, 0)
        val versionCode = if (android.os.Build.VERSION.SDK_INT >= 28) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
        "installed (versionName=${info.versionName}, versionCode=$versionCode)"
    } catch (_: PackageManager.NameNotFoundException) {
        "not installed"
    }

    private fun signatureHash(context: Context, packageName: String): String = try {
        getSignatureHash(context, packageName)?.let { "0x" + java.lang.Long.toHexString(it) } ?: "null"
    } catch (e: Exception) {
        "error: ${e.javaClass.simpleName}: ${e.message}"
    }

    private fun overlayService(context: Context, packageName: String): String = try {
        val intent = Intent(OVERLAY_ACTION)
            .setPackage(packageName)
            .setData(
                Uri.parse("app://$packageName:${Process.myUid()}")
                    .buildUpon()
                    .appendQueryParameter("v", "7")
                    .appendQueryParameter("cv", "9")
                    .build(),
            )
        val info = context.packageManager.resolveService(intent, 0)
        info?.serviceInfo?.let { "${it.name} exported=${it.exported}" } ?: "not resolved"
    } catch (e: Exception) {
        "error: ${e.javaClass.simpleName}: ${e.message}"
    }

    private fun isDebuggable(context: Context): Boolean = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
}
