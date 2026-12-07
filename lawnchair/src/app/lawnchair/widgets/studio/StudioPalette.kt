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

package app.lawnchair.widgets.studio

import com.android.launcher3.R

/**
 * Maps a [StudioWidgetSpec.Style] to the shared card drawable.
 *
 * Kept pure so the pairing can be unit tested without a device. The drawable's colors are
 * resource references, so the host can remap them from the wallpaper after inflation.
 */
internal fun studioCardBackground(style: StudioWidgetSpec.Style): Int = when (style) {
    StudioWidgetSpec.Style.FILLED -> R.drawable.widget_card_background
    StudioWidgetSpec.Style.TONAL -> R.drawable.widget_card_background_tonal
    StudioWidgetSpec.Style.TRANSPARENT -> R.drawable.widget_card_background_transparent
}
