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

package app.lawnchair.widgets

import android.app.WallpaperManager
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.lawnchair.AccentColorExtractor
import app.lawnchair.ui.theme.EdgeToEdge
import app.lawnchair.ui.theme.LawnchairTheme
import app.lawnchair.widgets.studio.StudioSize
import app.lawnchair.widgets.studio.StudioWidgetPreferences
import app.lawnchair.widgets.studio.StudioWidgetRenderer
import app.lawnchair.widgets.studio.StudioWidgetSpec
import com.android.launcher3.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Configuration screen for Widget Studio.
 *
 * The preview is not a mock-up: it inflates the same [StudioWidgetRenderer] output the home screen
 * will use, so a style or content change is visible exactly as it will look when placed.
 */
class StudioWidgetConfigActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_CANCELED)
            finish()
            return
        }

        val initial = StudioWidgetPreferences.get(this, appWidgetId)

        setContent {
            LawnchairTheme {
                EdgeToEdge()
                StudioConfigScreen(
                    appWidgetId = appWidgetId,
                    initial = initial,
                    onSave = { spec ->
                        if (spec.weatherLocation != initial.weatherLocation) {
                            NativeWidgetPreferences.setWeatherCache(this, appWidgetId, null)
                        }
                        StudioWidgetPreferences.set(this, appWidgetId, spec)
                        requestUpdate(appWidgetId)
                        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
                        finish()
                    },
                    onCancel = {
                        setResult(RESULT_CANCELED)
                        finish()
                    },
                )
            }
        }
    }

    private fun requestUpdate(appWidgetId: Int) {
        val manager = AppWidgetManager.getInstance(this) ?: return
        val provider = manager.getAppWidgetInfo(appWidgetId)?.provider ?: return
        sendBroadcast(
            Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).apply {
                component = provider
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(appWidgetId))
            },
        )
    }
}

@Composable
private fun StudioConfigScreen(
    appWidgetId: Int,
    initial: StudioWidgetSpec,
    onSave: (StudioWidgetSpec) -> Unit,
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    var spec by remember { mutableStateOf(initial) }
    var locationText by remember {
        mutableStateOf(WidgetFormat.parseWeatherLocation(initial.weatherLocation)?.label.orEmpty())
    }
    var searching by remember { mutableStateOf(false) }
    var searchFailed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val weather = remember(spec.weatherLocation, appWidgetId) {
        WidgetFormat.parseWeatherSnapshot(NativeWidgetPreferences.getWeatherCache(context, appWidgetId))
    }
    val battery = remember { BatteryWidgetProvider.BatteryReading.from(context) }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Text(
                text = stringResource(R.string.widget_studio_title),
                style = MaterialTheme.typography.headlineSmall,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.widget_studio_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(20.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                StudioPreview(spec = spec, weather = weather, battery = battery)
            }

            Spacer(Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.widget_studio_style),
                style = MaterialTheme.typography.titleSmall,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StyleChip(
                    labelRes = R.string.widget_studio_style_filled,
                    selected = spec.style == StudioWidgetSpec.Style.FILLED,
                    onClick = { spec = spec.copy(style = StudioWidgetSpec.Style.FILLED) },
                )
                StyleChip(
                    labelRes = R.string.widget_studio_style_tonal,
                    selected = spec.style == StudioWidgetSpec.Style.TONAL,
                    onClick = { spec = spec.copy(style = StudioWidgetSpec.Style.TONAL) },
                )
                StyleChip(
                    labelRes = R.string.widget_studio_style_transparent,
                    selected = spec.style == StudioWidgetSpec.Style.TRANSPARENT,
                    onClick = { spec = spec.copy(style = StudioWidgetSpec.Style.TRANSPARENT) },
                )
            }

            Spacer(Modifier.height(16.dp))
            StudioToggle(R.string.widget_studio_show_date, spec.showDate) { spec = spec.copy(showDate = it) }
            StudioToggle(R.string.widget_studio_show_weather, spec.showWeather) { spec = spec.copy(showWeather = it) }
            StudioToggle(R.string.widget_studio_show_battery, spec.showBattery) { spec = spec.copy(showBattery = it) }

            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = locationText,
                onValueChange = {
                    locationText = it
                    searchFailed = false
                },
                label = { Text(stringResource(R.string.widget_studio_weather_location)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        val query = locationText.trim()
                        if (query.isEmpty()) return@Button
                        searching = true
                        searchFailed = false
                        scope.launch {
                            val place = withContext(Dispatchers.IO) {
                                runCatching { WeatherClient.geocode(query) }.getOrNull()
                            }
                            searching = false
                            if (place == null) {
                                searchFailed = true
                            } else {
                                spec = spec.copy(
                                    weatherLocation = WidgetFormat.encodeWeatherLocation(place.latitude, place.longitude, place.name),
                                )
                                locationText = place.name
                            }
                        }
                    },
                    enabled = !searching && locationText.isNotBlank(),
                ) {
                    if (searching) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(R.string.widget_studio_search))
                    }
                }
                if (searchFailed) {
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.widget_studio_weather_not_found),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onCancel) {
                    Text(stringResource(android.R.string.cancel))
                }
                Spacer(Modifier.width(8.dp))
                Button(onClick = { onSave(spec) }) {
                    Text(stringResource(R.string.widget_studio_save))
                }
            }
        }
    }
}

@Composable
private fun StudioPreview(
    spec: StudioWidgetSpec,
    weather: WidgetFormat.WeatherSnapshot?,
    battery: BatteryWidgetProvider.BatteryReading,
) {
    val context = LocalContext.current
    val themedContext = remember(context) { wallpaperPreviewContext(context) }
    key(spec) {
        AndroidView(
            modifier = Modifier
                .size(176.dp)
                .clip(RoundedCornerShape(24.dp)),
            factory = { host ->
                FrameLayout(host).apply {
                    val views = StudioWidgetRenderer.render(themedContext, spec, StudioSize.SQUARE, weather, battery)
                    addView(views.apply(themedContext, this))
                }
            },
        )
    }
}

@Composable
private fun StyleChip(labelRes: Int, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(stringResource(labelRes)) },
    )
}

@Composable
private fun StudioToggle(labelRes: Int, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * A context whose `system_*` color resources are replaced by the wallpaper palette, so the preview
 * matches the placed widget. Falls back to the plain context when the platform cannot provide it.
 */
private fun wallpaperPreviewContext(context: Context): Context {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return context
    return runCatching {
        val base = context.createConfigurationContext(context.resources.configuration)
        val wallpaperColors = WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        if (wallpaperColors != null) {
            AccentColorExtractor(base).applyColorsOverride(base, wallpaperColors)
        }
        base
    }.getOrDefault(context)
}
