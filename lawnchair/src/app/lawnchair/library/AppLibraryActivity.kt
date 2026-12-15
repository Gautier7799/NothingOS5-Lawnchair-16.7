package app.lawnchair.library

import android.app.LauncherApps
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.lawnchair.data.folder.FolderEntry
import app.lawnchair.data.folder.model.FolderViewModel
import app.lawnchair.util.App
import app.lawnchair.util.appsState
import app.lawnchair.util.categorizeAppsWithSystemAndGoogle
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.util.ComponentKey
import java.util.Locale

class AppLibraryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        setContent {
            val dark = androidx.compose.foundation.isSystemInDarkTheme()
            val scheme = if (android.os.Build.VERSION.SDK_INT >= 31) {
                if (dark) androidx.compose.material3.dynamicDarkColorScheme(this)
                else androidx.compose.material3.dynamicLightColorScheme(this)
            } else {
                if (dark) androidx.compose.material3.darkColorScheme()
                else androidx.compose.material3.lightColorScheme()
            }
            MaterialTheme(colorScheme = scheme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppLibraryScreen(onClose = ::finish)
                }
            }
        }
    }
}

private data class LibraryCategory(
    val id: String,
    val title: String,
    val apps: List<App>,
    val custom: Boolean = false,
)

@Composable
private fun AppLibraryScreen(
    onClose: () -> Unit,
    folderViewModel: FolderViewModel = viewModel(),
) {
    val context = LocalContext.current
    val apps by appsState()
    val folders by folderViewModel.folders.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf<String?>(null) }

    val categories = remember(apps, folders) {
        buildLibraryCategories(context, apps, folders.orEmpty())
    }
    val selected = categories.firstOrNull { it.id == selectedCategory }
    val normalizedQuery = query.trim().lowercase(Locale.getDefault())
    val searchResults = remember(apps, normalizedQuery) {
        if (normalizedQuery.isEmpty()) emptyList()
        else apps.filter { it.label.lowercase(Locale.getDefault()).contains(normalizedQuery) }
    }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 20.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selected != null) {
                IconButton(onClick = { selectedCategory = null }) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                }
            } else {
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close library")
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = selected?.title ?: "App Library",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (selected != null) "${selected.apps.size} apps" else "${apps.size} apps",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        LibrarySearchField(
            query = query,
            onQueryChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(18.dp))

        when {
            normalizedQuery.isNotEmpty() -> {
                LibraryAppGrid(
                    apps = searchResults,
                    onAppClick = { launchLibraryApp(context, it) },
                    emptyMessage = "No apps found",
                    modifier = Modifier.weight(1f),
                )
            }
            selected != null -> {
                LibraryAppGrid(
                    apps = selected.apps,
                    onAppClick = { launchLibraryApp(context, it) },
                    modifier = Modifier.weight(1f),
                )
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(categories, key = { it.id }) { category ->
                        LibraryCategoryCard(category) { selectedCategory = category.id }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibrarySearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.size(10.dp))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            decorationBox = { inner ->
                Box {
                    if (query.isEmpty()) {
                        Text("Search apps", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    inner()
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun LibraryCategoryCard(
    category: LibraryCategory,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(154.dp),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    category.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    category.apps.size.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                category.apps.take(4).forEach { app ->
                    Image(
                        bitmap = app.icon.asImageBitmap(),
                        contentDescription = app.label,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryAppGrid(
    apps: List<App>,
    onAppClick: (App) -> Unit,
    modifier: Modifier = Modifier,
    emptyMessage: String? = null,
) {
    if (apps.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(emptyMessage ?: "No apps in this category", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 76.dp),
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 28.dp, top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        items(apps, key = { it.key.toString() }) { app ->
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { onAppClick(app) }.padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    bitmap = app.icon.asImageBitmap(),
                    contentDescription = app.label,
                    modifier = Modifier.size(52.dp),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    app.label,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

private fun buildLibraryCategories(
    context: Context,
    apps: List<App>,
    folders: List<FolderEntry>,
): List<LibraryCategory> {
    if (apps.isEmpty()) return emptyList()
    val appByKey = apps.associateBy { it.key.toString() }
    val assigned = mutableSetOf<String>()
    val result = mutableListOf<LibraryCategory>()

    folders.sortedBy { it.rank }.forEach { folder ->
        val members = folder.itemComponentKeys.mapNotNull(appByKey::get)
        if (members.isNotEmpty()) {
            assigned += members.map { it.key.toString() }
            result += LibraryCategory("folder:${folder.id}", folder.title, members, custom = true)
        }
    }

    val available = apps.filterNot { it.key.toString() in assigned }
    if (available.isNotEmpty()) {
        val grouped = categorizeAppsWithSystemAndGoogle(
            available.map { it.toAppInfo(context) },
            context,
        )
        grouped.forEach { (title, appInfos) ->
            val keys = appInfos.map { ComponentKey(it.componentName, it.user).toString() }.toSet()
            val members = available.filter { it.key.toString() in keys }
            if (members.isNotEmpty()) {
                result += LibraryCategory("auto:$title", title, members)
                assigned += members.map { it.key.toString() }
            }
        }
    }

    val remaining = apps.filterNot { it.key.toString() in assigned }
    if (remaining.isNotEmpty()) result += LibraryCategory("auto:other", "Other Apps", remaining)
    return result
}

private fun launchLibraryApp(context: Context, app: App) {
    val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return
    try {
        launcherApps.startMainActivity(app.key.componentName, app.key.user, null, null)
    } catch (_: SecurityException) {
        // The app may have been disabled or its profile may no longer be available.
    } catch (_: IllegalStateException) {
        // Profile or launcher state changed while the library was open.
    }
}
