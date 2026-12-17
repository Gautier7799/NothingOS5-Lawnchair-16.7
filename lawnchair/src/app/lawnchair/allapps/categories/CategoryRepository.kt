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

import java.util.UUID

/** Where [CategoryRepository] keeps its one JSON document. */
interface CategoryStorage {
    fun read(): String?
    fun write(value: String): Boolean
}

/**
 * The only writer of user-created categories.
 *
 * Everything the drawer and the editor need is here so the two cannot disagree about what is
 * stored: the drawer renders [categories], the editor validates through [duplicateOf] and writes
 * through [add] / [update] / [remove]. A write updates the in-memory copy only when the storage
 * accepted it, so a failed save leaves the UI showing exactly what is on disk.
 */
class CategoryRepository(
    private val storage: CategoryStorage,
    private val idFactory: () -> String = { randomId() },
) {

    private val lock = Any()
    private var cache: List<CategoryRecord>? = null

    fun categories(): List<CategoryRecord> = synchronized(lock) { loaded() }

    /**
     * The stored title that [candidate] collides with, or null when it is free.
     *
     * [extraTitles] are the automatic category names currently on screen: they are not stored,
     * but a user category sharing one of them would put two identically named cards in the drawer.
     */
    fun duplicateOf(candidate: CharSequence?, extraTitles: Collection<String> = emptyList()): String? {
        val wanted = candidate?.toString()?.trim().orEmpty()
        if (wanted.isEmpty()) return null
        return (categories().map { it.title } + extraTitles)
            .firstOrNull { it.trim().equals(wanted, ignoreCase = true) }
    }

    fun add(title: CharSequence, appKeys: Collection<String>): CategoryRecord? = mutate { records ->
        val clean = title.toString().trim()
        val keys = cleanKeys(appKeys)
        if (clean.isEmpty() || keys.isEmpty()) return@mutate null
        if (duplicateOf(clean) != null) return@mutate null
        val record = CategoryRecord(
            id = uniqueId(records),
            title = clean,
            appKeys = keys,
            order = (records.maxOfOrNull { it.order } ?: -1) + 1,
        )
        (records + record) to record
    }

    /** Renames and re-fills a category, keeping its id so its card keeps its identity. */
    fun update(id: String, title: CharSequence, appKeys: Collection<String>): Boolean = mutate { records ->
        val clean = title.toString().trim()
        val keys = cleanKeys(appKeys)
        val index = records.indexOfFirst { it.id == id }
        if (index < 0 || clean.isEmpty() || keys.isEmpty()) return@mutate null
        val taken = records.any { it.id != id && it.title.trim().equals(clean, ignoreCase = true) }
        if (taken) return@mutate null
        val updated = records[index].copy(title = clean, appKeys = keys)
        records.toMutableList().also { it[index] = updated } to true
    } ?: false

    fun remove(id: String): Boolean = mutate { records ->
        val remaining = records.filterNot { it.id == id }
        if (remaining.size == records.size) return@mutate null
        remaining to true
    } ?: false

    /**
     * Moves a category [delta] places within the stored order.
     *
     * Order is renumbered from zero on every move, so a document that accumulated gaps (a
     * removed category leaves one) still swaps with its true neighbour.
     */
    fun move(id: String, delta: Int): Boolean = mutate { records ->
        val ordered = records.sortedBy { it.order }
        val index = ordered.indexOfFirst { it.id == id }
        if (index < 0 || delta == 0) return@mutate null
        val target = (index + delta).coerceIn(0, ordered.lastIndex)
        if (target == index) return@mutate null
        val reordered = ordered.toMutableList().apply {
            add(target, removeAt(index))
        }
        reordered.mapIndexed { position, record -> record.copy(order = position) } to true
    } ?: false

    /** Replaces the whole document, for a restore from a backup. */
    fun replaceAll(records: List<CategoryRecord>): Boolean = mutate {
        records.mapIndexed { index, record -> record.copy(order = index) } to true
    } ?: false

    private fun loaded(): List<CategoryRecord> = cache ?: CategoryJson.decode(storage.read()).also { cache = it }

    private fun <T> mutate(block: (List<CategoryRecord>) -> Pair<List<CategoryRecord>, T>?): T? = synchronized(lock) {
        val next = block(loaded()) ?: return null
        if (!storage.write(CategoryJson.encode(next.first))) return null
        cache = next.first
        next.second
    }

    private fun cleanKeys(appKeys: Collection<String>): List<String> = appKeys.map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    private fun uniqueId(records: List<CategoryRecord>): String {
        val taken = records.mapTo(HashSet()) { it.id }
        var candidate = idFactory()
        while (candidate in taken) candidate = idFactory()
        return candidate
    }

    companion object {
        private fun randomId(): String = "custom:" + UUID.randomUUID().toString().replace("-", "").take(10)
    }
}
