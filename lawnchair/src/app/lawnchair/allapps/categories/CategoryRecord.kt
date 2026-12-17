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

/**
 * One user-created App Library category exactly as it is stored.
 *
 * [id] is opaque and independent of [title] so renaming a category keeps its identity: a
 * title-derived id (see [AppCategories.custom]) would give the renamed card a new `DiffUtil`
 * identity and let it trade contents with a neighbour.
 *
 * [appKeys] are `ComponentKey` strings. A key whose app is uninstalled stays in the record, so
 * reinstalling the app puts it back in its category instead of dropping it.
 *
 * [order] is the position the user sees; it is stored explicitly so removing a category does not
 * renumber the rest.
 */
data class CategoryRecord(
    val id: String,
    val title: String,
    val appKeys: List<String>,
    val order: Int,
)
