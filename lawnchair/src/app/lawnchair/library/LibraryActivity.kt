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

package app.lawnchair.library

import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import app.lawnchair.ui.theme.EdgeToEdge
import app.lawnchair.ui.theme.LawnchairTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A standalone App Library: every launchable app, grouped into sections and
 * searchable. It reads apps from LauncherApps so it does not depend on the
 * launcher process, and it reuses the same Google/System/Apps split the drawer
 * already uses.
 */
class LibraryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LawnchairTheme {
                EdgeToEdge()
                LibraryScreen()
            }
        }
    }
}

private data class LibraryApp(
    val componentName: android.content.ComponentName,
    val label: String,
    val icon: Bitmap,
    val packageName: String,
    val isSystem: Boolean,
)

private const val ICON_PX = 144

private suspend fun loadLibraryApps(context: android.content.Context): List<LibraryApp> =
    withContext(Dispatchers.IO) {
        val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return@withContext emptyList()
        val density = context.resources.displayMetrics.densityDpi
        launcherApps.getActivityList(null, Process.myUserHandle())
            .map { info ->
                val flags = info.applicationInfo.flags
                LibraryApp(
                    componentName = info.componentName,
                    label = info.label?.toString().orEmpty(),
                    icon = info.getIcon(density).toBitmap(ICON_PX, ICON_PX),
                    packageName = info.applicationInfo.packageName,
                    isSystem = (flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0,
                )
            }
            .sortedBy { it.label.lowercase() }
    }

private fun groupApps(apps: List<LibraryApp>): List<Pair<String, List<LibraryApp>>> {
    val google = apps.filter { it.packageName.startsWith("com.google.") }
    val system = apps.filter { !it.packageName.startsWith("com.google.") && it.isSystem }
    val user = apps.filter { !it.packageName.startsWith("com.google.") && !it.isSystem }
    return buildList {
        if (google.isNotEmpty()) add("Google" to google)
        if (system.isNotEmpty()) add("System" to system)
        if (user.isNotEmpty()) add("Apps" to user)
    }
}

@Composable
private fun LibraryScreen() {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val allApps by produceState(initialValue = emptyList<LibraryApp>()) {
        value = loadLibraryApps(context)
    }
    val filtered = remember(allApps, query) {
        if (query.isBlank()) {
            allApps
        } else {
            allApps.filter { it.label.contains(query, ignoreCase = true) }
        }
    }
    val sections = remember(filtered) { groupApps(filtered) }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text("Search apps") },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 80.dp),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            sections.forEach { (title, apps) ->
                item(key = "header-$title", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 4.dp),
                    )
                }
                items(apps, key = { it.componentName.flattenToString() }) { app ->
                    LibraryTile(app) {
                        val launcherApps = context.getSystemService(LauncherApps::class.java)
                        launcherApps?.startMainActivity(
                            app.componentName,
                            Process.myUserHandle(),
                            null,
                            null,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryTile(app: LibraryApp, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
    ) {
        Image(
            bitmap = app.icon.asImageBitmap(),
            contentDescription = app.label,
            modifier = Modifier
                .size(52.dp)
                .padding(2.dp),
        )
        Text(
            text = app.label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
        )
    }
}
