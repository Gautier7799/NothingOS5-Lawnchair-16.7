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

import org.json.JSONArray
import org.json.JSONObject

/**
 * On-disk format for the user's App Library categories.
 *
 * Version 1 was a bare JSON array of `{title, apps}` with no id and no explicit order, and it is
 * still what an un-migrated install holds. [decode] reads both shapes and never throws: a
 * corrupted or truncated value costs the user their categories only until the next successful
 * save, so failing the whole drawer over it would be worse than starting empty.
 *
 * A version 1 record has no id, so it gets one derived from its title. Titles were unique under
 * the old editor, and the suffix counter keeps the mapping stable if two titles normalise to the
 * same id.
 */
object CategoryJson {

    const val VERSION = 2

    private const val KEY_VERSION = "version"
    private const val KEY_CATEGORIES = "categories"
    private const val KEY_ID = "id"
    private const val KEY_TITLE = "title"
    private const val KEY_APPS = "apps"
    private const val KEY_ORDER = "order"

    fun decode(raw: String?): List<CategoryRecord> {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return emptyList()
        return runCatching {
            if (text.startsWith("[")) decodeLegacy(JSONArray(text)) else decodeCurrent(JSONObject(text))
        }.getOrDefault(emptyList())
    }

    fun encode(records: List<CategoryRecord>): String {
        val categories = JSONArray()
        records.sortedBy { it.order }.forEach { record ->
            categories.put(
                JSONObject()
                    .put(KEY_ID, record.id)
                    .put(KEY_TITLE, record.title)
                    .put(KEY_APPS, JSONArray(record.appKeys))
                    .put(KEY_ORDER, record.order),
            )
        }
        return JSONObject()
            .put(KEY_VERSION, VERSION)
            .put(KEY_CATEGORIES, categories)
            .toString()
    }

    private fun decodeCurrent(json: JSONObject): List<CategoryRecord> {
        val array = json.optJSONArray(KEY_CATEGORIES) ?: return emptyList()
        val usedIds = linkedSetOf<String>()
        val records = ArrayList<CategoryRecord>(array.length())
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val title = item.optString(KEY_TITLE).trim()
            if (title.isEmpty()) continue
            val storedId = item.optString(KEY_ID).trim()
            val id = if (storedId.isNotEmpty() && usedIds.add(storedId)) {
                storedId
            } else {
                uniqueId(title, usedIds)
            }
            records += CategoryRecord(id, title, appKeys(item), item.optInt(KEY_ORDER, index))
        }
        return records.sortedWith(compareBy({ it.order }, { it.title }))
    }

    private fun decodeLegacy(array: JSONArray): List<CategoryRecord> {
        val usedIds = linkedSetOf<String>()
        val records = ArrayList<CategoryRecord>(array.length())
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val title = item.optString(KEY_TITLE).trim()
            if (title.isEmpty()) continue
            records += CategoryRecord(uniqueId(title, usedIds), title, appKeys(item), index)
        }
        return records
    }

    private fun appKeys(item: JSONObject): List<String> {
        val array = item.optJSONArray(KEY_APPS) ?: return emptyList()
        val keys = LinkedHashSet<String>(array.length())
        for (index in 0 until array.length()) {
            val key = array.optString(index).trim()
            if (key.isNotEmpty()) keys += key
        }
        return keys.toList()
    }

    private fun uniqueId(title: String, used: MutableSet<String>): String {
        val base = AppCategories.custom(title)
        if (used.add(base)) return base
        var suffix = 2
        while (true) {
            val candidate = "$base-$suffix"
            if (used.add(candidate)) return candidate
            suffix++
        }
    }
}
