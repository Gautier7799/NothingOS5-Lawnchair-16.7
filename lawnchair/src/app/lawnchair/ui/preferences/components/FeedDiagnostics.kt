package app.lawnchair.ui.preferences.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import app.lawnchair.FeedBridge
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import com.android.launcher3.R

@Composable
fun FeedDiagnosticsPreference(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val provider = preferenceManager().feedProvider.get()
    val enableFeed = preferenceManager2().enableFeed.getAdapter().state.value
    val text = remember { feedDiagnostics(context, provider, enableFeed) }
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

private fun installed(context: Context, pkg: String): Boolean {
    return try {
        context.packageManager.getPackageInfo(pkg, 0)
        true
    } catch (e: Exception) {
        false
    }
}

private fun serviceVisible(context: Context, pkg: String): Boolean {
    val data = Uri.parse("app://$pkg:${Process.myUid()}").buildUpon()
        .appendQueryParameter("v", "7")
        .appendQueryParameter("cv", "9")
        .build()
    val intent = Intent("com.android.launcher3.WINDOW_OVERLAY").setPackage(pkg).setData(data)
    return try {
        context.packageManager.resolveService(intent, 0) != null
    } catch (e: Exception) {
        false
    }
}

private fun certHash(context: Context, pkg: String): String {
    return try {
        val info = context.packageManager.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
        info.signingInfo?.signingCertificateHistory?.joinToString(" ") {
            Integer.toHexString(it.hashCode())
        } ?: "none"
    } catch (e: Exception) {
        "error"
    }
}

private fun feedDiagnostics(context: Context, provider: String, enableFeed: Boolean): String {
    val bridge = try {
        FeedBridge.getInstance(context).resolveBridge()?.packageName
    } catch (e: Exception) {
        "error"
    }
    val expected = context.resources.getInteger(R.integer.lawnfeed_signature_hash)
    return buildString {
        appendLine("enableFeed=$enableFeed")
        appendLine("provider=$provider")
        appendLine("useBridge=${FeedBridge.useBridge(context)}")
        appendLine("resolved=$bridge")
        appendLine("lawnfeed installed=${installed(context, "app.lawnchair.lawnfeed")}")
        appendLine("lawnfeed service=${serviceVisible(context, "app.lawnchair.lawnfeed")}")
        appendLine("lawnfeed cert=${certHash(context, "app.lawnchair.lawnfeed")}")
        appendLine("expected=0x${Integer.toHexString(expected)}")
        appendLine("pixel installed=${installed(context, "com.google.android.apps.nexuslauncher")}")
        appendLine("google installed=${installed(context, "com.google.android.googlequicksearchbox")}")
        appendLine("google service=${serviceVisible(context, "com.google.android.googlequicksearchbox")}")
    }.trim()
}
