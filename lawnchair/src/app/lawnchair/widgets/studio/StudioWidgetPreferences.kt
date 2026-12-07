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

import android.content.Context
import android.content.SharedPreferences

/** Per-instance storage for [StudioWidgetSpec], keyed by app widget id. */
object StudioWidgetPreferences {

    private const val FILE_NAME = "lawnchair_widget_studio"
    private const val KEY_PREFIX = "spec_"

    private fun prefs(context: Context): SharedPreferences = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    private fun key(appWidgetId: Int) = "$KEY_PREFIX$appWidgetId"

    fun get(context: Context, appWidgetId: Int): StudioWidgetSpec = StudioWidgetSpec.decode(prefs(context).getString(key(appWidgetId), null))

    fun set(context: Context, appWidgetId: Int, spec: StudioWidgetSpec) {
        prefs(context).edit().putString(key(appWidgetId), spec.encode()).apply()
    }

    fun delete(context: Context, appWidgetId: Int) {
        prefs(context).edit().remove(key(appWidgetId)).apply()
    }
}
