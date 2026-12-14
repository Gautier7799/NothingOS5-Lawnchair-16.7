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

package app.lawnchair.ui.preferences.destinations

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import app.lawnchair.idroid.IdroidLauncher
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.components.layout.PreferenceTemplate

@Composable
fun IosPreferences(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs = preferenceManager()
    val installed = remember { IdroidLauncher.isInstalled(context) }

    PreferenceLayout(
        label = "iOS / iDroid",
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        PreferenceGroup(heading = "iDroid") {
            if (installed) {
                SwitchPreference(
                    adapter = prefs.showIdroidCard.getAdapter(),
                    label = "Show iOS card in the app drawer",
                    description = "Adds an iOS card next to the Caddy categories.",
                )
                PreferenceTemplate(
                    title = { Text("Open iDroid") },
                    description = { Text("Runs iOS inside an ordinary app.") },
                    onClick = { IdroidLauncher.open(context) },
                )
                PreferenceTemplate(
                    title = { Text("iDroid settings") },
                    description = { Text("Opens iDroid's own settings.") },
                    onClick = { IdroidLauncher.openSettings(context) },
                )
            } else {
                PreferenceTemplate(
                    title = { Text("iDroid is not installed") },
                    description = {
                        Text(
                            "Install iDroid from github.com/tiann/iDroid to run iOS on this device.",
                        )
                    },
                )
            }
        }
    }
}
