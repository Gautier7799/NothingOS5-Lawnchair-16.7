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

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** What the drawer and the category editor are allowed to assume about stored categories. */
class CategoryRepositoryTest {

    private class FakeStorage(
        var value: String? = null,
        var failWrites: Boolean = false,
    ) : CategoryStorage {
        override fun read(): String? = value

        override fun write(value: String): Boolean {
            if (failWrites) return false
            this.value = value
            return true
        }
    }

    private var nextId = 0

    private fun repository(storage: FakeStorage) = CategoryRepository(storage) { "custom:id${nextId++}" }

    @Test
    fun addTrimsTitleAndDropsRepeatedApps() {
        val repository = repository(FakeStorage())

        val record = repository.add("  Media  ", listOf("a#0", "b#0", "a#0"))

        assertThat(record?.title).isEqualTo("Media")
        assertThat(record?.appKeys).containsExactly("a#0", "b#0").inOrder()
        assertThat(record?.order).isEqualTo(0)
    }

    @Test
    fun duplicateAndEmptyTitlesAreRejected() {
        val repository = repository(FakeStorage())
        repository.add("Media", listOf("a#0"))

        assertThat(repository.add("media", listOf("b#0"))).isNull()
        assertThat(repository.add("  ", listOf("b#0"))).isNull()
        assertThat(repository.add("Empty", emptyList())).isNull()
    }

    @Test
    fun renameKeepsTheIdSoTheCardKeepsItsIdentity() {
        val repository = repository(FakeStorage())
        val media = repository.add("Media", listOf("a#0"))!!
        repository.add("Work", listOf("b#0"))

        assertThat(repository.update(media.id, "Personal", listOf("a#0", "c#0"))).isTrue()
        assertThat(repository.categories().first().id).isEqualTo(media.id)
        assertThat(repository.categories().first().title).isEqualTo("Personal")
        assertThat(repository.update(media.id, "Work", listOf("a#0"))).isFalse()
        assertThat(repository.update("custom:missing", "X", listOf("a#0"))).isFalse()
    }

    @Test
    fun removeReportsWhetherAnythingWasRemoved() {
        val repository = repository(FakeStorage())
        val media = repository.add("Media", listOf("a#0"))!!

        assertThat(repository.remove(media.id)).isTrue()
        assertThat(repository.remove(media.id)).isFalse()
        assertThat(repository.categories()).isEmpty()
    }

    @Test
    fun failedWriteLeavesTheVisibleCategoriesUntouched() {
        val storage = FakeStorage()
        val repository = repository(storage)
        repository.add("Media", listOf("a#0"))

        storage.failWrites = true

        assertThat(repository.add("Blocked", listOf("b#0"))).isNull()
        assertThat(repository.categories().map { it.title }).containsExactly("Media")
    }

    @Test
    fun storedCategoriesSurviveANewRepository() {
        val storage = FakeStorage()
        repository(storage).add("Media", listOf("a#0"))

        assertThat(repository(storage).categories().map { it.title }).containsExactly("Media")
    }

    @Test
    fun versionOneDocumentIsUpgradedOnTheFirstWrite() {
        val storage = FakeStorage("""[{"title":"Old","apps":["a#0"]}]""")
        val repository = repository(storage)

        assertThat(repository.categories().map { it.title }).containsExactly("Old")
        repository.add("Second", listOf("b#0"))

        val upgraded = CategoryJson.decode(storage.value)
        assertThat(upgraded.map { it.title }).containsExactly("Old", "Second").inOrder()
        assertThat(upgraded[0].id).isEqualTo("custom:Old")
    }

    @Test
    fun moveSwapsWithItsNeighbourAndRenumbers() {
        val repository = repository(FakeStorage())
        val a = repository.add("A", listOf("a#0"))!!
        val b = repository.add("B", listOf("b#0"))!!
        val c = repository.add("C", listOf("c#0"))!!

        assertThat(repository.move(c.id, -1)).isTrue()
        assertThat(repository.categories().map { it.title }).containsExactly("A", "C", "B").inOrder()
        assertThat(repository.categories().map { it.order }).containsExactly(0, 1, 2).inOrder()

        assertThat(repository.move(b.id, -1)).isTrue()
        assertThat(repository.categories().map { it.title }).containsExactly("A", "B", "C").inOrder()

        assertThat(repository.move(a.id, -1)).isFalse()
        assertThat(repository.move(c.id, 1)).isFalse()
        assertThat(repository.move("custom:missing", 1)).isFalse()
    }

    @Test
    fun duplicateCheckSeesStoredAndOnScreenTitles() {
        val repository = repository(FakeStorage())
        repository.add("Media", listOf("a#0"))

        assertThat(repository.duplicateOf(" media ", emptyList())).isEqualTo("Media")
        assertThat(repository.duplicateOf("Games", listOf("Games"))).isEqualTo("Games")
        assertThat(repository.duplicateOf("Free", listOf("Games"))).isNull()
        assertThat(repository.duplicateOf(null)).isNull()
    }
}
