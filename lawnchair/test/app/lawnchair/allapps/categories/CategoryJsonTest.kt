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

/**
 * The upgrade path from the version 1 document.
 *
 * Version 1 is what every existing install holds: a bare array of `{title, apps}`. Losing it, or
 * reading it back under a different id, would silently drop the categories a user built.
 */
class CategoryJsonTest {

    @Test
    fun legacyArrayBecomesRecordsWithStableIds() {
        val migrated = CategoryJson.decode(
            """[{"title":"Media","apps":["a#0","b#0"]},{"title":"Work","apps":["c#0"]}]""",
        )

        assertThat(migrated.map { it.title }).containsExactly("Media", "Work").inOrder()
        assertThat(migrated.map { it.id }).containsExactly("custom:Media", "custom:Work").inOrder()
        assertThat(migrated.map { it.order }).containsExactly(0, 1).inOrder()
        assertThat(migrated[0].appKeys).containsExactly("a#0", "b#0").inOrder()
    }

    @Test
    fun versionTwoRoundTrips() {
        val records = listOf(
            CategoryRecord("custom:abc123", "Media", listOf("a#0", "b#0"), 0),
            CategoryRecord("custom:def456", "Work", listOf("c#0"), 1),
        )

        assertThat(CategoryJson.decode(CategoryJson.encode(records))).isEqualTo(records)
    }

    @Test
    fun brokenDocumentCostsOnlyItsCategories() {
        assertThat(CategoryJson.decode(null)).isEmpty()
        assertThat(CategoryJson.decode("")).isEmpty()
        assertThat(CategoryJson.decode("not json")).isEmpty()
        assertThat(CategoryJson.decode("""{"version":2}""")).isEmpty()
        assertThat(CategoryJson.decode("""[{"title":"  ","apps":[]}]""")).isEmpty()
    }

    @Test
    fun duplicateIdsAreRepairedInsteadOfMerged() {
        val decoded = CategoryJson.decode(
            """{"version":2,"categories":[""" +
                """{"id":"custom:x","title":"One","apps":["a"],"order":0},""" +
                """{"id":"custom:x","title":"Two","apps":["b"],"order":1}]}""",
        )

        assertThat(decoded).hasSize(2)
        assertThat(decoded.map { it.id }.toSet()).hasSize(2)
        assertThat(decoded[1].id).isEqualTo("custom:Two")
    }

    @Test
    fun recordsAreReadBackInStoredOrder() {
        val decoded = CategoryJson.decode(
            """{"version":2,"categories":[""" +
                """{"id":"custom:b","title":"B","apps":["b"],"order":5},""" +
                """{"id":"custom:a","title":"A","apps":["a"],"order":2}]}""",
        )

        assertThat(decoded.map { it.title }).containsExactly("A", "B").inOrder()
    }
}
