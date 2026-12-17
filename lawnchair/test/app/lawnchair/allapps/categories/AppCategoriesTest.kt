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
 * Guards the category ids that App Library stores and matches on.
 *
 * A title is translated and can change at any time; an id must not. If an id moved with the
 * language, an app would change category after a locale switch and a stored custom category
 * would stop resolving.
 */
class AppCategoriesTest {

    @Test
    fun potNamesBecomeStableSlugs() {
        assertThat(AppCategories.flowerpot("TOOLS")).isEqualTo("flowerpot:tools")
        assertThat(AppCategories.flowerpot("HOUSE_AND_HOME")).isEqualTo("flowerpot:house-and-home")
        assertThat(AppCategories.flowerpot("Books And Reference"))
            .isEqualTo("flowerpot:books-and-reference")
    }

    @Test
    fun slugIgnoresSurroundingWhitespaceAndRepeatedSeparators() {
        assertThat(AppCategories.slug("  News  ")).isEqualTo("news")
        assertThat(AppCategories.slug("AUTO__AND__VEHICLES")).isEqualTo("auto-and-vehicles")
        assertThat(AppCategories.slug("--tools--")).isEqualTo("tools")
    }

    @Test
    fun customCategoriesKeepTheTitleTheUserTyped() {
        assertThat(AppCategories.custom("  Media  ")).isEqualTo("custom:Media")
        assertThat(AppCategories.custom(null)).isEqualTo("custom:")
    }

    @Test
    fun builtInTitlesDoNotDependOnTheUiLanguage() {
        assertThat(AppCategories.englishTitle(AppCategories.SYSTEM)).isEqualTo("System Apps")
        assertThat(AppCategories.englishTitle(AppCategories.GOOGLE)).isEqualTo("Google Apps")
        assertThat(AppCategories.englishTitle(AppCategories.OTHER)).isEqualTo("Other")
        assertThat(AppCategories.englishTitle("flowerpot:books-and-reference"))
            .isEqualTo("Books And Reference")
    }

    @Test
    fun englishTitlesMatchTheNamesFlowerpotProducedBeforeLocalization() {
        // The Deck names workspace folders with these titles and matches them across sessions.
        // They must stay byte-identical to the old `beautifyName` output.
        assertThat(AppCategories.englishTitle(AppCategories.flowerpot("TOOLS"))).isEqualTo("Tools")
        assertThat(AppCategories.englishTitle(AppCategories.flowerpot("HOUSE_AND_HOME")))
            .isEqualTo("House And Home")
    }

    @Test
    fun customTitlesAreReadBackWithoutTheirPrefix() {
        assertThat(AppCategories.englishTitle(AppCategories.custom("Media"))).isEqualTo("Media")
    }

    @Test
    fun prettifyTitleCasesEveryWord() {
        assertThat(AppCategories.prettify("maps-and-navigation")).isEqualTo("Maps And Navigation")
        assertThat(AppCategories.prettify("")).isEmpty()
    }

    @Test
    fun everyShippedPotHasATranslatedTitle() {
        // Adding a Flowerpot asset without a string resource would silently show English inside a
        // translated library, so the contract is pinned here.
        val shippedPots = setOf(
            "art-and-design",
            "auto-and-vehicles",
            "beauty",
            "books-and-reference",
            "business",
            "comics",
            "communication",
            "dating",
            "education",
            "entertainment",
            "events",
            "finance",
            "food-and-drink",
            "game",
            "health-and-fitness",
            "house-and-home",
            "libraries-and-demo",
            "lifestyle",
            "maps-and-navigation",
            "medical",
            "music",
            "news",
            "parenting",
            "personalization",
            "photography",
            "productivity",
            "shopping",
            "social",
            "sports",
            "tools",
            "video",
            "weather",
        )
        assertThat(AppCategories.translatedSlugs()).containsExactlyElementsIn(shippedPots)
    }
}
