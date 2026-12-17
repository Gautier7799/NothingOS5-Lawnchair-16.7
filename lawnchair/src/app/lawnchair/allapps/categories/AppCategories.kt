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
import com.android.launcher3.R
import java.util.Locale

/**
 * Stable identifiers and localized titles for the built-in app categories.
 *
 * The id, never the title, is a category's identity. Titles are translated, so keying anything on
 * the title would move an app to a different category, or hand a card's contents to another card,
 * as soon as the user changes language.
 */
object AppCategories {

    const val SYSTEM = "builtin:system"
    const val GOOGLE = "builtin:google"
    const val OTHER = "builtin:other"

    /** Generated card for apps installed in the last [RecentlyAdded.WINDOW_DAYS] days. */
    const val RECENT = RecentlyAdded.ID
    const val FLOWERPOT_PREFIX = "flowerpot:"
    const val CUSTOM_PREFIX = "custom:"

    /** Id of the category a Flowerpot pot named [name] produces. */
    fun flowerpot(name: String): String = FLOWERPOT_PREFIX + slug(name)

    /** Id of a user-created category, derived from the title the user typed. */
    fun custom(title: CharSequence?): String = CUSTOM_PREFIX + title?.toString().orEmpty().trim()

    /** Lowercase, hyphenated form of [name]; stable across rebuilds and locales. */
    fun slug(name: String): String = name.trim().lowercase(Locale.ROOT)
        .replace(NON_ALPHANUMERIC, "-")
        .trim('-')

    /** The title to show for [id], translated when the build ships a translation. */
    fun title(context: Context, id: String): String = when {
        id == SYSTEM -> context.getString(R.string.app_category_system)
        id == GOOGLE -> context.getString(R.string.app_category_google)
        id == OTHER -> context.getString(R.string.app_category_other)
        id == RECENT -> context.getString(R.string.app_category_recent)
        id.startsWith(FLOWERPOT_PREFIX) -> flowerpotTitle(context, id.removePrefix(FLOWERPOT_PREFIX))
        id.startsWith(CUSTOM_PREFIX) -> id.removePrefix(CUSTOM_PREFIX)
        else -> id
    }

    private fun flowerpotTitle(context: Context, potSlug: String): String {
        val resource = flowerpotTitles[potSlug]
        return if (resource != null) context.getString(resource) else prettify(potSlug)
    }

    /**
     * Untranslated English title for [id].
     *
     * Used where the title is written to storage or compared across sessions (the Deck names
     * folders after a category), so a language change cannot rename existing data.
     */
    fun englishTitle(id: String): String = when {
        id == SYSTEM -> "System Apps"
        id == GOOGLE -> "Google Apps"
        id == OTHER -> "Other"
        id == RECENT -> "Recently added"
        id.startsWith(FLOWERPOT_PREFIX) -> prettify(id.removePrefix(FLOWERPOT_PREFIX))
        id.startsWith(CUSTOM_PREFIX) -> id.removePrefix(CUSTOM_PREFIX)
        else -> id
    }

    /**
     * Fallback title for a pot that ships no translation:
     * `books-and-reference` -> `Books And Reference`.
     */
    fun prettify(slug: String): String = slug.split('-')
        .filter { it.isNotEmpty() }
        .joinToString(" ") { word -> word.replaceFirstChar { it.titlecase(Locale.getDefault()) } }

    /** Slugs that have a translated title. A new pot without an entry falls back to [prettify]. */
    internal fun translatedSlugs(): Set<String> = flowerpotTitles.keys

    private val NON_ALPHANUMERIC = Regex("[^a-z0-9]+")

    private val flowerpotTitles = mapOf(
        "art-and-design" to R.string.app_category_art_and_design,
        "auto-and-vehicles" to R.string.app_category_auto_and_vehicles,
        "beauty" to R.string.app_category_beauty,
        "books-and-reference" to R.string.app_category_books_and_reference,
        "business" to R.string.app_category_business,
        "comics" to R.string.app_category_comics,
        "communication" to R.string.app_category_communication,
        "dating" to R.string.app_category_dating,
        "education" to R.string.app_category_education,
        "entertainment" to R.string.app_category_entertainment,
        "events" to R.string.app_category_events,
        "finance" to R.string.app_category_finance,
        "food-and-drink" to R.string.app_category_food_and_drink,
        "game" to R.string.app_category_game,
        "health-and-fitness" to R.string.app_category_health_and_fitness,
        "house-and-home" to R.string.app_category_house_and_home,
        "libraries-and-demo" to R.string.app_category_libraries_and_demo,
        "lifestyle" to R.string.app_category_lifestyle,
        "maps-and-navigation" to R.string.app_category_maps_and_navigation,
        "medical" to R.string.app_category_medical,
        "music" to R.string.app_category_music,
        "news" to R.string.app_category_news,
        "parenting" to R.string.app_category_parenting,
        "personalization" to R.string.app_category_personalization,
        "photography" to R.string.app_category_photography,
        "productivity" to R.string.app_category_productivity,
        "shopping" to R.string.app_category_shopping,
        "social" to R.string.app_category_social,
        "sports" to R.string.app_category_sports,
        "tools" to R.string.app_category_tools,
        "video" to R.string.app_category_video,
        "weather" to R.string.app_category_weather,
    )
}
