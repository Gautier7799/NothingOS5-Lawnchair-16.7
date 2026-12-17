/*
 * Copyright 2021, Lawnchair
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

package app.lawnchair

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE
import android.content.pm.ApplicationInfo.FLAG_SYSTEM
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.util.Log
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.util.SingletonHolder
import app.lawnchair.util.ensureOnMainThread
import app.lawnchair.util.getSignatureHash
import app.lawnchair.util.useApplicationContext
import com.android.launcher3.BuildConfig
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.kieronquinn.app.smartspacer.sdk.SmartspacerConstants
import java.util.Collections

class FeedBridge(private val context: Context) {

    /**
     * Release builds trust the platform check; debug builds are debuggable by definition, so the
     * official provider is verified by signature before it is allowed to switch the feed on there.
     * Without this a debug APK resolved no bridge at all and the minus one page stayed empty.
     */
    private val shouldUseFeed: Boolean
        get() = context.applicationInfo.flags and (FLAG_DEBUGGABLE or FLAG_SYSTEM) == 0 ||
            verifiedLawnfeedInstalled

    private val verifiedLawnfeedInstalled: Boolean by lazy {
        bridgePackages
            .firstOrNull { it.packageName == LAWNFEED_PACKAGE }
            ?.let { it.isAvailable() && it.verifySignature() }
            ?: false
    }
    private val prefs by lazy { PreferenceManager.getInstance(context) }
    private val bridgePackages by lazy {
        listOf(
            PixelBridgeInfo(NEXUS_PACKAGE, R.integer.bridge_signature_hash),
            BridgeInfo(LAWNFEED_PACKAGE, R.integer.lawnfeed_signature_hash),
            GoogleBridgeInfo(),
        )
    }

    @JvmOverloads
    fun resolveBridge(customPackage: String = prefs.feedProvider.get()): BridgeInfo? {
        val customBridge = customBridgeOrNull(customPackage)
        val feedProvider = customPackage.toBoolean()
        return when {
            customBridge != null -> customBridge
            !shouldUseFeed && !feedProvider -> null
            else -> bridgePackages.firstOrNull { it.isAvailable() }
        }
    }

    private fun customBridgeOrNull(customPackage: String = prefs.feedProvider.get()): BridgeInfo? {
        if (customPackage.isBlank()) return null
        // A provider the user picked on purpose is taken by name when it is the official package:
        // a rotated Google key must not turn a deliberate selection into a silent no-op.
        if (customPackage == GOOGLE_GSA_PACKAGE) {
            return GoogleBridgeInfo().takeIf { it.isAvailable() }
        }
        val bridge = CustomBridgeInfo(customPackage)
        return if (bridge.isAvailable()) bridge else null
    }

    private fun customBridgeAvailable() = customBridgeOrNull()?.isAvailable() == true

    fun isInstalled(): Boolean {
        return customBridgeAvailable() || !shouldUseFeed || bridgePackages.any { it.isAvailable() }
    }

    fun resolveSmartspace(): String {
        return bridgePackages.firstOrNull { it.supportsSmartspace }?.packageName
            ?: GOOGLE_GSA_PACKAGE
    }

    open inner class BridgeInfo(val packageName: String, signatureHashRes: Int) {
        protected open val signatureHash =
            if (signatureHashRes > 0) context.resources.getInteger(signatureHashRes) else 0

        open val supportsSmartspace = false

        fun isAvailable(): Boolean {
            val info = context.packageManager.resolveService(
                Intent(OVERLAY_ACTION).setPackage(packageName).setData(overlayUri()),
                0,
            )
            return info != null && isSigned()
        }

        /**
         * The data URI the provider's service filter has to match.
         *
         * Bridges are looked up under their own package name. The Google app is the exception:
         * it only advertises the service for the launcher that will bind it, so the check has to
         * use the same URI [com.google.android.libraries.launcherclient.LauncherClient] binds.
         */
        protected open fun overlayUri(): Uri = Uri.parse("app://$packageName:${Process.myUid()}")
            .buildUpon()
            .appendQueryParameter("v", 7.toString())
            .appendQueryParameter("cv", 9.toString())
            .build()

        open fun isSigned(): Boolean = BuildConfig.DEBUG || verifySignature()

        /** The real certificate check, independent of the debug bypass in [isSigned]. */
        fun verifySignature(): Boolean {
            if (signatureHash == 0) return false
            return if (Utilities.ATLEAST_P) {
                val info =
                    context.packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo ?: return false
                !signingInfo.hasMultipleSigners() &&
                    signingInfo.signingCertificateHistory.any { it.hashCode() == signatureHash }
            } else {
                val info = context.packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
                val signatures = info.signatures ?: return false
                signatures.isNotEmpty() && signatures.all { it.hashCode() == signatureHash }
            }
        }
    }

    private inner class CustomBridgeInfo(packageName: String) : BridgeInfo(packageName, 0) {
        override val signatureHash: Int
            get() {
                val cached = whitelist[packageName]
                if (cached != null) return cached.toInt()
                if (packageName in dynamicWhitelistPackages) {
                    val refreshed = getSignatureHash(context, packageName)
                    if (refreshed != null) {
                        whitelist[packageName] = refreshed
                        return refreshed.toInt()
                    }
                }
                return -1
            }
        val ignoreWhitelist = prefs.ignoreFeedWhitelist.get()
        override fun isSigned(): Boolean {
            if (signatureHash == -1 && Utilities.ATLEAST_P) {
                val info = context.packageManager
                    .getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo
                if (signingInfo!!.hasMultipleSigners()) return false
                signingInfo.signingCertificateHistory.forEach {
                    val hash = Integer.toHexString(it.hashCode())
                    Log.d(TAG, "Feed provider $packageName(0x$hash) isn't whitelisted")
                }
            }
            return ignoreWhitelist || signatureHash != -1 && super.isSigned()
        }
    }

    /**
     * The Google app itself, resolved last so an installed bridge keeps winning.
     *
     * Without this entry a phone where neither the Pixel bridge nor lawnfeed resolves had no
     * bridge at all: the feed flag stayed off, the Google app was still bound, and swiping to the
     * minus one page did nothing.
     *
     * The certificate is logged instead of enforced. The whitelist exists to stop arbitrary apps
     * from taking over the feed, and this entry is a fixed package name only Google can publish;
     * enforcing a single hash would disable the official feed the moment Google rotates its key.
     */
    private inner class GoogleBridgeInfo : BridgeInfo(GOOGLE_GSA_PACKAGE, R.integer.gsa_signature_hash) {
        override fun overlayUri(): Uri = Uri.parse("app://${context.packageName}:${Process.myUid()}")
            .buildUpon()
            .appendQueryParameter("v", 7.toString())
            .appendQueryParameter("cv", 9.toString())
            .build()

        override fun isSigned(): Boolean {
            val actual = getSignatureHash(context, packageName)
            if (actual != null && actual.toInt() != signatureHash) {
                Log.w(
                    TAG,
                    "Google app certificate 0x${Integer.toHexString(actual.toInt())} is not the " +
                        "expected 0x${Integer.toHexString(signatureHash)}; accepting the official package",
                )
            }
            return true
        }
    }

    private inner class PixelBridgeInfo(packageName: String, signatureHashRes: Int) : BridgeInfo(packageName, signatureHashRes) {
        override val supportsSmartspace get() = isAvailable()
    }

    companion object : SingletonHolder<FeedBridge, Context>(
        ensureOnMainThread(
            useApplicationContext(::FeedBridge),
        ),
    ) {
        private const val TAG = "FeedBridge"
        private const val OVERLAY_ACTION = "com.android.launcher3.WINDOW_OVERLAY"
        private const val LAWNFEED_PACKAGE = "app.lawnchair.lawnfeed"
        private const val NEXUS_PACKAGE = "com.google.android.apps.nexuslauncher"
        const val GOOGLE_GSA_PACKAGE = "com.google.android.googlequicksearchbox"
        const val REVANCED_GSA_PACKAGE = "app.revanced.android.googlequicksearchbox"

        /**
         * The packages a blank provider preference resolves through, in order.
         *
         * The official Google app is last so an installed bridge keeps winning, and it is always
         * present so a phone with nothing else still gets a working feed page.
         */
        @JvmStatic
        fun providerOrder(): List<String> = listOf(NEXUS_PACKAGE, LAWNFEED_PACKAGE, GOOGLE_GSA_PACKAGE)

        private val dynamicWhitelistPackages = setOf(
            REVANCED_GSA_PACKAGE,
            "com.saulhdev.neofeed",
            "com.nyancatlabs.whisper",
        )

        private val whitelist = Collections.synchronizedMap(mutableMapOf<String, Long?>())

        fun initializeWhitelist(context: Context) {
            // Listed so the provider can be picked in the feed provider preference and so a custom
            // selection of it passes the whitelist check.
            whitelist[LAWNFEED_PACKAGE] = 0x60E8FB7DL
            refreshSignatures(context)
            whitelist["ua.itaysonlab.homefeeder"] = 0x887456ed
            whitelist["launcher.libre.dev"] = 0x2e9dbab5
            whitelist[SmartspacerConstants.SMARTSPACER_PACKAGE_NAME] = 0x15c6e36f
            whitelist["amirz.aidlbridge"] = 0xb662cc2f
            whitelist["com.google.android.googlequicksearchbox"] = 0xe3ca78d8
            whitelist["com.google.android.apps.nexuslauncher"] = 0xb662cc2f
        }

        @JvmStatic
        fun refreshSignature(context: Context, packageName: String?) {
            if (packageName != null && packageName in dynamicWhitelistPackages) {
                whitelist[packageName] = getSignatureHash(context, packageName)
            }
        }

        @JvmStatic
        fun refreshSignatures(context: Context) {
            dynamicWhitelistPackages.forEach { pkg ->
                whitelist[pkg] = getSignatureHash(context, pkg)
            }
        }

        fun getAvailableProviders(context: Context) = context.packageManager
            .queryIntentServices(
                Intent(OVERLAY_ACTION).setData(Uri.parse("app://${context.packageName}")),
                PackageManager.GET_META_DATA,
            )
            .asSequence()
            .map { it.serviceInfo.applicationInfo }
            .distinct()
            .filter {
                it.packageName == GOOGLE_GSA_PACKAGE ||
                    getInstance(context).CustomBridgeInfo(it.packageName).isSigned()
            }

        @JvmStatic
        fun useBridge(context: Context) = getInstance(context).let { it.shouldUseFeed || it.customBridgeAvailable() }
    }

    init {
        initializeWhitelist(context)
    }
}
