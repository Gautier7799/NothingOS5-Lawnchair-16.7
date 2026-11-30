package app.lawnchair.ui.preferences.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Process
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import app.lawnchair.FeedBridge
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import com.android.launcher3.R

@Composable
fun FeedDiagnosticsPreference(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val text = remember { feedDiagnostics(context) }
    ClickablePreference(
        label = "Feed diagnostics",
        subtitle = text,
        modifier = modifier,
        onClick = {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("feed diagnostics", text))
            Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
        },
    )
}

private fun feedDiagnostics(context: Context): String {
    val pm = context.packageManager
    fun installed(pkg: String) = runCatching { pm.getPackageInfo(pkg, 0); true }.getOrDefault(false)
    fun serviceVisible(pkg: String) = runCatching {
        pm.resolveService(
            Intent("com.android.launcher3.WINDOW_OVERLAY")
                .setPackage(pkg)
                .setData(
                    Uri.parse("app://$pkg:${Process.myUid()}").buildUpon()
                        .appendQueryParameter("v", "7")
                        .appendQueryParameter("cv", "9")
                        .build(),
                ),
            0,
        ) != null
    }.getOrDefault(false)
    fun certHash(pkg: String) = runCatching {
        val info = pm.getPackageInfo(pkg, android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES)
        info.signingInfo?.signingCertificateHistory?.joinToString(" ") {
            Integer.toHexString(it.hashCode())
        } ?: "none"
    }.getOrDefault("error")

    val bridge = runCatching { FeedBridge.getInstance(context).resolveBridge() }.getOrNull()
    val prefs = preferenceManager()
    return buildString {
        appendLine("enableFeed=${preferenceManager2().enableFeed.get()}")
        appendLine("provider='${prefs.feedProvider.get()}'")
        appendLine("useBridge=${FeedBridge.useBridge(context)}")
        appendLine("resolved=${bridge?.packageName ?: "none"}")
        appendLine("lawnfeed installed=${installed("app.lawnchair.lawnfeed")}")
        appendLine("lawnfeed service=${serviceVisible("app.lawnchair.lawnfeed")}")
        appendLine("lawnfeed cert=${certHash("app.lawnchair.lawnfeed")}")
        appendLine("expected=0x${Integer.toHexString(context.resources.getInteger(R.integer.lawnfeed_signature_hash))}")
        appendLine("pixel installed=${installed("com.google.android.apps.nexuslauncher")}")
        appendLine("google installed=${installed("com.google.android.googlequicksearchbox")}")
        appendLine("google service=${serviceVisible("com.google.android.googlequicksearchbox")}")
    }.trim()
}
