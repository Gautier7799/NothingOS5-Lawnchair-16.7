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

package app.lawnchair.allapps.categories

import android.content.Context

/**
 * Process-wide [CategoryRepository].
 *
 * The file name and key are the ones version 1 already wrote, so an existing install is upgraded
 * in place instead of losing its categories. The file is listed in `res/xml/backupscheme.xml` so
 * the user's categories travel with the rest of the launcher data on backup and device transfer.
 */
object CategoryRepositoryProvider {

    private const val PREFERENCES_NAME = "caddy_custom_categories"
    private const val KEY_CATEGORIES = "categories"

    @Volatile
    private var instance: CategoryRepository? = null

    fun get(context: Context): CategoryRepository = instance ?: synchronized(this) {
        instance ?: CategoryRepository(SharedPreferencesStorage(context.applicationContext))
            .also { instance = it }
    }

    private class SharedPreferencesStorage(context: Context) : CategoryStorage {
        private val preferences =
            context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

        override fun read(): String? = preferences.getString(KEY_CATEGORIES, null)

        // commit() rather than apply(): the caller rebuilds the drawer as soon as this returns,
        // and it must read back exactly what was written.
        override fun write(value: String): Boolean = preferences.edit().putString(KEY_CATEGORIES, value).commit()
    }
}
